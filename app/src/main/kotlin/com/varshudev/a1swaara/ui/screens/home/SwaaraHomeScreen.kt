package com.varshudev.a1swaara.ui.screens.home

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.Database
import com.varshudev.a1swaara.LocalAppContainer
import com.varshudev.a1swaara.LocalPlayerServiceBinder
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.cloud.SwaaraAnnouncement
import com.varshudev.a1swaara.cloud.SwaaraCloudAuth
import com.varshudev.a1swaara.cloud.SwaaraCommunityCharts
import com.varshudev.a1swaara.cloud.SwaaraFestiveVibe
import com.varshudev.a1swaara.cloud.SwaaraFrontendUiConfig
import com.varshudev.a1swaara.cloud.SwaaraGoogleAuthManager
import com.varshudev.a1swaara.cloud.SwaaraJamEngine
import com.varshudev.a1swaara.cloud.SwaaraRemoteConfig
import com.varshudev.a1swaara.cloud.SwaaraRemotePromoCard
import com.varshudev.a1swaara.cloud.SwaaraSoundVibe
import com.varshudev.a1swaara.cloud.TrendingSong
import com.varshudev.a1swaara.preferences.DataPreferences
import com.varshudev.a1swaara.ui.components.SwaaraAmbientBackground
import com.varshudev.a1swaara.ui.components.SwaaraBrandLoader
import com.varshudev.a1swaara.ui.components.SwaaraColors
import com.varshudev.a1swaara.ui.components.SwaaraCommunityShelf
import com.varshudev.a1swaara.ui.components.SwaaraCuratedMix
import com.varshudev.a1swaara.ui.components.SwaaraCuratedShelf
import com.varshudev.a1swaara.ui.components.SwaaraCyan
import com.varshudev.a1swaara.ui.components.SwaaraDisplayItem
import com.varshudev.a1swaara.ui.components.SwaaraElevatedSurface
import com.varshudev.a1swaara.ui.components.SwaaraHomeFeedSkeleton
import com.varshudev.a1swaara.ui.components.SwaaraJamRoomDialog
import com.varshudev.a1swaara.ui.components.SwaaraLanguageChips
import com.varshudev.a1swaara.ui.components.SwaaraMagenta
import com.varshudev.a1swaara.ui.components.SwaaraObsidian
import com.varshudev.a1swaara.ui.components.SwaaraPrimaryText
import com.varshudev.a1swaara.ui.components.SwaaraQuickGridItem
import com.varshudev.a1swaara.ui.components.SwaaraSecondaryText
import com.varshudev.a1swaara.ui.components.SwaaraTrendingShelf
import com.varshudev.a1swaara.ui.components.SwaaraViolet
import com.varshudev.a1swaara.ui.screens.LocalOpenNowPlaying
import com.varshudev.a1swaara.ui.screens.artistRoute
import com.varshudev.a1swaara.ui.screens.jamHubRoute
import com.varshudev.a1swaara.ui.screens.leaderboardRoute
import com.varshudev.a1swaara.ui.screens.liveJamRoute
import com.varshudev.a1swaara.ui.screens.podcast.SwaaraPodcastEnvironment
import com.varshudev.a1swaara.ui.screens.profileRoute
import com.varshudev.a1swaara.ui.screens.searchRoute
import com.varshudev.a1swaara.ui.screens.wrapped.SwaaraWrappedSheenOverlay
import com.varshudev.a1swaara.ui.screens.wrappedRoute
import com.varshudev.a1swaara.updater.SwaaraUpdateManager
import com.varshudev.a1swaara.utils.playTrackWithService
import com.varshudev.a1swaara.utils.thumbnail
import com.varshudev.a1swaara.utils.toast
import com.varshudev.a1swaara.wrapped.SwaaraWrappedAggregator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope as parallelScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class SwaaraFeedMode {
    MUSIC,
    PODCASTS
}

data class CuratedMix(
    val title: String,
    val description: String,
    val query: String,
    val gradient: List<Color>,
    val iconId: Int
)

data class SwaaraArtistDisplayItem(
    val id: String,
    val name: String,
    val thumbnailUrl: String? = null
)

