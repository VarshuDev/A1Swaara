package com.varshudev.a1swaara.ui.screens.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.varshudev.a1swaara.audio.SwaaraAudioEngine
import com.varshudev.a1swaara.audio.SwaaraVisualizerEngine
import com.varshudev.a1swaara.audio.VisualizerFrame
import com.varshudev.a1swaara.ui.components.SwaaraCyan
import com.varshudev.a1swaara.ui.components.SwaaraEmerald
import com.varshudev.a1swaara.ui.components.SwaaraMagenta
import com.varshudev.a1swaara.ui.components.SwaaraPrimaryText
import com.varshudev.a1swaara.ui.components.SwaaraSecondaryText
import com.varshudev.a1swaara.ui.components.SwaaraViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class VisualizerStyle(val label: String) {
    NEON_SPECTRUM("Spectrum"),
    FLUID_WAVE("Wave"),
    ORBITAL_CORE("Orbital"),
    ANALOG_VU("Analog VU")
}

@Composable
fun SwaaraStudioVisualizer(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {}
) {
    val frame by SwaaraVisualizerEngine.frame.collectAsState()
    val isHardware by SwaaraVisualizerEngine.isHardwareActive.collectAsState()
    val isTubeWarmth by SwaaraAudioEngine.isTubeWarmthActive.collectAsState()
    val isKaraoke by SwaaraAudioEngine.isKaraokeMode.collectAsState()

    var selectedStyle by remember { mutableStateOf(VisualizerStyle.NEON_SPECTRUM) }

    val infiniteTransition = rememberInfiniteTransition(label = "studio_vis")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val orbitalAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbital_angle"
    )

    // Compute live 3-band levels cleanly from magnitudes
    val mags = frame.magnitudes
    val count = mags.size.coerceAtLeast(1)
    val lowEnd = (count / 3).coerceAtLeast(1)
    val midEnd = ((count * 2) / 3).coerceAtLeast(lowEnd + 1).coerceAtMost(count)
    val bassLevel = remember(frame) {
        (0 until lowEnd).map { mags[it] }.average().toFloat().coerceIn(0.05f, 1f)
    }
    val midLevel = remember(frame) {
        (lowEnd until midEnd).map { mags.getOrElse(it) { 0f } }.average().toFloat().coerceIn(0.05f, 1f)
    }
    val highLevel = remember(frame) {
        if (midEnd < count) {
            (midEnd until count).map { mags[it] }.average().toFloat().coerceIn(0.05f, 1f)
        } else {
            midLevel
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Studio Telemetry Strip + Mode Selector
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.055f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(SwaaraEmerald.copy(alpha = pulseAlpha))
                    )
                    Text(
                        text = if (isHardware) "32-BIT FLOAT DAC · 48 KHZ" else "STUDIO DSP · 320 KBPS",
                        color = SwaaraPrimaryText.copy(alpha = 0.88f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Live 3-Band Frequency Telemetry Mini Bars
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniBandMeter(label = "LOW", level = bassLevel, color = SwaaraMagenta)
                    MiniBandMeter(label = "MID", level = midLevel, color = SwaaraViolet)
                    MiniBandMeter(label = "HI", level = highLevel, color = SwaaraCyan)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Frosted Mode Switcher Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.34f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                VisualizerStyle.entries.forEach { style ->
                    val isSelected = style == selectedStyle
                    val chipBg by animateColorAsState(
                        targetValue = if (isSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                        animationSpec = tween(220),
                        label = "vis_tab_${style.name}"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(chipBg)
                            .clickable { selectedStyle = style }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = style.label,
                            color = if (isSelected) Color.White else SwaaraSecondaryText,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2. Main Pro Visualizer Console Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 10.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0A0A14).copy(alpha = 0.72f),
                            Color(0xFF06060B).copy(alpha = 0.84f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.16f),
                            Color.White.copy(alpha = 0.06f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            when (selectedStyle) {
                VisualizerStyle.NEON_SPECTRUM -> NeonSpectrumCanvas(frame = frame, bassEnergy = bassLevel)
                VisualizerStyle.FLUID_WAVE -> FluidWaveCanvas(frame = frame)
                VisualizerStyle.ORBITAL_CORE -> OrbitalCoreCanvas(frame = frame, bassEnergy = bassLevel, angleDeg = orbitalAngle)
                VisualizerStyle.ANALOG_VU -> AnalogVuCanvas(frame = frame)
            }
        }

        // 3. Hardware DSP Rack Controls (Tube Warmth & Karaoke Vocal Cut)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DspRockerCard(
                title = "Tube Warmth",
                statusText = if (isTubeWarmth) "EVEN HARMONICS ON" else "CLEAN BYPASS",
                isActive = isTubeWarmth,
                activeColor = Color(0xFFFF9E44),
                onClick = { SwaaraAudioEngine.setTubeWarmthActive(!isTubeWarmth) },
                modifier = Modifier.weight(1f)
            )
            DspRockerCard(
                title = "Karaoke Cut",
                statusText = if (isKaraoke) "VOCALS SUPPRESSED" else "FULL VOCAL MIX",
                isActive = isKaraoke,
                activeColor = SwaaraCyan,
                onClick = { SwaaraAudioEngine.setKaraokeMode(!isKaraoke) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MiniBandMeter(
    label: String,
    level: Float,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            color = SwaaraSecondaryText,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.10f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(level)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun DspRockerCard(
    title: String,
    statusText: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f),
        animationSpec = tween(220),
        label = "dsp_bg_$title"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
        animationSpec = tween(220),
        label = "dsp_border_$title"
    )
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.99f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dsp_scale_$title"
    )

    Row(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .semantics { contentDescription = "$title, $statusText" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (isActive) activeColor else Color(0xFF4F546D))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isActive) SwaaraPrimaryText else SwaaraSecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = statusText,
                color = if (isActive) activeColor.copy(alpha = 0.95f) else SwaaraSecondaryText.copy(alpha = 0.7f),
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NeonSpectrumCanvas(frame: VisualizerFrame, bassEnergy: Float) {
    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp)) {
        val width = size.width
        val height = size.height
        val usableHeight = height * 0.80f
        val baselineY = height * 0.84f
        val count = frame.magnitudes.size.coerceAtLeast(1)
        val barSpacing = 4.dp.toPx()
        val totalSpacing = barSpacing * (count - 1)
        val barWidth = ((width - totalSpacing) / count).coerceAtLeast(2.dp.toPx())

        // Subtle bass bloom behind floor
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SwaaraMagenta.copy(alpha = 0.16f * bassEnergy),
                    SwaaraViolet.copy(alpha = 0.08f * bassEnergy),
                    Color.Transparent
                ),
                center = Offset(width * 0.5f, baselineY),
                radius = width * 0.55f
            )
        )

        // Subtle horizontal calibration grid lines
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val gy = baselineY - usableHeight * frac
            drawLine(
                color = Color.White.copy(alpha = 0.05f),
                start = Offset(0f, gy),
                end = Offset(width, gy),
                strokeWidth = 1.dp.toPx()
            )
        }

        val gradientBrush = Brush.verticalGradient(
            colors = listOf(SwaaraCyan, SwaaraViolet, SwaaraMagenta),
            startY = baselineY - usableHeight,
            endY = baselineY
        )

        val reflectionBrush = Brush.verticalGradient(
            colors = listOf(SwaaraMagenta.copy(alpha = 0.22f), Color.Transparent),
            startY = baselineY,
            endY = height
        )

        for (i in 0 until count) {
            val mag = frame.magnitudes[i].coerceIn(0.04f, 1.0f)
            val barHeight = usableHeight * mag
            val x = i * (barWidth + barSpacing)
            val y = baselineY - barHeight

            // Primary bar
            drawRoundRect(
                brush = gradientBrush,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )

            // Soft reflection beneath horizon
            val refHeight = (barHeight * 0.18f).coerceAtMost(height - baselineY - 2.dp.toPx())
            if (refHeight > 1f) {
                drawRoundRect(
                    brush = reflectionBrush,
                    topLeft = Offset(x, baselineY + 2.dp.toPx()),
                    size = Size(barWidth, refHeight),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }

            // Crisp floating peak-hold needle
            val peak = frame.peakHold.getOrNull(i)?.coerceIn(0.04f, 1.0f) ?: mag
            val peakY = (baselineY - usableHeight * peak).coerceIn(0f, baselineY - 3.dp.toPx())
            drawRoundRect(
                color = Color.White.copy(alpha = 0.92f),
                topLeft = Offset(x, peakY),
                size = Size(barWidth, 2.2.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }
    }
}

@Composable
private fun FluidWaveCanvas(frame: VisualizerFrame) {
    Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        val width = size.width
        val height = size.height
        val centerY = height / 2f
        val points = frame.waveform
        if (points.isEmpty()) return@Canvas

        // Oscilloscope calibration grid & zero axis
        for (row in 1..3) {
            val yLine = (height / 4f) * row
            drawLine(
                color = Color.White.copy(alpha = if (row == 2) 0.12f else 0.045f),
                start = Offset(0f, yLine),
                end = Offset(width, yLine),
                strokeWidth = 1.dp.toPx()
            )
        }
        for (col in 1..5) {
            val xLine = (width / 6f) * col
            drawLine(
                color = Color.White.copy(alpha = 0.045f),
                start = Offset(xLine, 0f),
                end = Offset(xLine, height),
                strokeWidth = 1.dp.toPx()
            )
        }

        val stepX = width / (points.size - 1).coerceAtLeast(1)
        val primaryPath = Path()
        val harmonicPath = Path()

        for (i in points.indices) {
            val sample = points[i].coerceIn(-1.0f, 1.0f)
            val altSample = points[(i + 2).coerceAtMost(points.lastIndex)].coerceIn(-1.0f, 1.0f)
            val x = i * stepX
            val y = centerY + sample * (height * 0.40f)
            val hy = centerY - altSample * (height * 0.24f)

            if (i == 0) {
                primaryPath.moveTo(x, y)
                harmonicPath.moveTo(x, hy)
            } else {
                val prevX = (i - 1) * stepX
                val prevY = centerY + points[i - 1].coerceIn(-1.0f, 1.0f) * (height * 0.40f)
                val prevHy = centerY - points[(i + 1).coerceAtMost(points.lastIndex)].coerceIn(-1.0f, 1.0f) * (height * 0.24f)
                primaryPath.quadraticBezierTo(prevX, prevY, (prevX + x) / 2f, (prevY + y) / 2f)
                harmonicPath.quadraticBezierTo(prevX, prevHy, (prevX + x) / 2f, (prevHy + hy) / 2f)
            }
        }

        // Secondary cyan-violet counter harmonic trace
        drawPath(
            path = harmonicPath,
            color = SwaaraCyan.copy(alpha = 0.34f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Wide ambient aura stroke
        drawPath(
            path = primaryPath,
            brush = Brush.horizontalGradient(listOf(SwaaraCyan.copy(alpha = 0.45f), SwaaraViolet.copy(alpha = 0.45f), SwaaraMagenta.copy(alpha = 0.45f))),
            style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
        )

        // Crisp white oscilloscope core trace
        drawPath(
            path = primaryPath,
            color = Color.White,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun OrbitalCoreCanvas(
    frame: VisualizerFrame,
    bassEnergy: Float,
    angleDeg: Float
) {
    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val minDim = minOf(size.width, size.height)
        val baseRadius = minDim * 0.23f + (minDim * 0.04f * bassEnergy)

        // Outer ambient pulse aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SwaaraViolet.copy(alpha = 0.28f * bassEnergy),
                    SwaaraCyan.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                center = center,
                radius = minDim * 0.5f
            ),
            center = center,
            radius = minDim * 0.5f
        )

        // Reference orbital guide rings
        drawCircle(
            color = Color.White.copy(alpha = 0.08f),
            radius = minDim * 0.39f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = baseRadius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx())
        )

        val mags = frame.magnitudes
        val barCount = mags.size.coerceAtLeast(1)
        val maxRayLen = minDim * 0.20f

        for (i in 0 until barCount) {
            val mag = mags[i].coerceIn(0.06f, 1f)
            val thetaDeg = angleDeg + (360f / barCount) * i
            val rad = thetaDeg * (PI / 180f)
            val rStart = baseRadius + 4.dp.toPx()
            val rEnd = rStart + maxRayLen * mag

            val start = Offset(
                center.x + rStart * cos(rad).toFloat(),
                center.y + rStart * sin(rad).toFloat()
            )
            val end = Offset(
                center.x + rEnd * cos(rad).toFloat(),
                center.y + rEnd * sin(rad).toFloat()
            )

            val rayColor = when (i % 3) {
                0 -> SwaaraCyan
                1 -> SwaaraViolet
                else -> SwaaraMagenta
            }
            drawLine(
                color = rayColor.copy(alpha = 0.85f),
                start = start,
                end = end,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Inner stereo ring core
        val vuMix = ((frame.leftVu + frame.rightVu) * 0.5f).coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SwaaraMagenta.copy(alpha = 0.45f + 0.35f * vuMix),
                    Color(0xFF0A0A14)
                ),
                center = center,
                radius = baseRadius * 0.72f
            ),
            radius = baseRadius * 0.72f,
            center = center
        )
    }
}

@Composable
private fun AnalogVuCanvas(frame: VisualizerFrame) {
    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        val width = size.width
        val height = size.height
        val gap = 12.dp.toPx()
        val meterWidth = (width - gap) / 2f

        drawAnalogMeter(
            vu = frame.leftVu,
            topLeft = Offset(0f, 0f),
            size = Size(meterWidth, height)
        )

        drawAnalogMeter(
            vu = frame.rightVu,
            topLeft = Offset(meterWidth + gap, 0f),
            size = Size(meterWidth, height)
        )
    }
}

