package com.varshudev.a1swaara.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class LanguageItem(
    val id: String,
    val label: String
)

val defaultLanguageItems = listOf(
    LanguageItem("for_you", "For You"),
    LanguageItem("punjabi", "Punjabi"),
    LanguageItem("hindi", "Hindi"),
    LanguageItem("english", "English"),
    LanguageItem("tamil", "Tamil"),
    LanguageItem("telugu", "Telugu"),
    LanguageItem("kannada", "Kannada"),
    LanguageItem("marathi", "Marathi"),
    LanguageItem("gujarati", "Gujarati"),
    LanguageItem("bengali", "Bengali"),
    LanguageItem("malayalam", "Malayalam")
)

@Composable
fun SwaaraLanguageChips(
    selectedLanguage: String,
    onLanguageSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    languages: List<LanguageItem> = defaultLanguageItems
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        languages.forEach { lang ->
            val isSelected = selectedLanguage.equals(lang.id, ignoreCase = true) ||
                (selectedLanguage.equals("kannada", ignoreCase = true) && lang.id == "for_you" && selectedLanguage == "for_you")

            val borderColor by animateColorAsState(
                targetValue = if (isSelected) SwaaraMagenta.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.11f),
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "lang_border_${lang.id}"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else SwaaraSecondaryText,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "lang_text_${lang.id}"
            )

            val bgBrush = if (isSelected) {
                Brush.horizontalGradient(
                    colors = listOf(
                        SwaaraMagenta.copy(alpha = 0.28f),
                        SwaaraViolet.copy(alpha = 0.22f)
                    )
                )
            } else {
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.055f),
                        Color.White.copy(alpha = 0.045f)
                    )
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(bgBrush)
                    .border(1.dp, borderColor, RoundedCornerShape(999.dp))
                    .clickable { onLanguageSelected(lang.id) }
                    .padding(horizontal = 15.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SwaaraMagenta)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = lang.label,
                    color = textColor,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
