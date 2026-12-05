package com.varshudev.a1swaara.wrapped

import android.content.Context
import com.varshudev.a1swaara.Database
import com.varshudev.a1swaara.cloud.GlobalTopListener
import com.varshudev.a1swaara.cloud.SwaaraCloudAuth
import com.varshudev.a1swaara.cloud.SwaaraCommunityCharts
import com.varshudev.a1swaara.cloud.SwaaraTopListenerManager
import com.varshudev.a1swaara.cloud.TrendingSong
import com.varshudev.a1swaara.cloud.UserListeningStats
import com.varshudev.a1swaara.models.EventWithSong
import com.varshudev.a1swaara.models.Format
import com.varshudev.a1swaara.models.Song
import com.varshudev.a1swaara.service.LOCAL_KEY_PREFIX
import com.varshudev.a1swaara.ui.screens.home.SwaaraArtistDisplayItem
import com.varshudev.a1swaara.ui.screens.home.SwaaraHomeFeedCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure analytics + live data aggregator for Swaara Wrap.
 * Combines unpruned Song playtime, timestamped Events, Format quality tiers,
 * SwaaraTopListenerManager stats, and global community charts without mock data.
 */
object SwaaraWrappedAggregator {
    const val MIN_PERSONAL_SONGS = 3
    const val MIN_PERSONAL_MINUTES = 5L
    const val HOME_BANNER_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L

    private const val ESTIMATED_PLAY_MS = 210_000L // Fallback duration when only play count is available

    /**
     * Checks whether the 7-day Home Screen launch banner window is active.
     * Callers stamp `firstSeenMs` once when the user first opens Home after updating.
     */
    fun isWithinHomeBannerWindow(firstSeenMs: Long, nowMs: Long): Boolean {
        if (firstSeenMs <= 0L) return true
        val elapsed = nowMs - firstSeenMs
        return elapsed in 0L until HOME_BANNER_WINDOW_MS
    }

    suspend fun buildSummary(
        context: Context,
        requestedTimeframe: WrappedTimeframe? = null,
        targetYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        nowMs: Long = System.currentTimeMillis()
    ): SwaaraWrappedSummary = withContext(Dispatchers.IO) {
        val auth = SwaaraCloudAuth.getInstance(context)
        val listenerName = auth.displayName.ifBlank { "Music Lover" }
        val listenerAvatarUrl = auth.avatarUrl

        val playedSongs = runCatching { Database.playedSongsSnapshot() }.getOrDefault(emptyList())
        val allEvents = runCatching { Database.allEventsSnapshot() }.getOrDefault(emptyList())
        val songArtists = runCatching { Database.songArtistsSnapshot() }.getOrDefault(emptyList())
        val formats = runCatching { Database.formatsSnapshot() }.getOrDefault(emptyList())
        val userStats = runCatching { SwaaraTopListenerManager.getUserStats(context) }
            .getOrDefault(SwaaraTopListenerManager.getLocalUserStats(context))

        val hasPersonal = hasSufficientPersonalHistory(playedSongs, allEvents, userStats)

        val effectiveTimeframe = when {
            requestedTimeframe == WrappedTimeframe.COMMUNITY_GLOBAL -> WrappedTimeframe.COMMUNITY_GLOBAL
            requestedTimeframe != null && hasPersonal -> requestedTimeframe
            requestedTimeframe != null && !hasPersonal -> WrappedTimeframe.COMMUNITY_GLOBAL
            hasPersonal -> WrappedTimeframe.CURRENT_YEAR
            else -> WrappedTimeframe.COMMUNITY_GLOBAL
        }

        if (effectiveTimeframe == WrappedTimeframe.COMMUNITY_GLOBAL) {
            val trendingDeferred = async {
                runCatching { SwaaraCommunityCharts.getTrendingSongs(limit = 50) }.getOrDefault(emptyList())
            }
            val leaderboardDeferred = async {
                runCatching { SwaaraTopListenerManager.getGlobalLeaderboard(limit = 50) }.getOrDefault(emptyList())
            }

            var trending = trendingDeferred.await()
            val leaders = leaderboardDeferred.await()

            if (trending.isEmpty()) {
                val cachedLanguage = context.getSharedPreferences("swaara_prefs", Context.MODE_PRIVATE)
                    .getString("active_language", "for_you") ?: "for_you"
                SwaaraHomeFeedCache.loadFromDiskIfNeeded(context, cachedLanguage)
                trending = buildTrendingFallbackFromFeedCache()
            }

            return@withContext aggregateCommunity(
                year = targetYear,
                listenerName = listenerName,
                listenerAvatarUrl = listenerAvatarUrl,
                hasPersonalHistory = hasPersonal,
                trendingSongs = trending,
                globalLeaders = leaders,
                cachedArtists = SwaaraHomeFeedCache.liveArtists
            )
        }

        aggregatePersonal(
            timeframe = effectiveTimeframe,
            targetYear = targetYear,
            listenerName = listenerName,
            listenerAvatarUrl = listenerAvatarUrl,
            playedSongs = playedSongs,
            events = allEvents,
            songArtists = songArtists,
            formats = formats,
            userStats = userStats
        )
    }

    fun hasSufficientPersonalHistory(
        playedSongs: List<Song>,
        events: List<EventWithSong>,
        userStats: UserListeningStats
    ): Boolean {
        val uniqueSongs = max(playedSongs.size, events.map { it.song.id }.distinct().size)
        val totalMs = max(
            playedSongs.sumOf { it.totalPlayTimeMs },
            (userStats.totalHours * 3_600_000.0).toLong()
        )
        return uniqueSongs >= MIN_PERSONAL_SONGS && (totalMs / 60_000L) >= MIN_PERSONAL_MINUTES
    }