private fun DrawScope.drawAnalogMeter(
    vu: Float,
    topLeft: Offset,
    size: Size
) {
    val x0 = topLeft.x
    val y0 = topLeft.y
    val w = size.width
    val h = size.height

    // Warm tungsten dial plate
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1A1610), Color(0xFF100E0A)),
            startY = y0,
            endY = y0 + h
        ),
        topLeft = Offset(x0, y0),
        size = Size(w, h),
        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
    )

    // Backlight filament warm glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFB86B).copy(alpha = 0.14f + 0.12f * vu),
                Color.Transparent
            ),
            center = Offset(x0 + w / 2f, y0 + h * 0.45f),
            radius = w * 0.6f
        ),
        center = Offset(x0 + w / 2f, y0 + h * 0.45f),
        radius = w * 0.55f
    )

    // Outer recessed bezel
    drawRoundRect(
        color = Color(0xFF332D24),
        topLeft = Offset(x0 + 3.dp.toPx(), y0 + 3.dp.toPx()),
        size = Size(w - 6.dp.toPx(), h - 6.dp.toPx()),
        cornerRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx()),
        style = Stroke(width = 1.dp.toPx())
    )

    val pivotX = x0 + w / 2f
    val pivotY = y0 + h * 0.88f
    val arcRadius = minOf(w * 0.44f, h * 0.66f)
    val startAngle = -46f
    val endAngle = 46f

    // Calibrated dB tick marks along the scale arc
    val tickCount = 12
    for (t in 0..tickCount) {
        val frac = t / tickCount.toFloat()
        val deg = startAngle + (endAngle - startAngle) * frac
        val rad = (deg - 90f) * (PI / 180f)
        val isRedZone = frac >= 0.75f
        val innerR = arcRadius * if (t % 3 == 0) 0.87f else 0.92f
        val outerR = arcRadius * 1.02f

        drawLine(
            color = if (isRedZone) Color(0xFFFF4055) else Color(0xFFD6B98C).copy(alpha = 0.72f),
            start = Offset(pivotX + innerR * cos(rad).toFloat(), pivotY + innerR * sin(rad).toFloat()),
            end = Offset(pivotX + outerR * cos(rad).toFloat(), pivotY + outerR * sin(rad).toFloat()),
            strokeWidth = if (t % 3 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Active needle + subtle cast shadow
    val angle = startAngle + (endAngle - startAngle) * vu.coerceIn(0f, 1f)
    val rad = (angle - 90f) * (PI / 180f)
    val needleLen = arcRadius * 1.04f
    val tipX = pivotX + needleLen * cos(rad).toFloat()
    val tipY = pivotY + needleLen * sin(rad).toFloat()

    drawLine(
        color = Color.Black.copy(alpha = 0.45f),
        start = Offset(pivotX + 2.dp.toPx(), pivotY + 2.dp.toPx()),
        end = Offset(tipX + 2.dp.toPx(), tipY + 2.dp.toPx()),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )

    drawLine(
        color = if (vu > 0.82f) Color(0xFFFF3B4E) else Color(0xFFFFC178),
        start = Offset(pivotX, pivotY),
        end = Offset(tipX, tipY),
        strokeWidth = 2.4.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Brass pivot cap
    drawCircle(
        color = Color(0xFFD6A76E),
        radius = 5.dp.toPx(),
        center = Offset(pivotX, pivotY)
    )

    // Peak Clipping LED
    val isPeaking = vu > 0.86f
    drawCircle(
        color = if (isPeaking) Color(0xFFFF2438) else Color(0xFF3E1418),
        radius = 4.dp.toPx(),
        center = Offset(x0 + w - 14.dp.toPx(), y0 + 14.dp.toPx())
    )
}
