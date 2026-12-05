package com.varshudev.a1swaara.wrapped

import com.varshudev.a1swaara.cloud.GlobalTopListener
import com.varshudev.a1swaara.cloud.TrendingSong
import com.varshudev.a1swaara.cloud.UserListeningStats
import com.varshudev.a1swaara.models.Event
import com.varshudev.a1swaara.models.EventWithSong
import com.varshudev.a1swaara.models.Format
import com.varshudev.a1swaara.models.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SwaaraWrappedAggregatorTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun newUsersDefaultToCommunityWrapInsteadOfPersonal() {
        val sparseSongs = listOf(
            Song(id = "vid_1", title = "Intro", artistsText = "Artist A", durationText = "3:00", thumbnailUrl = null, totalPlayTimeMs = 120_000L)
        )
        assertFalse(
            SwaaraWrappedAggregator.hasSufficientPersonalHistory(
                playedSongs = sparseSongs,
                events = emptyList(),
                userStats = UserListeningStats(totalHours = 0.0, totalTracks = 1, streakDays = 1)
            )
        )

        val communitySummary = SwaaraWrappedAggregator.aggregateCommunity(
            year = 2026,
            listenerName = "NewListener",
            listenerAvatarUrl = null,
            hasPersonalHistory = false,
            trendingSongs = listOf(
                TrendingSong("s1", "Anthem One", "A.R. Rahman, Mohit", "https://example.com/1.jpg", playCount = 120L, rank = 1),
                TrendingSong("s2", "Night Drive", "The Weeknd", "https://example.com/2.jpg", playCount = 95L, rank = 2),
                TrendingSong("s3", "Second Hit", "A.R. Rahman", "https://example.com/3.jpg", playCount = 80L, rank = 3)
            ),
            globalLeaders = listOf(
                GlobalTopListener(1, "u1", "TopFan", null, totalHours = 120.0, totalTracks = 1800, streakDays = 25),
                GlobalTopListener(2, "u2", "Audiophile", null, totalHours = 85.0, totalTracks = 1200, streakDays = 14)
            )
        )

        assertTrue(communitySummary.isCommunityFallback)
        assertEquals(WrappedTimeframe.COMMUNITY_GLOBAL, communitySummary.timeframe)
        assertEquals("A.R. Rahman", communitySummary.topArtists.first().name)
        assertEquals("Anthem One", communitySummary.topSongs.first().title)
        assertEquals(12_300L, communitySummary.totalMinutes)
        assertEquals(25, communitySummary.streakDays)
        assertEquals("https://example.com/1.jpg", communitySummary.topSongs.first().thumbnailUrl)
        assertEquals("HIVEMIND AUDIT", communitySummary.roastReport.stampLabel)
        assertEquals(3, communitySummary.roastReport.receipts.size)
        assertEquals(3, communitySummary.roastReport.altRoasts.size)
        assertTrue(communitySummary.roastReport.verdict.contains("Anthem One"))
    }

    @Test
    fun homeBannerDisplaysForExactlySevenDaysThenAutoRemoves() {
        val t0 = 1_765_000_000_000L
        assertTrue(SwaaraWrappedAggregator.isWithinHomeBannerWindow(0L, t0))
        assertTrue(SwaaraWrappedAggregator.isWithinHomeBannerWindow(t0, t0))
        assertTrue(SwaaraWrappedAggregator.isWithinHomeBannerWindow(t0, t0 + SwaaraWrappedAggregator.HOME_BANNER_WINDOW_MS - 1L))
        assertFalse(SwaaraWrappedAggregator.isWithinHomeBannerWindow(t0, t0 + SwaaraWrappedAggregator.HOME_BANNER_WINDOW_MS))
        assertFalse(SwaaraWrappedAggregator.isWithinHomeBannerWindow(t0, t0 + SwaaraWrappedAggregator.HOME_BANNER_WINDOW_MS + 86_400_000L))
    }

    @Test
    fun aggregatesPersonalSongsArtistsStreaksPeakHourAndLosslessRatio() {
        val song1 = Song("s1", "Track 1", "Maestro X & Singer Y", "4:00", "https://img/1.jpg", totalPlayTimeMs = 600_000L)
        val song2 = Song("s2", "Track 2", "Maestro X", "3:30", "https://img/2.jpg", totalPlayTimeMs = 420_000L)
        val song3 = Song("s3", "Track 3", "Indie Duo", "3:00", null, totalPlayTimeMs = 180_000L)

        fun ts(year: Int, month: Int, day: Int, hour: Int): Long {
            return Calendar.getInstance(utc).apply {
                set(year, month, day, hour, 15, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val events = listOf(
            EventWithSong(Event(1, "s1", ts(2026, Calendar.DECEMBER, 30, 23), 300_000L), song1),
            EventWithSong(Event(2, "s1", ts(2026, Calendar.DECEMBER, 31, 23), 300_000L), song1),
            EventWithSong(Event(3, "s2", ts(2027, Calendar.JANUARY, 1, 23), 420_000L), song2),
            EventWithSong(Event(4, "s3", ts(2027, Calendar.JANUARY, 2, 14), 180_000L), song3)
        )

        val joined = listOf(
            SongArtistJoined("s1", "art_x", "Maestro X", "https://art/x.jpg"),
            SongArtistJoined("s2", "art_x", "Maestro X", "https://art/x.jpg")
        )

        val formats = listOf(
            Format("s1", codec = "flac", bitrate = 1411, sampleRate = 96000),
            Format("s2", codec = "opus", bitrate = 256, sampleRate = 48000),
            Format("s3", codec = "aac", bitrate = 128, sampleRate = 44100)
        )

        val summary = SwaaraWrappedAggregator.aggregatePersonal(
            timeframe = WrappedTimeframe.ALL_TIME,
            targetYear = 2026,
            listenerName = "Varshu",
            listenerAvatarUrl = "https://avatar/v.jpg",
            playedSongs = listOf(song1, song2, song3),
            events = events,
            songArtists = joined,
            formats = formats,
            userStats = UserListeningStats(totalHours = 0.3, totalTracks = 4, streakDays = 1),
            timeZone = utc
        )

        assertFalse(summary.isCommunityFallback)
        assertEquals(20L, summary.totalMinutes)
        assertEquals(3, summary.uniqueSongsCount)
        assertEquals(4, summary.streakDays) // Dec 30, Dec 31, Jan 1, Jan 2 rollover!
        assertEquals(23, summary.peakHour24)
        assertEquals("11 PM", summary.peakHourLabel)
        assertEquals("Maestro X", summary.topArtists.first().name)
        assertEquals("https://art/x.jpg", summary.topArtists.first().thumbnailUrl)
        assertEquals(85, summary.hiResOrMaxPercentage) // (600k + 420k) / 1200k = 85%
        assertEquals("Midnight Purist", summary.persona.title)
        assertEquals("3AM OVERTHINKER", summary.roastReport.stampLabel)
        assertEquals(3, summary.roastReport.receipts.size)
        assertEquals(3, summary.roastReport.altRoasts.size)
        assertTrue(summary.roastReport.obsessionScorePct in 18..99)
        assertTrue(summary.roastReport.verdict.contains("Track 1"))
    }

    @Test
    fun populatesFunnySadAndCollectedIndianMemeTemplatesAcrossMoods() {
        val song = Song("s1", "Kesariya", "Arijit Singh", "4:28", "https://img/k.jpg", totalPlayTimeMs = 1_200_000L)
        val ts = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 4, 23, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val events = listOf(EventWithSong(Event(1, "s1", ts, 1_200_000L), song))
        val joined = listOf(SongArtistJoined("s1", "art_a", "Arijit Singh", "https://art/a.jpg"))

        val personal = SwaaraWrappedAggregator.aggregatePersonal(
            timeframe = WrappedTimeframe.CURRENT_YEAR,
            targetYear = 2026,
            listenerName = "Varshu",
            listenerAvatarUrl = null,
            playedSongs = listOf(song),
            events = events,
            songArtists = joined,
            formats = listOf(Format("s1", codec = "flac", bitrate = 1411, sampleRate = 48000)),
            userStats = UserListeningStats(totalHours = 0.4, totalTracks = 1, streakDays = 5),
            timeZone = utc
        )

        assertTrue(personal.funnyReport.awards.size == 3)
        assertTrue(personal.funnyReport.altPunchlines.size == 3)
        assertTrue(personal.sadReport.sadMeterPct in 38..99)
        assertEquals("Kesariya", personal.sadReport.comfortTrackTitle)
        assertEquals(12, personal.memeTemplates.size)
        assertTrue(personal.memeTemplates.any { it.mood == WrappedMemeMood.ROAST })
        assertTrue(personal.memeTemplates.any { it.mood == WrappedMemeMood.FUNNY })
        assertTrue(personal.memeTemplates.any { it.mood == WrappedMemeMood.SAD })
        assertTrue(personal.memeTemplates.all { it.topCaption.isNotBlank() && it.altCaptions.size == 3 })
        assertTrue(personal.memeTemplates.any { it.topCaption.contains("Kesariya") })

        val community = SwaaraWrappedAggregator.aggregateCommunity(
            year = 2026,
            listenerName = "Guest",
            listenerAvatarUrl = null,
            hasPersonalHistory = false,
            trendingSongs = listOf(TrendingSong("s1", "Kesariya", "Arijit Singh", null, playCount = 42L, rank = 1)),
            globalLeaders = emptyList()
        )
        assertEquals(12, community.memeTemplates.size)
        assertTrue(community.sadReport.confession.contains("Kesariya"))
    }
}