    /**
     * Pure Kotlin aggregator for a user's personal listening history.
     * Supports year-scoped Event filtering while merging unpruned Song.totalPlayTimeMs
     * and SwaaraTopListenerManager totals so lifetime streams remain intact.
     */
    fun aggregatePersonal(
        timeframe: WrappedTimeframe,
        targetYear: Int,
        listenerName: String,
        listenerAvatarUrl: String?,
        playedSongs: List<Song>,
        events: List<EventWithSong>,
        songArtists: List<SongArtistJoined>,
        formats: List<Format>,
        userStats: UserListeningStats,
        timeZone: TimeZone = TimeZone.getDefault()
    ): SwaaraWrappedSummary {
        val cal = Calendar.getInstance(timeZone)
        val yearEvents = if (timeframe == WrappedTimeframe.CURRENT_YEAR) {
            events.filter {
                cal.timeInMillis = it.event.timestamp
                cal.get(Calendar.YEAR) == targetYear
            }
        } else {
            events
        }

        val artistsBySongId = songArtists.groupBy { it.songId }
        val formatBySongId = formats.associateBy { it.songId }

        val songAccum = linkedMapOf<String, MutableSongAccum>()

        // Always seed with unpruned lifetime Song records so pruned Events never erase top favorites
        for (song in playedSongs) {
            if (song.totalPlayTimeMs <= 0L) continue
            songAccum[song.id] = MutableSongAccum(
                songId = song.id,
                title = song.title.ifBlank { "Track" },
                artistsText = song.artistsText?.takeIf { it.isNotBlank() } ?: "Independent Artist",
                playTimeMs = song.totalPlayTimeMs,
                playCount = max(1, (song.totalPlayTimeMs / ESTIMATED_PLAY_MS).toInt()),
                thumbnailUrl = resolveSongThumbnail(song.id, song.thumbnailUrl)
            )
        }

        // Refine play counts & event-based sessions; for CURRENT_YEAR when Event timestamps span many entries,
        // fold event playTimes cleanly without dropping unpruned songs.
        val eventPlayCountsBySong = mutableMapOf<String, Int>()
        val eventPlayMsBySong = mutableMapOf<String, Long>()
        for (ew in yearEvents) {
            val s = ew.song
            eventPlayCountsBySong[s.id] = (eventPlayCountsBySong[s.id] ?: 0) + 1
            eventPlayMsBySong[s.id] = (eventPlayMsBySong[s.id] ?: 0L) + max(0L, ew.event.playTime)
            if (s.id !in songAccum && ew.event.playTime > 0L) {
                songAccum[s.id] = MutableSongAccum(
                    songId = s.id,
                    title = s.title.ifBlank { "Track" },
                    artistsText = s.artistsText?.takeIf { it.isNotBlank() } ?: "Independent Artist",
                    playTimeMs = ew.event.playTime,
                    playCount = 1,
                    thumbnailUrl = resolveSongThumbnail(s.id, s.thumbnailUrl)
                )
            }
        }

        for ((songId, accum) in songAccum) {
            val eventCount = eventPlayCountsBySong[songId] ?: 0
            if (eventCount > accum.playCount) {
                accum.playCount = eventCount
            }
            val eventMs = eventPlayMsBySong[songId] ?: 0L
            if (eventMs > accum.playTimeMs) {
                accum.playTimeMs = eventMs
            }
        }

        val rankedSongs = songAccum.values
            .sortedWith(compareByDescending<MutableSongAccum> { it.playTimeMs }.thenByDescending { it.playCount })
            .map {
                WrappedSongStat(
                    songId = it.songId,
                    title = it.title,
                    artistName = it.artistsText,
                    playTimeMs = it.playTimeMs,
                    playCount = it.playCount,
                    thumbnailUrl = it.thumbnailUrl
                )
            }

        // Aggregate Artists preferring canonical SongArtistMap joins, falling back cleanly to normalized artistsText
        val artistAccum = linkedMapOf<String, MutableArtistAccum>()
        for (songStat in rankedSongs) {
            val mappedArtists = artistsBySongId[songStat.songId].orEmpty()
            if (mappedArtists.isNotEmpty()) {
                for (joined in mappedArtists) {
                    val cleanName = joined.artistName?.trim().orEmpty()
                    if (cleanName.isBlank()) continue
                    val key = cleanName.lowercase()
                    val entry = artistAccum.getOrPut(key) {
                        MutableArtistAccum(
                            artistId = joined.artistId,
                            name = cleanName,
                            thumbnailUrl = joined.artistThumbnailUrl ?: songStat.thumbnailUrl
                        )
                    }
                    entry.playTimeMs += songStat.playTimeMs
                    entry.playCount += songStat.playCount
                    if (entry.thumbnailUrl.isNullOrBlank()) {
                        entry.thumbnailUrl = joined.artistThumbnailUrl ?: songStat.thumbnailUrl
                    }
                }
            } else {
                val parsedNames = parseArtistNames(songStat.artistName)
                for (artistName in parsedNames) {
                    val key = artistName.lowercase()
                    val entry = artistAccum.getOrPut(key) {
                        MutableArtistAccum(
                            artistId = "artist_${key.hashCode()}",
                            name = artistName,
                            thumbnailUrl = songStat.thumbnailUrl
                        )
                    }
                    entry.playTimeMs += songStat.playTimeMs
                    entry.playCount += songStat.playCount
                    if (entry.thumbnailUrl.isNullOrBlank()) {
                        entry.thumbnailUrl = songStat.thumbnailUrl
                    }
                }
            }
        }

        val rankedArtists = artistAccum.values
            .sortedWith(compareByDescending<MutableArtistAccum> { it.playTimeMs }.thenByDescending { it.playCount })
            .map {
                WrappedArtistStat(
                    artistId = it.artistId,
                    name = it.name,
                    playTimeMs = it.playTimeMs,
                    playCount = it.playCount,
                    thumbnailUrl = it.thumbnailUrl
                )
            }

        val songTotalMs = rankedSongs.sumOf { it.playTimeMs }
        val cloudStatsMs = (userStats.totalHours * 3_600_000.0).toLong()
        val combinedTotalMs = max(songTotalMs, cloudStatsMs)
        val totalMinutes = max(1L, combinedTotalMs / 60_000L)
        val totalHours = (totalMinutes / 60.0).roundToInt()

        val streakDays = max(computeLongestStreakDays(events, timeZone), userStats.streakDays)
        val peakHour24 = computePeakHour(yearEvents.ifEmpty { events }, timeZone)
        val peakHourLabel = formatHourWindow(peakHour24)

        val qualityPct = computeHighQualityPercentage(rankedSongs, formatBySongId)

        val topArtist = rankedArtists.firstOrNull()
        val topArtistShare = if (topArtist != null && songTotalMs > 0L) {
            ((topArtist.playTimeMs * 100.0) / songTotalMs).roundToInt().coerceIn(1, 100)
        } else 0
        val topArtistFanBadge = when {
            topArtistShare >= 30 || (topArtist?.playCount ?: 0) >= 80 -> "Top 1% Fan"
            topArtistShare >= 15 || (topArtist?.playCount ?: 0) >= 35 -> "Core Superfan"
            else -> "Dedicated Listener"
        }

        val totalPlaysCount = max(
            rankedSongs.sumOf { it.playCount.toLong() },
            userStats.totalTracks
        )

        val persona = computePersona(
            peakHour24 = peakHour24,
            artistCount = rankedArtists.size,
            topArtistSharePct = topArtistShare,
            qualityPct = qualityPct,
            totalMinutes = totalMinutes
        )

        val topSong = rankedSongs.firstOrNull()
        val topSongSharePct = if (topSong != null && songTotalMs > 0L) {
            ((topSong.playTimeMs * 100.0) / songTotalMs).roundToInt().coerceIn(1, 100)
        } else 0

        val roastReport = computePersonalRoast(
            totalMinutes = totalMinutes,
            uniqueSongsCount = rankedSongs.size,
            totalPlaysCount = totalPlaysCount,
            streakDays = streakDays,
            peakHour24 = peakHour24,
            peakHourLabel = peakHourLabel,
            qualityPct = qualityPct,
            artistCount = rankedArtists.size,
            topArtist = topArtist,
            topArtistSharePct = topArtistShare,
            topSong = topSong,
            topSongSharePct = topSongSharePct
        )
        val funnyReport = computeFunnyReport(
            isCommunity = false,
            totalMinutes = totalMinutes,
            uniqueSongsCount = rankedSongs.size,
            totalPlaysCount = totalPlaysCount,
            streakDays = streakDays,
            peakHourLabel = peakHourLabel,
            qualityPct = qualityPct,
            topArtist = topArtist,
            topSong = topSong
        )
        val sadReport = computeSadReport(
            isCommunity = false,
            totalMinutes = totalMinutes,
            streakDays = streakDays,
            peakHour24 = peakHour24,
            peakHourLabel = peakHourLabel,
            topArtist = topArtist,
            topSong = topSong,
            topSongSharePct = topSongSharePct
        )
        val memeTemplates = buildIndianMemeTemplates(
            isCommunity = false,
            year = targetYear,
            totalMinutes = totalMinutes,
            totalHours = totalHours,
            uniqueSongsCount = rankedSongs.size,
            totalPlaysCount = totalPlaysCount,
            streakDays = streakDays,
            peakHourLabel = peakHourLabel,
            qualityPct = qualityPct,
            topArtist = topArtist,
            topSong = topSong
        )

        return SwaaraWrappedSummary(
            timeframe = timeframe,
            year = targetYear,
            isCommunityFallback = false,
            hasPersonalHistory = true,
            listenerName = listenerName,
            listenerAvatarUrl = listenerAvatarUrl,
            totalMinutes = totalMinutes,
            totalHours = totalHours,
            uniqueSongsCount = rankedSongs.size,
            totalPlaysCount = totalPlaysCount,
            streakDays = streakDays,
            peakHour24 = peakHour24,
            peakHourLabel = peakHourLabel,
            topArtists = rankedArtists.take(10),
            topSongs = rankedSongs.take(25),
            topArtistFanBadge = topArtistFanBadge,
            hiResOrMaxPercentage = qualityPct,
            persona = persona,
            roastReport = roastReport,
            funnyReport = funnyReport,
            sadReport = sadReport,
            memeTemplates = memeTemplates
        )
    }