private enum class SpotlightSlideType {
    REMOTE_PROMO,
    FEATURED_TRACK,
    WRAPPED_RECAP,
    HOLIDAY_CLASSICS
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SwaaraHomeScreen(
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val container = LocalAppContainer.current
    val binder = LocalPlayerServiceBinder.current
    val openNowPlaying = LocalOpenNowPlaying.current
    var selectedFeedMode by remember { mutableStateOf(SwaaraFeedMode.MUSIC) }
    val coroutineScope = rememberCoroutineScope()

    val initialPrefs = remember {
        val p = context.getSharedPreferences("swaara_prefs", Context.MODE_PRIVATE)
        val name = p.getString("user_name", "Music Lover") ?: "Music Lover"
        val activeLang = p.getString("active_language", null)
            ?: p.getStringSet("selected_languages", null)?.firstOrNull()
            ?: "for_you"
        Pair(name, activeLang)
    }

    var userName by remember { mutableStateOf(initialPrefs.first) }
    var selectedLanguage by remember { mutableStateOf(initialPrefs.second) }

    var liveTrendingSongs by remember { mutableStateOf<List<SwaaraDisplayItem>>(SwaaraHomeFeedCache.trendingSongs) }
    var liveArtists by remember { mutableStateOf<List<SwaaraArtistDisplayItem>>(SwaaraHomeFeedCache.liveArtists) }
    var quickGridItems by remember { mutableStateOf<List<SwaaraDisplayItem>>(SwaaraHomeFeedCache.quickGridItems) }
    var viralSongs by remember { mutableStateOf<List<SwaaraDisplayItem>>(SwaaraHomeFeedCache.viralSongs) }
    var topTwentyList by remember { mutableStateOf<List<SwaaraDisplayItem>>(SwaaraHomeFeedCache.topTwentyList) }
    var communitySongs by remember { mutableStateOf<List<TrendingSong>>(SwaaraHomeFeedCache.communitySongs) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showAllTopTwenty by remember { mutableStateOf(false) }

    var isLoadingFeed by remember {
        mutableStateOf(!SwaaraHomeFeedCache.hasDataFor(initialPrefs.second))
    }
    var feedError by remember { mutableStateOf<String?>(null) }
    val userPrefs = remember { context.getSharedPreferences("swaara_prefs", Context.MODE_PRIVATE) }
    var showJamDialog by remember { mutableStateOf(false) }
    var showNotificationDialog by remember { mutableStateOf(false) }

    val showWrappedHomeBanner = remember {
        val now = System.currentTimeMillis()
        if (DataPreferences.wrappedHomeBannerFirstSeenMs <= 0L) {
            DataPreferences.wrappedHomeBannerFirstSeenMs = now
        }
        SwaaraWrappedAggregator.isWithinHomeBannerWindow(
            firstSeenMs = DataPreferences.wrappedHomeBannerFirstSeenMs,
            nowMs = now
        )
    }

    val unreadNotificationCount by com.varshudev.a1swaara.notifications.SwaaraNotificationStore.unreadCount.collectAsState()
    val activeBroadcast by com.varshudev.a1swaara.cloud.SwaaraPushNotificationEngine.activeNotification.collectAsState()
    var readBroadcastId by remember {
        mutableStateOf(userPrefs.getString("swaara_read_broadcast_id", "") ?: "")
    }
    val hasUnreadBroadcast = unreadNotificationCount > 0 || (activeBroadcast != null && activeBroadcast?.id != readBroadcastId)

    LaunchedEffect(Unit) {
        com.varshudev.a1swaara.notifications.SwaaraNotificationStore.openActivityCenter.collect {
            showNotificationDialog = true
        }
    }

    val currentJamRoom by SwaaraJamEngine.currentRoom.collectAsState()
    val remoteConfigState by SwaaraRemoteConfig.configState.collectAsState()
    val uiPatch: SwaaraFrontendUiConfig = remoteConfigState.frontendUi
    val remotePrimaryAccent = remember(uiPatch.accentPrimaryHex) {
        SwaaraRemoteConfig.parseHexColorOrDefault(uiPatch.accentPrimaryHex, SwaaraMagenta)
    }
    val remoteSecondaryAccent = remember(uiPatch.accentSecondaryHex) {
        SwaaraRemoteConfig.parseHexColorOrDefault(uiPatch.accentSecondaryHex, SwaaraCyan)
    }

    LaunchedEffect(Unit) {
        SwaaraRemoteConfig.hydrateCachedUi(context)
        coroutineScope.launch(Dispatchers.IO) {
            val trending = SwaaraCommunityCharts.getTrendingSongs(limit = 20, forceRefresh = communitySongs.isEmpty())
            if (trending.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    communitySongs = trending
                    SwaaraHomeFeedCache.communitySongs = trending
                }
            }
        }
        coroutineScope.launch(Dispatchers.IO) {
            SwaaraRemoteConfig.fetchAndApply(context)
            com.varshudev.a1swaara.cloud.SwaaraPushNotificationEngine.checkAndPostNotifications(context)
        }
    }

    val cloudAuth = remember { SwaaraCloudAuth.getInstance(context) }
    val isSignedInFlowVal by cloudAuth.isSignedInFlow.collectAsState()
    var showSignInModal by remember {
        mutableStateOf(!cloudAuth.isSignedIn && !userPrefs.getBoolean("google_signin_prompt_dismissed", false))
    }
    var showSignInBanner by remember {
        mutableStateOf(!cloudAuth.isSignedIn)
    }

    LaunchedEffect(isSignedInFlowVal) {
        if (isSignedInFlowVal) {
            showSignInModal = false
            showSignInBanner = false
        }
    }

    if (showJamDialog) {
        SwaaraJamRoomDialog(onDismiss = { showJamDialog = false })
    }

    if (showNotificationDialog) {
        SwaaraNotificationSheet(
            onDismiss = { showNotificationDialog = false }
        )
    }

    if (showSignInModal) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {
                showSignInModal = false
                userPrefs.edit().putBoolean("google_signin_prompt_dismissed", true).apply()
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(SwaaraColors.DeepSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                    .padding(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Sign in to A1 Swaara",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SwaaraPrimaryText
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Connect your Google account to back up liked songs, climb Top Listener leaderboards, and join Live Jam sessions.",
                        fontSize = 13.sp,
                        color = SwaaraSecondaryText,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .clickable {
                                showSignInModal = false
                                userPrefs.edit().putBoolean("google_signin_prompt_dismissed", true).apply()
                                coroutineScope.launch {
                                    SwaaraGoogleAuthManager.launchGoogleSignIn(context)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Sign in with Google",
                            color = SwaaraObsidian,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Maybe later",
                        color = SwaaraSecondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable {
                                showSignInModal = false
                                userPrefs.edit().putBoolean("google_signin_prompt_dismissed", true).apply()
                            }
                            .padding(8.dp)
                    )
                }
            }
        }
    }

    val curatedMixes = remember(selectedLanguage, uiPatch.customMixes) {
        val isForYou = selectedLanguage.equals("for_you", ignoreCase = true)
        val langTitle = if (isForYou) "Daily" else selectedLanguage.replaceFirstChar { it.uppercase() }
        val prefix = if (isForYou) "" else "$selectedLanguage "
        val remoteMappedMixes = uiPatch.customMixes.map { remoteMix ->
            SwaaraCuratedMix(
                id = remoteMix.id,
                title = remoteMix.title,
                description = remoteMix.description,
                gradientColors = listOf(
                    SwaaraRemoteConfig.parseHexColorOrDefault(remoteMix.primaryColorHex, Color(0xFF4A148C)),
                    SwaaraRemoteConfig.parseHexColorOrDefault(remoteMix.secondaryColorHex, SwaaraMagenta)
                ),
                query = remoteMix.query,
                iconId = R.drawable.sparkles
            )
        }
        val defaults = listOf(
            SwaaraCuratedMix(
                id = "pulse",
                title = if (isForYou) "Daily Flow" else "$langTitle Pulse",
                description = if (isForYou) "Curated hits tailored for your vibe" else "Today's biggest $langTitle tracks",
                gradientColors = listOf(Color(0xFF4A148C), SwaaraMagenta),
                query = if (isForYou) "latest top trending music hits official" else "$prefix top trending hits",
                iconId = R.drawable.sparkles
            ),
            SwaaraCuratedMix(
                id = "midnight",
                title = "Midnight Swaara",
                description = "Late-night atmospheric sounds",
                gradientColors = listOf(Color(0xFF143642), SwaaraCyan),
                query = if (isForYou) "lofi beats chill late night relaxing" else "$prefix late night lofi chill",
                iconId = R.drawable.musical_notes
            ),
            SwaaraCuratedMix(
                id = "chill",
                title = "Chill Flow",
                description = "Relaxing beats & smooth vocals",
                gradientColors = listOf(Color(0xFF134E5E), SwaaraColors.Emerald),
                query = if (isForYou) "acoustic chill relaxing songs" else "$prefix acoustic chill relaxing",
                iconId = R.drawable.heart
            ),
            SwaaraCuratedMix(
                id = "favourites",
                title = "All-Time Favourites",
                description = "Timeless songs you love",
                gradientColors = listOf(SwaaraViolet, Color(0xFF6B21FF)),
                query = if (isForYou) "all time greatest hits evergreen songs" else "$prefix all time evergreen classics",
                iconId = R.drawable.disc
            )
        )
        if (remoteMappedMixes.isNotEmpty()) remoteMappedMixes + defaults else defaults
    }

    val playSongWithInfiniteRadio: (String, String, String?, String?) -> Unit = { videoId, songTitle, artist, thumb ->
        if (SwaaraUpdateManager.isUpdateAvailable.value && SwaaraUpdateManager.isMandatoryLockActive.value) {
            context.toast("Online music is locked. Please update A1 Swaara to stream online tracks.")
        } else {
            playTrackWithService(
                context = context,
                binder = binder,
                videoId = videoId,
                title = songTitle,
                artist = artist,
                thumbnailUrl = thumb,
                onStarted = { openNowPlaying() }
            )
        }
    }

    fun loadLiveFeed(lang: String, forceRefresh: Boolean, silent: Boolean = false) {
        if (forceRefresh || !SwaaraHomeFeedCache.hasDataFor(lang)) {
            if (forceRefresh) {
                isRefreshing = true
            }
            if (!silent) {
                isLoadingFeed = true
                feedError = null
            }
            if (forceRefresh) {
                coroutineScope.launch(Dispatchers.IO) {
                    SwaaraRemoteConfig.fetchAndApply(context)
                    val freshCommunity = SwaaraCommunityCharts.getTrendingSongs(limit = 20, forceRefresh = true)
                    if (freshCommunity.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            communitySongs = freshCommunity
                            SwaaraHomeFeedCache.communitySongs = freshCommunity
                        }
                    }
                }
            }
            coroutineScope.launch(Dispatchers.IO) {
                if (!forceRefresh) {
                    val diskHit = SwaaraHomeFeedCache.loadFromDiskIfNeeded(context, lang)
                    if (diskHit) {
                        withContext(Dispatchers.Main) {
                            liveTrendingSongs = SwaaraHomeFeedCache.trendingSongs
                            quickGridItems = SwaaraHomeFeedCache.quickGridItems
                            liveArtists = SwaaraHomeFeedCache.liveArtists
                            viralSongs = SwaaraHomeFeedCache.viralSongs
                            topTwentyList = SwaaraHomeFeedCache.topTwentyList
                            if (SwaaraHomeFeedCache.communitySongs.isNotEmpty()) {
                                communitySongs = SwaaraHomeFeedCache.communitySongs
                            }
                            isLoadingFeed = false
                            feedError = null
                        }
                        if (!SwaaraHomeFeedCache.isStale()) {
                            return@launch
                        }
                    }
                }

                val userHistoryEvents = runCatching {
                    Database.events().first()
                }.getOrNull().orEmpty()

                val historyDisplayItems = userHistoryEvents
                    .map { it.song }
                    .distinctBy { it.id }
                    .take(6)
                    .map { song ->
                        SwaaraDisplayItem(
                            id = song.id,
                            title = song.title,
                            subtitle = song.artistsText ?: "Artist",
                            thumbnailUrl = song.thumbnailUrl ?: "https://i.ytimg.com/vi/${song.id}/maxresdefault.jpg"
                        )
                    }

                val topDatabaseSongs = runCatching {
                    Database.songsByPlayTimeDesc(20).first()
                }.getOrNull().orEmpty()

                val topArtistsList = (topDatabaseSongs.mapNotNull { it.artistsText } +
                    historyDisplayItems.map { it.subtitle })
                    .flatMap { it.split(",", "&", "/") }
                    .map { it.trim() }
                    .filter { it.isNotBlank() && !it.equals("artist", ignoreCase = true) && !it.equals("various artists", ignoreCase = true) }
                    .distinct()
                    .take(4)

                val personalizedQueries = com.varshudev.a1swaara.recommendation.SwaaraRecommendationEngine.buildFeedQueries(
                    lang = lang,
                    topArtists = topArtistsList
                )

                val trendingQuery = personalizedQueries.trendingQuery
                val viralQuery = personalizedQueries.viralQuery
                val topChartQuery = personalizedQueries.topChartQuery
                val artistQuery = personalizedQueries.artistQuery

                val (liveSongsResult, viralResult, topChartResult, liveArtistsResult) = parallelScope {
                    val dSongs = async { runCatching { container.searchResultRepository.searchSongs(trendingQuery, null)?.getOrNull()?.items }.getOrNull() }
                    val dViral = async { runCatching { container.searchResultRepository.searchSongs(viralQuery, null)?.getOrNull()?.items }.getOrNull() }
                    val dTop = async { runCatching { container.searchResultRepository.searchSongs(topChartQuery, null)?.getOrNull()?.items }.getOrNull() }
                    val dArtists = async { runCatching { container.searchResultRepository.searchArtists(artistQuery, null)?.getOrNull()?.items }.getOrNull() }
                    listOf(dSongs.await(), dViral.await(), dTop.await(), dArtists.await())
                }

                @Suppress("UNCHECKED_CAST")
                val typedSongs = liveSongsResult as? List<app.a1swaara.providers.youtubemusic.innertube.YoutubeMusicInnertube.SongItem>
                @Suppress("UNCHECKED_CAST")
                val typedViral = viralResult as? List<app.a1swaara.providers.youtubemusic.innertube.YoutubeMusicInnertube.SongItem>
                @Suppress("UNCHECKED_CAST")
                val typedTopChart = topChartResult as? List<app.a1swaara.providers.youtubemusic.innertube.YoutubeMusicInnertube.SongItem>
                @Suppress("UNCHECKED_CAST")
                val typedArtists = liveArtistsResult as? List<app.a1swaara.providers.youtubemusic.innertube.YoutubeMusicInnertube.ArtistItem>

                val fetchedAnything = !typedSongs.isNullOrEmpty() || !typedViral.isNullOrEmpty() || !typedTopChart.isNullOrEmpty() || !typedArtists.isNullOrEmpty()

                if (fetchedAnything) {
                    val mappedSongs = if (!typedSongs.isNullOrEmpty()) {
                        typedSongs.map { item ->
                            SwaaraDisplayItem(
                                id = item.key,
                                title = item.info?.name ?: "Unknown Title",
                                subtitle = item.authors?.joinToString { it.name.orEmpty() }?.replace(Regex("[,&\\s]{2,}"), ", ")?.trim(',', ' ') ?: "Various Artists",
                                thumbnailUrl = item.thumbnail?.url?.thumbnail(800) ?: "https://i.ytimg.com/vi/${item.key}/maxresdefault.jpg"
                            )
                        }
                    } else if (SwaaraHomeFeedCache.cachedLanguage == lang) {
                        SwaaraHomeFeedCache.trendingSongs
                    } else emptyList()

                    val resolvedQuickGrid = if (historyDisplayItems.isNotEmpty()) {
                        if (historyDisplayItems.size < 6 && mappedSongs.isNotEmpty()) {
                            val historyIds = historyDisplayItems.map { it.id }.toSet()
                            val filler = mappedSongs.filter { it.id !in historyIds }.take(6 - historyDisplayItems.size)
                            historyDisplayItems + filler
                        } else {
                            historyDisplayItems
                        }
                    } else if (mappedSongs.isNotEmpty()) {
                        mappedSongs.take(6)
                    } else if (SwaaraHomeFeedCache.cachedLanguage == lang) {
                        SwaaraHomeFeedCache.quickGridItems
                    } else emptyList()

                    val resolvedArtists = if (!typedArtists.isNullOrEmpty()) {
                        typedArtists.take(12).map { item ->
                            SwaaraArtistDisplayItem(
                                id = item.key,
                                name = item.info?.name ?: "Artist",
                                thumbnailUrl = item.thumbnail?.url?.thumbnail(800)
                            )
                        }
                    } else if (SwaaraHomeFeedCache.cachedLanguage == lang) {
                        SwaaraHomeFeedCache.liveArtists
                    } else emptyList()

                    val resolvedViral = if (!typedViral.isNullOrEmpty()) {
                        typedViral.map { item ->
                            SwaaraDisplayItem(
                                id = item.key,
                                title = item.info?.name ?: "Viral Hit",
                                subtitle = item.authors?.joinToString { it.name.orEmpty() }?.replace(Regex("[,&\\s]{2,}"), ", ")?.trim(',', ' ') ?: "Artist",
                                thumbnailUrl = item.thumbnail?.url?.thumbnail(800) ?: "https://i.ytimg.com/vi/${item.key}/maxresdefault.jpg"
                            )
                        }
                    } else if (SwaaraHomeFeedCache.cachedLanguage == lang) {
                        SwaaraHomeFeedCache.viralSongs
                    } else emptyList()

                    val allSongs = (typedTopChart ?: typedSongs).orEmpty()
                    val resolvedTopTwenty = if (allSongs.isNotEmpty()) {
                        allSongs.take(20).map { item ->
                            SwaaraDisplayItem(
                                id = item.key,
                                title = item.info?.name ?: "Top Song",
                                subtitle = item.authors?.joinToString { it.name.orEmpty() }?.replace(Regex("[,&\\s]{2,}"), ", ")?.trim(',', ' ') ?: "Artist",
                                thumbnailUrl = item.thumbnail?.url?.thumbnail(800) ?: "https://i.ytimg.com/vi/${item.key}/maxresdefault.jpg"
                            )
                        }
                    } else if (SwaaraHomeFeedCache.cachedLanguage == lang) {
                        SwaaraHomeFeedCache.topTwentyList
                    } else emptyList()

                    SwaaraHomeFeedCache.cachedLanguage = lang
                    SwaaraHomeFeedCache.trendingSongs = mappedSongs
                    SwaaraHomeFeedCache.quickGridItems = resolvedQuickGrid
                    SwaaraHomeFeedCache.liveArtists = resolvedArtists
                    SwaaraHomeFeedCache.viralSongs = resolvedViral
                    SwaaraHomeFeedCache.topTwentyList = resolvedTopTwenty
                    SwaaraHomeFeedCache.lastUpdatedMs = System.currentTimeMillis()
                    SwaaraHomeFeedCache.isInitialized = true
                    SwaaraHomeFeedCache.saveToDisk(context, lang)

                    withContext(Dispatchers.Main) {
                        liveTrendingSongs = mappedSongs
                        quickGridItems = resolvedQuickGrid
                        liveArtists = resolvedArtists
                        viralSongs = resolvedViral
                        topTwentyList = resolvedTopTwenty
                        feedError = null
                        isLoadingFeed = false
                        isRefreshing = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        val hasExistingData = liveTrendingSongs.isNotEmpty() || quickGridItems.isNotEmpty()
                        if (!hasExistingData && historyDisplayItems.isNotEmpty()) {
                            quickGridItems = historyDisplayItems
                        }
                        feedError = if (hasExistingData || historyDisplayItems.isNotEmpty()) {
                            "Offline mode — showing saved feed"
                        } else {
                            "Unable to load music feed. Check your connection and retry."
                        }
                        isLoadingFeed = false
                        isRefreshing = false
                    }
                }
            }
        } else {
            liveTrendingSongs = SwaaraHomeFeedCache.trendingSongs
            quickGridItems = SwaaraHomeFeedCache.quickGridItems
            liveArtists = SwaaraHomeFeedCache.liveArtists
            viralSongs = SwaaraHomeFeedCache.viralSongs
            topTwentyList = SwaaraHomeFeedCache.topTwentyList
            isLoadingFeed = false
            feedError = null
            if (SwaaraHomeFeedCache.isStale()) {
                loadLiveFeed(lang, true, true)
            }
        }
    }

