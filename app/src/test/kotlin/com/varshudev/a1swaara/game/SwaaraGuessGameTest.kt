package com.varshudev.a1swaara.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwaaraGuessGameTest {

    private fun samplePool(count: Int): List<GuessTrackCandidate> = (1..count).map { i ->
        GuessTrackCandidate(
            songId = "song_$i",
            title = "Track $i",
            artist = "Artist $i",
            artworkUrl = null
        )
    }

    @Test
    fun `scoring and snippet tiers scale properly`() {
        assertEquals(2000L, SwaaraGuessGameEngine.snippetDurationForAttempt(1))
        assertEquals(4000L, SwaaraGuessGameEngine.snippetDurationForAttempt(2))
        assertEquals(7000L, SwaaraGuessGameEngine.snippetDurationForAttempt(3))

        assertEquals(300, SwaaraGuessGameEngine.pointsForAttempt(1))
        assertEquals(200, SwaaraGuessGameEngine.pointsForAttempt(2))
        assertEquals(100, SwaaraGuessGameEngine.pointsForAttempt(3))
    }

    @Test
    fun `hook start window clamps safely for normal and short durations`() {
        val midNormal = SwaaraGuessGameEngine.computeHookStartMs(durationMs = 200_000L, snippetLenMs = 2000L)
        assertTrue(midNormal in 70_000L..130_000L)

        val shortTrack = SwaaraGuessGameEngine.computeHookStartMs(durationMs = 3_000L, snippetLenMs = 2000L)
        assertEquals(0L, shortTrack)

        val unknownDuration = SwaaraGuessGameEngine.computeHookStartMs(durationMs = -1L, snippetLenMs = 2000L)
        assertEquals(15_000L, unknownDuration)
    }

    @Test
    fun `round builder guarantees 4 unique options including target`() {
        val rounds = SwaaraGuessGameEngine.buildRounds(samplePool(8), roundCount = 5)
        assertEquals(5, rounds.size)
        rounds.forEach { round ->
            assertEquals(4, round.choices.size)
            assertEquals(4, round.choices.distinctBy { it.songId }.size)
            assertTrue(round.choices.any { it.songId == round.target.songId })
        }

        val tooSmall = SwaaraGuessGameEngine.buildRounds(samplePool(3), roundCount = 5)
        assertTrue(tooSmall.isEmpty())
    }
}