    /**
     * Pure aggregator for the Default Global Community Wrap (shown automatically to new users
     * or whenever anyone selects "Swaara Global"). Uses real community_trending & user_stats data.
     */
    fun aggregateCommunity(
        year: Int,
        listenerName: String,
        listenerAvatarUrl: String?,
        hasPersonalHistory: Boolean,
        trendingSongs: List<TrendingSong>,
        globalLeaders: List<GlobalTopListener>,
        cachedArtists: List<SwaaraArtistDisplayItem> = emptyList()
    ): SwaaraWrappedSummary {
        val songs = trendingSongs
            .filter { it.songId.isNotBlank() && it.title.isNotBlank() }
            .sortedByDescending { it.playCount }
            .map { ts ->
                val estMs = max(1L, ts.playCount) * ESTIMATED_PLAY_MS
                WrappedSongStat(
                    songId = ts.songId,
                    title = ts.title,
                    artistName = ts.artist.ifBlank { "Featured Artist" },
                    playTimeMs = estMs,
                    playCount = max(1, ts.playCount.toInt()),
                    thumbnailUrl = resolveSongThumbnail(ts.songId, ts.artworkUrl)
                )
            }

        val artistThumbLookup = cachedArtists.associateBy({ it.name.trim().lowercase() }, { it.thumbnailUrl })
        val artistAccum = linkedMapOf<String, MutableArtistAccum>()

        for (song in songs) {
            val names = parseArtistNames(song.artistName)
            for (name in names) {
                val key = name.lowercase()
                val entry = artistAccum.getOrPut(key) {
                    MutableArtistAccum(
                        artistId = "community_${key.hashCode()}",
                        name = name,
                        thumbnailUrl = artistThumbLookup[key] ?: song.thumbnailUrl
                    )
                }
                entry.playTimeMs += song.playTimeMs
                entry.playCount += song.playCount
                if (entry.thumbnailUrl.isNullOrBlank()) {
                    entry.thumbnailUrl = artistThumbLookup[key] ?: song.thumbnailUrl
                }
            }
        }

        val topArtists = artistAccum.values
            .sortedWith(compareByDescending<MutableArtistAccum> { it.playCount }.thenByDescending { it.playTimeMs })
            .map {
                WrappedArtistStat(
                    artistId = it.artistId,
                    name = it.name,
                    playTimeMs = it.playTimeMs,
                    playCount = it.playCount,
                    thumbnailUrl = it.thumbnailUrl
                )
            }

        val leaderMinutes = (globalLeaders.sumOf { it.totalHours } * 60.0).toLong()
        val songsMinutes = songs.sumOf { it.playTimeMs } / 60_000L
        val totalMinutes = max(leaderMinutes, songsMinutes).coerceAtLeast(1L)
        val totalHours = (totalMinutes / 60.0).roundToInt()

        val leaderTracks = globalLeaders.sumOf { it.totalTracks }
        val songPlays = songs.sumOf { it.playCount.toLong() }
        val totalPlays = max(leaderTracks, songPlays).coerceAtLeast(songs.size.toLong())
        val maxCommunityStreak = globalLeaders.maxOfOrNull { it.streakDays }?.coerceAtLeast(1) ?: 1

        val topArtistName = topArtists.firstOrNull()?.name ?: "A1 Swaara Community"
        val persona = WrappedPersona(
            title = "Global Soundwave",
            tagline = "How everyone on A1 Swaara listened together—led by $topArtistName and top community anthems.",
            footerNote = if (hasPersonalHistory) {
                "Combined across active A1 Swaara community listeners"
            } else {
                "Community Wrap · Listen more to unlock your personal Wrap"
            }
        )

        val communityRoast = computeCommunityRoast(
            totalMinutes = totalMinutes,
            totalPlays = totalPlays,
            maxCommunityStreak = maxCommunityStreak,
            uniqueSongsCount = songs.size,
            topArtist = topArtists.firstOrNull(),
            topSong = songs.firstOrNull()
        )
        val communityFunny = computeFunnyReport(
            isCommunity = true,
            totalMinutes = totalMinutes,
            uniqueSongsCount = songs.size,
            totalPlaysCount = totalPlays,
            streakDays = maxCommunityStreak,
            peakHourLabel = "9 PM",
            qualityPct = 76,
            topArtist = topArtists.firstOrNull(),
            topSong = songs.firstOrNull()
        )
        val communitySad = computeSadReport(
            isCommunity = true,
            totalMinutes = totalMinutes,
            streakDays = maxCommunityStreak,
            peakHour24 = 23,
            peakHourLabel = "9 PM",
            topArtist = topArtists.firstOrNull(),
            topSong = songs.firstOrNull(),
            topSongSharePct = 24
        )
        val communityMemes = buildIndianMemeTemplates(
            isCommunity = true,
            year = year,
            totalMinutes = totalMinutes,
            totalHours = totalHours,
            uniqueSongsCount = songs.size,
            totalPlaysCount = totalPlays,
            streakDays = maxCommunityStreak,
            peakHourLabel = "9 PM",
            qualityPct = 76,
            topArtist = topArtists.firstOrNull(),
            topSong = songs.firstOrNull()
        )

        return SwaaraWrappedSummary(
            timeframe = WrappedTimeframe.COMMUNITY_GLOBAL,
            year = year,
            isCommunityFallback = true,
            hasPersonalHistory = hasPersonalHistory,
            listenerName = listenerName,
            listenerAvatarUrl = listenerAvatarUrl,
            totalMinutes = totalMinutes,
            totalHours = totalHours,
            uniqueSongsCount = songs.size,
            totalPlaysCount = totalPlays,
            streakDays = maxCommunityStreak,
            peakHour24 = 21,
            peakHourLabel = "9 PM Community Peak",
            topArtists = topArtists.take(10),
            topSongs = songs.take(25),
            topArtistFanBadge = "Community #1",
            hiResOrMaxPercentage = 76,
            persona = persona,
            roastReport = communityRoast,
            funnyReport = communityFunny,
            sadReport = communitySad,
            memeTemplates = communityMemes
        )
    }

