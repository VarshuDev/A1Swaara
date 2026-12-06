package com.varshudev.a1swaara.ui.screens.game

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.varshudev.a1swaara.LocalPlayerServiceBinder
import com.varshudev.a1swaara.R
import com.varshudev.a1swaara.game.GuessRoundStatus
import com.varshudev.a1swaara.game.GuessTrackCandidate
import com.varshudev.a1swaara.game.SwaaraGuessGameEngine
import com.varshudev.a1swaara.ui.components.SwaaraBorderSubtle
import com.varshudev.a1swaara.ui.components.SwaaraCyan
import com.varshudev.a1swaara.ui.components.SwaaraDeepSurface
import com.varshudev.a1swaara.ui.components.SwaaraElevatedSurface
import com.varshudev.a1swaara.ui.components.SwaaraMagenta
import com.varshudev.a1swaara.ui.components.SwaaraPrimaryText
import com.varshudev.a1swaara.ui.components.SwaaraSecondaryText
import com.varshudev.a1swaara.ui.components.SwaaraViolet
import com.varshudev.a1swaara.utils.thumbnail
import kotlinx.coroutines.launch

@Composable
fun SwaaraGuessGameDialog(
    extraPool: List<GuessTrackCandidate> = emptyList(),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val binder = LocalPlayerServiceBinder.current
    val player = binder?.player
    val scope = rememberCoroutineScope()
    val gameState by SwaaraGuessGameEngine.state.collectAsState()

    LaunchedEffect(Unit) {
        SwaaraGuessGameEngine.startGame(
            context = context,
            player = player,
            extraPool = extraPool
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            SwaaraGuessGameEngine.exitGameAndRestore(player)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "snippetPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb"
    )

    Dialog(
        onDismissRequest = {
            SwaaraGuessGameEngine.exitGameAndRestore(player)
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF171225), Color(0xFF0A0A10)))
                )
                .border(1.2.dp, SwaaraViolet.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Guess the Song",
                            color = SwaaraPrimaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Score: ${gameState.score} • Best: ${gameState.highScore}",
                            color = SwaaraCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f))
                            .clickable {
                                SwaaraGuessGameEngine.exitGameAndRestore(player)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.close),
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                when {
                    gameState.isLoading -> {
                        Spacer(modifier = Modifier.height(16.dp))
                        CircularProgressIndicator(color = SwaaraMagenta)
                        Text(
                            text = "Shuffling tracks for your quiz...",
                            color = SwaaraSecondaryText,
                            fontSize = 13.sp
                        )
                    }

                    gameState.errorMessage != null -> {
                        Text(
                            text = gameState.errorMessage.orEmpty(),
                            color = SwaaraSecondaryText,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                SwaaraGuessGameEngine.exitGameAndRestore(player)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SwaaraMagenta),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    gameState.isFinished -> {
                        Text(
                            text = "FINAL SCORE",
                            color = SwaaraCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = "${gameState.score} pts",
                            color = Color.White,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "High Score: ${gameState.highScore} pts",
                            color = Color(0xFFFFC857),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    SwaaraGuessGameEngine.exitGameAndRestore(player)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SwaaraElevatedSurface),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        SwaaraGuessGameEngine.startGame(context, player, extraPool)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SwaaraMagenta),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text("Play Again", color = Color.White, fontWeight = FontWeight.Black)
                            }
                        }
                    }

                    else -> {
                        val round = gameState.rounds.getOrNull(gameState.roundIndex)
                        if (round != null) {
                            val snippetSec = SwaaraGuessGameEngine.snippetDurationForAttempt(gameState.attemptNumber) / 1000L
                            val isRevealed = gameState.status == GuessRoundStatus.SOLVED ||
                                gameState.status == GuessRoundStatus.REVEALED_SKIPPED

                            // Round pill bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Round ${gameState.roundIndex + 1}/${gameState.rounds.size}",
                                    color = SwaaraPrimaryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (gameState.streak > 0) "Streak x${gameState.streak}" else "Snippet: ${snippetSec}s",
                                    color = if (gameState.streak > 0) Color(0xFFFFC857) else SwaaraSecondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Center Mystery / Reveal Orb
                            Box(
                                modifier = Modifier
                                    .size(114.dp)
                                    .scale(if (gameState.isSnippetPlaying) pulse else 1f)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(listOf(SwaaraMagenta.copy(alpha = 0.4f), SwaaraDeepSurface))
                                    )
                                    .border(2.dp, if (isRevealed) Color(0xFF22E58B) else SwaaraCyan, CircleShape)
                                    .clickable {
                                        SwaaraGuessGameEngine.playCurrentSnippet(context, binder, scope)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isRevealed && !round.target.artworkUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = round.target.artworkUrl.thumbnail(400),
                                        contentDescription = round.target.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(
                                            id = if (gameState.isSnippetPlaying) R.drawable.pause else R.drawable.play
                                        ),
                                        contentDescription = "Play Snippet",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            if (gameState.isSnippetPlaying) {
                                val totalMs = SwaaraGuessGameEngine.snippetDurationForAttempt(gameState.attemptNumber).toFloat()
                                val frac = (gameState.snippetRemainingMs / totalMs).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = SwaaraCyan,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            } else if (isRevealed) {
                                Text(
                                    text = round.target.title,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = round.target.artist,
                                    color = SwaaraSecondaryText,
                                    fontSize = 12.5.sp
                                )
                            } else {
                                Text(
                                    text = when (gameState.status) {
                                        GuessRoundStatus.WRONG_TRY_AGAIN -> "Close! Snippet expanded to ${snippetSec}s — tap orb to replay"
                                        else -> "Tap the orb to hear a ${snippetSec}s hook"
                                    },
                                    color = if (gameState.status == GuessRoundStatus.WRONG_TRY_AGAIN) Color(0xFFFF8A65) else SwaaraSecondaryText,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }

                            if (!isRevealed) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SwaaraElevatedSurface)
                                            .clickable {
                                                SwaaraGuessGameEngine.playCurrentSnippet(context, binder, scope)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Play ${snippetSec}s", color = SwaaraCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SwaaraElevatedSurface)
                                            .clickable { SwaaraGuessGameEngine.revealArtistHint() }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (gameState.artistHintRevealed) round.target.artist else "Artist Hint",
                                            color = Color(0xFFFFC857),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        )
                                    }
                                }

                                // 4 Multiple Choice Options
                                round.choices.forEach { option ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(SwaaraElevatedSurface)
                                            .border(1.dp, SwaaraBorderSubtle, RoundedCornerShape(14.dp))
                                            .clickable {
                                                SwaaraGuessGameEngine.submitGuess(context, option, player)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = option.title,
                                                color = SwaaraPrimaryText,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = option.artist,
                                                color = SwaaraSecondaryText,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            painter = painterResource(id = R.drawable.musical_notes),
                                            contentDescription = null,
                                            tint = SwaaraCyan.copy(alpha = 0.7f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "Skip this round",
                                    color = SwaaraSecondaryText,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .clickable { SwaaraGuessGameEngine.skipRound(player) }
                                        .padding(6.dp)
                                )
                            } else {
                                Button(
                                    onClick = { SwaaraGuessGameEngine.nextRound() },
                                    colors = ButtonDefaults.buttonColors(containerColor = SwaaraMagenta),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                ) {
                                    Text(
                                        text = if (gameState.roundIndex + 1 >= gameState.rounds.size) "See Final Score" else "Next Round ->",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
