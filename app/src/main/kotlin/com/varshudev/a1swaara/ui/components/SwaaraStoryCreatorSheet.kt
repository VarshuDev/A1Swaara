package com.varshudev.a1swaara.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.Database
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.audio.SwaaraAudioEngine
import com.varshudev.a1swaara.cloud.SwaaraSoundVibe
import com.varshudev.a1swaara.player.SwaaraLoopCounter
import com.varshudev.a1swaara.preferences.PlayerPreferences
import com.varshudev.a1swaara.utils.StoryArtDirection
import com.varshudev.a1swaara.utils.SwaaraStoryExporter
import com.varshudev.a1swaara.utils.SyncedLyricLine
import com.varshudev.a1swaara.utils.setPlaybackPitch
import com.varshudev.a1swaara.utils.thumbnail
import com.varshudev.a1swaara.utils.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class DirectionPalette(
    val sheetBg: Color,
    val panelBg: Color,
    val primaryText: Color,
    val mutedText: Color,
    val accent: Color,
    val accentInk: Color,
    val cardRadius: Int
)

private fun paletteFor(dir: StoryArtDirection): DirectionPalette = when (dir) {
    StoryArtDirection.CELLULOID -> DirectionPalette(
        sheetBg = Color(0xFF171610),
        panelBg = Color(0xFF211F19),
        primaryText = Color(0xFFF2ECDF),
        mutedText = Color(0xFFADA392),
        accent = Color(0xFFDFA75D),
        accentInk = Color(0xFF21190F),
        cardRadius = 18
    )
    StoryArtDirection.PAPER_SLEEVE -> DirectionPalette(
        sheetBg = Color(0xFFDDD0B9),
        panelBg = Color(0xFFF4EAD7),
        primaryText = Color(0xFF2A211B),
        mutedText = Color(0xFF78695A),
        accent = Color(0xFFB63E32),
        accentInk = Color(0xFFFFF5E7),
        cardRadius = 6
    )
    StoryArtDirection.SIDE_B -> DirectionPalette(
        sheetBg = Color(0xFF20271E),
        panelBg = Color(0xFF2B3327),
        primaryText = Color(0xFFF1EAD8),
        mutedText = Color(0xFFAAA082),
        accent = Color(0xFFD3B64F),
        accentInk = Color(0xFF202218),
        cardRadius = 10
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwaaraStoryCreatorSheet(
    title: String,
    artist: String,
    artworkUrl: String?,
    songDurationMs: Long,
    player: Player?,
    videoId: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    var artDirection by remember { mutableStateOf(StoryArtDirection.CELLULOID) }
    var selectedMode by remember { mutableIntStateOf(1) } // 0 = Image Story, 1 = 9:16 Video Story
    var videoDurationSeconds by remember { mutableIntStateOf(15) }
    var snippetStartSec by remember { mutableFloatStateOf(0f) }
    var includeLyrics by remember { mutableStateOf(true) }
    var selectedVibe by remember { mutableStateOf(SwaaraSoundVibe.captureCurrent().presetName) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewPosSec by remember { mutableFloatStateOf(0f) }

    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableIntStateOf(0) }
    var exportStatusText by remember { mutableStateOf("") }
    var parsedLyrics by remember { mutableStateOf<List<SyncedLyricLine>>(emptyList()) }

    val abLoopActive by SwaaraLoopCounter.abLoopActive.collectAsState()
    val abStartMs by SwaaraLoopCounter.abStartMs.collectAsState()

    val totalDurationSec = (songDurationMs / 1000f).coerceAtLeast(30f)
    val maxStartSec = (totalDurationSec - videoDurationSeconds).coerceAtLeast(0f)

    // Initialize hook start from active loop window or safe mid-song hook
    LaunchedEffect(videoId, songDurationMs) {
        val activeStart = abStartMs
        snippetStartSec = if (activeStart != null) {
            (activeStart / 1000f).coerceIn(0f, maxStartSec)
        } else {
            (totalDurationSec * 0.28f).coerceIn(0f, maxStartSec)
        }
        previewPosSec = snippetStartSec

        if (!videoId.isNullOrBlank()) {
            val raw = withContext(Dispatchers.IO) {
                runCatching { Database.lyrics(videoId).firstOrNull()?.synced }.getOrNull()
            }
            parsedLyrics = withContext(Dispatchers.Default) {
                SwaaraStoryExporter.parseSyncedLyrics(raw)
            }
        } else {
            parsedLyrics = emptyList()
        }
    }

    LaunchedEffect(isPreviewPlaying, snippetStartSec, videoDurationSeconds) {
        if (isPreviewPlaying && player != null) {
            runCatching {
                player.seekTo((snippetStartSec * 1000f).toLong())
                player.play()
            }
            while (isActive && isPreviewPlaying) {
                val curSec = (player.currentPosition / 1000f).coerceAtLeast(snippetStartSec)
                previewPosSec = curSec
                if (curSec >= snippetStartSec + videoDurationSeconds) {
                    player.seekTo((snippetStartSec * 1000f).toLong())
                }
                delay(140L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isPreviewPlaying && player != null && !SwaaraLoopCounter.abLoopActive.value) {
                runCatching { player.pause() }
            }
        }
    }

    val palette = remember(artDirection) { paletteFor(artDirection) }
    val infiniteTransition = rememberInfiniteTransition(label = "storyDrift")
    val cameraDrift by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )

    val activeLyric = remember(parsedLyrics, previewPosSec, snippetStartSec, includeLyrics) {
        if (!includeLyrics || parsedLyrics.isEmpty()) null
        else SwaaraStoryExporter.resolveLyricAtTime(parsedLyrics, (previewPosSec * 1000f).toLong())?.text
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetBg,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.mutedText.copy(alpha = 0.45f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "HOOK CLIPPER · STORY STUDIO",
                        color = palette.accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "Make a hook",
                        color = palette.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Text(
                    text = "Done",
                    color = palette.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // 2. Art Direction Tabs (01 · CELLULOID / 02 · PAPER SLEEVE / 03 · SIDE B)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StoryArtDirection.entries.forEach { dir ->
                    val selected = artDirection == dir
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) palette.accent else palette.panelBg)
                            .border(
                                1.dp,
                                if (selected) palette.accent else palette.mutedText.copy(alpha = 0.25f),
                                CircleShape
                            )
                            .clickable { artDirection = dir }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = dir.chipLabel,
                            color = if (selected) palette.accentInk else palette.mutedText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Live 9:16 Mini Story Preview Card + Export Type Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(palette.cardRadius.dp))
                    .background(palette.panelBg)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Miniature 9:16 Card matching chosen ArtDirection
                val isPaper = artDirection == StoryArtDirection.PAPER_SLEEVE
                val isSideB = artDirection == StoryArtDirection.SIDE_B
                val previewBg = when (artDirection) {
                    StoryArtDirection.CELLULOID -> Color(0xFF17150F)
                    StoryArtDirection.PAPER_SLEEVE -> Color(0xFFF0E5D0)
                    StoryArtDirection.SIDE_B -> Color(0xFF252B1F)
                }
                val previewInk = if (isPaper) Color(0xFF241D18) else Color(0xFFF4EFE2)

                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(if (isPaper) 6.dp else if (isSideB) 10.dp else 16.dp))
                        .background(previewBg)
                        .border(1.dp, palette.mutedText.copy(alpha = 0.28f), RoundedCornerShape(if (isPaper) 6.dp else 14.dp))
                ) {
                    AsyncImage(
                        model = artworkUrl?.thumbnail(600),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isPaper) Modifier.fillMaxHeight(0.54f) else Modifier.fillMaxSize()
                            )
                            .scale(if (isPreviewPlaying) cameraDrift else 1.02f)
                    )
                    if (!isPaper) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x11120F0B), Color(0xAA120F0B), Color(0xE6120F0B))
                                    )
                                )
                        )
                    }
                    if (isSideB) {
                        Box(
                            modifier = Modifier
                                .padding(top = 34.dp, start = 8.dp)
                                .rotate(-4f)
                                .background(palette.accent)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "SIDE A · ${videoDurationSeconds}S",
                                color = palette.accentInk,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "A1 SWAARA",
                            color = previewInk.copy(alpha = 0.85f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = selectedVibe.uppercase(),
                                color = palette.accent,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = title,
                                color = previewInk,
                                fontFamily = FontFamily.Serif,
                                fontStyle = if (isPaper) FontStyle.Italic else FontStyle.Normal,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (includeLyrics) {
                                Text(
                                    text = activeLyric ?: if (parsedLyrics.isEmpty()) "No synced lyrics for track" else "Synced lyric ready",
                                    color = previewInk.copy(alpha = 0.88f),
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 9.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Track + Format + Preview Controls
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        color = palette.primaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artist,
                        color = palette.mutedText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Duration Pills: 15 SEC / 30 SEC
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30).forEach { sec ->
                            val active = videoDurationSeconds == sec
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) palette.accent else palette.sheetBg)
                                    .clickable {
                                        videoDurationSeconds = sec
                                        val nextMax = (totalDurationSec - sec).coerceAtLeast(0f)
                                        if (snippetStartSec > nextMax) snippetStartSec = nextMax
                                        if (abLoopActive) {
                                            val startMs = (snippetStartSec * 1000f).toLong()
                                            SwaaraLoopCounter.setHookWindow(
                                                startMs = startMs,
                                                endMs = startMs + sec * 1000L,
                                                totalDurationMs = songDurationMs,
                                                player = player
                                            )
                                        }
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${sec}S",
                                    color = if (active) palette.accentInk else palette.mutedText,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Format Tabs: Video Reel vs Image Story
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "MP4 Reel", 0 to "Still Card").forEach { (m, label) ->
                            val active = selectedMode == m
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) palette.accent.copy(alpha = 0.22f) else palette.sheetBg)
                                    .border(
                                        1.dp,
                                        if (active) palette.accent else palette.mutedText.copy(alpha = 0.2f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedMode = m }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) palette.accent else palette.mutedText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Play / Pause Snippet Preview
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.accent)
                            .clickable { isPreviewPlaying = !isPreviewPlaying }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = if (isPreviewPlaying) R.drawable.pause else R.drawable.play),
                                contentDescription = "Preview Hook",
                                tint = palette.accentInk,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isPreviewPlaying) "Pause Hook" else "Play Hook",
                                color = palette.accentInk,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            // 4. Waveform A-B Scrubber Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(palette.cardRadius.dp))
                    .background(palette.panelBg)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HOOK RANGE · DRAG MARKERS",
                        color = palette.mutedText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val sInt = snippetStartSec.toInt()
                    val eInt = (snippetStartSec + videoDurationSeconds).toInt().coerceAtMost(totalDurationSec.toInt())
                    Text(
                        text = "${formatSec(sInt)} → ${formatSec(eInt)}",
                        color = palette.accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.sheetBg.copy(alpha = 0.85f))
                ) {
                    val fullWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val windowRatio = (videoDurationSeconds / totalDurationSec).coerceIn(0.08f, 0.75f)
                    val windowWidthPx = fullWidthPx * windowRatio
                    val maxOffsetPx = (fullWidthPx - windowWidthPx).coerceAtLeast(1f)
                    val startFrac = (snippetStartSec / maxStartSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                    val currentOffsetPx = startFrac * maxOffsetPx
                    val endOffsetPx = currentOffsetPx + windowWidthPx

                    // 72 vertical rounded waveform bars matching prototype amplitude envelope
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(maxStartSec, videoDurationSeconds) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val nextPx = (currentOffsetPx + dragAmount.x).coerceIn(0f, maxOffsetPx)
                                    val nextStart = (nextPx / maxOffsetPx) * maxStartSec
                                    snippetStartSec = nextStart.coerceIn(0f, maxStartSec)
                                    previewPosSec = snippetStartSec
                                    if (abLoopActive) {
                                        val sMs = (snippetStartSec * 1000f).toLong()
                                        SwaaraLoopCounter.setHookWindow(
                                            startMs = sMs,
                                            endMs = sMs + videoDurationSeconds * 1000L,
                                            totalDurationMs = songDurationMs,
                                            player = player
                                        )
                                    }
                                }
                            }
                    ) {
                        val barCount = 72
                        val gapPx = 2.dp.toPx()
                        val barW = ((size.width - (barCount - 1) * gapPx) / barCount).coerceAtLeast(2f)
                        for (i in 0 until barCount) {
                            val x = i * (barW + gapPx)
                            val phase = i * 0.34
                            val amp = (0.18 + 0.58 * abs(sin(phase) * cos(phase * 0.43)) + 0.18 * abs(sin(i * 0.11 + 1.2)))
                                .coerceAtMost(0.95)
                                .toFloat()
                            val hBar = 6f + amp * (size.height - 14f)
                            val centerX = x + barW / 2f
                            val inSelection = centerX in currentOffsetPx..endOffsetPx
                            drawRoundRect(
                                color = if (inSelection) palette.accent else palette.mutedText.copy(alpha = 0.38f),
                                topLeft = Offset(x, (size.height - hBar) / 2f),
                                size = Size(barW, hBar),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                        // Highlight selection tint + handle A/B vertical markers
                        drawRect(
                            color = palette.accent.copy(alpha = 0.12f),
                            topLeft = Offset(currentOffsetPx, 0f),
                            size = Size(windowWidthPx, size.height)
                        )
                        val markerW = 3.dp.toPx()
                        drawRoundRect(
                            color = palette.accent,
                            topLeft = Offset(currentOffsetPx, 4.dp.toPx()),
                            size = Size(markerW, size.height - 8.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                        drawRoundRect(
                            color = palette.accent,
                            topLeft = Offset((endOffsetPx - markerW).coerceAtLeast(0f), 4.dp.toPx()),
                            size = Size(markerW, size.height - 8.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }

                // Toggles: Loop Non-Stop + Synced Lyrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Loop this hook non-stop",
                            color = palette.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Repeats A → B cleanly in Now Playing",
                            color = palette.mutedText,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = abLoopActive,
                        onCheckedChange = { enable ->
                            if (enable) {
                                val startMs = (snippetStartSec * 1000f).toLong()
                                SwaaraLoopCounter.setHookWindow(
                                    startMs = startMs,
                                    endMs = startMs + videoDurationSeconds * 1000L,
                                    totalDurationMs = songDurationMs,
                                    player = player
                                )
                            } else {
                                SwaaraLoopCounter.clearHookWindow()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.accentInk,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Include synced lyrics",
                            color = palette.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (parsedLyrics.isNotEmpty()) "${parsedLyrics.size} synced lines found" else "No LRC lines cached for track",
                            color = palette.mutedText,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = includeLyrics,
                        onCheckedChange = { includeLyrics = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.accentInk,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                // Sound Vibe Chips
                Text(
                    text = "SOUND VIBE TAG",
                    color = palette.mutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Slowed + Reverb", "Nightcore", "Bass Heavy", "Original").forEach { vibe ->
                        val active = selectedVibe == vibe
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) palette.accent.copy(alpha = 0.16f) else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (active) palette.accent else palette.mutedText.copy(alpha = 0.28f),
                                    CircleShape
                                )
                                .clickable {
                                    selectedVibe = vibe
                                    when (vibe) {
                                        "Slowed + Reverb" -> {
                                            PlayerPreferences.speed = 0.85f
                                            PlayerPreferences.pitch = 0.90f
                                            PlayerPreferences.reverb = PlayerPreferences.Reverb.LargeHall
                                            player?.setPlaybackSpeed(0.85f)
                                            player?.setPlaybackPitch(0.90f)
                                        }
                                        "Nightcore" -> {
                                            PlayerPreferences.speed = 1.22f
                                            PlayerPreferences.pitch = 1.15f
                                            PlayerPreferences.reverb = PlayerPreferences.Reverb.None
                                            player?.setPlaybackSpeed(1.22f)
                                            player?.setPlaybackPitch(1.15f)
                                        }
                                        "Bass Heavy" -> {
                                            SwaaraAudioEngine.setBassBoost(900f)
                                        }
                                        else -> {
                                            PlayerPreferences.speed = 1.0f
                                            PlayerPreferences.pitch = 1.0f
                                            PlayerPreferences.reverb = PlayerPreferences.Reverb.None
                                            player?.setPlaybackSpeed(1.0f)
                                            player?.setPlaybackPitch(1.0f)
                                        }
                                    }
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = vibe,
                                color = if (active) palette.primaryText else palette.mutedText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 5. Export Controls
            if (isExporting) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.panelBg)
                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = exportStatusText.ifEmpty { "Rendering Story..." },
                                color = palette.primaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "$exportProgress%",
                            color = palette.accent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (exportProgress / 100f).coerceIn(0f, 1f) },
                        color = palette.accent,
                        trackColor = palette.mutedText.copy(alpha = 0.22f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.panelBg)
                            .border(1.dp, palette.mutedText.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .clickable {
                                isExporting = true
                                exportProgress = 5
                                exportStatusText = if (selectedMode == 0) "Saving Still..." else "Exporting MP4..."
                                val exportLyrics = if (includeLyrics) parsedLyrics else emptyList()
                                coroutineScope.launch {
                                    try {
                                        if (selectedMode == 0) {
                                            SwaaraStoryExporter.saveImageToGallery(
                                                context = context,
                                                title = title,
                                                artist = artist,
                                                artworkUrl = artworkUrl,
                                                artDirection = artDirection,
                                                dspLabel = selectedVibe,
                                                lyricLine = activeLyric
                                            )
                                        } else {
                                            SwaaraStoryExporter.saveVideoToGallery(
                                                context = context,
                                                title = title,
                                                artist = artist,
                                                artworkUrl = artworkUrl,
                                                durationSeconds = videoDurationSeconds,
                                                snippetStartSec = snippetStartSec,
                                                videoId = videoId,
                                                artDirection = artDirection,
                                                dspLabel = selectedVibe,
                                                lyricLines = exportLyrics,
                                                onProgress = { p ->
                                                    exportProgress = p
                                                    exportStatusText = "Exporting: $p%"
                                                }
                                            )
                                        }
                                    } finally {
                                        isExporting = false
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedMode == 0) "Save Card" else "Save MP4",
                            color = palette.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1.35f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent)
                            .clickable {
                                isExporting = true
                                exportProgress = 5
                                exportStatusText = if (selectedMode == 0) "Preparing Card..." else "Encoding Reel..."
                                val exportLyrics = if (includeLyrics) parsedLyrics else emptyList()
                                coroutineScope.launch {
                                    try {
                                        if (selectedMode == 0) {
                                            SwaaraStoryExporter.shareImageStory(
                                                context = context,
                                                title = title,
                                                artist = artist,
                                                artworkUrl = artworkUrl,
                                                videoId = videoId,
                                                artDirection = artDirection,
                                                dspLabel = selectedVibe,
                                                lyricLine = activeLyric
                                            )
                                            onDismiss()
                                        } else {
                                            SwaaraStoryExporter.shareVideoStory(
                                                context = context,
                                                title = title,
                                                artist = artist,
                                                artworkUrl = artworkUrl,
                                                durationSeconds = videoDurationSeconds,
                                                snippetStartSec = snippetStartSec,
                                                videoId = videoId,
                                                artDirection = artDirection,
                                                dspLabel = selectedVibe,
                                                lyricLines = exportLyrics,
                                                onProgress = { p ->
                                                    exportProgress = p
                                                    exportStatusText = "Encoding: $p%"
                                                }
                                            )
                                            onDismiss()
                                        }
                                    } finally {
                                        isExporting = false
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedMode == 0) "Share Card" else "Share Story Reel",
                            color = palette.accentInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

private fun formatSec(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format("%d:%02d", mins, secs)
}