    LaunchedEffect(selectedLanguage) {
        val p = context.getSharedPreferences("swaara_prefs", Context.MODE_PRIVATE)
        userName = p.getString("user_name", "Music Lover") ?: "Music Lover"
        p.edit().putString("active_language", selectedLanguage).apply()
        loadLiveFeed(selectedLanguage, false, false)
    }

    val greeting = remember {
        val cal = Calendar.getInstance()
        val isSunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (isSunday) {
            when (hour) {
                in 4..11 -> "Sunday Morning Vibes"
                in 12..16 -> "Lazy Sunday Afternoon"
                in 17..21 -> "Sunday Sunset Chill"
                else -> "Quiet Sunday Night"
            }
        } else {
            when (hour) {
                in 4..11 -> "Good Morning"
                in 12..16 -> "Good Afternoon"
                in 17..21 -> "Good Evening"
                else -> "Welcome back"
            }
        }
    }

    val displayGreeting = remember(userName, greeting, uiPatch.greetingTemplate) {
        val cleanName = userName.trim()
        val effectiveName = if (cleanName.isNotBlank() && !cleanName.equals("Music Lover", ignoreCase = true)) {
            cleanName
        } else {
            "Listener"
        }
        val remoteTpl = uiPatch.greetingTemplate
        if (!remoteTpl.isNullOrBlank()) {
            remoteTpl.replace("{name}", effectiveName)
        } else if (cleanName.isNotBlank() && !cleanName.equals("Music Lover", ignoreCase = true)) {
            "$greeting, $cleanName"
        } else {
            greeting
        }
    }