    private fun buildTrendingFallbackFromFeedCache(): List<TrendingSong> {
        if (SwaaraHomeFeedCache.communitySongs.isNotEmpty()) {
            return SwaaraHomeFeedCache.communitySongs
        }
        val combined = SwaaraHomeFeedCache.trendingSongs +
            SwaaraHomeFeedCache.topTwentyList +
            SwaaraHomeFeedCache.viralSongs +
            SwaaraHomeFeedCache.quickGridItems

        return combined
            .distinctBy { it.id }
            .mapIndexed { idx, item ->
                TrendingSong(
                    songId = item.id,
                    title = item.title,
                    artist = item.subtitle,
                    artworkUrl = item.thumbnailUrl,
                    playCount = max(1L, (30 - idx).toLong()),
                    rank = idx + 1
                )
            }
    }

    fun resolveSongThumbnail(songId: String, rawUrl: String?): String? {
        if (!rawUrl.isNullOrBlank() && rawUrl != "null") return rawUrl
        if (!songId.startsWith(LOCAL_KEY_PREFIX) && songId.length == 11) {
            return "https://i.ytimg.com/vi/$songId/hqdefault.jpg"
        }
        return null
    }

    fun parseArtistNames(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return listOf("Independent Artist")
        val tokens = raw.split(",", "&", "feat.", "Feat.", "ft.", "Ft.", "•")
            .map { it.trim() }
            .filter { it.length >= 2 && !it.equals("unknown", ignoreCase = true) }
            .distinctBy { it.lowercase() }
        return tokens.ifEmpty { listOf(raw.trim()) }
    }

    fun computeLongestStreakDays(events: List<EventWithSong>, timeZone: TimeZone = TimeZone.getDefault()): Int {
        if (events.isEmpty()) return 1
        val cal = Calendar.getInstance(timeZone)
        val dayKeys = events.map { ew ->
            cal.timeInMillis = ew.event.timestamp
            cal.get(Calendar.YEAR) * 400 + cal.get(Calendar.DAY_OF_YEAR)
        }.distinct().sorted()

        if (dayKeys.isEmpty()) return 1
        var longest = 1
        var current = 1
        for (i in 1 until dayKeys.size) {
            val prev = dayKeys[i - 1]
            val curr = dayKeys[i]
            val isConsecutive = curr == prev + 1 ||
                // Handle Dec 31 -> Jan 1 year rollover cleanly
                (curr / 400 == (prev / 400) + 1 && curr % 400 == 1 && prev % 400 >= 365)
            if (isConsecutive) {
                current++
                if (current > longest) longest = current
            } else {
                current = 1
            }
        }
        return longest
    }

    fun computePeakHour(events: List<EventWithSong>, timeZone: TimeZone = TimeZone.getDefault()): Int {
        if (events.isEmpty()) return 21
        val cal = Calendar.getInstance(timeZone)
        val buckets = LongArray(24)
        for (ew in events) {
            cal.timeInMillis = ew.event.timestamp
            val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
            buckets[hour] += max(1L, ew.event.playTime)
        }
        var bestHour = 21
        var bestWeight = -1L
        for (h in 0 until 24) {
            if (buckets[h] > bestWeight) {
                bestWeight = buckets[h]
                bestHour = h
            }
        }
        return bestHour
    }

