package com.varshudev.a1swaara.ui.screens.onboarding

import android.content.Context
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.ui.components.SwaaraColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

data class TourChapter(
    val id: String,
    val badge: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val actionHint: String,
    val accentColor: Color
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SwaaraFeatureTourScreen(
    onTourCompleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val chapters = remember {
        listOf(
            TourChapter(
                id = "stage_tilt",
                badge = "SPATIAL PLAYER & DJ",
                title = "3D Stage Tilt &\nLive DJ Auto-Blend",
                subtitle = "320 kbps & Lossless with beat-matched transitions",
                description = "Artwork tilts organically in 3D space as you move, while Live DJ Auto-Blend smoothly transitions tracks without dead air.",
                actionHint = "Tap the preview card to test gyro tilt & DJ blend",
                accentColor = SwaaraColors.Magenta
            ),
            TourChapter(
                id = "lyrics_flow",
                badge = "SWIPE FLOW & LYRICS",
                title = "Synced Karaoke &\nZero-Friction Swipes",
                subtitle = "Line-accurate seeking and gesture cover navigation",
                description = "Swipe across the artwork to skip tracks effortlessly, or switch to Lyrics mode and tap any glowing line to seek instantly.",
                actionHint = "Tap any lyric capsule below to jump timestamp",
                accentColor = SwaaraColors.Cyan
            ),
            TourChapter(
                id = "studio_lab",
                badge = "STUDIO DSP ENGINE",
                title = "Studio Visualizer &\nSound Lab",
                subtitle = "Live 4-mode analyzer, Tube Warmth & Karaoke Vocal Cut",
                description = "Switch Now Playing into Studio mode for Spectrum, Oscilloscope, Orbital, and Dual Analog VU consoles with live DSP toggles.",
                actionHint = "Toggle the DSP rack switches in the demo below",
                accentColor = SwaaraColors.Violet
            ),
            TourChapter(
                id = "story_studio",
                badge = "15S HOOK CLIPPER",
                title = "Clip the Hook.\nShare as a Story.",
                subtitle = "Celluloid Film, Paper Sleeve & Side B editions",
                description = "Pick any 15-second hook from your favorite track, style it across three signature visual templates, and export cleanly.",
                actionHint = "Switch between the 3 Story Studio styles below",
                accentColor = SwaaraColors.Gold
            ),
            TourChapter(
                id = "live_jam",
                badge = "SOCIAL AUDIO",
                title = "Live Jam Rooms &\nSteal the Exact Vibe",
                subtitle = "Listen in real-time sync and drop emoji bursts",
                description = "Host or join synchronized listening sessions with friends, send live burst reactions, and steal the room's exact queue + EQ vibe.",
                actionHint = "Tap the reaction pulse to fire a Jam Burst",
                accentColor = SwaaraColors.Magenta
            ),
            TourChapter(
                id = "vault_offline",
                badge = "CAPSULES · QUIZ · ROAD",
                title = "Time Capsules,\nQuiz & Car Mode",
                subtitle = "Plus full offline downloads across 12 regional feeds",
                description = "Seal secret song Time Capsules for friends, play Guess the Song snippets, go offline in Downloads, or switch to oversized Car Mode.",
                actionHint = "Swipe back anytime or tap Start Listening to enter",
                accentColor = SwaaraColors.Emerald
            )
        )
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { chapters.size })
    val activeChapter = chapters[pagerState.currentPage]

    val animatedAccent by animateColorAsState(
        targetValue = activeChapter.accentColor,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "tour_accent"
    )

    val completeTour: () -> Unit = {
        val prefs = context.getSharedPreferences("swaara_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("tour_completed", true)
            .putBoolean("tour_v2_seen", true)
            .apply()
        onTourCompleted()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SwaaraColors.Obsidian)
    ) {
        // Subtle Ambient Spotlight Atmosphere matching Now Playing aesthetic
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedAccent.copy(alpha = 0.19f),
                        animatedAccent.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.24f),
                    radius = size.width * 0.95f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SwaaraColors.Violet.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.82f),
                    radius = size.width * 0.7f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Top Chrome: Brand Telemetry + Skip Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(animatedAccent)
                    )
                    Text(
                        text = "A1 SWAARA · %02d / %02d".format(pagerState.currentPage + 1, chapters.size),
                        color = SwaaraColors.PrimaryText,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                        .clickable { completeTour() }
                        .padding(horizontal = 14.dp)
                        .semantics { contentDescription = "Skip feature tour" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Skip",
                        color = SwaaraColors.SecondaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Segmented Progress Rail (tap any segment to jump)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chapters.indices.forEach { index ->
                    val isCurrent = index == pagerState.currentPage
                    val isPassed = index < pagerState.currentPage
                    val segWeight by animateFloatAsState(
                        targetValue = if (isCurrent) 2.3f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "seg_weight_$index"
                    )
                    val segColor by animateColorAsState(
                        targetValue = when {
                            isCurrent -> animatedAccent
                            isPassed -> animatedAccent.copy(alpha = 0.48f)
                            else -> Color.White.copy(alpha = 0.12f)
                        },
                        animationSpec = tween(300),
                        label = "seg_color_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(segWeight)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(segColor)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Swipeable Chapter Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val chapter = chapters[pageIndex]
                val pageOffset = abs(
                    (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                ).coerceIn(0f, 1f)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = 1f - (pageOffset * 0.35f)
                            val s = 1f - (pageOffset * 0.04f)
                            scaleX = s
                            scaleY = s
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Interactive Frosted Stage Showcase
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.06f),
                                        SwaaraColors.DeepSurface.copy(alpha = 0.92f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        chapter.accentColor.copy(alpha = 0.42f),
                                        Color.White.copy(alpha = 0.08f)
                                    )
                                ),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TourChapterPreview(
                            chapterIndex = pageIndex,
                            accentColor = chapter.accentColor
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Editorial Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(chapter.accentColor.copy(alpha = 0.14f))
                            .border(
                                1.dp,
                                chapter.accentColor.copy(alpha = 0.32f),
                                RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = chapter.badge,
                            color = chapter.accentColor,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = chapter.title,
                        color = SwaaraColors.PrimaryText,
                        fontSize = 24.sp,
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = chapter.subtitle,
                        color = chapter.accentColor.copy(alpha = 0.92f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = chapter.description,
                        color = SwaaraColors.SecondaryText,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Interactive Tip Pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.045f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.sparkles),
                            contentDescription = null,
                            tint = chapter.accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = chapter.actionHint,
                            color = SwaaraColors.PrimaryText.copy(alpha = 0.9f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Bottom Navigation Row
            val isFirst = pagerState.currentPage == 0
            val isLast = pagerState.currentPage == chapters.lastIndex

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isFirst) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                            .clickable {
                                scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                }
                            }
                            .semantics { contentDescription = "Previous tour step" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.chevron_back),
                            contentDescription = null,
                            tint = SwaaraColors.PrimaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    animatedAccent,
                                    if (isLast) SwaaraColors.Cyan else SwaaraColors.Violet
                                )
                            )
                        )
                        .clickable {
                            if (isLast) {
                                completeTour()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(chapters.lastIndex))
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isLast) "Start Listening" else "Continue",
                            color = if (animatedAccent == SwaaraColors.Gold || animatedAccent == SwaaraColors.Emerald) {
                                Color(0xFF07070B)
                            } else {
                                Color.White
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.2.sp
                        )
                        Icon(
                            painter = painterResource(
                                id = if (isLast) R.drawable.play else R.drawable.chevron_forward
                            ),
                            contentDescription = null,
                            tint = if (animatedAccent == SwaaraColors.Gold || animatedAccent == SwaaraColors.Emerald) {
                                Color(0xFF07070B)
                            } else {
                                Color.White
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TourChapterPreview(
    chapterIndex: Int,
    accentColor: Color
) {
    val infiniteTransition = rememberInfiniteTransition(label = "tour_preview_$chapterIndex")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tour_phase"
    )
    val spinDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinyl_spin"
    )

    when (chapterIndex) {
        0 -> {
            // Chapter 1: Interactive 3D Stage Tilt + Live DJ Crossfade badge
            var tilted by remember { mutableStateOf(false) }
            var djActive by remember { mutableStateOf(true) }
            val rotY by animateFloatAsState(
                targetValue = if (tilted) 14f else -8f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "tilt_y"
            )
            val rotX by animateFloatAsState(
                targetValue = if (tilted) -9f else 6f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "tilt_x"
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(142.dp)
                        .graphicsLayer {
                            rotationY = rotY
                            rotationX = rotX
                            cameraDistance = 12f * density
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.85f),
                                    SwaaraColors.Violet,
                                    Color(0xFF141428)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                        .clickable { tilted = !tilted },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.disc),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier
                            .size(72.dp)
                            .rotate(spinDeg)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "MAX · LOSSLESS",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TourInteractivePill(
                        label = if (djActive) "Live DJ Blend ON" else "Live DJ OFF",
                        isActive = djActive,
                        accent = accentColor,
                        onClick = { djActive = !djActive }
                    )
                    TourInteractivePill(
                        label = "Tilt Stage",
                        isActive = tilted,
                        accent = SwaaraColors.Cyan,
                        onClick = { tilted = !tilted }
                    )
                }
            }
        }

        1 -> {
            // Chapter 2: Interactive Lyric Line Seeking Preview
            val lines = remember {
                listOf(
                    "01:12" to "Neon skyline humming in the rain",
                    "01:24" to "Every beat locks into crystal focus",
                    "01:38" to "Lost inside the late-night frequency"
                )
            }
            var activeLine by remember { mutableIntStateOf(1) }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KARAOKE STREAM",
                        color = accentColor,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = lines[activeLine].first,
                        color = SwaaraColors.PrimaryText,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                lines.forEachIndexed { idx, (ts, lyric) ->
                    val isSelected = idx == activeLine
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) accentColor.copy(alpha = 0.16f)
                                else Color.White.copy(alpha = 0.03f)
                            )
                            .border(
                                1.dp,
                                if (isSelected) accentColor.copy(alpha = 0.45f)
                                else Color.White.copy(alpha = 0.06f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { activeLine = idx }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lyric,
                            color = if (isSelected) Color.White else SwaaraColors.SecondaryText,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = ts,
                            color = if (isSelected) accentColor else SwaaraColors.TertiaryText,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        2 -> {
            // Chapter 3: Studio Visualizer + Live DSP Toggles
            var tubeWarmth by remember { mutableStateOf(true) }
            var karaokeCut by remember { mutableStateOf(false) }
            var slowedReverb by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Live animated spectrum strip
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    val bars = 24
                    val gap = 4.dp.toPx()
                    val bw = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(3f)
                    val speedFactor = if (slowedReverb) 0.55f else 1f
                    for (i in 0 until bars) {
                        val raw = 0.3f + 0.65f * abs(sin(phase * speedFactor + i * 0.42f))
                        val bh = (size.height * raw).coerceAtLeast(8f)
                        val x = i * (bw + gap)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = if (tubeWarmth) {
                                    listOf(Color(0xFFFFB86B), accentColor, SwaaraColors.Magenta)
                                } else {
                                    listOf(SwaaraColors.Cyan, accentColor)
                                }
                            ),
                            topLeft = Offset(x, size.height - bh),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    TourInteractivePill(
                        label = "Tube Warmth",
                        isActive = tubeWarmth,
                        accent = Color(0xFFFFB86B),
                        onClick = { tubeWarmth = !tubeWarmth }
                    )
                    TourInteractivePill(
                        label = "Karaoke Cut",
                        isActive = karaokeCut,
                        accent = SwaaraColors.Cyan,
                        onClick = { karaokeCut = !karaokeCut }
                    )
                    TourInteractivePill(
                        label = "Slowed",
                        isActive = slowedReverb,
                        accent = accentColor,
                        onClick = { slowedReverb = !slowedReverb }
                    )
                }
            }
        }

        3 -> {
            // Chapter 4: Story Studio 3 Aesthetics Switcher
            var selectedTheme by remember { mutableIntStateOf(0) }
            val styles = remember { listOf("Celluloid Film", "Paper Sleeve", "Side B") }
            val cardBg = when (selectedTheme) {
                0 -> Color(0xFF141118)
                1 -> Color(0xFFF3EFE6)
                else -> Color(0xFF0C121D)
            }
            val cardTextColor = if (selectedTheme == 1) Color(0xFF161519) else Color.White
            val trimBorder = when (selectedTheme) {
                0 -> Color(0xFFFFD700)
                1 -> SwaaraColors.Magenta
                else -> SwaaraColors.Cyan
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(1.5.dp, trimBorder.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(trimBorder, SwaaraColors.Violet)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.film),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = styles[selectedTheme].uppercase(),
                                color = trimBorder,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "0:42 – 0:57 Hook Clip",
                                color = cardTextColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "15s audio-synced story card",
                                color = cardTextColor.copy(alpha = 0.65f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    styles.forEachIndexed { idx, label ->
                        TourInteractivePill(
                            label = label,
                            isActive = selectedTheme == idx,
                            accent = trimBorder,
                            onClick = { selectedTheme = idx }
                        )
                    }
                }
            }
        }

        4 -> {
            // Chapter 5: Live Jam + Interactive Burst Counter
            var burstCount by remember { mutableIntStateOf(3) }
            val popScale by animateFloatAsState(
                targetValue = if (burstCount % 2 == 0) 1.06f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "jam_pop"
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.radio),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "MIDNIGHT DRIVE JAM",
                                color = SwaaraColors.PrimaryText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "4 synced listeners · ±18 ms",
                                color = SwaaraColors.Cyan,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SwaaraColors.Cyan.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            color = SwaaraColors.Cyan,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .scale(popScale)
                            .clip(RoundedCornerShape(999.dp))
                            .background(accentColor.copy(alpha = 0.20f))
                            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .clickable { burstCount++ }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.heart),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Send Burst ($burstCount)",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    TourInteractivePill(
                        label = "Steal Exact Vibe",
                        isActive = true,
                        accent = SwaaraColors.Violet,
                        onClick = { burstCount++ }
                    )
                }
            }
        }

        else -> {
            // Chapter 6: Time Capsule, Guess Game, Offline & Car Mode Grid
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TourMiniFeatureTile(
                        iconId = R.drawable.time,
                        title = "Time Capsule",
                        subtitle = "Secret song drop",
                        accent = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    TourMiniFeatureTile(
                        iconId = R.drawable.musical_notes,
                        title = "Guess the Song",
                        subtitle = "5s snippet quiz",
                        accent = SwaaraColors.Gold,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TourMiniFeatureTile(
                        iconId = R.drawable.download,
                        title = "Offline Vault",
                        subtitle = "Zero-data playback",
                        accent = SwaaraColors.Cyan,
                        modifier = Modifier.weight(1f)
                    )
                    TourMiniFeatureTile(
                        iconId = R.drawable.car,
                        title = "Car Mode",
                        subtitle = "86dp safe UI",
                        accent = SwaaraColors.Magenta,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TourInteractivePill(
    label: String,
    isActive: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isActive) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
            .border(
                width = 1.dp,
                color = if (isActive) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (isActive) Color.White else SwaaraColors.SecondaryText,
            fontSize = 11.5.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun TourMiniFeatureTile(
    iconId: Int,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            painter = painterResource(id = iconId),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            color = SwaaraColors.PrimaryText,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            color = SwaaraColors.SecondaryText,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
