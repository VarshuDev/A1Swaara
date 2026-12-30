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

private val NewYearMidnight = Color(0xFF0E1018)
private val NewYearSlate = Color(0xFF151824)
private val NewYearWarmCharcoal = Color(0xFF18141E)
private val NewYearChampagne = Color(0xFFF6E9D0)
private val NewYearGold = Color(0xFFE6B85C)

private data class StarlightOrb(
    val xRatio: Float,
    val yRatio: Float,
    val radiusDp: Float,
    val color: Color,
    val phase: Float
)

private data class AmberSpark(
    val xRatio: Float,
    val yOffset: Float,
    val speedMultiplier: Float,
    val radiusDp: Float,
    val alpha: Float,
    val swayAmplitudeDp: Float,
    val phase: Float
)

/**
 * Restrained pointer-transparent New Year starlight ember overlay for the Home surface.
 */
@Composable
fun SwaaraNewYearOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = enabled,
        enter = fadeIn(tween(500)),
        exit = fadeOut(tween(350)),
        modifier = modifier
    ) {
        val orbs = remember {
            listOf(
                StarlightOrb(0.84f, 0.14f, 82f, Color(0xFFE6B85C), 0.3f),
                StarlightOrb(0.18f, 0.12f, 68f, Color(0xFF20CFFF), 2.1f),
                StarlightOrb(0.72f, 0.28f, 70f, Color(0xFFFF2DAA), 4.0f)
            )
        }

        val sparks = remember {
            val rng = Random(20270101)
            List(22) { idx ->
                val tier = idx % 3
                AmberSpark(
                    xRatio = rng.nextFloat(),
                    yOffset = rng.nextFloat(),
                    speedMultiplier = listOf(0.8f, 1.4f, 2.0f)[tier],
                    radiusDp = when (tier) {
                        0 -> 1.6f
                        1 -> 2.4f
                        else -> 3.6f
                    },
                    alpha = when (tier) {
                        0 -> 0.22f
                        1 -> 0.30f
                        else -> 0.14f
                    },
                    swayAmplitudeDp = 4f + rng.nextFloat() * 7f,
                    phase = rng.nextFloat() * (2f * PI.toFloat())
                )
            }
        }

        val transition = rememberInfiniteTransition(label = "newYearStarlight")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "newYearDrift"
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            orbs.forEach { orb ->
                val driftX = cos(progress * 2f * PI.toFloat() + orb.phase) * 8.dp.toPx()
                val driftY = sin(progress * 2f * PI.toFloat() + orb.phase) * 6.dp.toPx()
                val cx = orb.xRatio * w + driftX
                val cy = orb.yRatio * h + driftY
                val r = orb.radiusDp.dp.toPx()
                val pulse = 0.04f + 0.025f * sin(progress * 2f * PI.toFloat() * 2f + orb.phase)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            orb.color.copy(alpha = pulse),
                            orb.color.copy(alpha = pulse * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
            }

            sparks.forEach { spark ->
                val rawY = (1f - ((spark.yOffset + progress * spark.speedMultiplier) % 1f))
                val y = rawY * h
                val swayPx = sin(progress * 2f * PI.toFloat() + spark.phase) *
                    spark.swayAmplitudeDp.dp.toPx()
                val x = (spark.xRatio * w + swayPx).coerceIn(0f, w)
                val radiusPx = spark.radiusDp.dp.toPx()

                val edgeFade = when {
                    rawY < 0.12f -> rawY / 0.12f
                    rawY > 0.88f -> (1f - rawY) / 0.12f
                    else -> 1f
                }.coerceIn(0f, 1f)

                val a = spark.alpha * edgeFade
                if (a > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                NewYearChampagne.copy(alpha = a),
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
 * Editorial New Year 2027 Home card with matte midnight background, champagne gold accent, and cover stack.
 */
@Composable
fun SwaaraNewYearHeroCard(
    glowEnabled: Boolean,
    onToggleGlow: () -> Unit,
    onPlayNewYearMix: () -> Unit,
    modifier: Modifier = Modifier,
    useOuterPadding: Boolean = true
) {
    val breathTransition = rememberInfiniteTransition(label = "newYearCollageBreath")
    val breath by breathTransition.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "newYearCollageFloat"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (useOuterPadding) Modifier.padding(horizontal = 20.dp, vertical = 6.dp) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        NewYearMidnight,
                        NewYearSlate,
                        NewYearWarmCharcoal
                    )
                )
            )
            .border(0.8.dp, NewYearGold.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
            .clickable(onClick = onPlayNewYearMix)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            NewYearGold.copy(alpha = 0.11f),
                            Color.Transparent
                        ),
                        center = Offset(100f, 70f),
                        radius = 380f
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEW YEAR 2027",
                    color = NewYearGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Happy\nNew Year",
                    color = NewYearChampagne,
                    fontSize = 22.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Wishing every listener crisp sound & midnight mixes ahead",
                    color = NewYearChampagne.copy(alpha = 0.76f),
                    fontSize = 11.sp,
                    lineHeight = 14.5.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .clickable(onClick = onPlayNewYearMix)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.play),
                                contentDescription = null,
                                tint = Color(0xFF0E1018),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play Mix",
                                color = Color(0xFF0E1018),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onToggleGlow)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (glowEnabled) "Lights On" else "Lights Off",
                            color = NewYearChampagne.copy(alpha = 0.85f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .width(134.dp)
                    .height(114.dp),
                contentAlignment = Alignment.Center
            ) {
                NewYearFannedCover(
                    resId = R.drawable.nye_cover_1,
                    contentDesc = "Midnight Turntable Mix",
                    modifier = Modifier
                        .offset(x = (-22).dp, y = (4f + breath).dp)
                        .graphicsLayer { rotationZ = -9f }
                )
                NewYearFannedCover(
                    resId = R.drawable.nye_cover_2,
                    contentDesc = "Late Night Studio Session",
                    modifier = Modifier
                        .offset(x = 22.dp, y = (2f - breath).dp)
                        .graphicsLayer { rotationZ = 9f }
                )
                NewYearFannedCover(
                    resId = R.drawable.nye_cover_3,
                    contentDesc = "City Skyline Countdown",
                    modifier = Modifier
                        .offset(x = 0.dp, y = (-2f + breath * 0.5f).dp)
                        .graphicsLayer { rotationZ = -1.5f }
                )
            }
        }
    }
}

@Composable
private fun NewYearFannedCover(
    resId: Int,
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(76.dp)
            .shadow(10.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDesc,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