    fun formatHourWindow(hour24: Int): String {
        val h = ((hour24 % 24) + 24) % 24
        return when {
            h == 0 -> "12 AM"
            h < 12 -> "$h AM"
            h == 12 -> "12 PM"
            else -> "${h - 12} PM"
        }
    }

    private fun computeHighQualityPercentage(
        songs: List<WrappedSongStat>,
        formatBySongId: Map<String, Format>
    ): Int {
        if (songs.isEmpty() || formatBySongId.isEmpty()) return 78
        var knownTotal = 0L
        var hiResOrMax = 0L
        for (song in songs) {
            val format = formatBySongId[song.songId] ?: continue
            val tier = format.qualityTier
            if (tier == "UNKNOWN") continue
            knownTotal += song.playTimeMs
            if (tier == "HI-RES LOSSLESS" || tier == "LOSSLESS" || tier == "MAXIMUM") {
                hiResOrMax += song.playTimeMs
            }
        }
        if (knownTotal == 0L) return 78
        return ((hiResOrMax * 100.0) / knownTotal).roundToInt().coerceIn(5, 100)
    }

    private fun computePersona(
        peakHour24: Int,
        artistCount: Int,
        topArtistSharePct: Int,
        qualityPct: Int,
        totalMinutes: Long
    ): WrappedPersona {
        return when {
            peakHour24 >= 22 || peakHour24 <= 3 -> WrappedPersona(
                title = "Midnight Purist",
                tagline = "You lived for late-night anthems in $qualityPct% lossless & high clarity.",
                footerNote = "Synced across your local library & cloud stats"
            )
            topArtistSharePct >= 28 -> WrappedPersona(
                title = "Devoted Loyalist",
                tagline = "When you find an artist you love, you stay locked in on repeat—$qualityPct% crisp.",
                footerNote = "Synced across your local library & cloud stats"
            )
            artistCount >= 18 -> WrappedPersona(
                title = "Sonic Explorer",
                tagline = "$artistCount distinct artists rotated through your queue in $qualityPct% high clarity.",
                footerNote = "Synced across your local library & cloud stats"
            )
            totalMinutes >= 3_000 -> WrappedPersona(
                title = "Daily Curator",
                tagline = "Nonstop soundtracks from dawn to dusk in $qualityPct% maximum clarity.",
                footerNote = "Synced across your local library & cloud stats"
            )
            else -> WrappedPersona(
                title = "Pure Listener",
                tagline = "Every track handpicked, every session crystal clear at $qualityPct% fidelity.",
                footerNote = "Synced across your local library & cloud stats"
            )
        }
    }

    private fun computePersonalRoast(
        totalMinutes: Long,
        uniqueSongsCount: Int,
        totalPlaysCount: Long,
        streakDays: Int,
        peakHour24: Int,
        peakHourLabel: String,
        qualityPct: Int,
        artistCount: Int,
        topArtist: WrappedArtistStat?,
        topArtistSharePct: Int,
        topSong: WrappedSongStat?,
        topSongSharePct: Int
    ): WrappedRoastReport {
        val avgPlaysPerSong = if (uniqueSongsCount > 0) totalPlaysCount.toDouble() / uniqueSongsCount else 1.0
        val obsessionPct = ((topArtistSharePct * 0.55) + (topSongSharePct * 0.85) + (avgPlaysPerSong * 5.0))
            .roundToInt()
            .coerceIn(18, 99)

        val topSongTitle = topSong?.title ?: "your #1 track"
        val topArtistName = topArtist?.name ?: "your #1 artist"
        val topSongMinutes = ((topSong?.playTimeMs ?: 0L) / 60_000L).coerceAtLeast(1L)
        val topArtistMinutes = ((topArtist?.playTimeMs ?: 0L) / 60_000L).coerceAtLeast(1L)

        val (stampLabel, headline, verdict) = when {
            peakHour24 >= 22 || peakHour24 <= 4 -> Triple(
                "3AM OVERTHINKER",
                "Does Sleep Even Exist?",
                "Your peak hour is $peakHourLabel and '$topSongTitle' did suspicious amounts of emotional heavy lifting."
            )
            topSong != null && (topSong.playCount >= 20 || topSongSharePct >= 18) -> Triple(
                "LOOP HOSTAGE",
                "Zero Impulse Control",
                "You hammered '$topSongTitle' ${topSong.playCount} times ($topSongSharePct% of all minutes). Your replay button wants a restraining order."
            )
            topArtistSharePct >= 30 -> Triple(
                "SINGLE ARTIST CULT",
                "Blink Twice If Trapped",
                "$topArtistName holds $topArtistSharePct% of your listening time. You do know other musicians exist, right?"
            )
            qualityPct >= 80 && totalMinutes >= 120L -> Triple(
                "BITRATE SNOB",
                "Too Fancy For Regular Audio",
                "$qualityPct% Hi-Res/Lossless clarity. You definitely squint silently whenever a friend connects a cheap Bluetooth speaker."
            )
            uniqueSongsCount >= 35 && avgPlaysPerSong < 2.2 -> Triple(
                "QUEUE ADHD",
                "Commitment Issues Found",
                "$uniqueSongsCount different tracks touched and barely anything replayed. You skip queues faster than playlists load."
            )
            else -> Triple(
                "MAIN CHARACTER",
                "Full Cinematic Delusion",
                "$totalMinutes minutes of dramatic headphone pacing led by $topArtistName at $peakHourLabel."
            )
        }

        val replayReceipt = if (topSong != null && topSong.playCount >= 5) {
            WrappedRoastReceipt(
                badge = "${topSong.playCount}x LOOP",
                title = topSongTitle,
                roast = "$topSongMinutes mins on one song. Even the chorus wants to unionize."
            )
        } else {
            WrappedRoastReceipt(
                badge = "$topArtistSharePct% SHARE",
                title = topArtistName,
                roast = "$topArtistMinutes mins clocked — unpaid PR manager status unlocked."
            )
        }

        val clockReceipt = if (streakDays >= 7) {
            WrappedRoastReceipt(
                badge = "${streakDays}D STREAK",
                title = "$peakHourLabel Peak",
                roast = "$streakDays straight days of noise. Complete silence scares you, doesn't it?"
            )
        } else {
            WrappedRoastReceipt(
                badge = "$peakHourLabel",
                title = "${streakDays}-Day Longest Streak",
                roast = "Showing up reliably around $peakHourLabel—headphones glued on."
            )
        }

        val audioReceipt = if (qualityPct >= 75) {
            WrappedRoastReceipt(
                badge = "$qualityPct% HI-RES",
                title = "$artistCount Artists Rotated",
                roast = "Golden-ears mode at $qualityPct% lossless/max clarity. Normal MP3s hurt your feelings."
            )
        } else {
            WrappedRoastReceipt(
                badge = "$uniqueSongsCount SONGS",
                title = "$qualityPct% High Clarity",
                roast = "Pure chaos over spec sheets across $artistCount different artists."
            )
        }

        val funnyComparison = if (totalMinutes >= 180L) {
            val movieEquiv = String.format(Locale.US, "%.1f", totalMinutes / 120.0)
            "$totalMinutes mins = $movieEquiv full movies back-to-back with zero bathroom breaks"
        } else {
            val loopEquiv = (totalMinutes / 3.5).roundToInt().coerceAtLeast(1)
            "$totalMinutes mins = ~$loopEquiv straight loops before touching grass"
        }

        val altRoasts = listOf(
            verdict,
            "$topArtistName owes you royalties for $topArtistMinutes mins of dedicated free promotion.",
            "$totalPlaysCount plays across $uniqueSongsCount tracks—your Pause button is basically decorative."
        )

        return WrappedRoastReport(
            stampLabel = stampLabel,
            headline = headline,
            verdict = verdict,
            obsessionScorePct = obsessionPct,
            funnyComparison = funnyComparison,
            receipts = listOf(replayReceipt, clockReceipt, audioReceipt),
            altRoasts = altRoasts
        )
    }

