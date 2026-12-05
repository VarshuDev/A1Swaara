package com.varshudev.a1swaara.ui.screens.wrapped

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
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
import com.varshudev.a1swaara.preferences.DataPreferences
import com.varshudev.a1swaara.updater.SwaaraUpdateManager
import com.varshudev.a1swaara.utils.SwaaraStoryExporter
import com.varshudev.a1swaara.utils.playTrackWithService
import com.varshudev.a1swaara.utils.toast
import com.varshudev.a1swaara.wrapped.SwaaraWrappedAggregator
import com.varshudev.a1swaara.wrapped.SwaaraWrappedSummary
import com.varshudev.a1swaara.wrapped.WrappedArtistStat
import com.varshudev.a1swaara.wrapped.WrappedIndianMemeTemplate
import com.varshudev.a1swaara.wrapped.WrappedMemeCardStyle
import com.varshudev.a1swaara.wrapped.WrappedMemeMood
import com.varshudev.a1swaara.wrapped.WrappedMemeSourceMode
import com.varshudev.a1swaara.wrapped.WrappedPosterEdition
import com.varshudev.a1swaara.wrapped.WrappedSongStat
import com.varshudev.a1swaara.wrapped.WrappedTimeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val TOTAL_WRAPPED_SLIDES = 11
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

    var requestedTimeframe by remember { mutableStateOf<WrappedTimeframe?>(null) }
    var summary by remember { mutableStateOf<SwaaraWrappedSummary?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    var posterEdition by remember { mutableStateOf(WrappedPosterEdition.ELECTRIC_WAVE) }
    var isAutoPlaying by remember { mutableStateOf(true) }
    var isHoldingToPause by remember { mutableStateOf(false) }
    var previewingSongId by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var isSavingPlaylist by remember { mutableStateOf(false) }
    var memeMoodFilter by remember { mutableStateOf(WrappedMemeMood.ALL) }
    var memeCardStyle by remember { mutableStateOf(WrappedMemeCardStyle.WRAPPED_CLASH) }
    var memeSourceMode by remember { mutableStateOf(WrappedMemeSourceMode.TEMPLATE) }
    var customMemePhotoUri by remember { mutableStateOf<String?>(null) }
    var exportAsVideoReel by remember { mutableStateOf(false) }
    var selectedMemeId by remember { mutableStateOf("panchayat_bezzati") }
    var memeAltIndex by remember { mutableIntStateOf(0) }
    var memeCustomTop by remember { mutableStateOf<String?>(null) }
    var memeCustomBottom by remember { mutableStateOf<String?>(null) }
    val slideCaptureLayer = rememberGraphicsLayer()

    val memePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            customMemePhotoUri = uri.toString()
            memeSourceMode = WrappedMemeSourceMode.CUSTOM_PHOTO
            isAutoPlaying = false
        }
    }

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

    LaunchedEffect(pagerState.currentPage, summary?.year) {
        if (pagerState.currentPage != 4) {
            previewingSongId = null
        }
        val activeYear = summary?.year
        if (activeYear != null && pagerState.currentPage >= TOTAL_WRAPPED_SLIDES - 1) {
            if (DataPreferences.wrappedCompletedYear < activeYear) {
                DataPreferences.wrappedCompletedYear = activeYear
            }
        }
    }

    val currentPage = pagerState.currentPage
    val isDarkHeaderInk = currentPage == 3 || (currentPage == 10 && posterEdition.isLightSurface)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B11))
    ) {
        if (isLoading || summary == null) {
            SwaaraWrappedSlideBackground(
                slideIndex = currentPage,
                posterEdition = posterEdition
            )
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
            val filteredMemes = remember(activeSummary, memeMoodFilter) {
                if (memeMoodFilter == WrappedMemeMood.ALL) {
                    activeSummary.memeTemplates
                } else {
                    activeSummary.memeTemplates.filter { it.mood == memeMoodFilter }
                }
            }
            val activeMemeTemplate = filteredMemes.firstOrNull { it.id == selectedMemeId }
                ?: filteredMemes.firstOrNull()
                ?: activeSummary.memeTemplates.firstOrNull()
            val activeCaptionPair = activeMemeTemplate?.altCaptions?.getOrElse(
                memeAltIndex % activeMemeTemplate.altCaptions.size.coerceAtLeast(1)
            ) { activeMemeTemplate.topCaption to activeMemeTemplate.bottomCaption }
            val resolvedMemeTop = memeCustomTop ?: activeCaptionPair?.first ?: activeMemeTemplate?.topCaption.orEmpty()
            val resolvedMemeBottom = memeCustomBottom ?: activeCaptionPair?.second ?: activeMemeTemplate?.bottomCaption.orEmpty()
            val playerMediaItem = binder?.player?.currentMediaItem
            val currentCoverUrl = playerMediaItem?.mediaMetadata?.artworkUri?.toString()?.takeIf { it.isNotBlank() }
                ?: activeSummary.topSongs.firstOrNull()?.thumbnailUrl
            val currentCoverTitle = playerMediaItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
                ?: activeSummary.topSongs.firstOrNull()?.title
                ?: "Top Track"
            val preferredReelVideoId = playerMediaItem?.mediaId?.takeIf { it.isNotBlank() }
                ?: activeSummary.topSongs.firstOrNull()?.songId
            val activeCustomImageModel = when (memeSourceMode) {
                WrappedMemeSourceMode.CUSTOM_PHOTO -> customMemePhotoUri
                WrappedMemeSourceMode.CURRENT_COVER -> currentCoverUrl
                WrappedMemeSourceMode.TEMPLATE -> null
            }
            val activeOriginOverride = when {
                memeSourceMode == WrappedMemeSourceMode.CUSTOM_PHOTO && !customMemePhotoUri.isNullOrBlank() -> "My Photo"
                memeSourceMode == WrappedMemeSourceMode.CURRENT_COVER && !currentCoverUrl.isNullOrBlank() -> currentCoverTitle.take(22)
                else -> null
            }

            // Record live animated background + slide layer (without top chrome overlay) for 1-tap Instagram Story export
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        slideCaptureLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(slideCaptureLayer)
                    }
            ) {
                SwaaraWrappedSlideBackground(
                    slideIndex = currentPage,
                    posterEdition = posterEdition
                )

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
                            0 -> SlideIntro(
                                summary = activeSummary,
                                isActive = currentPage == 0,
                                onJumpToSlide = { targetPage ->
                                    isAutoPlaying = false
                                    coroutineScope.launch { pagerState.animateScrollToPage(targetPage) }
                                }
                            )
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
                            5 -> SlideRoast(
                                summary = activeSummary,
                                isActive = currentPage == 5,
                                onUserInteract = { isAutoPlaying = false }
                            )
                            6 -> SlideFunnyWrap(
                                summary = activeSummary,
                                isActive = currentPage == 6,
                                onUserInteract = { isAutoPlaying = false }
                            )
                            7 -> SlideSadWrap(
                                summary = activeSummary,
                                isActive = currentPage == 7,
                                onUserInteract = { isAutoPlaying = false }
                            )
                            8 -> SlideIndianMemeWrap(
                                summary = activeSummary,
                                moodFilter = memeMoodFilter,
                                cardStyle = memeCardStyle,
                                sourceMode = memeSourceMode,
                                customImageModel = activeCustomImageModel,
                                customPhotoUri = customMemePhotoUri,
                                songCoverUrl = currentCoverUrl,
                                originLabelOverride = activeOriginOverride,
                                exportAsVideoReel = exportAsVideoReel,
                                templates = filteredMemes,
                                selectedTemplate = activeMemeTemplate,
                                topCaption = resolvedMemeTop,
                                bottomCaption = resolvedMemeBottom,
                                isExporting = isExporting,
                                onSelectMood = { mood ->
                                    isAutoPlaying = false
                                    memeMoodFilter = mood
                                    memeSourceMode = WrappedMemeSourceMode.TEMPLATE
                                    memeCustomTop = null
                                    memeCustomBottom = null
                                },
                                onSelectCardStyle = { style ->
                                    isAutoPlaying = false
                                    memeCardStyle = style
                                },
                                onToggleVideoReel = {
                                    isAutoPlaying = false
                                    exportAsVideoReel = !exportAsVideoReel
                                },
                                onPickGalleryPhoto = {
                                    isAutoPlaying = false
                                    memePhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onSelectSongCoverMode = {
                                    isAutoPlaying = false
                                    if (!currentCoverUrl.isNullOrBlank()) {
                                        memeSourceMode = WrappedMemeSourceMode.CURRENT_COVER
                                    } else {
                                        context.toast("Play or load a track cover first")
                                    }
                                },
                                onSelectTemplate = { tpl ->
                                    isAutoPlaying = false
                                    memeSourceMode = WrappedMemeSourceMode.TEMPLATE
                                    selectedMemeId = tpl.id
                                    memeAltIndex = 0
                                    memeCustomTop = null
                                    memeCustomBottom = null
                                },
                                onShuffleCaption = {
                                    isAutoPlaying = false
                                    memeCustomTop = null
                                    memeCustomBottom = null
                                    memeAltIndex++
                                },
                                onUpdateCustomCaptions = { newTop, newBottom ->
                                    isAutoPlaying = false
                                    memeCustomTop = newTop.ifBlank { null }
                                    memeCustomBottom = newBottom.ifBlank { null }
                                },
                                onShareInstagram = {
                                    val tpl = activeMemeTemplate ?: return@SlideIndianMemeWrap
                                    if (!isExporting) {
                                        isAutoPlaying = false
                                        isExporting = true
                                        coroutineScope.launch {
                                            try {
                                                if (exportAsVideoReel) {
                                                    SwaaraStoryExporter.shareIndianMemeReelToInstagram(
                                                        context = context,
                                                        template = tpl,
                                                        topCaption = resolvedMemeTop,
                                                        bottomCaption = resolvedMemeBottom,
                                                        summary = activeSummary,
                                                        edition = posterEdition,
                                                        cardStyle = memeCardStyle,
                                                        customImageModel = activeCustomImageModel,
                                                        originLabelOverride = activeOriginOverride,
                                                        preferredAudioVideoId = preferredReelVideoId
                                                    )
                                                } else {
                                                    SwaaraStoryExporter.shareIndianMemeToInstagram(
                                                        context = context,
                                                        template = tpl,
                                                        topCaption = resolvedMemeTop,
                                                        bottomCaption = resolvedMemeBottom,
                                                        summary = activeSummary,
                                                        edition = posterEdition,
                                                        cardStyle = memeCardStyle,
                                                        customImageModel = activeCustomImageModel,
                                                        originLabelOverride = activeOriginOverride
                                                    )
                                                }
                                            } finally {
                                                isExporting = false
                                            }
                                        }
                                    }
                                },
                                onSaveMeme = {
                                    val tpl = activeMemeTemplate ?: return@SlideIndianMemeWrap
                                    if (!isExporting) {
                                        isAutoPlaying = false
                                        isExporting = true
                                        coroutineScope.launch {
                                            try {
                                                SwaaraStoryExporter.saveIndianMemeToGallery(
                                                    context = context,
                                                    template = tpl,
                                                    topCaption = resolvedMemeTop,
                                                    bottomCaption = resolvedMemeBottom,
                                                    summary = activeSummary,
                                                    cardStyle = memeCardStyle,
                                                    customImageModel = activeCustomImageModel,
                                                    originLabelOverride = activeOriginOverride
                                                )
                                            } finally {
                                                isExporting = false
                                            }
                                        }
                                    }
                                },
                                onShareMore = {
                                    val tpl = activeMemeTemplate ?: return@SlideIndianMemeWrap
                                    if (!isExporting) {
                                        isAutoPlaying = false
                                        isExporting = true
                                        coroutineScope.launch {
                                            try {
                                                SwaaraStoryExporter.shareIndianMemeChooser(
                                                    context = context,
                                                    template = tpl,
                                                    topCaption = resolvedMemeTop,
                                                    bottomCaption = resolvedMemeBottom,
                                                    summary = activeSummary,
                                                    cardStyle = memeCardStyle,
                                                    customImageModel = activeCustomImageModel,
                                                    originLabelOverride = activeOriginOverride
                                                )
                                            } finally {
                                                isExporting = false
                                            }
                                        }
                                    }
                                }
                            )
                            9 -> SlideAudioAura(summary = activeSummary, isActive = currentPage == 9)
                            else -> SlideSharePoster(
                                summary = activeSummary,
                                edition = posterEdition,
                                exportAsVideoReel = exportAsVideoReel,
                                isExporting = isExporting,
                                isSavingPlaylist = isSavingPlaylist,
                                onSelectEdition = { posterEdition = it },
                                onToggleVideoReel = { exportAsVideoReel = !exportAsVideoReel },
                                onShareInstagram = {
                                    if (!isExporting) {
                                        isExporting = true
                                        coroutineScope.launch {
                                            try {
                                                if (exportAsVideoReel) {
                                                    SwaaraStoryExporter.shareWrappedReelToInstagram(
                                                        context = context,
                                                        summary = activeSummary,
                                                        edition = posterEdition,
                                                        preferredAudioVideoId = preferredReelVideoId
                                                    )
                                                } else {
                                                    SwaaraStoryExporter.shareWrappedToInstagramStory(context, activeSummary, posterEdition)
                                                }
                                            } finally {
                                                isExporting = false
                                            }
                                        }
                                    }
                                },
                                onShareCard = {
                                    if (!isExporting) {
                                        isExporting = true
                                        coroutineScope.launch {
                                            try {
                                                SwaaraStoryExporter.shareWrappedPoster(context, activeSummary, posterEdition)
                                            } finally {
                                                isExporting = false
                                            }
                                        }
                                    }
                                },
                                onSaveCard = {
                                    if (!isExporting) {
                                        isExporting = true
                                        coroutineScope.launch {
                                            try {
                                                SwaaraStoryExporter.saveWrappedPosterToGallery(context, activeSummary, posterEdition)
                                            } finally {
                                                isExporting = false
                                            }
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
                                .clickable(enabled = !isExporting) {
                                    isAutoPlaying = false
                                    isExporting = true
                                    coroutineScope.launch {
                                        try {
                                            if (currentPage == TOTAL_WRAPPED_SLIDES - 1) {
                                                if (exportAsVideoReel) {
                                                    SwaaraStoryExporter.shareWrappedReelToInstagram(
                                                        context = context,
                                                        summary = activeSummary,
                                                        edition = posterEdition,
                                                        preferredAudioVideoId = preferredReelVideoId
                                                    )
                                                } else {
                                                    SwaaraStoryExporter.shareWrappedToInstagramStory(
                                                        context = context,
                                                        summary = activeSummary,
                                                        edition = posterEdition
                                                    )
                                                }
                                            } else if (currentPage == 8 && activeMemeTemplate != null) {
                                                if (exportAsVideoReel) {
                                                    SwaaraStoryExporter.shareIndianMemeReelToInstagram(
                                                        context = context,
                                                        template = activeMemeTemplate,
                                                        topCaption = resolvedMemeTop,
                                                        bottomCaption = resolvedMemeBottom,
                                                        summary = activeSummary,
                                                        edition = posterEdition,
                                                        cardStyle = memeCardStyle,
                                                        customImageModel = activeCustomImageModel,
                                                        originLabelOverride = activeOriginOverride,
                                                        preferredAudioVideoId = preferredReelVideoId
                                                    )
                                                } else {
                                                    SwaaraStoryExporter.shareIndianMemeToInstagram(
                                                        context = context,
                                                        template = activeMemeTemplate,
                                                        topCaption = resolvedMemeTop,
                                                        bottomCaption = resolvedMemeBottom,
                                                        summary = activeSummary,
                                                        edition = posterEdition,
                                                        cardStyle = memeCardStyle,
                                                        customImageModel = activeCustomImageModel,
                                                        originLabelOverride = activeOriginOverride
                                                    )
                                                }
                                            } else {
                                                val captured = slideCaptureLayer.toImageBitmap().asAndroidBitmap()
                                                SwaaraStoryExporter.shareWrappedSlideToInstagram(
                                                    context = context,
                                                    capturedSlide = captured,
                                                    summary = activeSummary,
                                                    edition = posterEdition
                                                )
                                            }
                                        } finally {
                                            isExporting = false
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                InstagramGlyph(size = 13.dp, tint = pillText)
                                Text(
                                    text = if (isExporting) "Sharing…" else "IG Story",
                                    color = pillText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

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
private fun SlideIntro(
    summary: SwaaraWrappedSummary,
    isActive: Boolean,
    onJumpToSlide: (Int) -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "intro_cta")
    val ctaScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cta_scale"
    )
    val avatarOrbit by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_orbit"
    )
    val bobY by pulseTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_bob"
    )

    val revealScale = remember { Animatable(0.86f) }
    LaunchedEffect(isActive) {
        if (isActive) {
            revealScale.snapTo(0.86f)
            revealScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(
                modifier = Modifier
                    .offset(y = bobY.dp)
                    .size(82.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .rotate(avatarOrbit)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.sweepGradient(
                                listOf(Color(0xFFD6FF38), Color(0xFF8B35FF), Color(0xFFFF2DAA), Color(0xFFD6FF38))
                            )
                        )
                )
                WrappedAvatarThumbnail(
                    imageUrl = summary.listenerAvatarUrl,
                    fallbackInitial = summary.listenerName.firstOrNull()?.uppercase() ?: "S",
                    size = 72.dp,
                    cornerRadius = 19.dp,
                    borderColor = Color(0xFF0B0B11)
                )
            }

            Column(modifier = Modifier.scale(revealScale.value)) {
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
                        "Receipts, global hits & how everyone on A1 Swaara streamed together."
                    } else {
                        "Your top tracks, questionable loops & brutally honest Wrap roast are ready."
                    },
                    color = Color(0xFFE2E2F0),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 21.sp,
                    modifier = Modifier.fillMaxWidth(0.86f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "QUICK JUMP PACKS",
                    color = Color(0xFFA0A0B8),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Roast" to 5,
                        "Funny" to 6,
                        "Sad" to 7,
                        "Desi Memes" to 8
                    ).forEach { (label, targetSlide) ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x28FFFFFF))
                                .border(1.dp, Color(0x40FFFFFF), CircleShape)
                                .clickable { onJumpToSlide(targetSlide) }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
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
}

@Composable
private fun SlideMinutes(summary: SwaaraWrappedSummary, isActive: Boolean) {
    val countAnim = remember { Animatable(0f) }
    val ringBurst = remember { Animatable(0f) }
    LaunchedEffect(isActive, summary.totalMinutes) {
        if (isActive) {
            countAnim.snapTo(0f)
            ringBurst.snapTo(0f)
            countAnim.animateTo(
                targetValue = summary.totalMinutes.toFloat(),
                animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing)
            )
            ringBurst.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
            )
        }
    }

    val eqTransition = rememberInfiniteTransition(label = "mins_eq")
    val eqPhase by eqTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "eq_phase"
    )

    val formattedCount = NumberFormat.getIntegerInstance().format(countAnim.value.toLong())

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            // Shockwave ring that expands as the counter locks in
            Canvas(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(210.dp)
            ) {
                val p = ringBurst.value
                if (p in 0.01f..0.99f) {
                    val alpha = (1f - p) * 0.55f
                    drawCircle(
                        color = Color(0xFFD6FF38).copy(alpha = alpha),
                        radius = size.minDimension * (0.28f + 0.55f * p),
                        style = Stroke(width = (8.dp.toPx() * (1f - p)).coerceAtLeast(1.dp.toPx()))
                    )
                }
            }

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
                    modifier = Modifier.fillMaxWidth(0.88f)
                )
                Spacer(modifier = Modifier.height(16.dp))

                // 12-Bar Live Kinetic Audio Equalizer Strip
                Row(
                    modifier = Modifier.height(26.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    for (bar in 0 until 12) {
                        val hFrac = 0.25f + 0.75f * abs(sin(eqPhase + bar * 0.6f))
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight(hFrac)
                                .clip(CircleShape)
                                .background(if (bar % 2 == 0) Color(0xFFD6FF38) else Color(0xFFFF4D79))
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x42000000))
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(
                    text = summary.roastReport.funnyComparison,
                    color = Color(0xFFD6FF38),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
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
}

@Composable
private fun SlideTopArtist(summary: SwaaraWrappedSummary, isActive: Boolean) {
    val topArtist: WrappedArtistStat? = summary.topArtists.firstOrNull()
    val scaleAnim = remember { Animatable(0.76f) }
    val vinylTransition = rememberInfiniteTransition(label = "artist_vinyl")
    val vinylSpin by vinylTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "vinyl_spin"
    )
    val vinylPeek by animateDpAsState(
        targetValue = if (isActive) 34.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "vinyl_peek"
    )

    LaunchedEffect(isActive, topArtist?.name) {
        if (isActive) {
            scaleAnim.snapTo(0.76f)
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
                    .size(width = 248.dp, height = 212.dp),
                contentAlignment = Alignment.Center
            ) {
                // Spinning Vinyl Disc peeking out behind cover
                Canvas(
                    modifier = Modifier
                        .offset(x = vinylPeek)
                        .size(180.dp)
                        .rotate(vinylSpin)
                ) {
                    drawCircle(color = Color(0xFF141418))
                    drawCircle(color = Color(0x33FFFFFF), radius = size.minDimension * 0.42f, style = Stroke(width = 1.5.dp.toPx()))
                    drawCircle(color = Color(0x28FFFFFF), radius = size.minDimension * 0.31f, style = Stroke(width = 1.2.dp.toPx()))
                    drawCircle(color = Color(0xFFFFE838), radius = size.minDimension * 0.14f)
                    drawCircle(color = Color(0xFF141418), radius = size.minDimension * 0.045f)
                }

                if (topArtist != null && !topArtist.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = topArtist.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .offset(x = (-10).dp)
                            .size(204.dp)
                            .clip(CircleShape)
                            .alpha(0.65f)
                            .blur(26.dp)
                    )
                }
                Box(modifier = Modifier.offset(x = (-10).dp)) {
                    WrappedSquareArtwork(
                        imageUrl = topArtist?.thumbnailUrl,
                        fallbackLabel = topArtist?.name ?: "A1",
                        size = 188.dp,
                        cornerRadius = 32.dp,
                        borderWidth = 4.dp,
                        borderColor = Color(0xFFFFF5E8),
                        bgColor = Color(0xFF1F122A),
                        textColor = Color(0xFFFFE838)
                    )
                }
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
    val maxMs = artists.firstOrNull()?.playTimeMs?.coerceAtLeast(1L) ?: 1L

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

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                artists.forEachIndexed { idx, artist ->
                    var visible by remember(isActive, artist.name) { mutableStateOf(!isActive) }
                    val barFill = remember(artist.name) { Animatable(0f) }
                    val targetShare = (artist.playTimeMs.toFloat() / maxMs.toFloat()).coerceIn(0.18f, 1f)

                    LaunchedEffect(isActive, artist.name) {
                        if (isActive) {
                            visible = false
                            barFill.snapTo(0f)
                            delay(85L * idx)
                            visible = true
                            barFill.animateTo(
                                targetValue = targetShare,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                            )
                        } else {
                            barFill.snapTo(targetShare)
                        }
                    }

                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(340)) + slideInHorizontally(
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                        ) { -90 }
                    ) {
                        val mins = (artist.playTimeMs / 60_000L).coerceAtLeast(1L)
                        val barColor = dotPalette[idx % dotPalette.size]
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                                        size = 44.dp,
                                        cornerRadius = 12.dp,
                                        borderWidth = 0.dp,
                                        borderColor = Color.Transparent,
                                        bgColor = barColor,
                                        textColor = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = artist.name,
                                        color = Color(0xFF111114),
                                        fontSize = 16.5.sp,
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 26.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x18111114))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(barFill.value)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }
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
    val heroScale = remember { Animatable(0.84f) }
    LaunchedEffect(isActive) {
        if (isActive) {
            heroScale.snapTo(0.84f)
            heroScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }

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
                    Box(
                        modifier = Modifier.scale(heroScale.value),
                        contentAlignment = Alignment.Center
                    ) {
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
private fun SlideRoast(
    summary: SwaaraWrappedSummary,
    isActive: Boolean,
    onUserInteract: () -> Unit
) {
    val roast = summary.roastReport
    var altIndex by remember(roast.stampLabel, summary.timeframe) { mutableIntStateOf(0) }
    val activeVerdict = roast.altRoasts.getOrElse(altIndex % roast.altRoasts.size.coerceAtLeast(1)) { roast.verdict }

    val stampScale = remember { Animatable(2.2f) }
    val stampAlpha = remember { Animatable(0f) }
    val meterFill = remember { Animatable(0f) }
    val shakeX = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(isActive, roast.stampLabel) {
        if (isActive) {
            stampScale.snapTo(2.2f)
            stampAlpha.snapTo(0f)
            meterFill.snapTo(0f)
            stampAlpha.animateTo(1f, tween(180))
            stampScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)
            )
            meterFill.animateTo(
                targetValue = (roast.obsessionScorePct / 100f).coerceIn(0.15f, 1f),
                animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
            )
        } else {
            stampScale.snapTo(1f)
            stampAlpha.snapTo(1f)
            meterFill.snapTo((roast.obsessionScorePct / 100f).coerceIn(0.15f, 1f))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = shakeX.value },
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header + SLAM Rubber Stamp
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SWAARA REALITY CHECK",
                    color = Color(0xFFFF4D79),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.8.sp
                )

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = stampScale.value
                            scaleY = stampScale.value
                            alpha = stampAlpha.value
                            rotationZ = -4.5f
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFD6FF38))
                        .border(2.dp, Color(0xFF111114), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = roast.stampLabel,
                        color = Color(0xFF111114),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
            }

            Text(
                text = roast.headline,
                color = Color.White,
                fontSize = 30.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp
            )

            Text(
                text = activeVerdict,
                color = Color(0xFFF3E8EE),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 19.sp
            )
        }

        // Frosted Roast Receipt Card with Obsession Meter & Staggered Receipts
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xD916101B))
                .border(1.dp, Color(0x48FF2D55), RoundedCornerShape(22.dp))
        ) {
            SwaaraWrappedSheenOverlay(modifier = Modifier.matchParentSize())

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Animated Obsession Meter
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "OBSESSION LEVEL",
                            color = Color(0xFFCAC2D4),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "${roast.obsessionScorePct}% UNHINGED",
                            color = Color(0xFFD6FF38),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(Color(0x28FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(meterFill.value)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFD6FF38), Color(0xFFFF8C3B), Color(0xFFFF2D55))
                                    )
                                )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0x22FFFFFF))
                )

                roast.receipts.forEachIndexed { idx, item ->
                    var shown by remember(isActive, item.badge) { mutableStateOf(!isActive) }
                    LaunchedEffect(isActive, item.badge) {
                        if (isActive) {
                            shown = false
                            delay(140L + 110L * idx)
                            shown = true
                        }
                    }

                    AnimatedVisibility(
                        visible = shown,
                        enter = fadeIn(tween(300)) + slideInHorizontally(
                            spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        ) { 70 }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (idx == 0) Color(0x38FF2D55) else Color(0x28D6FF38))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = item.badge,
                                    color = if (idx == 0) Color(0xFFFF6B8B) else Color(0xFFD6FF38),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.roast,
                                    color = Color(0xFFCBC4D6),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive Re-Roll Burn CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "100% real local/cloud data",
                color = Color(0xFF9F95AD),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFFFF2D55))
                    .clickable {
                        onUserInteract()
                        altIndex++
                        coroutineScope.launch {
                            for (offset in listOf(-14f, 14f, -9f, 9f, -4f, 0f)) {
                                shakeX.animateTo(offset, tween(38))
                            }
                        }
                    }
                    .padding(horizontal = 15.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Roast Harder ↻",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun SlideAudioAura(summary: SwaaraWrappedSummary, isActive: Boolean) {
    val transition = rememberInfiniteTransition(label = "aura_orb")
    val spinDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(10_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_spin"
    )
    val counterSpinDeg by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(15_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_counter_spin"
    )
    val floatY by transition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_float"
    )
    val revealScale by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.88f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "aura_reveal"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Column(
            modifier = Modifier.scale(revealScale),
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
                    .size(224.dp),
                contentAlignment = Alignment.Center
            ) {
                // Orbiting Aura Satellites
                Canvas(modifier = Modifier.size(224.dp).rotate(counterSpinDeg)) {
                    val r = size.minDimension * 0.47f
                    drawCircle(
                        color = Color(0x33FFFFFF),
                        radius = r,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    drawCircle(color = Color(0xFFD6FF38), radius = 5.dp.toPx(), center = Offset(center.x + r, center.y))
                    drawCircle(color = Color(0xFFFF2DAA), radius = 4.dp.toPx(), center = Offset(center.x - r, center.y))
                }
                Box(
                    modifier = Modifier
                        .size(204.dp)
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
                        .size(160.dp)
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
private fun SlideFunnyWrap(
    summary: SwaaraWrappedSummary,
    isActive: Boolean,
    onUserInteract: () -> Unit
) {
    val funny = summary.funnyReport
    var altIdx by remember(funny.headline, summary.timeframe) { mutableIntStateOf(0) }
    val activePunchline = funny.altPunchlines.getOrElse(altIdx % funny.altPunchlines.size.coerceAtLeast(1)) {
        funny.punchline
    }
    val badgeScale = remember { Animatable(0.84f) }
    LaunchedEffect(isActive, funny.headline) {
        if (isActive) {
            badgeScale.snapTo(0.84f)
            badgeScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
        } else {
            badgeScale.snapTo(1f)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .scale(badgeScale.value)
                    .clip(CircleShape)
                    .background(Color(0xFFFFE600))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = funny.badgeLabel.ifBlank { "SWAARA COMEDY AWARDS" },
                    color = Color(0xFF190A30),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.3.sp
                )
            }
            Text(
                text = funny.headline.ifBlank { "Zero Chill Soundcheck" },
                color = Color.White,
                fontSize = 31.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp
            )
            Text(
                text = activePunchline,
                color = Color(0xFFF3EBFF),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            funny.awards.forEachIndexed { idx, award ->
                var shown by remember(isActive, award.tag) { mutableStateOf(!isActive) }
                LaunchedEffect(isActive, award.tag) {
                    if (isActive) {
                        shown = false
                        delay(110L + 100L * idx)
                        shown = true
                    }
                }
                AnimatedVisibility(
                    visible = shown,
                    enter = fadeIn(tween(260)) + slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { 40 }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xCC17092B))
                            .border(1.dp, Color(0x45FFE600), RoundedCornerShape(18.dp))
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = award.tag,
                                color = Color(0xFFFFE600),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = award.awardTitle,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = award.subtitle,
                                color = Color(0xFFD8CBEF),
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap IG Story above to flex",
                color = Color(0xFFD1C2EA),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFFFFE600))
                    .clickable {
                        onUserInteract()
                        altIdx++
                    }
                    .padding(horizontal = 15.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Next Joke ↻",
                    color = Color(0xFF190A30),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun SlideSadWrap(
    summary: SwaaraWrappedSummary,
    isActive: Boolean,
    onUserInteract: () -> Unit
) {
    val sad = summary.sadReport
    var altIdx by remember(sad.headline, summary.timeframe) { mutableIntStateOf(0) }
    val activeConfession = sad.altConfessions.getOrElse(altIdx % sad.altConfessions.size.coerceAtLeast(1)) {
        sad.confession
    }
    val spiralFill = remember { Animatable(0f) }
    LaunchedEffect(isActive, sad.sadMeterPct) {
        val target = (sad.sadMeterPct / 100f).coerceIn(0.2f, 1f)
        if (isActive) {
            spiralFill.snapTo(0f)
            spiralFill.animateTo(target, tween(900, easing = FastOutSlowInEasing))
        } else {
            spiralFill.snapTo(target)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x2E7AA8FF))
                    .border(1.dp, Color(0x557AA8FF), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = sad.badgeLabel.ifBlank { "2 AM FEELS REPORT" },
                    color = Color(0xFFAECBFF),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp
                )
            }
            Text(
                text = sad.headline.ifBlank { "Main Character Tears" },
                color = Color.White,
                fontSize = 31.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp
            )
            Text(
                text = activeConfession,
                color = Color(0xFFD5E1FA),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xC20B1328))
                    .border(1.dp, Color(0x3D7AA8FF), RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "OVERTHINKING INDEX",
                                color = Color(0xFF9CB4E0),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = "${sad.sadMeterPct}% IN FEELS",
                                color = Color(0xFF7AA8FF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Color(0x24FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(spiralFill.value)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF7AA8FF), Color(0xFF9D6BFF))
                                        )
                                    )
                            )
                        }
                        Text(
                            text = sad.lateNightWindow,
                            color = Color(0xFFB4C5E8),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color(0x22FFFFFF))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WrappedSquareArtwork(
                            imageUrl = sad.comfortTrackArtUrl,
                            fallbackLabel = sad.comfortTrackTitle,
                            size = 56.dp,
                            cornerRadius = 14.dp,
                            borderWidth = 1.5.dp,
                            borderColor = Color(0xFF7AA8FF),
                            bgColor = Color(0xFF152242),
                            textColor = Color.White
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "EMOTIONAL SUPPORT TRACK",
                                color = Color(0xFF7AA8FF),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.1.sp
                            )
                            Text(
                                text = sad.comfortTrackTitle,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = sad.comfortArtistName,
                                color = Color(0xFFC2D0EE),
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Certified late-night soundtrack",
                color = Color(0xFF99ACCF),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF7AA8FF))
                    .clickable {
                        onUserInteract()
                        altIdx++
                    }
                    .padding(horizontal = 15.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Other Feels ↻",
                    color = Color(0xFF070C1E),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun SlideIndianMemeWrap(
    summary: SwaaraWrappedSummary,
    moodFilter: WrappedMemeMood,
    cardStyle: WrappedMemeCardStyle,
    sourceMode: WrappedMemeSourceMode,
    customImageModel: String?,
    customPhotoUri: String?,
    songCoverUrl: String?,
    originLabelOverride: String?,
    exportAsVideoReel: Boolean,
    templates: List<WrappedIndianMemeTemplate>,
    selectedTemplate: WrappedIndianMemeTemplate?,
    topCaption: String,
    bottomCaption: String,
    isExporting: Boolean,
    onSelectMood: (WrappedMemeMood) -> Unit,
    onSelectCardStyle: (WrappedMemeCardStyle) -> Unit,
    onToggleVideoReel: () -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onSelectSongCoverMode: () -> Unit,
    onSelectTemplate: (WrappedIndianMemeTemplate) -> Unit,
    onShuffleCaption: () -> Unit,
    onUpdateCustomCaptions: (String, String) -> Unit,
    onShareInstagram: () -> Unit,
    onSaveMeme: () -> Unit,
    onShareMore: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }

    if (showEditDialog && selectedTemplate != null) {
        var draftTop by remember(topCaption) { mutableStateOf(topCaption) }
        var draftBottom by remember(bottomCaption) { mutableStateOf(bottomCaption) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = Color(0xFF17141F),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Customize Meme Text", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftTop,
                        onValueChange = { draftTop = it },
                        label = { Text("Top Setup") },
                        maxLines = 3
                    )
                    OutlinedTextField(
                        value = draftBottom,
                        onValueChange = { draftBottom = it },
                        label = { Text("Bottom Punchline") },
                        maxLines = 2
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateCustomCaptions(draftTop, draftBottom)
                    showEditDialog = false
                }) {
                    Text("Apply", color = Color(0xFFFFD166), fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = Color(0xFFB5B5C7))
                }
            }
        )
    }

    val tplMood = selectedTemplate?.mood ?: WrappedMemeMood.FUNNY
    val moodAccent = when (tplMood) {
        WrappedMemeMood.ROAST -> Color(0xFFFF3B6B)
        WrappedMemeMood.FUNNY -> Color(0xFFFFD60A)
        WrappedMemeMood.SAD -> Color(0xFF74A4FF)
        WrappedMemeMood.ALL -> Color(0xFFD6FF38)
    }
    val moodBadge = when (tplMood) {
        WrappedMemeMood.ROAST -> "BAWAAL ROAST"
        WrappedMemeMood.FUNNY -> "COMEDY CLUB"
        WrappedMemeMood.SAD -> "2 AM FEELS"
        WrappedMemeMood.ALL -> "DESI MEME"
    }
    val moodStamp = when (tplMood) {
        WrappedMemeMood.ROAST -> "NO MERCY"
        WrappedMemeMood.FUNNY -> "ZERO CHILL"
        WrappedMemeMood.SAD -> "IN FEELS"
        WrappedMemeMood.ALL -> "WRAP"
    }
    val statChipText = "${summary.streakDays}d • ${summary.peakHourLabel}"
    val activeIdx = templates.indexOfFirst { it.id == selectedTemplate?.id }.coerceAtLeast(0)
    val effectiveOrigin = originLabelOverride?.takeIf { it.isNotBlank() } ?: selectedTemplate?.originShow.orEmpty()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Clean Top Header: Balanced Mood Filter Pills (Left) + Template Index Badge (Right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WrappedMemeMood.entries.forEach { mood ->
                    val active = mood == moodFilter
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) Color(0xFFFFD166) else Color(0x22FFFFFF))
                            .border(
                                width = 1.dp,
                                color = if (active) Color(0xFFFFD166) else Color(0x28FFFFFF),
                                shape = CircleShape
                            )
                            .clickable { onSelectMood(mood) }
                            .padding(horizontal = 11.dp, vertical = 5.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mood.label,
                            color = if (active) Color(0xFF140D0B) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            if (templates.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x24FFFFFF))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${activeIdx + 1} / ${templates.size}",
                        color = Color(0xFFE6DFF2),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. Centered Flexible Showcase Box + Dedicated 3-Style Capsule
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (selectedTemplate != null) {
                val cardBg = when (cardStyle) {
                    WrappedMemeCardStyle.WRAPPED_CLASH -> Color(0xFFFCFCFE)
                    WrappedMemeCardStyle.VIRAL_POST -> Color(0xFFFFFDF8)
                    WrappedMemeCardStyle.CINEMA_DARK -> Color(0xFF121018)
                }
                val cardBorder = when (cardStyle) {
                    WrappedMemeCardStyle.WRAPPED_CLASH -> moodAccent
                    WrappedMemeCardStyle.VIRAL_POST -> Color(0x28000000)
                    WrappedMemeCardStyle.CINEMA_DARK -> moodAccent.copy(alpha = 0.55f)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 20.dp,
                            shape = RoundedCornerShape(22.dp),
                            ambientColor = Color.Black,
                            spotColor = moodAccent.copy(alpha = 0.45f)
                        )
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(if (cardStyle == WrappedMemeCardStyle.WRAPPED_CLASH) 2.dp else 1.dp, cardBorder, RoundedCornerShape(22.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Style-specific Aligned Card Header
                        when (cardStyle) {
                            WrappedMemeCardStyle.WRAPPED_CLASH -> {
                                val barInk = if (tplMood == WrappedMemeMood.ROAST) Color.White else Color(0xFF111114)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(moodAccent)
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$moodBadge • ${selectedTemplate.title.uppercase()}",
                                        color = barInk,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.7.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0x28000000))
                                            .padding(horizontal = 7.dp, vertical = 2.5.dp)
                                    ) {
                                        Text(
                                            text = moodStamp,
                                            color = barInk,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                            WrappedMemeCardStyle.VIRAL_POST -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, top = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("A1", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                        }
                                        Column {
                                            Text(
                                                text = "Swaara Wrap ✓",
                                                color = Color(0xFF111116),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                            Text(
                                                text = "$effectiveOrigin • ${summary.totalMinutes} mins",
                                                color = Color(0xFF6A6A7A),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(moodAccent.copy(alpha = 0.24f))
                                            .padding(horizontal = 9.dp, vertical = 3.5.dp)
                                    ) {
                                        Text(
                                            text = moodStamp,
                                            color = Color(0xFF111116),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                            WrappedMemeCardStyle.CINEMA_DARK -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, top = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(moodAccent)
                                            .padding(horizontal = 8.dp, vertical = 3.5.dp)
                                    ) {
                                        Text(
                                            text = moodBadge,
                                            color = Color(0xFF111114),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.8.sp
                                        )
                                    }
                                    Text(
                                        text = effectiveOrigin,
                                        color = Color(0xCCFFFFFF),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Aligned Meme Content Body
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = topCaption,
                                color = if (cardStyle == WrappedMemeCardStyle.CINEMA_DARK) Color.White else Color(0xFF111116),
                                fontSize = 14.sp,
                                lineHeight = 18.5.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 148.dp, max = 232.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0A0A0F))
                                    .border(
                                        1.dp,
                                        if (cardStyle == WrappedMemeCardStyle.CINEMA_DARK) Color(0x30FFFFFF) else Color(0x18000000),
                                        RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!customImageModel.isNullOrBlank()) {
                                    AsyncImage(
                                        model = customImageModel,
                                        contentDescription = effectiveOrigin,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 232.dp)
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = SwaaraStoryExporter.resolveMemeDrawableRes(selectedTemplate.drawableName)),
                                        contentDescription = selectedTemplate.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 232.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (cardStyle == WrappedMemeCardStyle.CINEMA_DARK) Color(0x16FFFFFF) else Color(0x0A000000))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bottomCaption,
                                    color = if (cardStyle == WrappedMemeCardStyle.CINEMA_DARK) Color(0xFFFFE59E) else Color(0xFF2D2D38),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (cardStyle == WrappedMemeCardStyle.WRAPPED_CLASH) Color(0xFF111116) else Color.Transparent)
                                        .padding(
                                            horizontal = if (cardStyle == WrappedMemeCardStyle.WRAPPED_CLASH) 7.dp else 0.dp,
                                            vertical = if (cardStyle == WrappedMemeCardStyle.WRAPPED_CLASH) 2.5.dp else 0.dp
                                        )
                                ) {
                                    Text(
                                        text = statChipText,
                                        color = when (cardStyle) {
                                            WrappedMemeCardStyle.WRAPPED_CLASH -> Color(0xFFD6FF38)
                                            WrappedMemeCardStyle.VIRAL_POST -> Color(0xFF6B6B7A)
                                            WrappedMemeCardStyle.CINEMA_DARK -> Color(0xB8FFFFFF)
                                        },
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Centered Style Switcher + MP4 Reel Toggle Capsule
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x26FFFFFF))
                    .border(1.dp, Color(0x22FFFFFF), CircleShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WrappedMemeCardStyle.entries.forEach { style ->
                    val active = style == cardStyle
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) Color.White else Color.Transparent)
                            .clickable { onSelectCardStyle(style) }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = style.label,
                            color = if (active) Color(0xFF111114) else Color(0xFFE0DCEB),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (exportAsVideoReel) Color(0xFFFFD166) else Color(0x26FFFFFF))
                    .border(
                        1.dp,
                        if (exportAsVideoReel) Color(0xFFFFD166) else Color(0x30FFFFFF),
                        CircleShape
                    )
                    .clickable(onClick = onToggleVideoReel)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (exportAsVideoReel) "MP4 Reel ✓" else "MP4 Reel",
                    color = if (exportAsVideoReel) Color(0xFF140D0B) else Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // 4. Bottom Template Picker Strip (+ My Photo, Song Cover, and 12 Indian Templates) + Unified Action Bar
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "custom_photo_tile") {
                    val isSel = sourceMode == WrappedMemeSourceMode.CUSTOM_PHOTO
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clickable(onClick = onPickGalleryPhoto)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 60.dp, height = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x28FFFFFF))
                                .border(
                                    width = if (isSel) 2.5.dp else 1.dp,
                                    color = if (isSel) Color(0xFFFFD166) else Color(0x40FFFFFF),
                                    shape = RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!customPhotoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = customPhotoUri,
                                    contentDescription = "My Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.add),
                                    contentDescription = "My Photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "My Photo",
                            color = if (isSel) Color(0xFFFFD166) else Color(0xFFCAC2D6),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                item(key = "song_cover_tile") {
                    val isSel = sourceMode == WrappedMemeSourceMode.CURRENT_COVER
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clickable(onClick = onSelectSongCoverMode)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 60.dp, height = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x28FFFFFF))
                                .border(
                                    width = if (isSel) 2.5.dp else 1.dp,
                                    color = if (isSel) Color(0xFFFFD166) else Color(0x40FFFFFF),
                                    shape = RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!songCoverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = songCoverUrl,
                                    contentDescription = "Track Cover",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.musical_notes),
                                    contentDescription = "Track Cover",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Cover Art",
                            color = if (isSel) Color(0xFFFFD166) else Color(0xFFCAC2D6),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                items(templates, key = { it.id }) { tpl ->
                    val isSel = sourceMode == WrappedMemeSourceMode.TEMPLATE && tpl.id == selectedTemplate?.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clickable { onSelectTemplate(tpl) }
                    ) {
                        Image(
                            painter = painterResource(id = SwaaraStoryExporter.resolveMemeDrawableRes(tpl.drawableName)),
                            contentDescription = tpl.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 60.dp, height = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSel) 2.5.dp else 1.dp,
                                    color = if (isSel) Color(0xFFFFD166) else Color(0x40FFFFFF),
                                    shape = RoundedCornerShape(10.dp)
                                )
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tpl.title,
                            color = if (isSel) Color(0xFFFFD166) else Color(0xFFCAC2D6),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Unified 1-Row Control Dock: Shuffle | Edit | Share IG Story | Save | More
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0x28FFFFFF))
                        .clickable(onClick = onShuffleCaption),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.shuffle),
                        contentDescription = "Shuffle Caption",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0x28FFFFFF))
                        .clickable { showEditDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.pencil),
                        contentDescription = "Edit Caption",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
                            )
                        )
                        .clickable(enabled = !isExporting, onClick = onShareInstagram),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        InstagramGlyph(size = 15.dp, tint = Color.White)
                        Text(
                            text = when {
                                isExporting && exportAsVideoReel -> "Rendering MP4…"
                                isExporting -> "Sharing…"
                                exportAsVideoReel -> "Share IG Reel"
                                else -> "Share IG Story"
                            },
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFD166))
                        .clickable(enabled = !isExporting, onClick = onSaveMeme),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.download),
                        contentDescription = "Save Meme",
                        tint = Color(0xFF140D0B),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0x28FFFFFF))
                        .clickable(enabled = !isExporting, onClick = onShareMore),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.share_social),
                        contentDescription = "Share to Other Apps",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideSharePoster(
    summary: SwaaraWrappedSummary,
    edition: WrappedPosterEdition,
    exportAsVideoReel: Boolean,
    isExporting: Boolean,
    isSavingPlaylist: Boolean,
    onSelectEdition: (WrappedPosterEdition) -> Unit,
    onToggleVideoReel: () -> Unit,
    onShareInstagram: () -> Unit,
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
                .weight(1f, fill = false)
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
                            .padding(horizontal = 5.dp)
                            .size(if (selected) 28.dp else 22.dp)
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

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (exportAsVideoReel) chipBg else if (edition.isLightSurface) Color(0x38FFFFFF) else Color(0x30FFFFFF))
                        .clickable(onClick = onToggleVideoReel)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (exportAsVideoReel) "MP4 Reel ✓" else "MP4 Reel",
                        color = if (exportAsVideoReel) chipText else textColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Primary Instagram Story / Reel CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFF58529),
                                Color(0xFFDD2A7B),
                                Color(0xFF8134AF)
                            )
                        )
                    )
                    .clickable(enabled = !isExporting, onClick = onShareInstagram),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InstagramGlyph(size = 17.dp, tint = Color.White)
                    Text(
                        text = when {
                            isExporting && exportAsVideoReel -> "Rendering Video Reel…"
                            isExporting -> "Preparing Story…"
                            exportAsVideoReel -> "Share Audio Reel to Instagram"
                            else -> "Share to Instagram Story"
                        },
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Black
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
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .clickable(enabled = !isExporting, onClick = onSaveCard),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save Image",
                        color = chipText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(if (edition.isLightSurface) Color(0x38FFFFFF) else Color(0x33FFFFFF))
                        .clickable(enabled = !isExporting, onClick = onShareCard),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "More Apps",
                        color = textColor,
                        fontSize = 12.5.sp,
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
private fun InstagramGlyph(size: Dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val strokeW = w * 0.12f
        val inset = strokeW * 0.6f
        val rectSize = w - inset * 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(rectSize, rectSize),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = tint,
            radius = w * 0.21f,
            center = Offset(w * 0.5f, w * 0.5f),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = tint,
            radius = w * 0.065f,
            center = Offset(w * 0.74f, w * 0.26f)
        )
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
