package com.varshudev.a1swaara.ui.screens.wrapped

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.varshudev.a1swaara.wrapped.WrappedPosterEdition
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class SparkSeed(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val speed: Float,
    val phase: Float
)

/**
 * Full-bleed kinetic Canvas backgrounds for all 8 Swaara Wrap story slides.
 * Uses smooth continuous wave ribbons, topographic contours, rotating sunburst rays,
 * silkscreen wave hills, diagonal tempo bands, roast hazard lasers + spectrum,
 * and drifting Aura clouds.
 */
@Composable
fun SwaaraWrappedSlideBackground(
    slideIndex: Int,
    posterEdition: WrappedPosterEdition,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wrapped_bg_motion")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val slowSpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sunburst_spin"
    )

    val sparks = remember {
        List(18) { i ->
            SparkSeed(
                xFraction = ((i * 53) % 100) / 100f,
                yFraction = ((i * 97) % 100) / 100f,
                radiusDp = 1.8f + (i % 4) * 1.1f,
                speed = 1f + (i % 4) * 0.4f,
                phase = i * 0.7f
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (slideIndex) {
            0 -> {
                // Slide 1: Ink Obsidian + Glowing Lime highlight + Swirling Neon S-Ribbons + Sparks
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF100B1E), Color(0xFF0B0B11), Color(0xFF0B1D26)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x55D6FF38), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.18f),
                        radius = w * 0.6f
                    ),
                    center = Offset(w * 0.85f, h * 0.18f),
                    radius = w * 0.6f
                )

                drawWaveRibbon(h * 0.16f, 44.dp.toPx(), 0.011f, phase, Color(0xB88B35FF), 64.dp.toPx())
                drawWaveRibbon(h * 0.22f, 38.dp.toPx(), 0.012f, phase + 0.45f, Color(0xEBD6FF38), 32.dp.toPx())
                drawWaveRibbon(h * 0.82f, 48.dp.toPx(), 0.010f, -phase * 0.9f, Color(0x8CFF2DAA), 68.dp.toPx())
                drawWaveRibbon(h * 0.88f, 36.dp.toPx(), 0.013f, -phase * 0.9f + 0.5f, Color(0xD920CFFF), 28.dp.toPx())

                val norm = phase / (2f * PI.toFloat())
                for (s in sparks) {
                    val yFrac = (1f + s.yFraction - (norm * s.speed) % 1f) % 1f
                    val driftX = s.xFraction * w + sin(phase + s.phase) * 10.dp.toPx()
                    val alpha = 0.25f + 0.45f * abs(sin(phase + s.phase))
                    drawCircle(
                        color = Color(0xFFD6FF38).copy(alpha = alpha),
                        radius = s.radiusDp.dp.toPx(),
                        center = Offset(driftX, yFrac * h)
                    )
                }
            }

            1 -> {
                // Slide 2: Cobalt Gradient + Expanding Bass-Drop Contours + Coral Bottom Wave
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF1A32FF), Color(0xFF281EFF), Color(0xFF4F15BA)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )

                val center = Offset(w * 0.78f, h * 0.34f)
                val maxRad = w * 0.95f
                val progress = phase / (2f * PI.toFloat())
                for (i in 0 until 6) {
                    val frac = (progress + i / 6f) % 1f
                    val radius = frac * maxRad
                    val fade = (1f - frac).coerceIn(0f, 1f)
                    val ringColor = if (i % 2 == 0) {
                        Color(0xFFD6FF38).copy(alpha = fade * 0.45f)
                    } else {
                        Color.White.copy(alpha = fade * 0.32f)
                    }
                    drawCircle(
                        color = ringColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = (3f + fade * 8f).dp.toPx())
                    )
                }

                drawFilledWave(h * 0.71f, 32.dp.toPx(), 0.014f, phase, Color(0xF2FF4D79))
                drawFilledWave(h * 0.82f, 26.dp.toPx(), 0.016f, phase + 1.2f, Color(0x59111116))
            }

            2 -> {
                // Slide 3: Tangerine-Coral Silk + Rotating Sunburst Rays + Yellow Ribbon
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFF632B), Color(0xFFFF453A), Color(0xFFD81B60))
                    )
                )

                val pivot = Offset(w * 0.5f, h * 0.43f)
                val rayCount = 14
                val raySpan = (360f / rayCount) * 0.44f
                rotate(degrees = slowSpin, pivot = pivot) {
                    val radius = maxOf(w, h) * 0.9f
                    for (i in 0 until rayCount) {
                        drawArc(
                            color = if (i % 2 == 0) Color(0x2BFFE838) else Color(0x1F111114),
                            startAngle = i * (360f / rayCount),
                            sweepAngle = raySpan,
                            useCenter = true,
                            topLeft = Offset(pivot.x - radius, pivot.y - radius),
                            size = Size(radius * 2f, radius * 2f)
                        )
                    }
                }

                drawWaveRibbon(h * 0.88f, 24.dp.toPx(), 0.015f, phase, Color(0xD9FFE838), 32.dp.toPx())
            }

            3 -> {
                // Slide 4: Warm Cream Paper + Silkscreen Retro-Pop Wave Hills
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFFF6EA), Color(0xFFFFEAD1)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )

                drawWaveRibbon(h * 0.10f, 22.dp.toPx(), 0.014f, phase, Color(0xF2D6FF38), 46.dp.toPx())
                drawFilledWave(h * 0.81f, 28.dp.toPx(), 0.015f, phase * 0.9f, Color(0x3DFF4D79))
                drawFilledWave(h * 0.86f, 24.dp.toPx(), 0.018f, -phase, Color(0x331F3BFF))
                drawWaveRibbon(h * 0.93f, 18.dp.toPx(), 0.013f, phase * 1.1f, Color(0xB8FF5A26), 22.dp.toPx())
            }

            4 -> {
                // Slide 5: Electric Magenta + Sweeping Diagonal Tempo Bands + Dark Wave
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFE61E6E), Color(0xFFB5179E), Color(0xFF5E17EB)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )

                rotate(degrees = -18f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                    for (b in -3..3) {
                        val yOff = h * 0.5f + b * 88.dp.toPx() + sin(phase + b) * 14.dp.toPx()
                        drawRect(
                            color = if (b % 2 == 0) Color(0x29FFE838) else Color(0x2E111114),
                            topLeft = Offset(-w * 0.4f, yOff),
                            size = Size(w * 1.8f, 34.dp.toPx())
                        )
                    }
                }

                drawFilledWave(h * 0.85f, 28.dp.toPx(), 0.015f, phase, Color(0x59111116))
            }

            5 -> {
                // Slide 5: Swaara Roast Hazard Canvas — Deep Crimson Charcoal + Sweeping Alert Lasers + Dancing Spectrum
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF140710), Color(0xFF0D0A12), Color(0xFF210818)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )

                val hazardPivot = Offset(w * 0.5f, h * 0.25f)
                val maxRing = w * 0.72f
                val beatProg = (phase / (2f * PI.toFloat()) * 2f) % 1f
                for (r in 0 until 4) {
                    val f = (beatProg + r / 4f) % 1f
                    val alpha = (1f - f).coerceIn(0f, 1f) * 0.34f
                    drawCircle(
                        color = if (r % 2 == 0) Color(0xFFFF2D55).copy(alpha = alpha) else Color(0xFFD6FF38).copy(alpha = alpha * 0.85f),
                        radius = f * maxRing,
                        center = hazardPivot,
                        style = Stroke(width = (2.5f + (1f - f) * 5f).dp.toPx())
                    )
                }

                rotate(degrees = 14f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                    for (stripe in -3..3) {
                        val sy = h * 0.48f + stripe * 96.dp.toPx() + cos(phase * 1.3f + stripe) * 18.dp.toPx()
                        drawRect(
                            color = if (stripe % 2 == 0) Color(0x1AFF2D55) else Color(0x14D6FF38),
                            topLeft = Offset(-w * 0.4f, sy),
                            size = Size(w * 1.8f, 20.dp.toPx())
                        )
                    }
                }

                // Bottom dancing spectrum bars
                val barCount = 16
                val barSlot = w / barCount
                for (b in 0 until barCount) {
                    val pulse = 0.25f + 0.75f * abs(sin(phase * 2f + b * 0.55f))
                    val barH = (18f + pulse * 64f).dp.toPx()
                    drawRect(
                        color = if (b % 3 == 0) Color(0x48D6FF38) else Color(0x4DFF2D55),
                        topLeft = Offset(b * barSlot + barSlot * 0.22f, h - barH),
                        size = Size(barSlot * 0.56f, barH)
                    )
                }
            }

            6 -> {
                // Slide 6: Royal Comic Purple + Pop Yellow Halftone Ribbons + Playful Stars
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF1F0A3D), Color(0xFF340D6E), Color(0xFF150B2E)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x45FFE600), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.2f),
                        radius = w * 0.62f
                    ),
                    center = Offset(w * 0.85f, h * 0.2f),
                    radius = w * 0.62f
                )
                drawWaveRibbon(h * 0.14f, 28.dp.toPx(), 0.015f, phase, Color(0xD9FFE600), 22.dp.toPx())
                drawFilledWave(h * 0.82f, 24.dp.toPx(), 0.016f, -phase * 0.9f, Color(0x42FF4D79))
                drawWaveRibbon(h * 0.89f, 20.dp.toPx(), 0.014f, phase * 1.1f, Color(0x8800F5D4), 16.dp.toPx())
                for (s in sparks) {
                    val pulse = 0.2f + 0.55f * abs(sin(phase * 1.2f + s.phase))
                    drawCircle(
                        color = if (s.speed > 1.5f) Color(0xFFFFE600).copy(alpha = pulse) else Color(0xFFFF4D79).copy(alpha = pulse),
                        radius = (s.radiusDp * 1.15f).dp.toPx(),
                        center = Offset(s.xFraction * w, ((s.yFraction + phase / (4f * PI.toFloat())) % 1f) * h)
                    )
                }
            }

            7 -> {
                // Slide 7: Midnight Rain & Window Bokeh (Sad Boi Hours)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF070C1E), Color(0xFF0F1A36), Color(0xFF17112B))
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x485E8BFF), Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.30f),
                        radius = w * 0.68f
                    ),
                    center = Offset(w * 0.25f, h * 0.30f),
                    radius = w * 0.68f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x3D9D6BFF), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.72f),
                        radius = w * 0.62f
                    ),
                    center = Offset(w * 0.82f, h * 0.72f),
                    radius = w * 0.62f
                )
                val rainNorm = (phase / (2f * PI.toFloat())) * 1.6f
                for (i in 0 until 22) {
                    val rx = ((i * 71) % 100) / 100f * w
                    val ry = ((((i * 37) % 100) / 100f + rainNorm) % 1f) * h
                    val rLen = (18f + (i % 4) * 10f).dp.toPx()
                    drawLine(
                        color = Color(0x36A8C5FF),
                        start = Offset(rx, ry),
                        end = Offset(rx - 6.dp.toPx(), ry + rLen),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            8 -> {
                // Slide 8: Desi Cinema Spotlight Backdrop (Indian Meme Templates)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF140D0B), Color(0xFF161221), Color(0xFF0A0A10)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x40FFD166), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.36f),
                        radius = w * 0.75f
                    ),
                    center = Offset(w * 0.5f, h * 0.36f),
                    radius = w * 0.75f
                )
                drawWaveRibbon(h * 0.90f, 18.dp.toPx(), 0.013f, phase * 0.7f, Color(0x3DFF9F1C), 24.dp.toPx())
            }

            9 -> {
                // Slide 9: Deep Plum + Drifting 3-Octave Aura Clouds + Twinkling Stars
                drawRect(Color(0xFF0F081E))

                val c1 = Offset(w * (0.30f + 0.12f * sin(phase)), h * (0.28f + 0.08f * cos(phase)))
                val c2 = Offset(w * (0.75f + 0.09f * cos(phase * 0.85f)), h * (0.45f + 0.10f * sin(phase * 0.9f)))
                val c3 = Offset(w * (0.45f + 0.10f * sin(phase * 0.7f)), h * (0.78f + 0.07f * cos(phase * 1.1f)))

                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x702CE69B), Color.Transparent), c1, w * 0.65f),
                    center = c1,
                    radius = w * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x808B35FF), Color.Transparent), c2, w * 0.68f),
                    center = c2,
                    radius = w * 0.68f
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x6BFF2DAA), Color.Transparent), c3, w * 0.65f),
                    center = c3,
                    radius = w * 0.65f
                )

                drawWaveRibbon(h * 0.72f, 32.dp.toPx(), 0.011f, phase, Color(0x3DA7FFEB), 2.2.dp.toPx())
                drawWaveRibbon(h * 0.77f, 26.dp.toPx(), 0.012f, phase + 1.1f, Color(0x3DFF5376), 2.2.dp.toPx())

                for (s in sparks) {
                    val twinkle = 0.15f + 0.75f * abs(sin(phase * 1.5f + s.phase))
                    drawCircle(
                        color = Color.White.copy(alpha = twinkle),
                        radius = 1.6.dp.toPx(),
                        center = Offset(s.xFraction * w, ((s.yFraction + 0.12f) % 1f) * h)
                    )
                }
            }

            else -> {
                // Slide 7: 4 Switchable Sculpted Wave Poster Backgrounds
                val bgTop = Color(posterEdition.bgTopHex)
                val bgBot = Color(posterEdition.bgBottomHex)
                val wave1 = Color(posterEdition.wave1Hex)
                val wave2 = Color(posterEdition.wave2Hex)

                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(bgTop, bgBot),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )

                val w1Alpha = if (posterEdition.isLightSurface) 0.25f else 0.42f
                val w2Alpha = if (posterEdition.isLightSurface) 0.14f else 0.28f
                drawWaveRibbon(h * 0.13f, 30.dp.toPx(), 0.012f, phase * 0.8f, wave1.copy(alpha = w1Alpha), 58.dp.toPx())
                drawFilledWave(h * 0.79f, 30.dp.toPx(), 0.014f, phase * 0.75f, wave2.copy(alpha = w2Alpha))
                drawWaveRibbon(h * 0.89f, 22.dp.toPx(), 0.016f, -phase * 0.8f, wave1.copy(alpha = w1Alpha + 0.08f), 28.dp.toPx())
            }
        }
    }
}