    var christmasSnowEnabled by remember {
        mutableStateOf(userPrefs.getBoolean("christmas_snow_enabled", true))
    }

    val ambientSpotlightArt = remember(liveTrendingSongs, quickGridItems, communitySongs) {
        liveTrendingSongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            ?: quickGridItems.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            ?: communitySongs.firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl
    }

    val spotlightTrack = remember(liveTrendingSongs, quickGridItems) {
        liveTrendingSongs.firstOrNull() ?: quickGridItems.firstOrNull()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SwaaraObsidian)
    ) {
        // Living Ambient Artwork Stage Atmosphere fading cleanly into Obsidian
        SwaaraAmbientBackground(
            artworkUri = ambientSpotlightArt,
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(390.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF07070B).copy(alpha = 0.56f),
                            Color(0xFF07070B).copy(alpha = 0.86f),
                            SwaaraObsidian
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 134.dp)
        ) {
            // 1. Frosted Editorial Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { profileRoute.global() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.2.dp,
                                brush = Brush.linearGradient(
                                    listOf(SwaaraMagenta.copy(alpha = 0.75f), SwaaraCyan.copy(alpha = 0.75f))
                                ),
                                shape = CircleShape
                            )
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(SwaaraElevatedSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!cloudAuth.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = cloudAuth.avatarUrl,
                                contentDescription = "Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Text(
                                text = cloudAuth.displayName.firstOrNull()?.uppercase() ?: "S",
                                color = SwaaraMagenta,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedFeedMode == SwaaraFeedMode.PODCASTS) "STUDIO PODCASTS" else (uiPatch.homeBadgeText ?: "A1 SWAARA · STAGE"),
                            color = if (selectedFeedMode == SwaaraFeedMode.PODCASTS) remoteSecondaryAccent else remotePrimaryAccent,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = displayGreeting,
                            color = SwaaraPrimaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Frosted Chrome Action Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.13f), CircleShape)
                            .clickable(enabled = !isRefreshing) {
                                loadLiveFeed(selectedLanguage, forceRefresh = true, silent = false)
                                context.toast("Refreshing feed...")
                            }
                            .semantics { contentDescription = "Refresh home feed" },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = SwaaraCyan,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.sync),
                                contentDescription = null,
                                tint = SwaaraPrimaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasUnreadBroadcast) SwaaraMagenta.copy(alpha = 0.16f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                1.dp,
                                if (hasUnreadBroadcast) SwaaraMagenta.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.13f),
                                CircleShape
                            )
                            .clickable { showNotificationDialog = true }
                            .semantics { contentDescription = "Notifications" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_notification_bell),
                            contentDescription = null,
                            tint = if (hasUnreadBroadcast) SwaaraMagenta else SwaaraPrimaryText,
                            modifier = Modifier.size(17.dp)
                        )
                        if (hasUnreadBroadcast) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(SwaaraMagenta)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.13f), CircleShape)
                            .clickable(onClick = onSearchClick)
                            .semantics { contentDescription = "Search" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.search),
                            contentDescription = null,
                            tint = SwaaraPrimaryText,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            // 2. Unified Segmented Feed Switcher + Quick Social Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isMusic = selectedFeedMode == SwaaraFeedMode.MUSIC
                val isPodcast = selectedFeedMode == SwaaraFeedMode.PODCASTS

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.36f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val musicBg by animateColorAsState(
                        targetValue = if (isMusic) SwaaraMagenta.copy(alpha = 0.28f) else Color.Transparent,
                        animationSpec = tween(200),
                        label = "mode_music_bg"
                    )
                    val podBg by animateColorAsState(
                        targetValue = if (isPodcast) SwaaraCyan.copy(alpha = 0.25f) else Color.Transparent,
                        animationSpec = tween(200),
                        label = "mode_pod_bg"
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(musicBg)
                            .clickable { selectedFeedMode = SwaaraFeedMode.MUSIC }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Music",
                            fontSize = 12.5.sp,
                            fontWeight = if (isMusic) FontWeight.Bold else FontWeight.Medium,
                            color = if (isMusic) Color.White else SwaaraSecondaryText
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(podBg)
                            .clickable { selectedFeedMode = SwaaraFeedMode.PODCASTS }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Podcasts",
                            fontSize = 12.5.sp,
                            fontWeight = if (isPodcast) FontWeight.Bold else FontWeight.Medium,
                            color = if (isPodcast) Color.White else SwaaraSecondaryText
                        )
                    }
                }

                if (uiPatch.showLiveJamChip) {
                    HomeQuickActionChip(
                        iconRes = R.drawable.radio,
                        label = if (currentJamRoom != null) "Live Jam ●" else "Live Jam",
                        accent = remotePrimaryAccent,
                        onClick = {
                            if (currentJamRoom != null) liveJamRoute.global() else jamHubRoute.global()
                        }
                    )
                }

                if (uiPatch.showLeaderboardChip) {
                    HomeQuickActionChip(
                        iconRes = R.drawable.star,
                        label = "Leaderboard",
                        accent = SwaaraColors.Gold,
                        onClick = { leaderboardRoute.global(null) }
                    )
                }

                if (uiPatch.showWrapChip) {
                    HomeQuickActionChip(
                        iconRes = R.drawable.sparkles,
                        label = "2026 Wrap",
                        accent = SwaaraColors.Emerald,
                        onClick = { wrappedRoute.global(null) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 3. Contextual Priority Banners (Concise Frosted Strips)
            if (!cloudAuth.isSignedIn && showSignInBanner) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.055f))
                        .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.person),
                            contentDescription = null,
                            tint = SwaaraCyan,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Sync Playlists & Cloud Vault",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SwaaraPrimaryText
                            )
                            Text(
                                text = "Sign in to join Live Jams & leaderboards",
                                fontSize = 11.sp,
                                color = SwaaraSecondaryText
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SwaaraMagenta.copy(alpha = 0.18f))
                                .border(1.dp, SwaaraMagenta.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .clickable {
                                    coroutineScope.launch {
                                        SwaaraGoogleAuthManager.launchGoogleSignIn(context)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Sign In",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Icon(
                            painter = painterResource(id = R.drawable.close),
                            contentDescription = "Dismiss",
                            tint = SwaaraSecondaryText.copy(alpha = 0.65f),
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { showSignInBanner = false }
                        )
                    }
                }
            }

            if (currentJamRoom != null) {
                val r = currentJamRoom!!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SwaaraMagenta.copy(alpha = 0.14f))
                        .border(1.dp, SwaaraMagenta.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                        .clickable { liveJamRoute.global() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SwaaraMagenta)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Live Jam · ${r.roomName}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SwaaraPrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (r.isHost) "Hosting (${r.roomCode})" else "With ${r.hostName} · ${r.activeListenersCount} listening",
                                fontSize = 11.sp,
                                color = SwaaraSecondaryText
                            )
                        }
                    }
                    Text(
                        text = "Open →",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SwaaraMagenta
                    )
                }
            }

            val activeAnnouncement: SwaaraAnnouncement? = remoteConfigState.announcement
            if (activeAnnouncement != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.055f))
                        .border(1.dp, SwaaraCyan.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeAnnouncement.title,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SwaaraPrimaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = activeAnnouncement.message,
                                fontSize = 11.5.sp,
                                color = SwaaraSecondaryText
                            )
                        }

                        if (activeAnnouncement.isDismissible) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                painter = painterResource(id = R.drawable.close),
                                contentDescription = "Dismiss",
                                tint = SwaaraSecondaryText.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        SwaaraRemoteConfig.dismissAnnouncement(context, activeAnnouncement.id)
                                    }
                            )
                        }
                    }
                }
            }

            val activeFestiveVibe: SwaaraFestiveVibe? = remoteConfigState.festiveVibe
            if (activeFestiveVibe != null) {
                SwaaraFestiveCard(
                    festiveVibe = activeFestiveVibe,
                    onDismiss = {
                        SwaaraRemoteConfig.dismissFestiveVibe(context, activeFestiveVibe.id)
                    },
                    onClick = {
                        val url = activeFestiveVibe.actionUrl
                        if (!url.isNullOrBlank()) {
                            if (url.startsWith("http://") || url.startsWith("https://")) {
                                uriHandler.openUri(url)
                            } else {
                                searchRoute.global(url)
                            }
                        } else {
                            searchRoute.global("${activeFestiveVibe.festivalName} songs")
                        }
                    }
                )
            }

            if (selectedFeedMode == SwaaraFeedMode.PODCASTS) {
                SwaaraPodcastEnvironment()
            } else {
                // 4. Language Discovery Rail (immediately reachable!)
                SwaaraLanguageChips(
                    selectedLanguage = selectedLanguage,
                    onLanguageSelected = { langId ->
                        selectedLanguage = langId
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                // 5. Swipeable Editorial Spotlight Carousel (Replaces double stacked hero cards, SDUI controllable)
                val effectiveShowWrap = showWrappedHomeBanner || uiPatch.forceShowWrapBanner
                val spotlightSlides = remember(spotlightTrack, effectiveShowWrap, uiPatch.showSpotlightCarousel, uiPatch.showHolidayCard, uiPatch.promoCard) {
                    if (!uiPatch.showSpotlightCarousel) {
                        emptyList()
                    } else {
                        buildList {
                            if (uiPatch.promoCard != null) add(SpotlightSlideType.REMOTE_PROMO)
                            if (spotlightTrack != null) add(SpotlightSlideType.FEATURED_TRACK)
                            if (effectiveShowWrap) add(SpotlightSlideType.WRAPPED_RECAP)
                            if (uiPatch.showHolidayCard) add(SpotlightSlideType.HOLIDAY_CLASSICS)
                        }
                    }
                }

                if (spotlightSlides.isNotEmpty()) {
                    val pagerState = rememberPagerState(pageCount = { spotlightSlides.size })
                    val previewThumb = remember(communitySongs, liveArtists, liveTrendingSongs) {
                        liveArtists.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
                            ?: communitySongs.firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl
                            ?: liveTrendingSongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
                    }

                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { pageIndex ->
                        when (spotlightSlides[pageIndex]) {
                            SpotlightSlideType.REMOTE_PROMO -> {
                                val promo = uiPatch.promoCard!!
                                HomeRemotePromoCard(
                                    promo = promo,
                                    onAction = {
                                        when (promo.actionType.lowercase()) {
                                            "song" -> if (promo.actionValue.isNotBlank()) {
                                                playSongWithInfiniteRadio(
                                                    promo.actionValue,
                                                    promo.title,
                                                    promo.actionArtist ?: promo.subtitle,
                                                    promo.artworkUrl
                                                )
                                            }
                                            "url" -> if (promo.actionValue.startsWith("http")) uriHandler.openUri(promo.actionValue)
                                            "wrapped" -> wrappedRoute.global(null)
                                            "jam" -> if (currentJamRoom != null) liveJamRoute.global() else jamHubRoute.global()
                                            "leaderboard" -> leaderboardRoute.global(null)
                                            else -> searchRoute.global(promo.actionValue.ifBlank { promo.title })
                                        }
                                    }
                                )
                            }

                            SpotlightSlideType.FEATURED_TRACK -> {
                                val track = spotlightTrack!!
                                HomeSpotlightTrackCard(
                                    track = track,
                                    onPlay = {
                                        playSongWithInfiniteRadio(track.id, track.title, track.subtitle, track.thumbnailUrl)
                                    }
                                )
                            }

                            SpotlightSlideType.WRAPPED_RECAP -> {
                                SwaaraWrappedHomeHeroBanner(
                                    artworkUrl = previewThumb,
                                    onClick = { wrappedRoute.global(null) },
                                    useOuterPadding = false,
                                    modifier = Modifier.height(172.dp)
                                )
                            }

                            SpotlightSlideType.HOLIDAY_CLASSICS -> {
                                SwaaraChristmasHeroCard(
                                    snowEnabled = christmasSnowEnabled,
                                    onToggleSnow = {
                                        val next = !christmasSnowEnabled
                                        christmasSnowEnabled = next
                                        userPrefs.edit().putBoolean("christmas_snow_enabled", next).apply()
                                    },
                                    onPlayHolidayMix = {
                                        searchRoute.global("Christmas holiday acoustic hits")
                                    },
                                    useOuterPadding = false,
                                    modifier = Modifier.height(172.dp)
                                )
                            }
                        }
                    }

                    if (spotlightSlides.size > 1) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            spotlightSlides.indices.forEach { dotIdx ->
                                val isActive = pagerState.currentPage == dotIdx
                                val dotWidth by animateDpAsState(
                                    targetValue = if (isActive) 18.dp else 6.dp,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "spotlight_dot_$dotIdx"
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .width(dotWidth)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isActive) SwaaraMagenta else Color.White.copy(alpha = 0.22f)
                                        )
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Offline / Error Banner
                if (feedError != null && (quickGridItems.isNotEmpty() || liveTrendingSongs.isNotEmpty())) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.055f))
                            .border(1.dp, SwaaraMagenta.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = feedError ?: "Offline mode — showing saved feed",
                            color = SwaaraSecondaryText,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Retry",
                            color = SwaaraMagenta,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { loadLiveFeed(selectedLanguage, true, false) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (isLoadingFeed && quickGridItems.isEmpty() && liveTrendingSongs.isEmpty()) {
                    SwaaraBrandLoader(language = selectedLanguage)
                    Spacer(modifier = Modifier.height(10.dp))
                    SwaaraHomeFeedSkeleton()
                } else if (feedError != null && quickGridItems.isEmpty() && liveTrendingSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = feedError ?: "Couldn't load music feed",
                                color = SwaaraSecondaryText,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SwaaraMagenta.copy(alpha = 0.16f))
                                    .border(1.dp, SwaaraMagenta.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                    .clickable { loadLiveFeed(selectedLanguage, true, false) }
                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Retry Feed",
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    // Render Home feed sections dynamically in remote-configured order (SDUI)
                    uiPatch.sectionOrder.forEach { sectionKey ->
                        when (sectionKey) {
                            "jump_back_in" -> if (quickGridItems.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Jump Back In",
                                                color = SwaaraPrimaryText,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = (-0.2).sp
                                            )
                                            Text(
                                                text = "Pick up where you left off",
                                                color = SwaaraSecondaryText,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Text(
                                            text = "QUICK PLAY",
                                            color = remoteSecondaryAccent,
                                            fontSize = 9.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    val chunked = quickGridItems.take(6).chunked(2)
                                    chunked.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowItems.forEach { item ->
                                                Box(modifier = Modifier.weight(1f)) {
                                                    SwaaraQuickGridItem(
                                                        item = item,
                                                        onClick = {
                                                            playSongWithInfiniteRadio(item.id, item.title, item.subtitle, item.thumbnailUrl)
                                                        }
                                                    )
                                                }
                                            }
                                            if (rowItems.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            "curated_mixes" -> SwaaraCuratedShelf(
                                title = "Curated Mixes",
                                subtitle = "Handcrafted for your daily soundtrack",
                                mixes = curatedMixes,
                                onMixClick = { mix ->
                                    coroutineScope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            container.searchResultRepository.searchSongs(mix.query, null)?.getOrNull()?.items
                                        }
                                        result?.firstOrNull()?.let { firstSong ->
                                            playSongWithInfiniteRadio(
                                                firstSong.key,
                                                firstSong.info?.name ?: mix.title,
                                                firstSong.authors?.joinToString { it.name.orEmpty() } ?: mix.title,
                                                firstSong.thumbnail?.url
                                            )
                                        }
                                    }
                                }
                            )

                            "trending" -> if (liveTrendingSongs.isNotEmpty()) {
                                val isForYou = selectedLanguage.equals("for_you", ignoreCase = true)
                                val timeSlot = com.varshudev.a1swaara.recommendation.SwaaraRecommendationEngine.getTimeOfDaySlot()
                                val shelfTitle = if (isForYou) timeSlot.label else "Trending ${selectedLanguage.replaceFirstChar { it.uppercase() }} Hits"
                                val shelfSubtitle = if (isForYou) "Personalized flow matching your current listening vibe" else "Live charts updating continuously with fresh hits"
                                SwaaraTrendingShelf(
                                    title = shelfTitle,
                                    subtitle = shelfSubtitle,
                                    items = liveTrendingSongs,
                                    onItemClick = { item ->
                                        playSongWithInfiniteRadio(item.id, item.title, item.subtitle, item.thumbnailUrl)
                                    }
                                )
                            }

                            "community_pulse" -> if (communitySongs.isNotEmpty()) {
                                val activeStolenVibe by SwaaraSoundVibe.activeStolenLabel.collectAsState()
                                SwaaraCommunityShelf(
                                    songs = communitySongs,
                                    onSongClick = { song ->
                                        playSongWithInfiniteRadio(song.songId, song.title, song.artist, song.artworkUrl)
                                    },
                                    onStealVibeClick = { song ->
                                        val vibe = song.vibeSnapshot
                                        if (vibe != null) {
                                            SwaaraSoundVibe.applyVibe(vibe, player = binder?.player, saveRestorePoint = true)
                                            context.toast("Stole vibe: ${vibe.presetName} ⚡")
                                        }
                                        playSongWithInfiniteRadio(song.songId, song.title, song.artist, song.artworkUrl)
                                    },
                                    activeStolenLabel = activeStolenVibe,
                                    onRestoreVibeClick = {
                                        if (SwaaraSoundVibe.restorePrevious(player = binder?.player)) {
                                            context.toast("Restored your previous sound preset")
                                        }
                                    }
                                )
                            }

                            "top_artists" -> if (liveArtists.isNotEmpty()) {
                                val isForYou = selectedLanguage.equals("for_you", ignoreCase = true)
                                val langTitle = if (isForYou) "Popular" else selectedLanguage.replaceFirstChar { it.uppercase() }
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Top $langTitle Artists",
                                                color = SwaaraPrimaryText,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = (-0.2).sp
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "Tap to explore discography, albums & top fans",
                                                color = SwaaraSecondaryText,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(liveArtists) { artist ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .width(88.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        artistRoute.global(artist.id)
                                                    }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(82.dp)
                                                        .clip(CircleShape)
                                                        .border(
                                                            1.2.dp,
                                                            Brush.linearGradient(
                                                                listOf(remoteSecondaryAccent.copy(alpha = 0.55f), Color.White.copy(alpha = 0.14f))
                                                            ),
                                                            CircleShape
                                                        )
                                                        .padding(3.dp)
                                                        .clip(CircleShape)
                                                        .background(SwaaraElevatedSurface),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = artist.name.take(1).uppercase(),
                                                        color = SwaaraPrimaryText,
                                                        fontSize = 22.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    AsyncImage(
                                                        model = artist.thumbnailUrl,
                                                        contentDescription = artist.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.matchParentSize()
                                                    )
                                                }

                                                Spacer(modifier = Modifier.height(8.dp))

                                                Text(
                                                    text = artist.name,
                                                    color = SwaaraPrimaryText,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    lineHeight = 15.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            "viral_hits" -> if (viralSongs.isNotEmpty()) {
                                val isForYou = selectedLanguage.equals("for_you", ignoreCase = true)
                                val langTitle = if (isForYou) "Global" else selectedLanguage.replaceFirstChar { it.uppercase() }
                                Spacer(modifier = Modifier.height(6.dp))
                                SwaaraTrendingShelf(
                                    title = "Viral & Top Hits",
                                    subtitle = "Most viral tracks in $langTitle",
                                    items = viralSongs,
                                    onItemClick = { item ->
                                        playSongWithInfiniteRadio(item.id, item.title, item.subtitle, item.thumbnailUrl)
                                    }
                                )
                            }

                            "top_charts" -> if (topTwentyList.isNotEmpty()) {
                                val isForYou = selectedLanguage.equals("for_you", ignoreCase = true)
                                val langTitle = if (isForYou) "Global" else selectedLanguage.replaceFirstChar { it.uppercase() }
                                val displayedCharts = if (showAllTopTwenty) topTwentyList else topTwentyList.take(5)

                                Spacer(modifier = Modifier.height(14.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Top 20 Chartbusters",
                                                color = SwaaraPrimaryText,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = (-0.2).sp
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "Most streamed songs in $langTitle",
                                                color = SwaaraSecondaryText,
                                                fontSize = 12.sp
                                            )
                                        }

                                        if (topTwentyList.size > 5) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color.White.copy(alpha = 0.06f))
                                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                                                    .clickable { showAllTopTwenty = !showAllTopTwenty }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = if (showAllTopTwenty) "Collapse" else "Show All ${topTwentyList.size}",
                                                    color = remoteSecondaryAccent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(Color.White.copy(alpha = 0.045f))
                                            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(20.dp))
                                            .padding(vertical = 4.dp)
                                    ) {
                                        displayedCharts.forEachIndexed { idx, song ->
                                            val rankColor = when (idx) {
                                                0 -> SwaaraColors.Gold
                                                1 -> remotePrimaryAccent
                                                2 -> remoteSecondaryAccent
                                                else -> SwaaraSecondaryText
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        playSongWithInfiniteRadio(song.id, song.title, song.subtitle, song.thumbnailUrl)
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "%02d".format(idx + 1),
                                                    color = rankColor,
                                                    fontSize = 13.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.width(28.dp)
                                                )

                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(SwaaraElevatedSurface)
                                                ) {
                                                    AsyncImage(
                                                        model = song.thumbnailUrl,
                                                        contentDescription = song.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.matchParentSize()
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(12.dp))

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = song.title,
                                                        color = SwaaraPrimaryText,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = song.subtitle,
                                                        color = SwaaraSecondaryText,
                                                        fontSize = 11.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(8.dp))

                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = 0.08f))
                                                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.play),
                                                        contentDescription = "Play",
                                                        tint = SwaaraPrimaryText,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                            }

                                            if (idx < displayedCharts.lastIndex) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 54.dp, end = 14.dp)
                                                        .height(0.7.dp)
                                                        .background(Color.White.copy(alpha = 0.06f))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SwaaraChristmasSnowfallOverlay(
            enabled = christmasSnowEnabled,
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
private fun HomeQuickActionChip(
    iconRes: Int,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.055f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            color = SwaaraPrimaryText,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun HomeRemotePromoCard(
    promo: SwaaraRemotePromoCard,
    onAction: () -> Unit
) {
    val accent = remember(promo.accentColorHex) {
        SwaaraRemoteConfig.parseHexColorOrDefault(promo.accentColorHex, SwaaraMagenta)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF151226), Color(0xFF0A0A14))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.58f), Color.White.copy(alpha = 0.12f))
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(onClick = onAction)
    ) {
        if (!promo.artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = promo.artworkUrl,
                contentDescription = promo.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                alpha = 0.28f
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF090912).copy(alpha = 0.94f),
                                Color(0xFF0B0B14).copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = 0.20f))
                        .border(1.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = promo.badge.uppercase(),
                        color = accent,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = promo.title,
                    color = Color.White,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (promo.subtitle.isNotBlank()) {
                    Text(
                        text = promo.subtitle,
                        color = SwaaraSecondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = promo.ctaText,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!promo.artworkUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                        .background(SwaaraElevatedSurface)
                ) {
                    AsyncImage(
                        model = promo.artworkUrl,
                        contentDescription = promo.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSpotlightTrackCard(
    track: SwaaraDisplayItem,
    onPlay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF17132A), Color(0xFF0A0A14))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(SwaaraMagenta.copy(alpha = 0.50f), Color.White.copy(alpha = 0.12f))
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(onClick = onPlay)
    ) {
        if (!track.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = track.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                alpha = 0.28f
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF090912).copy(alpha = 0.94f),
                                Color(0xFF0B0B14).copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SwaaraMagenta.copy(alpha = 0.20f))
                        .border(1.dp, SwaaraMagenta.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "TONIGHT'S PICK · 320 KBPS",
                        color = SwaaraMagenta,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = track.title,
                    color = Color.White,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = track.subtitle,
                    color = SwaaraCyan.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(listOf(SwaaraMagenta, SwaaraViolet))
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.play),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Play Now",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .background(SwaaraElevatedSurface)
            ) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
    }
}

@Composable
fun SwaaraFestiveCard(
    festiveVibe: SwaaraFestiveVibe,
    onDismiss: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = remember(festiveVibe.accentColorHex) {
        try {
            Color(android.graphics.Color.parseColor(festiveVibe.accentColorHex))
        } catch (_: Exception) {
            Color(0xFFFFD700)
        }
    }
    val secondaryColor = remember(festiveVibe.secondaryColorHex) {
        try {
            Color(android.graphics.Color.parseColor(festiveVibe.secondaryColorHex))
        } catch (_: Exception) {
            Color(0xFFFF2DAA)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.22f),
                        secondaryColor.copy(alpha = 0.16f),
                        SwaaraElevatedSurface
                    )
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.85f),
                        secondaryColor.copy(alpha = 0.65f),
                        accentColor.copy(alpha = 0.3f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.22f))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.sparkles),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = festiveVibe.badgeText.uppercase(),
                            color = accentColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp
                        )
                    }
                }

                if (festiveVibe.isDismissible) {
                    Icon(
                        painter = painterResource(id = R.drawable.close),
                        contentDescription = "Dismiss",
                        tint = SwaaraSecondaryText,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = festiveVibe.title,
                        color = SwaaraPrimaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.3).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = festiveVibe.message,
                        color = SwaaraSecondaryText,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(accentColor)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.play),
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = festiveVibe.actionText,
                                color = Color.Black,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (!festiveVibe.bannerImageUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(12.dp))
                    AsyncImage(
                        model = festiveVibe.bannerImageUrl,
                        contentDescription = festiveVibe.festivalName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun SwaaraWrappedHomeHeroBanner(
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    useOuterPadding: Boolean = true
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(172.dp)
            .then(if (useOuterPadding) Modifier.padding(horizontal = 20.dp) else Modifier)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1A2BFF),
                        Color(0xFF6B21FF),
                        Color(0xFFFF4170)
                    )
                )
            )
            .clickable(onClick = onClick)
    ) {
        ComposeCanvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val limeWave = ComposePath().apply {
                moveTo(-10f, h * 0.78f)
                cubicTo(w * 0.25f, h * 0.40f, w * 0.55f, h * 1.05f, w * 0.85f, h * 0.56f)
                lineTo(w + 20f, h * 0.42f)
                lineTo(w + 20f, h + 10f)
                lineTo(-10f, h + 10f)
                close()
            }
            drawPath(limeWave, color = Color(0xEBD6FF38))

            val coralAccent = ComposePath().apply {
                moveTo(w * 0.48f, -10f)
                cubicTo(w * 0.68f, h * 0.28f, w * 0.82f, h * 0.14f, w + 10f, h * 0.45f)
                lineTo(w + 10f, -10f)
                close()
            }
            drawPath(coralAccent, color = Color(0xD9FF4170))
        }

        SwaaraWrappedSheenOverlay(modifier = Modifier.matchParentSize())

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF111114))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "2026 WRAPPED",
                        color = Color(0xFFD6FF38),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Your year in\nmusic is live.",
                    color = Color.White,
                    fontSize = 20.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Open Wrap →",
                        color = Color(0xFF111114),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            if (!artworkUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(12.dp))
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = "Swaara Wrap Featured Cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(2.dp, Color.White, RoundedCornerShape(18.dp))
                )
            }
        }
    }
}
