package com.varshudev.a1swaara.ui.screens.wrapped

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.Database
import com.varshudev.a1swaara.LocalPlayerServiceBinder
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.internal
import com.varshudev.a1swaara.models.Playlist
import com.varshudev.a1swaara.models.Song
import com.varshudev.a1swaara.models.SongPlaylistMap
import com.varshudev.a1swaara.updater.SwaaraUpdateManager
import com.varshudev.a1swaara.utils.SwaaraStoryExporter
import com.varshudev.a1swaara.utils.playTrackWithService
import com.varshudev.a1swaara.utils.toast
import com.varshudev.a1swaara.wrapped.SwaaraWrappedAggregator
import com.varshudev.a1swaara.wrapped.SwaaraWrappedSummary
import com.varshudev.a1swaara.wrapped.WrappedArtistStat
import com.varshudev.a1swaara.wrapped.WrappedPosterEdition
import com.varshudev.a1swaara.wrapped.WrappedSongStat
import com.varshudev.a1swaara.wrapped.WrappedTimeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat

private const val TOTAL_WRAPPED_SLIDES = 7
private const val SLIDE_DURATION_MS = 6500L

@Composable
fun SwaaraWrappedScreen(
    initialYear: Int? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val binder = LocalPlayerServiceBinder.current

    BackHandler(onBack = onDismiss)

    var requestedTimeframe by remember { mutableStateOf<WrappedTimeframe?>(null) }
    var summary by remember { mutableStateOf<SwaaraWrappedSummary?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    var posterEdition by remember { mutableStateOf(WrappedPosterEdition.ELECTRIC_WAVE) }
    var isAutoPlaying by remember { mutableStateOf(true) }
    var isHoldingToPause by remember { mutableStateOf(false) }
    var previewingSongId by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var isSavingPlaylist by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { TOTAL_WRAPPED_SLIDES })
    var slideProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(requestedTimeframe, initialYear) {
        isLoading = true
        val built = if (initialYear != null) {
            SwaaraWrappedAggregator.buildSummary(context, requestedTimeframe, targetYear = initialYear)
        } else {
            SwaaraWrappedAggregator.buildSummary(context, requestedTimeframe)
        }
        summary = built
        isLoading = false
    }

    // Story auto-advance timer (pauses on last slide, when holding, or while previewing audio)
    LaunchedEffect(pagerState.currentPage, isAutoPlaying, isHoldingToPause, previewingSongId, isLoading) {
        if (isLoading || pagerState.currentPage >= TOTAL_WRAPPED_SLIDES - 1) {
            slideProgress = if (pagerState.currentPage >= TOTAL_WRAPPED_SLIDES - 1) 1f else slideProgress
            return@LaunchedEffect
        }
        slideProgress = 0f
        val stepMs = 50L
        var elapsed = 0L
        while (elapsed < SLIDE_DURATION_MS) {
            delay(stepMs)
            if (isAutoPlaying && !isHoldingToPause && previewingSongId == null) {
                elapsed += stepMs
                slideProgress = (elapsed.toFloat() / SLIDE_DURATION_MS).coerceIn(0f, 1f)
            }
        }
        val next = pagerState.currentPage + 1
        if (next < TOTAL_WRAPPED_SLIDES) {
            pagerState.animateScrollToPage(next)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != 4) {
            previewingSongId = null
        }
    }

    val currentPage = pagerState.currentPage
    val isDarkHeaderInk = currentPage == 3 || (currentPage == 6 && posterEdition.isLightSurface)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B11))
    ) {
        // 1. Live Kinetic Canvas Backdrop per slide
        SwaaraWrappedSlideBackground(
            slideIndex = currentPage,
            posterEdition = posterEdition
        )

        if (isLoading || summary == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFFD6FF38), strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Crafting your Swaara Wrap…",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            val activeSummary = summary!!

            // 2. Story Pager + Tap Left/Right/Hold Gesture Surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(currentPage) {
                        detectTapGestures(
                            onPress = {
                                isHoldingToPause = true
                                tryAwaitRelease()
                                isHoldingToPause = false
                            },
                            onTap = { offset ->
                                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                                if (offset.x < widthPx * 0.28f && currentPage > 0) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(currentPage - 1)
                                    }
                                } else if (offset.x > widthPx * 0.72f && currentPage < TOTAL_WRAPPED_SLIDES - 1) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(currentPage + 1)
                                    }
                                }
                            }
                        )
                    }
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(top = 74.dp, bottom = 26.dp, start = 24.dp, end = 24.dp)
                    ) {
                        when (page) {
                            0 -> SlideIntro(summary = activeSummary)
                            1 -> SlideMinutes(summary = activeSummary, isActive = currentPage == 1)
                            2 -> SlideTopArtist(summary = activeSummary, isActive = currentPage == 2)
                            3 -> SlideTopArtistsList(summary = activeSummary, isActive = currentPage == 3)
                            4 -> SlideTopSongsList(
                                summary = activeSummary,
                                isActive = currentPage == 4,
                                previewingSongId = previewingSongId,
                                onTogglePreview = { song ->
                                    if (previewingSongId == song.songId) {
                                        previewingSongId = null
                                        binder?.player?.pause()
                                    } else if (SwaaraUpdateManager.isUpdateAvailable.value && SwaaraUpdateManager.isMandatoryLockActive.value) {
                                        context.toast("Online previews are locked until update completes.")
                                    } else {
                                        previewingSongId = song.songId
                                        isAutoPlaying = false
                                        playTrackWithService(
                                            context = context,
                                            binder = binder,
                                            videoId = song.songId,
                                            title = song.title,
                                            artist = song.artistName,
                                            thumbnailUrl = song.thumbnailUrl
                                        )
                                    }
                                }
                            )
                            5 -> SlideAudioAura(summary = activeSummary, isActive = currentPage == 5)
                            else -> SlideSharePoster(
                                summary = activeSummary,
                                edition = posterEdition,
                                isExporting = isExporting,
                                isSavingPlaylist = isSavingPlaylist,
                                onSelectEdition = { posterEdition = it },
                                onShareCard = {
                                    if (!isExporting) {
                                        isExporting = true
                                        coroutineScope.launch {
                                            SwaaraStoryExporter.shareWrappedPoster(context, activeSummary, posterEdition)
                                            isExporting = false
                                        }
                                    }
                                },
                                onSaveCard = {
                                    if (!isExporting) {
                                        isExporting = true
                                        coroutineScope.launch {
                                            SwaaraStoryExporter.saveWrappedPosterToGallery(context, activeSummary, posterEdition)
                                            isExporting = false
                                        }
                                    }
                                },
                                onSaveTopPlaylist = {
                                    if (!isSavingPlaylist && activeSummary.topSongs.isNotEmpty()) {
                                        isSavingPlaylist = true
                                        coroutineScope.launch {
                                            val savedCount = saveTopSongsAsPlaylist(activeSummary)
                                            isSavingPlaylist = false
                                            context.toast("Saved $savedCount songs to Library playlists")
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 3. Top Progress Bars & Controls Overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .zIndex(5f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val trackTint = if (isDarkHeaderInk) Color(0x30000000) else Color(0x48FFFFFF)
                    val fillTint = if (isDarkHeaderInk) Color(0xFF111114) else Color.White
                    for (i in 0 until TOTAL_WRAPPED_SLIDES) {
                        val frac = when {
                            i < currentPage -> 1f
                            i == currentPage -> slideProgress
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(trackTint)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac)
                                    .background(fillTint)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val pillBg = if (isDarkHeaderInk) Color(0x1C000000) else Color(0x42000000)
                val pillText = if (isDarkHeaderInk) Color(0xFF111114) else Color.White

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Timeframe / Mode switcher pill
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(pillBg)
                            .clickable {
                                val next = when (activeSummary.timeframe) {
                                    WrappedTimeframe.CURRENT_YEAR -> WrappedTimeframe.COMMUNITY_GLOBAL
                                    WrappedTimeframe.COMMUNITY_GLOBAL ->
                                        if (activeSummary.hasPersonalHistory) WrappedTimeframe.ALL_TIME else WrappedTimeframe.COMMUNITY_GLOBAL
                                    WrappedTimeframe.ALL_TIME -> WrappedTimeframe.CURRENT_YEAR
                                }
                                if (next == activeSummary.timeframe) {
                                    context.toast("Play a few songs to unlock personal 2026 & All-Time modes")
                                } else {
                                    requestedTimeframe = next
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${activeSummary.timeframe.label} ▾",
                            color = pillText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillBg)
                                .clickable { isAutoPlaying = !isAutoPlaying }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isAutoPlaying) "Pause" else "Play",
                                color = pillText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(pillBg)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.close),
                                contentDescription = "Close Wrap",
                                tint = pillText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideIntro(summary: SwaaraWrappedSummary) {
    val pulseTransition = rememberInfiniteTransition(label = "intro_cta")
    val ctaScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cta_scale"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            WrappedAvatarThumbnail(
                imageUrl = summary.listenerAvatarUrl,
                fallbackInitial = summary.listenerName.firstOrNull()?.uppercase() ?: "S",
                size = 66.dp,
                cornerRadius = 18.dp,
                borderColor = Color(0xFFD6FF38)
            )

            Column {
                Text(
                    text = if (summary.isCommunityFallback) {
                        "Welcome to Swaara, ${summary.listenerName}"
                    } else {
                        "Hey ${summary.listenerName}, your"
                    },
                    color = Color(0xFFE6E6F2),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (summary.isCommunityFallback) "Every\nListener" else "${summary.year}\nSwaara",
                    color = Color.White,
                    fontSize = 48.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.5).sp
                )
                Text(
                    text = if (summary.isCommunityFallback) "Global Wrap" else "Wrap",
                    color = Color(0xFFD6FF38),
                    fontSize = 48.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.5).sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (summary.isCommunityFallback) {
                        "Here is what everyone across A1 Swaara streamed together."
                    } else {
                        "is ready. Let's look back at the sound of your year."
                    },
                    color = Color(0xFFE2E2F0),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 21.sp,
                    modifier = Modifier.fillMaxWidth(0.84f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "A1 Swaara",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Box(
                modifier = Modifier
                    .scale(ctaScale)
                    .clip(CircleShape)
                    .background(Color(0xFFD6FF38))
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(
                    text = "Tap right to begin →",
                    color = Color(0xFF111114),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun SlideMinutes(summary: SwaaraWrappedSummary, isActive: Boolean) {
    val countAnim = remember { Animatable(0f) }
    LaunchedEffect(isActive, summary.totalMinutes) {
        if (isActive) {
            countAnim.snapTo(0f)
            countAnim.animateTo(
                targetValue = summary.totalMinutes.toFloat(),
                animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing)
            )
        }
    }

    val formattedCount = NumberFormat.getIntegerInstance().format(countAnim.value.toLong())

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Column {
            Text(
                text = if (summary.isCommunityFallback) {
                    "Together, A1 Swaara streamed"
                } else {
                    "You pressed play. A lot."
                },
                color = Color(0xFFD6FF38),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = formattedCount,
                color = Color.White,
                fontSize = 62.sp,
                lineHeight = 60.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp,
                maxLines = 1
            )
            Text(
                text = "minutes listened",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (summary.isCommunityFallback) {
                    "${summary.totalHours} community hours across ${summary.uniqueSongsCount} trending tracks."
                } else {
                    "That's ${summary.totalHours} hours across ${summary.uniqueSongsCount} songs—with a ${summary.streakDays}-day streak."
                },
                color = Color(0xFFFFF6EB),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 20.sp,
                modifier = Modifier.fillMaxWidth(0.86f)
            )
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0xFF111114))
                .padding(horizontal = 16.dp, vertical = 9.dp)
        ) {
            Text(
                text = if (summary.isCommunityFallback) {
                    summary.peakHourLabel
                } else {
                    "Peak listening hour: ${summary.peakHourLabel}"
                },
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun SlideTopArtist(summary: SwaaraWrappedSummary, isActive: Boolean) {
    val topArtist: WrappedArtistStat? = summary.topArtists.firstOrNull()
    val scaleAnim = remember { Animatable(0.82f) }

    LaunchedEffect(isActive, topArtist?.name) {
        if (isActive) {
            scaleAnim.snapTo(0.82f)
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
    }

    val artistMins = ((topArtist?.playTimeMs ?: 0L) / 60_000L).coerceAtLeast(1L)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (summary.isCommunityFallback) "COMMUNITY #1 ARTIST" else "YOUR #1 ARTIST",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .scale(scaleAnim.value)
                    .size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!topArtist?.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = topArtist?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(210.dp)
                            .clip(CircleShape)
                            .alpha(0.65f)
                            .blur(26.dp)
                    )
                }
                WrappedSquareArtwork(
                    imageUrl = topArtist?.thumbnailUrl,
                    fallbackLabel = topArtist?.name ?: "A1",
                    size = 194.dp,
                    cornerRadius = 32.dp,
                    borderWidth = 4.dp,
                    borderColor = Color(0xFFFFF5E8),
                    bgColor = Color(0xFF1F122A),
                    textColor = Color(0xFFFFE838)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = topArtist?.name ?: "A1 Swaara",
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${NumberFormat.getIntegerInstance().format(artistMins)} minutes streamed",
                    color = Color(0xFFFFE838),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0xFF111114))
                .padding(horizontal = 18.dp, vertical = 9.dp)
        ) {
            Text(
                text = summary.topArtistFanBadge,
                color = Color(0xFFFFE838),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun SlideTopArtistsList(summary: SwaaraWrappedSummary, isActive: Boolean) {
    val dotPalette = listOf(
        Color(0xFFE61E6E),
        Color(0xFF1F3BFF),
        Color(0xFFFF5A26),
        Color(0xFF00B87C),
        Color(0xFF8B35FF)
    )
    val artists = summary.topArtists.take(5)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Column {
                Text(
                    text = if (summary.isCommunityFallback) "GLOBAL LINEUP" else "YOUR LINEUP",
                    color = Color(0xFFFF5A26),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (summary.isCommunityFallback) "Global Top Artists" else "Top Artists",
                    color = Color(0xFF111114),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1).sp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
                artists.forEachIndexed { idx, artist ->
                    var visible by remember(isActive, artist.name) { mutableStateOf(!isActive) }
                    LaunchedEffect(isActive, artist.name) {
                        if (isActive) {
                            visible = false
                            delay(90L * idx)
                            visible = true
                        }
                    }

                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(340)) + slideInHorizontally(tween(380)) { -60 }
                    ) {
                        val mins = (artist.playTimeMs / 60_000L).coerceAtLeast(1L)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = Color(0xFF111114),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.width(26.dp)
                                )
                                WrappedSquareArtwork(
                                    imageUrl = artist.thumbnailUrl,
                                    fallbackLabel = artist.name,
                                    size = 46.dp,
                                    cornerRadius = 12.dp,
                                    borderWidth = 0.dp,
                                    borderColor = Color.Transparent,
                                    bgColor = dotPalette[idx % dotPalette.size],
                                    textColor = Color.White
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = artist.name,
                                    color = Color(0xFF111114),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "${mins}m",
                                color = Color(0xFF4B433A),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "A1 Swaara • ${summary.timeframe.label}",
            color = Color(0xFF4B433A),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun SlideTopSongsList(
    summary: SwaaraWrappedSummary,
    isActive: Boolean,
    previewingSongId: String?,
    onTogglePreview: (WrappedSongStat) -> Unit
) {
    val songs = summary.topSongs.take(5)
    val topSong = songs.firstOrNull()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            if (topSong != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (!topSong.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = topSong.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .alpha(0.7f)
                                    .blur(16.dp)
                            )
                        }
                        WrappedSquareArtwork(
                            imageUrl = topSong.thumbnailUrl,
                            fallbackLabel = topSong.title,
                            size = 82.dp,
                            cornerRadius = 18.dp,
                            borderWidth = 2.dp,
                            borderColor = Color(0x88FFFFFF),
                            bgColor = Color(0xFF111114),
                            textColor = Color(0xFFFFE838)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (summary.isCommunityFallback) "GLOBAL #1 ANTHEM" else "MOST PLAYED SONG",
                            color = Color(0xFFFFE838),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = topSong.title,
                            color = Color.White,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${topSong.artistName} • ${topSong.playCount} plays",
                            color = Color(0xFFFFE3EF),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                songs.forEachIndexed { idx, song ->
                    var visible by remember(isActive, song.songId) { mutableStateOf(!isActive) }
                    LaunchedEffect(isActive, song.songId) {
                        if (isActive) {
                            visible = false
                            delay(75L * idx)
                            visible = true
                        }
                    }

                    val isPlayingThis = previewingSongId == song.songId

                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(320)) + slideInVertically(tween(360)) { 30 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isPlayingThis) Color(0x52000000) else Color.Transparent)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onTogglePreview(song) }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.width(22.dp)
                                )
                                WrappedSquareArtwork(
                                    imageUrl = song.thumbnailUrl,
                                    fallbackLabel = song.title,
                                    size = 38.dp,
                                    cornerRadius = 9.dp,
                                    borderWidth = 0.dp,
                                    borderColor = Color.Transparent,
                                    bgColor = Color(0xFF181822),
                                    textColor = Color.White
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = Color.White,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artistName,
                                        color = Color(0xFFFFE3EF),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isPlayingThis) {
                                    WrappedMiniEqualizer()
                                } else {
                                    Icon(
                                        painter = painterResource(id = R.drawable.play),
                                        contentDescription = "Preview",
                                        tint = Color(0xFF111114),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Tap any track to preview audio",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun SlideAudioAura(summary: SwaaraWrappedSummary, isActive: Boolean) {
    val transition = rememberInfiniteTransition(label = "aura_orb")
    val spinDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_spin"
    )
    val floatY by transition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_float"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                text = "YOUR AUDIO AURA",
                color = Color(0xFF2CE69B),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.4.sp
            )

            Box(
                modifier = Modifier
                    .offset(y = floatY.dp)
                    .size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .rotate(spinDeg)
                        .clip(CircleShape)
                        .blur(20.dp)
                        .background(
                            Brush.sweepGradient(
                                listOf(
                                    Color(0xFF2CE69B),
                                    Color(0xFF8B35FF),
                                    Color(0xFFFF2DAA),
                                    Color(0xFF20CFFF),
                                    Color(0xFF2CE69B)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xFFB2FFEB),
                                    Color(0xFF2CE69B),
                                    Color(0xFF8B35FF),
                                    Color(0xFFFF2DAA)
                                )
                            )
                        )
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = summary.persona.title,
                    color = Color.White,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = summary.persona.tagline,
                    color = Color(0xFFE0DAF0),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(0.88f)
                )
            }
        }

        Text(
            text = summary.persona.footerNote,
            color = Color(0xFFBEB4D8),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SlideSharePoster(
    summary: SwaaraWrappedSummary,
    edition: WrappedPosterEdition,
    isExporting: Boolean,
    isSavingPlaylist: Boolean,
    onSelectEdition: (WrappedPosterEdition) -> Unit,
    onShareCard: () -> Unit,
    onSaveCard: () -> Unit,
    onSaveTopPlaylist: () -> Unit
) {
    val textColor = Color(edition.textHex)
    val subTextColor = Color(edition.subTextHex)
    val chipBg = Color(edition.chipBgHex)
    val chipText = Color(edition.chipTextHex)

    val topArtist = summary.topArtists.firstOrNull()
    val topSong = summary.topSongs.firstOrNull()
    val formattedMinutes = NumberFormat.getIntegerInstance().format(summary.totalMinutes)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Frosted Collector Summary Sheet
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(if (edition.isLightSurface) Color(0x55FFFFFF) else Color(0x18FFFFFF))
                .border(1.dp, subTextColor.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
        ) {
            SwaaraWrappedSheenOverlay(modifier = Modifier.matchParentSize())

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    // Staggered real artist & song album covers
                    Box(modifier = Modifier.width(126.dp).height(94.dp)) {
                        WrappedSquareArtwork(
                            imageUrl = topArtist?.thumbnailUrl,
                            fallbackLabel = topArtist?.name ?: "A1",
                            size = 78.dp,
                            cornerRadius = 16.dp,
                            borderWidth = 2.dp,
                            borderColor = chipBg,
                            bgColor = chipBg,
                            textColor = chipText
                        )
                        Box(modifier = Modifier.offset(x = 46.dp, y = 14.dp)) {
                            WrappedSquareArtwork(
                                imageUrl = topSong?.thumbnailUrl,
                                fallbackLabel = topSong?.title ?: "SW",
                                size = 78.dp,
                                cornerRadius = 16.dp,
                                borderWidth = 2.dp,
                                borderColor = chipBg,
                                bgColor = chipBg,
                                textColor = chipText
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "A1 SWAARA",
                            color = subTextColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (summary.isCommunityFallback) "Global ${summary.year}" else summary.timeframe.label,
                            color = textColor,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.5).sp
                        )
                    }
                }

                // Dual Top 5 Columns
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "TOP ARTISTS",
                            color = subTextColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp
                        )
                        summary.topArtists.take(5).forEachIndexed { i, ar ->
                            Text(
                                text = "${i + 1}  ${ar.name}",
                                color = textColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "TOP SONGS",
                            color = subTextColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp
                        )
                        summary.topSongs.take(5).forEachIndexed { i, s ->
                            Text(
                                text = "${i + 1}  ${s.title}",
                                color = textColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(subTextColor.copy(alpha = 0.25f))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "Minutes Listened",
                            color = subTextColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = formattedMinutes,
                            color = textColor,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1).sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Audio Aura",
                            color = subTextColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = summary.persona.title,
                            color = textColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        // Bottom Controls: 4 Theme Switcher Pills + Export Actions
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WrappedPosterEdition.entries.forEachIndexed { i, item ->
                    val selected = item == edition
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .size(if (selected) 30.dp else 24.dp)
                            .clip(CircleShape)
                            .background(Color(item.bgTopHex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) textColor else textColor.copy(alpha = 0.4f),
                                shape = CircleShape
                            )
                            .clickable { onSelectEdition(item) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .clickable(enabled = !isExporting, onClick = onShareCard),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isExporting) "Rendering…" else "Share Card",
                        color = chipText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(if (edition.isLightSurface) Color(0x38FFFFFF) else Color(0x33FFFFFF))
                        .clickable(enabled = !isExporting, onClick = onSaveCard),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save Image",
                        color = textColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Text(
                text = if (isSavingPlaylist) "Saving Playlist…" else "+ Save Top Songs as Playlist",
                color = textColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isSavingPlaylist, onClick = onSaveTopPlaylist)
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun WrappedAvatarThumbnail(
    imageUrl: String?,
    fallbackInitial: String,
    size: Dp,
    cornerRadius: Dp,
    borderColor: Color
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF1A1A26))
            .border(2.dp, borderColor, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = fallbackInitial,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Text(
                text = fallbackInitial,
                color = borderColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun WrappedSquareArtwork(
    imageUrl: String?,
    fallbackLabel: String,
    size: Dp,
    cornerRadius: Dp,
    borderWidth: Dp,
    borderColor: Color,
    bgColor: Color,
    textColor: Color
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = Modifier
        .size(size)
        .clip(shape)
        .background(bgColor)
    val mod = if (borderWidth > 0.dp) baseModifier.border(borderWidth, borderColor, shape) else baseModifier

    Box(modifier = mod, contentAlignment = Alignment.Center) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = fallbackLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Text(
                text = fallbackLabel.take(2).uppercase(),
                color = textColor,
                fontSize = (size.value * 0.34f).sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun WrappedMiniEqualizer() {
    val transition = rememberInfiniteTransition(label = "eq")
    val b1 by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by transition.animateFloat(0.95f, 0.3f, infiniteRepeatable(tween(340), RepeatMode.Reverse), label = "b2")
    val b3 by transition.animateFloat(0.35f, 0.9f, infiniteRepeatable(tween(480), RepeatMode.Reverse), label = "b3")

    Row(
        modifier = Modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(modifier = Modifier.width(2.5.dp).fillMaxHeight(b1).clip(CircleShape).background(Color(0xFFE61E6E)))
        Box(modifier = Modifier.width(2.5.dp).fillMaxHeight(b2).clip(CircleShape).background(Color(0xFF111114)))
        Box(modifier = Modifier.width(2.5.dp).fillMaxHeight(b3).clip(CircleShape).background(Color(0xFFE61E6E)))
    }
}

private suspend fun saveTopSongsAsPlaylist(summary: SwaaraWrappedSummary): Int = withContext(Dispatchers.IO) {
    val songs = summary.topSongs.take(25)
    if (songs.isEmpty()) return@withContext 0

    val playlistName = if (summary.isCommunityFallback) {
        "Swaara Global ${summary.year} Anthems"
    } else {
        "Swaara ${summary.timeframe.label} Top ${songs.size}"
    }

    var savedCount = 0
    Database.internal.runInTransaction {
        val playlistId = Database.insert(
            Playlist(
                name = playlistName,
                thumbnail = songs.firstOrNull()?.thumbnailUrl
            )
        )
        if (playlistId > 0L) {
            songs.forEach { stat ->
                // Ensure Song exists in Room before inserting SongPlaylistMap (critical for Global Community tracks)
                Database.insert(
                    Song(
                        id = stat.songId,
                        title = stat.title,
                        artistsText = stat.artistName,
                        durationText = null,
                        thumbnailUrl = stat.thumbnailUrl
                    )
                )
            }
            val maps = songs.mapIndexed { idx, stat ->
                SongPlaylistMap(
                    songId = stat.songId,
                    playlistId = playlistId,
                    position = idx
                )
            }
            Database.insertSongPlaylistMaps(maps)
            savedCount = songs.size
        }
    }
    savedCount
}
