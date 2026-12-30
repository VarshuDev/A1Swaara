package com.varshudev.a1swaara.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val SwaaraObsidian = Color(0xFF08080C)
val SwaaraDeepSurface = Color(0xFF111119)
val SwaaraModalSurface = Color(0xFF141424)
val SwaaraElevatedSurface = Color(0xFF171722)
val SwaaraMagenta = Color(0xFFFF2DAA)
val SwaaraViolet = Color(0xFF8B35FF)
val SwaaraCyan = Color(0xFF20CFFF)
val SwaaraPrimaryText = Color(0xFFF7F7FA)
val SwaaraSecondaryText = Color(0xFF9696A5)
val SwaaraBorderSubtle = Color.White.copy(alpha = 0.08f)
val SwaaraErrorRed = Color(0xFFFF526B)

// Compatibility aliases
val SwaaraPink = SwaaraMagenta
val SwaaraPurple = SwaaraViolet

val SwaaraSignatureGradient = Brush.horizontalGradient(
    colors = listOf(SwaaraMagenta, SwaaraViolet, SwaaraCyan)
)

val SwaaraSignatureGradientLinear = Brush.linearGradient(
    colors = listOf(SwaaraMagenta, SwaaraViolet, SwaaraCyan)
)

val SwaaraBrandGradient = Brush.linearGradient(
    colors = listOf(SwaaraMagenta, SwaaraViolet)
)

val SwaaraBrandGradientHorizontal = Brush.horizontalGradient(
    colors = listOf(SwaaraMagenta, SwaaraViolet)
)

val SwaaraCyanPurpleGradient = Brush.linearGradient(
    colors = listOf(SwaaraViolet, SwaaraCyan)
)

@Composable
fun SwaaraGlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    backgroundColor: Color = SwaaraDeepSurface,
    borderColor: Color = Color.White.copy(alpha = 0.06f),
    borderWidth: Dp = 0.6.dp,
    shadowElevation: Dp = 0.dp,
    borderBrush: Brush? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val borderStroke = if (borderBrush != null) {
        BorderStroke(borderWidth, borderBrush)
    } else {
        BorderStroke(borderWidth, borderColor)
    }
    val baseModifier = if (shadowElevation > 0.dp) {
        modifier.shadow(
            elevation = shadowElevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.45f),
            spotColor = Color.Black.copy(alpha = 0.45f)
        )
    } else {
        modifier
    }
    Box(
        modifier = baseModifier
            .clip(shape)
            .background(backgroundColor)
            .then(
                if (borderWidth > 0.dp) Modifier.border(border = borderStroke, shape = shape) else Modifier
            )
    ) {
        content()
    }
}
