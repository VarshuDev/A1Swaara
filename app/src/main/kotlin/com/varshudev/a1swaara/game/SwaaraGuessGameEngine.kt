package com.varshudev.a1swaara.game

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.varshudev.a1swaara.Database
import com.varshudev.a1swaara.cloud.SwaaraCommunityCharts
import com.varshudev.a1swaara.models.Song
import com.varshudev.a1swaara.service.PlayerService
import com.varshudev.a1swaara.utils.forcePlay
import com.varshudev.a1swaara.utils.playTrackWithService
import com.varshudev.a1swaara.utils.thumbnail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GuessTrackCandidate(
    val songId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?
)

data class GuessGameRound(
    val target: GuessTrackCandidate,
    val choices: List<GuessTrackCandidate>
)

enum class GuessRoundStatus {
    LISTENING,
    WRONG_TRY_AGAIN,
    SOLVED,
    REVEALED_SKIPPED
}

data class GuessGameState(
    val isLoading: Boolean = false,
    val rounds: List<GuessGameRound> = emptyList(),
    val roundIndex: Int = 0,
    val attemptNumber: Int = 1, // 1=2s, 2=4s, 3=7s
    val status: GuessRoundStatus = GuessRoundStatus.LISTENING,
    val artistHintRevealed: Boolean = false,
    val isSnippetPlaying: Boolean = false,
    val snippetRemainingMs: Long = 0L,
    val score: Int = 0,
    val streak: Int = 0,
    val highScore: Int = 0,
    val isFinished: Boolean = false,
    val errorMessage: String? = null
)

/**
 * "Guess the Song" Mini-Game Engine.
 * Builds a 5-round quiz deck from local library favorites/most-played (with community trending fallback),
 * plays 2s -> 4s -> 7s hook snippets strictly on Dispatchers.Main, and restores previous playback on exit.
 */
object SwaaraGuessGameEngine {
    private const val PREFS_NAME = "swaara_guess_game"
    private const val KEY_HIGH_SCORE = "high_score_v1"
    private const val ROUND_COUNT = 5

    private val _state = MutableStateFlow(GuessGameState())
    val state: StateFlow<GuessGameState> = _state.asStateFlow()

    private var savedMediaItem: MediaItem? = null
    private var savedPositionMs: Long = 0L
    private var savedWasPlaying: Boolean = false
    private var snippetJob: Job? = null

    fun snippetDurationForAttempt(attemptNumber: Int): Long = when (attemptNumber.coerceIn(1, 3)) {
        1 -> 2000L
        2 -> 4000L
        else -> 7000L
    }

    fun pointsForAttempt(attemptNumber: Int): Int = when (attemptNumber.coerceIn(1, 3)) {
        1 -> 300
        2 -> 200
        else -> 100
    }

    fun computeHookStartMs(durationMs: Long, snippetLenMs: Long): Long {
        if (durationMs <= 0L) return 15_000L
        val safeLen = snippetLenMs.coerceAtLeast(1000L)
        if (durationMs <= safeLen + 2000L) return 0L
        val rawMid = (durationMs * 0.42).toLong()
        return rawMid.coerceIn(0L, (durationMs - safeLen).coerceAtLeast(0L))
    }

    fun buildRounds(pool: List<GuessTrackCandidate>, roundCount: Int = ROUND_COUNT): List<GuessGameRound> {
        val unique = pool
            .filter { it.songId.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.songId }
        if (unique.size < 4) return emptyList()

        val targets = unique.shuffled().take(roundCount.coerceAtMost(unique.size))
        return targets.map { target ->
            val distractors = unique.filter { it.songId != target.songId }.shuffled().take(3)
            GuessGameRound(
                target = target,
                choices = (distractors + target).shuffled()
            )
        }
    }

    suspend fun startGame(
        context: Context,
        player: Player?,
        extraPool: List<GuessTrackCandidate> = emptyList()
    ) {
        if (_state.value.isLoading) return
        if (savedMediaItem == null) {
            snapshotPlayback(player)
        } else {
            runCatching { player?.pause() }
        }
        val highScore = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_HIGH_SCORE, 0)

        _state.value = GuessGameState(isLoading = true, highScore = highScore)

        val candidates = withContext(Dispatchers.IO) {
            val combined = mutableListOf<GuessTrackCandidate>()
            combined += extraPool

            runCatching {
                Database.playedSongsSnapshot().take(30).forEach { s ->
                    combined += songToCandidate(s)
                }
            }
            if (combined.distinctBy { it.songId }.size < 6) {
                runCatching {
                    Database.songsByRowIdDesc().first().take(20).forEach { s ->
                        combined += songToCandidate(s)
                    }
                }
            }
            if (combined.distinctBy { it.songId }.size < 6) {
                runCatching {
                    val trending = SwaaraCommunityCharts.getTrendingSongs(limit = 20)
                    trending.forEach { t ->
                        combined += GuessTrackCandidate(
                            songId = t.songId,
                            title = t.title,
                            artist = t.artist,
                            artworkUrl = t.artworkUrl
                        )
                    }
                }
            }
            combined.distinctBy { it.songId }
        }

        val rounds = buildRounds(candidates, ROUND_COUNT)
        if (rounds.isEmpty()) {
            _state.value = GuessGameState(
                isLoading = false,
                highScore = highScore,
                errorMessage = "Play or trend at least 4 songs first to unlock Guess the Song!"
            )
            return
        }