private fun DrawScope.drawWaveRibbon(
    yCenter: Float,
    amplitude: Float,
    freq: Float,
    phase: Float,
    color: Color,
    strokeWidthPx: Float
) {
    val w = size.width
    val path = Path()
    val step = 18f
    var x = -24f
    var first = true
    while (x <= w + 24f) {
        val y = yCenter + sin(x * freq * (366f / w.coerceAtLeast(1f)) + phase) * amplitude +
            cos(x * freq * 0.5f * (366f / w.coerceAtLeast(1f)) - phase * 0.7f) * (amplitude * 0.42f)
        if (first) {
            path.moveTo(x, y)
            first = false
        } else {
            path.lineTo(x, y)
        }
        x += step
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawFilledWave(
    yBase: Float,
    amplitude: Float,
    freq: Float,
    phase: Float,
    color: Color
) {
    val w = size.width
    val h = size.height
    val path = Path().apply { moveTo(-20f, h + 20f) }
    val step = 18f
    var x = -20f
    while (x <= w + 20f) {
        val y = yBase + sin(x * freq * (366f / w.coerceAtLeast(1f)) + phase) * amplitude +
            cos(x * freq * 0.6f * (366f / w.coerceAtLeast(1f)) + phase * 0.5f) * (amplitude * 0.4f)
        path.lineTo(x, y)
        x += step
    }
    path.lineTo(w + 20f, h + 20f)
    path.close()
    drawPath(path = path, color = color)
}

/** Subtle diagonal glossy sheen sweep matching the collector poster & home banner motion. */
@Composable
fun SwaaraWrappedSheenOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "sheen_sweep")
    val shift by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_shift"
    )
    Box(
        modifier = modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                start = Offset(shift * 600f, 0f),
                end = Offset(shift * 600f + 260f, 380f)
            )
        )
    )
}
