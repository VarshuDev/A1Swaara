package com.varshudev.a1swaara.cloud

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwaaraListenTogetherTest {

    private fun sampleRoom(roomCode: String, isHost: Boolean) = RoomState(
        roomCode = roomCode,
        hostId = "host_1",
        hostName = "Host",
        roomName = "Room",
        songId = "song_1",
        title = "Title",
        artist = "Artist",
        artworkUrl = null,
        isPlaying = true,
        positionMs = 0L,
        updatedAt = 0L,
        isHost = isHost
    )

    @Test
    fun `only matching host can update room playback`() {
        assertFalse(SwaaraListenTogether.canUpdateHostPlayback(null, "JAM123"))
        assertFalse(SwaaraListenTogether.canUpdateHostPlayback(sampleRoom("JAM123", isHost = false), "JAM123"))
        assertFalse(SwaaraListenTogether.canUpdateHostPlayback(sampleRoom("JAM123", isHost = true), "JAM999"))
        assertTrue(SwaaraListenTogether.canUpdateHostPlayback(sampleRoom("JAM123", isHost = true), "JAM123"))
    }
}
