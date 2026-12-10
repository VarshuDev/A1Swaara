package com.varshudev.a1swaara.ui.components

import androidx.compose.foundation.background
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Community Charts",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = SwaaraPrimaryText,
                    letterSpacing = (-0.3).sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "What A1 Swaara listeners are playing right now",
                    fontSize = 12.sp,
                    color = SwaaraSecondaryText
                )
            }
            if (!activeStolenLabel.isNullOrBlank() && onRestoreVibeClick != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF1A1A24))
                        .clickable(onClick = onRestoreVibeClick)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Restore sound",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SwaaraCyan
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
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
            .width(142.dp)
            .clickable(onClick = onClick)
    ) {
        // Full-bleed borderless album artwork
        Box(
            modifier = Modifier
                .size(142.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF14141C))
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
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                        )
                    )
            )

            // Quiet rank & plays text directly on scrim
            Text(
                text = "#${song.rank}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )

            Text(
                text = playsFormatted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = song.title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = SwaaraPrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = song.artist,
            fontSize = 12.sp,
            color = SwaaraSecondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val label = song.vibeLabel?.takeIf { it.isNotBlank() }
        if (label != null && onStealVibe != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF181822))
                    .clickable(onClick = onStealVibe)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "⚡ $label",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SwaaraPrimaryText.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
