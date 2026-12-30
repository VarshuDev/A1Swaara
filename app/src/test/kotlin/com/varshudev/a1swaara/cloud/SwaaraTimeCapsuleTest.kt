package com.varshudev.a1swaara.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwaaraTimeCapsuleTest {

    private fun sampleCapsule(
        type: CapsuleUnlockType,
        target: Long,
        opened: Boolean = false
    ) = SwaaraTimeCapsule(
        code = "CAP7X9A",
        songId = "vid_123",
        songTitle = "Unakkul Naane",
        artistName = "Pritt",
        artworkUrl = "https://example.com/art.jpg",
        senderName = "Varshu",
        recipientName = "Future Me",
        secretNote = "Listen to this at midnight!",
        unlockType = type,
        unlockTargetValue = target,
        createdAtMs = 1_000_000L,
        isOpened = opened
    )

    @Test
    fun `date time lock stays sealed and redacted before deadline`() {
        val cap = sampleCapsule(CapsuleUnlockType.DATE_TIME, target = 2_000_000L)
        assertFalse(SwaaraTimeCapsuleEngine.isUnlockSatisfied(cap, nowMs = 1_500_000L, songPlays = 99L, streakDays = 99))

        val lockedText = SwaaraTimeCapsuleEngine.redactedViewNote(cap, nowMs = 1_500_000L, songPlays = 0L, streakDays = 1)
        assertFalse(lockedText.contains("Listen to this at midnight!"))
        assertTrue(lockedText.contains("Locked until"))

        assertTrue(SwaaraTimeCapsuleEngine.isUnlockSatisfied(cap, nowMs = 2_000_000L, songPlays = 0L, streakDays = 1))
        val revealedText = SwaaraTimeCapsuleEngine.redactedViewNote(cap, nowMs = 2_000_000L, songPlays = 0L, streakDays = 1)
        assertEquals("Listen to this at midnight!", revealedText)
    }

    @Test
    fun `play count and streak milestone unlock rules evaluate accurately`() {
        val playCap = sampleCapsule(CapsuleUnlockType.PLAY_COUNT, target = 5L)
        assertFalse(SwaaraTimeCapsuleEngine.isUnlockSatisfied(playCap, nowMs = 1_000L, songPlays = 4L, streakDays = 1))
        assertTrue(SwaaraTimeCapsuleEngine.isUnlockSatisfied(playCap, nowMs = 1_000L, songPlays = 5L, streakDays = 1))

        val streakCap = sampleCapsule(CapsuleUnlockType.STREAK_DAYS, target = 7L)
        assertFalse(SwaaraTimeCapsuleEngine.isUnlockSatisfied(streakCap, nowMs = 1_000L, songPlays = 100L, streakDays = 6))
        assertTrue(SwaaraTimeCapsuleEngine.isUnlockSatisfied(streakCap, nowMs = 1_000L, songPlays = 0L, streakDays = 7))
    }

    @Test
    fun `code extraction and firestore round trip preserve capsule data`() {
        assertEquals("CAP7X9A", SwaaraTimeCapsuleEngine.extractCodeFromInput("https://a1swaara.vercel.app/capsule/cap7x9a?src=ig"))
        assertEquals("CAP7X9A", SwaaraTimeCapsuleEngine.extractCodeFromInput("https://a1swaara.vercel.app/capsule/cap7x9a/"))
        assertEquals("CAP7X9A", SwaaraTimeCapsuleEngine.extractCodeFromInput("https://a1swaara.vercel.app/capsule/?code=cap7x9a#share"))
        assertEquals("CAP7X9A", SwaaraTimeCapsuleEngine.extractCodeFromInput("  cap-7x9a "))

        val cap = sampleCapsule(CapsuleUnlockType.PLAY_COUNT, target = 10L)
        val map = SwaaraTimeCapsuleEngine.toFirestoreMap(cap)
        val decoded = SwaaraTimeCapsuleEngine.fromFirestoreMap("CAP7X9A", map)
        assertNotNull(decoded)
        assertEquals(cap.songId, decoded?.songId)
        assertEquals(cap.secretNote, decoded?.secretNote)
        assertEquals(cap.unlockType, decoded?.unlockType)
        assertEquals(cap.unlockTargetValue, decoded?.unlockTargetValue)
    }
}
