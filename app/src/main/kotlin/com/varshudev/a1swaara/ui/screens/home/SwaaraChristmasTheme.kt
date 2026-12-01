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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.ui.components.SwaaraPrimaryText
import com.varshudev.a1swaara.ui.components.SwaaraSecondaryText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val ChristmasCrimson = Color(0xFFFF335E)
private val ChristmasPine = Color(0xFF0FE39A)
private val ChristmasGold = Color(0xFFFFD166)
private val ChristmasIce = Color(0xFF8BE9FD)
private val ChristmasVelvetDark = Color(0xFF210A15)
private val ChristmasPineDark = Color(0xFF0A1D19)
private val ChristmasSurface = Color(0xFF14111A)

private data class SnowFlake(
    val xRatio: Float,
    val yOffset: Float,
    val speedMultiplier: Float,
    val radiusDp: Float,
    val alpha: Float,
    val swayAmplitudeDp: Float,
    val swayCycles: Float,
    val phase: Float,
    val isTintedIce: Boolean
)

/**
 * Pointer-transparent, 60fps ambient winter snowfall + subtle top holiday aurora.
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
        val flakes = remember {
            val rng = Random(20261225)
            List(38) { idx ->
                SnowFlake(
                    xRatio = rng.nextFloat(),
                    yOffset = rng.nextFloat(),
                    speedMultiplier = listOf(1f, 2f, 3f)[idx % 3], // Integer cycles keep loop seamless
                    radiusDp = 1.4f + rng.nextFloat() * 2.6f,
                    alpha = 0.22f + rng.nextFloat() * 0.55f,
                    swayAmplitudeDp = 8f + rng.nextFloat() * 14f,
                    swayCycles = listOf(1f, 2f)[idx % 2],
                    phase = rng.nextFloat() * (2f * PI.toFloat()),
                    isTintedIce = idx % 5 == 0
                )
            }
        }

        val transition = rememberInfiniteTransition(label = "christmasSnow")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "snowProgress"
        )

        val twinkle by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "snowTwinkle"
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle winter aurora glow across top header
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        ChristmasCrimson.copy(alpha = 0.11f * twinkle),
                        ChristmasPine.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = h * 0.28f
                ),
                size = size
            )

            flakes.forEach { flake ->
                val rawY = (flake.yOffset + progress * flake.speedMultiplier) % 1f
                val y = rawY * h
                val swayPx = sin(progress * 2f * PI.toFloat() * flake.swayCycles + flake.phase) *
                    flake.swayAmplitudeDp.dp.toPx()
                val x = (flake.xRatio * w + swayPx).coerceIn(0f, w)
                val radiusPx = flake.radiusDp.dp.toPx()

                // Fade gently at very top & bottom edges
                val edgeFade = when {
                    rawY < 0.06f -> rawY / 0.06f
                    rawY > 0.88f -> (1f - rawY) / 0.12f
                    else -> 1f
                }.coerceIn(0f, 1f)

                val color = if (flake.isTintedIce) ChristmasIce else Color.White

                // Soft outer halo for larger flakes
                if (flake.radiusDp > 2.6f) {
                    drawCircle(
                        color = color.copy(alpha = flake.alpha * 0.22f * edgeFade),
                        radius = radiusPx * 2.2f,
                        center = Offset(x, y)
                    )
                }

                drawCircle(
                    color = color.copy(alpha = flake.alpha * edgeFade),
                    radius = radiusPx,
                    center = Offset(x, y)
                )
            }
        }
    }
}

/**
 * Festive twinkling holiday string lights strip rendered cleanly beneath the Home header.
 */
@Composable
fun SwaaraChristmasLightsDivider(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "holidayLights")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lightsPhase"
    )

    val bulbColors = remember {
        listOf(ChristmasGold, ChristmasCrimson, ChristmasPine, ChristmasIce)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .padding(horizontal = 16.dp)
    ) {
        val w = size.width
        val count = 13
        val spacing = w / (count + 1)

        // Subtle dark metallic garland wire with gentle scalloped sag
        val wirePath = Path()
        wirePath.moveTo(0f, 3.dp.toPx())
        for (i in 0..count) {
            val startX = i * spacing
            val endX = if (i == count) w else (i + 1) * spacing
            val midX = (startX + endX) / 2f
            wirePath.quadraticTo(midX, 11.dp.toPx(), endX, 4.dp.toPx())
        }
        drawPath(
            path = wirePath,
            color = Color.White.copy(alpha = 0.14f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        )

        for (i in 1..count) {
            val cx = i * spacing
            val cy = 8.dp.toPx()
            val color = bulbColors[(i - 1) % bulbColors.size]
            val pulse = 0.45f + 0.55f * ((sin(phase + i * 0.95f) + 1f) * 0.5f)

            // Warm outer glow
            drawCircle(
                color = color.copy(alpha = 0.28f * pulse),
                radius = 7.5.dp.toPx(),
                center = Offset(cx, cy + 2.dp.toPx())
            )
            // Bulb filament core
            drawCircle(
                color = color.copy(alpha = 0.92f * pulse + 0.08f),
                radius = 2.6.dp.toPx(),
                center = Offset(cx, cy + 2.dp.toPx())
            )
            // Tiny socket cap
            drawCircle(
                color = Color(0xFF2B2B38),
                radius = 1.6.dp.toPx(),
                center = Offset(cx, cy - 0.8.dp.toPx())
            )
        }
    }
}