    private fun computeCommunityRoast(
        totalMinutes: Long,
        totalPlays: Long,
        maxCommunityStreak: Int,
        uniqueSongsCount: Int,
        topArtist: WrappedArtistStat?,
        topSong: WrappedSongStat?
    ): WrappedRoastReport {
        val topSongTitle = topSong?.title ?: "Top Community Anthem"
        val topArtistName = topArtist?.name ?: "Featured Artists"
        val topPlays = topSong?.playCount ?: 1
        val obsessionPct = minOf(97, maxOf(58, 52 + topPlays / 4))
        val verdict = "Everyone on A1 Swaara collectively spammed '$topSongTitle' ($topPlays plays). Originality took a holiday."

        val receipts = listOf(
            WrappedRoastReceipt(
                badge = "${topPlays}x CROWD HIT",
                title = topSongTitle,
                roast = "Shared custody anthem of the whole Swaara community."
            ),
            WrappedRoastReceipt(
                badge = "${maxCommunityStreak}D RECORD",
                title = "9 PM Peak Traffic",
                roast = "Top listener held a $maxCommunityStreak-day streak without touching silence."
            ),
            WrappedRoastReceipt(
                badge = "$uniqueSongsCount CHARTS",
                title = "$topArtistName Leads",
                roast = "$totalPlays global plays clocked across A1 Swaara charts."
            )
        )

        val hoursEquiv = (totalMinutes / 60.0).roundToInt().coerceAtLeast(1)
        return WrappedRoastReport(
            stampLabel = "HIVEMIND AUDIT",
            headline = "Shared Braincell Playlist",
            verdict = verdict,
            obsessionScorePct = obsessionPct,
            funnyComparison = "$totalMinutes community mins = $hoursEquiv nonstop concert hours",
            receipts = receipts,
            altRoasts = listOf(
                verdict,
                "$topArtistName practically owns A1 Swaara trending charts right now.",
                "$totalPlays global streams proved nobody can resist '$topSongTitle'. Play a few tracks to unlock your personal roast!"
            )
        )
    }

    private fun computeFunnyReport(
        isCommunity: Boolean,
        totalMinutes: Long,
        uniqueSongsCount: Int,
        totalPlaysCount: Long,
        streakDays: Int,
        peakHourLabel: String,
        qualityPct: Int,
        topArtist: WrappedArtistStat?,
        topSong: WrappedSongStat?
    ): WrappedFunnyReport {
        val topSongTitle = topSong?.title ?: "that one track"
        val topArtistName = topArtist?.name ?: "your #1 artist"
        val topPlays = topSong?.playCount ?: 1
        val topArtistMins = ((topArtist?.playTimeMs ?: 60_000L) / 60_000L).coerceAtLeast(1L)
        val chaiCups = (totalMinutes / 12).coerceAtLeast(1L)

        val punchline = if (isCommunity) {
            "Everyone on A1 Swaara collectively treated '$topSongTitle' like national anthem duty ($topPlays loops)."
        } else {
            "Your headphones clocked $totalMinutes mins—that's $chaiCups cutting chais of uninterrupted '$topArtistName' propaganda."
        }

        val awards = listOf(
            WrappedFunnyAward(
                tag = "REPLAY TAX",
                awardTitle = "Repeat Button Needs Therapy",
                subtitle = "'$topSongTitle' got hammered $topPlays times without calling a lawyer."
            ),
            WrappedFunnyAward(
                tag = "SKIP DEBT",
                awardTitle = "Paid PR Intern for $topArtistName",
                subtitle = "$topArtistMins free promo mins logged. Still waiting for that VIP concert pass."
            ),
            WrappedFunnyAward(
                tag = "$qualityPct% AUDIO SNOB",
                awardTitle = "$chaiCups Chai-Sessions Certified",
                subtitle = "$streakDays-day streak peaking around $peakHourLabel across $uniqueSongsCount tracks."
            )
        )

        val altPunchlines = listOf(
            punchline,
            "$totalPlaysCount plays this season and your Skip button is filing for unemployment benefits.",
            "Imagine paying concert tickets when you already streamed $topArtistName for $topArtistMins mins in pajamas."
        )

        return WrappedFunnyReport(
            badgeLabel = if (isCommunity) "COMEDY CLUB · GLOBAL" else "SWAARA COMEDY AWARDS",
            headline = "Zero Chill Soundcheck",
            punchline = punchline,
            awards = awards,
            altPunchlines = altPunchlines
        )
    }