        _state.value = GuessGameState(
            isLoading = false,
            rounds = rounds,
            roundIndex = 0,
            attemptNumber = 1,
            status = GuessRoundStatus.LISTENING,
            highScore = highScore
        )
    }

    fun playCurrentSnippet(
        context: Context,
        binder: PlayerService.Binder?,
        scope: CoroutineScope
    ) {
        val current = _state.value
        val round = current.rounds.getOrNull(current.roundIndex) ?: return
        val player = binder?.player ?: return
        val snippetMs = snippetDurationForAttempt(current.attemptNumber)

        snippetJob?.cancel()
        snippetJob = scope.launch(Dispatchers.Main) {
            _state.value = _state.value.copy(
                isSnippetPlaying = true,
                snippetRemainingMs = snippetMs
            )

            val target = round.target
            if (player.currentMediaItem?.mediaId != target.songId) {
                playTrackWithService(
                    context = context,
                    binder = binder,
                    videoId = target.songId,
                    title = target.title,
                    artist = target.artist,
                    thumbnailUrl = target.artworkUrl,
                    durationText = null
                )
                // Brief wait for stream preparation before seeking into hook window
                var waited = 0L
                while (waited < 4500L && player.duration <= 0L && _state.value.isSnippetPlaying) {
                    delay(150L)
                    waited += 150L
                }
            }

            if (!_state.value.isSnippetPlaying) return@launch
            val hookStart = computeHookStartMs(player.duration, snippetMs)
            runCatching {
                player.seekTo(hookStart)
                player.play()
            }

            var left = snippetMs
            while (left > 0L && _state.value.isSnippetPlaying) {
                _state.value = _state.value.copy(snippetRemainingMs = left)
                delay(100L)
                left = (left - 100L).coerceAtLeast(0L)
            }

            runCatching { player.pause() }
            _state.value = _state.value.copy(
                isSnippetPlaying = false,
                snippetRemainingMs = 0L
            )
        }
    }

    fun revealArtistHint() {
        _state.value = _state.value.copy(artistHintRevealed = true)
    }

    fun submitGuess(context: Context, choice: GuessTrackCandidate, player: Player?) {
        val cur = _state.value
        val round = cur.rounds.getOrNull(cur.roundIndex) ?: return
        if (cur.status == GuessRoundStatus.SOLVED || cur.status == GuessRoundStatus.REVEALED_SKIPPED) return

        snippetJob?.cancel()
        runCatching { player?.pause() }

        if (choice.songId == round.target.songId) {
            val earned = pointsForAttempt(cur.attemptNumber)
            val nextScore = cur.score + earned
            val nextBest = maxOf(cur.highScore, nextScore)
            if (nextBest > cur.highScore) {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(KEY_HIGH_SCORE, nextBest)
                    .apply()
            }
            _state.value = cur.copy(
                status = GuessRoundStatus.SOLVED,
                isSnippetPlaying = false,
                snippetRemainingMs = 0L,
                score = nextScore,
                streak = cur.streak + 1,
                highScore = nextBest
            )
        } else {
            if (cur.attemptNumber >= 3) {
                _state.value = cur.copy(
                    status = GuessRoundStatus.REVEALED_SKIPPED,
                    isSnippetPlaying = false,
                    snippetRemainingMs = 0L,
                    streak = 0
                )
            } else {
                _state.value = cur.copy(
                    attemptNumber = cur.attemptNumber + 1,
                    status = GuessRoundStatus.WRONG_TRY_AGAIN,
                    isSnippetPlaying = false,
                    snippetRemainingMs = 0L,
                    streak = 0
                )
            }
        }
    }

    fun skipRound(player: Player?) {
        val cur = _state.value
        snippetJob?.cancel()
        runCatching { player?.pause() }
        _state.value = cur.copy(
            status = GuessRoundStatus.REVEALED_SKIPPED,
            isSnippetPlaying = false,
            snippetRemainingMs = 0L,
            streak = 0
        )
    }

    fun nextRound() {
        val cur = _state.value
        val nextIdx = cur.roundIndex + 1
        if (nextIdx >= cur.rounds.size) {
            _state.value = cur.copy(isFinished = true)
        } else {
            _state.value = cur.copy(
                roundIndex = nextIdx,
                attemptNumber = 1,
                status = GuessRoundStatus.LISTENING,
                artistHintRevealed = false,
                isSnippetPlaying = false,
                snippetRemainingMs = 0L
            )
        }
    }

    fun exitGameAndRestore(player: Player?) {
        snippetJob?.cancel()
        snippetJob = null
        val prevItem = savedMediaItem
        val prevPos = savedPositionMs
        val wasPlaying = savedWasPlaying
        savedMediaItem = null

        if (player != null && prevItem != null) {
            runCatching {
                player.forcePlay(prevItem)
                if (prevPos > 0L) player.seekTo(prevPos)
                if (!wasPlaying) player.pause()
            }
        } else {
            runCatching { player?.pause() }
        }
        _state.value = GuessGameState(highScore = _state.value.highScore)
    }

    private fun snapshotPlayback(player: Player?) {
        if (player == null) {
            savedMediaItem = null
            savedPositionMs = 0L
            savedWasPlaying = false
            return
        }
        runCatching {
            savedMediaItem = player.currentMediaItem
            savedPositionMs = player.currentPosition.coerceAtLeast(0L)
            savedWasPlaying = player.isPlaying
            player.pause()
        }
    }

    private fun songToCandidate(song: Song): GuessTrackCandidate = GuessTrackCandidate(
        songId = song.id,
        title = song.title,
        artist = song.artistsText.orEmpty().ifBlank { "Unknown Artist" },
        artworkUrl = song.thumbnailUrl?.thumbnail(500)
    )
}