/**
 * Luxury Christmas Winter Edition hero card for the Home Screen.
 */
@Composable
fun SwaaraChristmasHeroCard(
    snowEnabled: Boolean,
    onToggleSnow: () -> Unit,
    onPlayHolidayMix: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shimmerTransition = rememberInfiniteTransition(label = "christmasCardShimmer")
    val shimmerOffset by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer"
    )
    val starPulse by shimmerTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "starPulse"
    )

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            ChristmasGold.copy(alpha = 0.55f + 0.35f * shimmerOffset),
            ChristmasCrimson.copy(alpha = 0.75f),
            ChristmasPine.copy(alpha = 0.65f),
            ChristmasGold.copy(alpha = 0.5f)
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = ChristmasCrimson.copy(alpha = 0.25f),
                spotColor = ChristmasGold.copy(alpha = 0.25f)
            )
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        ChristmasVelvetDark,
                        ChristmasSurface,
                        ChristmasPineDark
                    )
                )
            )
            .border(1.2.dp, borderBrush, RoundedCornerShape(20.dp))
            .clickable(onClick = onPlayHolidayMix)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ChristmasGold.copy(alpha = 0.16f))
                            .border(0.8.dp, ChristmasGold.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.sparkles),
                                contentDescription = null,
                                tint = ChristmasGold,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "CHRISTMAS EDITION",
                                color = ChristmasGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    // Toggle snowfall pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onToggleSnow)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (snowEnabled) "Snow On" else "Snow Off",
                            color = if (snowEnabled) ChristmasIce else SwaaraSecondaryText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Winter Wonderland Mix",
                    color = SwaaraPrimaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.3).sp
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "Cozy festive hits, holiday jazz & fireplace acoustics",
                    color = SwaaraSecondaryText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.horizontalGradient(listOf(ChristmasCrimson, ChristmasGold)))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.play),
                            contentDescription = null,
                            tint = Color(0xFF14080C),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play Holiday Mix",
                            color = Color(0xFF14080C),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Animated Vector Christmas Tree + Golden Star Emblem
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.25f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(68.dp)) {
                    val cx = size.width / 2f
                    val h = size.height

                    // Tree glow
                    drawCircle(
                        color = ChristmasPine.copy(alpha = 0.16f * starPulse),
                        radius = size.width * 0.45f,
                        center = Offset(cx, h * 0.55f)
                    )

                    // Top golden star glow
                    val starCenter = Offset(cx, h * 0.16f)
                    drawCircle(
                        color = ChristmasGold.copy(alpha = 0.35f * starPulse),
                        radius = 10.dp.toPx(),
                        center = starCenter
                    )
                    // 4-point star
                    val starPath = Path().apply {
                        val rOuter = 6.dp.toPx()
                        val rInner = 2.2.dp.toPx()
                        for (i in 0 until 8) {
                            val angle = i * PI / 4.0 - PI / 2.0
                            val r = if (i % 2 == 0) rOuter else rInner
                            val px = starCenter.x + (cos(angle) * r).toFloat()
                            val py = starCenter.y + (sin(angle) * r).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(starPath, color = ChristmasGold)

                    // Layered pine tree tiers
                    val tierColors = listOf(
                        Color(0xFF14B882),
                        Color(0xFF0E9F6E),
                        Color(0xFF097D56)
                    )
                    val tiers = listOf(
                        Triple(h * 0.22f, h * 0.45f, 13.dp.toPx()),
                        Triple(h * 0.37f, h * 0.65f, 19.dp.toPx()),
                        Triple(h * 0.53f, h * 0.84f, 25.dp.toPx())
                    )
                    tiers.forEachIndexed { idx, (topY, botY, halfW) ->
                        val p = Path().apply {
                            moveTo(cx, topY)
                            lineTo(cx + halfW, botY)
                            lineTo(cx - halfW, botY)
                            close()
                        }
                        drawPath(p, color = tierColors[idx])
                    }

                    // Trunk
                    drawLine(
                        color = Color(0xFF7C4D30),
                        start = Offset(cx, h * 0.84f),
                        end = Offset(cx, h * 0.94f),
                        strokeWidth = 5.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Twinkling ornaments on tree
                    val ornaments = listOf(
                        Offset(cx - 5.dp.toPx(), h * 0.41f) to ChristmasCrimson,
                        Offset(cx + 6.dp.toPx(), h * 0.58f) to ChristmasGold,
                        Offset(cx - 9.dp.toPx(), h * 0.62f) to ChristmasIce,
                        Offset(cx + 9.dp.toPx(), h * 0.78f) to ChristmasCrimson,
                        Offset(cx - 11.dp.toPx(), h * 0.79f) to ChristmasGold
                    )
                    ornaments.forEachIndexed { idx, (pos, col) ->
                        val pAlpha = if (idx % 2 == 0) starPulse else (1.35f - starPulse).coerceIn(0.4f, 1f)
                        drawCircle(
                            color = col.copy(alpha = pAlpha),
                            radius = 2.4.dp.toPx(),
                            center = pos
                        )
                    }
                }
            }
        }
    }
}
