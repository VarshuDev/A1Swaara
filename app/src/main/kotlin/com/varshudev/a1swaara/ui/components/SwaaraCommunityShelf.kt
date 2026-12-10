package com.varshudev.a1swaara.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.cloud.TrendingSong

@Composable
fun SwaaraCommunityShelf(
    songs: List<TrendingSong>,
    onSongClick: (TrendingSong) -> Unit,
    modifier: Modifier = Modifier,
    onStealVibeClick: ((TrendingSong) -> Unit)? = null,
    activeStolenLabel: String? = null,
    onRestoreVibeClick: (() -> Unit)? = null
) {
    if (songs.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        // Editorial Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SwaaraMagenta.copy(alpha = 0.16f))
                            .border(1.dp, SwaaraMagenta.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 2.5.dp)
                    ) {
                        Text(
                            text = "LIVE PULSE",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = SwaaraMagenta,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Community Charts",
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SwaaraPrimaryText,
                        letterSpacing = (-0.2).sp
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Tap any vibe badge to apply a listener's sound preset",
                    fontSize = 11.5.sp,
                    color = SwaaraSecondaryText
                )
            }
            if (!activeStolenLabel.isNullOrBlank() && onRestoreVibeClick != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SwaaraCyan.copy(alpha = 0.16f))
                        .border(1.dp, SwaaraCyan.copy(alpha = 0.48f), CircleShape)
                        .clickable(onClick = onRestoreVibeClick)
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Restore Sound",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SwaaraCyan
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(songs) { song ->
                CommunitySongCard(
                    song = song,
                    onClick = { onSongClick(song) },
                    onStealVibe = if (song.vibeSnapshot != null && onStealVibeClick != null) {
                        { onStealVibeClick(song) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun CommunitySongCard(
    song: TrendingSong,
    onClick: () -> Unit,
    onStealVibe: (() -> Unit)? = null
) {
    val playsFormatted = when {
        song.playCount >= 1000 -> "${song.playCount / 1000}K plays"
        else -> "${song.playCount} plays"
    }

    Column(
        modifier = Modifier
            .width(146.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.048f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(9.dp)
    ) {
        // Framed Artwork Box with Rank & Play Badge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF141424))
        ) {
            AsyncImage(
                model = song.artworkUrl?.takeIf { it.isNotBlank() }
                    ?: "https://i.ytimg.com/vi/${song.songId}/hqdefault.jpg",
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f))
                        )
                    )
            )

            // Rank Pill (Top-Left)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "#${song.rank}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = SwaaraCyan
                )
            }

            // Play count badge (Bottom-End)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = playsFormatted,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = song.title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = SwaaraPrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = song.artist,
            fontSize = 11.sp,
            color = SwaaraSecondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val label = song.vibeLabel?.takeIf { it.isNotBlank() }
        if (label != null && onStealVibe != null) {
            Spacer(modifier = Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(SwaaraMagenta.copy(alpha = 0.15f))
                    .border(1.dp, SwaaraMagenta.copy(alpha = 0.42f), RoundedCornerShape(9.dp))
                    .clickable(onClick = onStealVibe)
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⚡ $label",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