    private fun computeSadReport(
        isCommunity: Boolean,
        totalMinutes: Long,
        streakDays: Int,
        peakHour24: Int,
        peakHourLabel: String,
        topArtist: WrappedArtistStat?,
        topSong: WrappedSongStat?,
        topSongSharePct: Int
    ): WrappedSadReport {
        val topSongTitle = topSong?.title ?: "Late Night Anthem"
        val topArtistName = topArtist?.name ?: "Main Character Artist"
        val isLateNight = peakHour24 >= 22 || peakHour24 <= 4
        val sadScore = (
            (if (isLateNight) 72 else 46) +
                (topSongSharePct / 2) +
                (streakDays.coerceAtMost(14))
            ).coerceIn(38, 99)

        val confession = if (isCommunity) {
            "At $peakHourLabel, thousands opened A1 Swaara just to stare at the ceiling while '$topSongTitle' played."
        } else if (isLateNight) {
            "$peakHourLabel, ceiling fan on speed 3, and '$topSongTitle' hitting way harder than it had any right to."
        } else {
            "Acting totally fine in daylight while quietly clocking $totalMinutes mins of emotional damage to $topArtistName."
        }

        val altConfessions = listOf(
            confession,
            "\"One last song before sleep\" turned into $streakDays consecutive days of $topArtistName comfort therapy.",
            "Skipped zero lyrics, skipped zero heartbreaks—'$topSongTitle' carried your entire emotional support budget."
        )

        return WrappedSadReport(
            badgeLabel = "2 AM FEELS REPORT",
            headline = if (isLateNight) "Main Character Tears" else "Quiet Spiral Hours",
            confession = confession,
            sadMeterPct = sadScore,
            lateNightWindow = if (isLateNight) "$peakHourLabel • Certified Ceiling-Staring Window" else "$peakHourLabel • Undercover Overthinking",
            comfortTrackTitle = topSongTitle,
            comfortArtistName = topArtistName,
            comfortTrackArtUrl = topSong?.thumbnailUrl,
            altConfessions = altConfessions
        )
    }

