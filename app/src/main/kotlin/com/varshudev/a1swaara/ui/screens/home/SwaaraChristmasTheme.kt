package com.varshudev.a1swaara.ui.screens.home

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
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varshudev.a1swaara.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val HolidayBurgundy = Color(0xFF8F1526)
private val HolidayWine = Color(0xFF520D1B)
private val HolidayPineDeep = Color(0xFF141B19)
private val HolidayCream = Color(0xFFF6E7CB)
private val HolidayAmber = Color(0xFFFFD699)

private data class BokehOrb(
    val xRatio: Float,
    val yRatio: Float,
    val radiusDp: Float,
    val color: Color,
    val phase: Float,
    val speed: Float
)

private data class SnowFlake(
    val xRatio: Float,
    val yOffset: Float,
    val speedMultiplier: Float,
    val radiusDp: Float,
    val alpha: Float,
    val swayAmplitudeDp: Float,
    val swayCycles: Float,
    val phase: Float
)

/**
 * Pointer-transparent soft out-of-focus fairy-light photography bokeh + realistic radial snowfall.
 */
@Composable
fun SwaaraChristmasSnowfallOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = enabled,
        enter = fadeIn(tween(600)),
        exit = fadeOut(tween(400)),
        modifier = modifier
    ) {
        val orbs = remember {
            listOf(
                BokehOrb(0.82f, 0.14f, 88f, Color(0xFFFFC66C), 0.2f, 1f),
                BokehOrb(0.90f, 0.30f, 72f, Color(0xFFC92A42), 1.4f, 1f),
                BokehOrb(0.16f, 0.12f, 68f, Color(0xFFFFD48C), 2.8f, 1f),
                BokehOrb(0.66f, 0.24f, 76f, Color(0xFFE87A3D), 4.1f, 1f)
            )
        }

        val flakes = remember {
            val rng = Random(20261225)
            List(36) { idx ->
                val tier = idx % 3
                SnowFlake(
                    xRatio = rng.nextFloat(),
                    yOffset = rng.nextFloat(),
                    speedMultiplier = listOf(1f, 2f, 3f)[tier],
                    radiusDp = when (tier) {
                        0 -> 1.8f
                        1 -> 3.0f
                        else -> 5.2f
                    },
                    alpha = when (tier) {
                        0 -> 0.24f
                        1 -> 0.36f
                        else -> 0.12f
                    },
                    swayAmplitudeDp = 6f + rng.nextFloat() * 10f,
                    swayCycles = listOf(1f, 2f)[idx % 2],
                    phase = rng.nextFloat() * (2f * PI.toFloat())
                )
            }
        }

        val transition = rememberInfiniteTransition(label = "editorialWinter")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "winterDrift"
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft out-of-focus warm photography bokeh washes (only upper ambient zone)
            orbs.forEach { orb ->
                val driftX = cos(progress * 2f * PI.toFloat() * orb.speed + orb.phase) * 10.dp.toPx()
                val driftY = sin(progress * 2f * PI.toFloat() * orb.speed + orb.phase) * 8.dp.toPx()
                val cx = orb.xRatio * w + driftX
                val cy = orb.yRatio * h + driftY
                val r = orb.radiusDp.dp.toPx()
                val pulse = 0.055f + 0.035f * sin(progress * 2f * PI.toFloat() * 2f + orb.phase)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            orb.color.copy(alpha = pulse),
                            orb.color.copy(alpha = pulse * 0.4f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
            }

            // Soft radial-blurred falling snow motes (zero sharp hard-edged dots)
            flakes.forEach { flake ->
                val rawY = (flake.yOffset + progress * flake.speedMultiplier) % 1f
                val y = rawY * h
                val swayPx = sin(progress * 2f * PI.toFloat() * flake.swayCycles + flake.phase) *
                    flake.swayAmplitudeDp.dp.toPx()
                val x = (flake.xRatio * w + swayPx).coerceIn(0f, w)
                val radiusPx = flake.radiusDp.dp.toPx()

                val edgeFade = when {
                    rawY < 0.08f -> rawY / 0.08f
                    rawY > 0.85f -> (1f - rawY) / 0.15f
                    else -> 1f
                }.coerceIn(0f, 1f)

                val a = flake.alpha * edgeFade
                if (a > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFFAF4).copy(alpha = a),
                                Color.Transparent
                            ),
                            center = Offset(x, y),
                            radius = radiusPx
                        ),
                        radius = radiusPx,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

/**
 * Intentionally kept clean — Apple/Spotify editorial holiday aesthetic drops the busy string-lights header divider.
 */
@Composable
fun SwaaraChristmasLightsDivider(modifier: Modifier = Modifier) {
    // Intentionally empty for a clean editorial Home header.
}

/**
 * Editorial Holiday Classics feature card (real cover stack collage, warm vignette lighting, white Play Mix pill).
 */
@Composable
fun SwaaraChristmasHeroCard(
    snowEnabled: Boolean,
    onToggleSnow: () -> Unit,
    onPlayHolidayMix: () -> Unit,
    modifier: Modifier = Modifier,
    useOuterPadding: Boolean = true
) {
    val breathTransition = rememberInfiniteTransition(label = "holidayCollageBreath")
    val breath by breathTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "collageFloat"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (useOuterPadding) Modifier.padding(horizontal = 20.dp, vertical = 6.dp) else Modifier)
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = Color.Black.copy(alpha = 0.65f),
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        HolidayBurgundy,
                        HolidayWine,
                        HolidayPineDeep
                    )
                )
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
            .clickable(onClick = onPlayHolidayMix)
    ) {
        // Warm subtle photographic candlelight wash
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            HolidayAmber.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(120f, 80f),
                        radius = 420f
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Holiday\nClassics",
                    color = HolidayCream,
                    fontSize = 23.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Fireside acoustics, timeless carols & late-night winter jazz",
                    color = Color(0xFFFFF4E8).copy(alpha = 0.80f),
                    fontSize = 11.5.sp,
                    lineHeight = 15.5.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White)
                            .clickable(onClick = onPlayHolidayMix)
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.play),
                                contentDescription = null,
                                tint = Color(0xFF111114),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play Mix",
                                color = Color(0xFF111114),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.11f))
                            .clickable(onClick = onToggleSnow)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (snowEnabled) "Snow On" else "Snow Off",
                            color = HolidayCream.copy(alpha = 0.85f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 3 Fanned Real Holiday Album Covers with subtle parallax breath
            Box(
                modifier = Modifier
                    .width(134.dp)
                    .height(114.dp),
                contentAlignment = Alignment.Center
            ) {
                HolidayFannedCover(
                    resId = R.drawable.xmas_cover_1,
                    contentDesc = "Acoustic Christmas Guitar",
                    modifier = Modifier
                        .offset(x = (-22).dp, y = (4f + breath).dp)
                        .graphicsLayer { rotationZ = -11f }
                )
                HolidayFannedCover(
                    resId = R.drawable.xmas_cover_2,
                    contentDesc = "Winter Warmth Acoustic",
                    modifier = Modifier
                        .offset(x = 22.dp, y = (2f - breath).dp)
                        .graphicsLayer { rotationZ = 10f }
                )
                HolidayFannedCover(
                    resId = R.drawable.xmas_cover_3,
                    contentDesc = "Cozy Fireplace Classics",
                    modifier = Modifier
                        .offset(x = 0.dp, y = (-2f + breath * 0.5f).dp)
                        .graphicsLayer { rotationZ = -2f }
                )
            }
        }
    }
}

@Composable
private fun HolidayFannedCover(
    resId: Int,
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(78.dp)
            .shadow(14.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .border(0.8.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDesc,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