    private fun buildIndianMemeTemplates(
        isCommunity: Boolean,
        year: Int,
        totalMinutes: Long,
        totalHours: Int,
        uniqueSongsCount: Int,
        totalPlaysCount: Long,
        streakDays: Int,
        peakHourLabel: String,
        qualityPct: Int,
        topArtist: WrappedArtistStat?,
        topSong: WrappedSongStat?
    ): List<WrappedIndianMemeTemplate> {
        val song = (topSong?.title ?: "Top Song").take(26)
        val artist = (topArtist?.name ?: "Top Artist").take(24)
        val songPlays = topSong?.playCount ?: 1
        val artistMins = ((topArtist?.playTimeMs ?: 60_000L) / 60_000L).coerceAtLeast(1L)
        val footerStat = if (isCommunity) "Global $year • A1 Swaara" else "$totalMinutes mins • $year Wrap"

        return listOf(
            WrappedIndianMemeTemplate(
                id = "panchayat_bezzati",
                title = "Gajab Bezzati Hai",
                originShow = "Panchayat",
                mood = WrappedMemeMood.ROAST,
                drawableName = "meme_panchayat_bezzati",
                topCaption = "Me calling my taste elite after playing '$song' $songPlays times straight",
                bottomCaption = "Spotify & A1 Swaara Wrap ->",
                altCaptions = listOf(
                    "Me calling my taste elite after playing '$song' $songPlays times straight" to "Swaara Wrap · $footerStat",
                    "Shuffle button watching me queue '$song' again at $peakHourLabel" to "$songPlays plays • zero variety",
                    "$artist fans defending $artistMins mins of repeat loops" to "Every friend checking my Wrap"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "3idiots_kehna",
                title = "Kahna Kya Chahte Ho",
                originShow = "3 Idiots",
                mood = WrappedMemeMood.ROAST,
                drawableName = "meme_3idiots_kehna",
                topCaption = "Played $uniqueSongsCount random songs from 5 genres before '$song' at $peakHourLabel",
                bottomCaption = "Recommendation Algorithm:",
                altCaptions = listOf(
                    "Played $uniqueSongsCount random songs from 5 genres before '$song' at $peakHourLabel" to "Recommendation Engine:",
                    "Going from romantic 90s to heartbreak to phonk in 8 minutes" to "Queue AI · $footerStat",
                    "Trying to justify my $totalMinutes-minute Wrap aura to normal people" to "Nobody understands the vibe"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "mirzapur_munna",
                title = "Bohut Takleef Hoti Hai",
                originShow = "Mirzapur",
                mood = WrappedMemeMood.ROAST,
                drawableName = "meme_mirzapur_munna",
                topCaption = "Did free PR for $artist for $artistMins mins ($qualityPct% lossless)",
                bottomCaption = "And still got $0 royalty check:",
                altCaptions = listOf(
                    "Did free PR for $artist for $artistMins mins ($qualityPct% lossless)" to "Munna Bhaiya Mood · $footerStat",
                    "Curating a $uniqueSongsCount-track masterpiece playlist nobody listens to" to "Main Character Pain",
                    "Being top listener of '$song' with $songPlays plays and zero recognition" to "$streakDays-day dedication"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "tmkoc_soch",
                title = "Jaisi Jiski Soch",
                originShow = "TMKOC · Bagha",
                mood = WrappedMemeMood.ROAST,
                drawableName = "meme_tmkoc_soch",
                topCaption = "Friends: \"Bro play something upbeat for the drive\"\nMe queuing '$song' again:",
                bottomCaption = "My Wrap · $footerStat",
                altCaptions = listOf(
                    "Friends: \"Bro play something upbeat for the drive\"\nMe queuing '$song' again:" to "Bagha Logic · $footerStat",
                    "People: 128kbps MP3 sounds fine\nMe flexing $qualityPct% Hi-Res clarity:" to "Audiophile Check",
                    "Listening at $peakHourLabel instead of sleeping 8 hours" to "$streakDays-day streak"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "herapheri_daro",
                title = "Bhagwan Se To Daro",
                originShow = "Phir Hera Pheri",
                mood = WrappedMemeMood.FUNNY,
                drawableName = "meme_herapheri_daro",
                topCaption = "Me pressing Repeat on '$song' for the ${songPlays}th time this season",
                bottomCaption = "My Earphones at 20% Battery:",
                altCaptions = listOf(
                    "Me pressing Repeat on '$song' for the ${songPlays}th time this season" to "My Earphones · $footerStat",
                    "Me promising \"Just one last song\" at $peakHourLabel" to "3 hours later still streaming $artist",
                    "Me skipping 19 songs just to play '$song' again" to "$totalPlaysCount plays logged"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "panchayat_binod",
                title = "Dekh Raha Hai Binod",
                originShow = "Panchayat",
                mood = WrappedMemeMood.FUNNY,
                drawableName = "meme_panchayat_binod",
                topCaption = "Dekh raha hai Binod, how \"$artist fan\" clocked $artistMins mins at $peakHourLabel",
                bottomCaption = "Zero sleep, pure vibes · $footerStat",
                altCaptions = listOf(
                    "Dekh raha hai Binod, how this listener clocked $totalMinutes mins without touching grass" to "Pure vibes · $footerStat",
                    "Dekh raha hai Binod, \"$song\" ko $songPlays baar bajake \"diverse taste\" bolte hai" to "Panchayat Audit",
                    "Dekh raha hai Binod, $streakDays-day streak aur Skip button unemployed hai" to "Swaara Comedy Wrap"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "welcome_control",
                title = "Control Uday, Control",
                originShow = "Welcome · Uday Shetty",
                mood = WrappedMemeMood.FUNNY,
                drawableName = "meme_welcome_control",
                topCaption = "Me: I'm going to explore new artists this month\nAlso me seeing '$song' in Queue:",
                bottomCaption = "My Brain: \"Control Uday, Control!\"",
                altCaptions = listOf(
                    "Me: I'll explore new music\nAlso me seeing '$song' in Queue:" to "Control Uday, Control! ($songPlays loops)",
                    "When '$song' drops at $peakHourLabel and I'm trying not to sing in public" to "Hold it together · $footerStat",
                    "Trying not to start a Live Jam just to force friends to hear $artist" to "Welcome Energy"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "phirherapheri_paisa",
                title = "Paisa Hi Paisa Hoga",
                originShow = "Phir Hera Pheri",
                mood = WrappedMemeMood.FUNNY,
                drawableName = "meme_phirherapheri_paisa",
                topCaption = "$artist checking their streaming stats after my $artistMins mins alone",
                bottomCaption = "Single-handedly funding their next album:",
                altCaptions = listOf(
                    "$artist checking their streaming stats after my $artistMins mins alone" to "Raju Certified · $footerStat",
                    "A1 Swaara counting my $totalPlaysCount streams across $uniqueSongsCount tracks" to "25 din mein streams double",
                    "My Wrap dropping with $qualityPct% Hi-Res flex & $streakDays-day streak" to "Big Flex Mode"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "3idiots_abba",
                title = "Abba Nahi Manenge",
                originShow = "3 Idiots · Farhan",
                mood = WrappedMemeMood.FUNNY,
                drawableName = "meme_3idiots_abba",
                topCaption = "Friends: Go to sleep, it's $peakHourLabel\nMe explaining my $totalHours-hour $artist marathon:",
                bottomCaption = "My Sleep Schedule:",
                altCaptions = listOf(
                    "Friends: Go to sleep, it's $peakHourLabel\nMe explaining my $totalHours-hour $artist marathon:" to "Sleep Cycle · $footerStat",
                    "Trying to convince everyone my '$song' loop was healthy" to "A1 Swaara Verdict",
                    "\"Just 5 more minutes of music\" before exams/work" to "$totalMinutes mins later..."
                )
            ),
            WrappedIndianMemeTemplate(
                id = "masaan_dukh",
                title = "Ye Dukh Kaahe Khatam",
                originShow = "Masaan",
                mood = WrappedMemeMood.SAD,
                drawableName = "meme_masaan_dukh",
                topCaption = "Clock strikes $peakHourLabel and '$song' auto-plays again",
                bottomCaption = "My Heart · $streakDays-day loop:",
                altCaptions = listOf(
                    "Clock strikes $peakHourLabel and '$song' auto-plays again" to "2 AM Feels · $footerStat",
                    "Spent $artistMins mins with $artist just staring at the ceiling fan" to "Pain + $qualityPct% Clarity",
                    "Playlist said \"Chill Mix\" then threw '$song' at $peakHourLabel" to "Zero Mercy"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "adhm_chalta",
                title = "Acha Chalta Hoon",
                originShow = "Ae Dil Hai Mushkil",
                mood = WrappedMemeMood.SAD,
                drawableName = "meme_adhm_chalta",
                topCaption = "Me to my productivity whenever '$song' by $artist plays:",
                bottomCaption = "Main Character Exit · $footerStat",
                altCaptions = listOf(
                    "Me to my productivity whenever '$song' by $artist plays:" to "ADHM Mode · $footerStat",
                    "Me to my normal sleep schedule during a $streakDays-day $artist streak:" to "Duaaon mein yaad rakhna",
                    "Dramatic slow-motion walk home listening to '$song' ($songPlays loops)" to "Full Bollywood Delusion"
                )
            ),
            WrappedIndianMemeTemplate(
                id = "dil_se_bura",
                title = "Dil Se Bura Lagta Hai",
                originShow = "Viral Classic",
                mood = WrappedMemeMood.SAD,
                drawableName = "meme_dil_se_bura",
                topCaption = "When A1 Swaara Wrap exposes my $totalMinutes mins of late-night overthinking to $artist:",
                bottomCaption = "Chup kar yaar Wrap · $footerStat",
                altCaptions = listOf(
                    "When Wrap exposes my $totalMinutes mins of late-night overthinking to $artist:" to "Dil Se Bura · $footerStat",
                    "Bro stop calling me out for playing '$song' $songPlays times at $peakHourLabel" to "Personal Attack Detected",
                    "When the heartbreak track slaps hardest during a $streakDays-day streak" to "Too Real"
                )
            )
        )
    }

    private class MutableSongAccum(
        val songId: String,
        val title: String,
        val artistsText: String,
        var playTimeMs: Long,
        var playCount: Int,
        val thumbnailUrl: String?
    )

    private class MutableArtistAccum(
        val artistId: String,
        val name: String,
        var playTimeMs: Long = 0L,
        var playCount: Int = 0,
        var thumbnailUrl: String? = null
    )
}
