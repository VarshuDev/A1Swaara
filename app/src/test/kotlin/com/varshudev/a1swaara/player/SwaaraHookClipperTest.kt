package com.varshudev.a1swaara.player

import com.varshudev.a1swaara.utils.SwaaraStoryExporter
import com.varshudev.a1swaara.utils.SyncedLyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwaaraHookClipperTest {

    @Test
    fun `hook window clamping respects track bounds`() {
        val (s1, e1) = SwaaraLoopCounter.clampHookWindow(
            startMs = 210_000L,
            windowMs = 15_000L,
            totalDurationMs = 220_000L
        )
        assertEquals(205_000L, s1)
        assertEquals(220_000L, e1)

        val (s2, e2) = SwaaraLoopCounter.clampHookWindow(
            startMs = -500L,
            windowMs = 30_000L,
            totalDurationMs = 20_000L
        )
        assertEquals(0L, s2)
        assertEquals(20_000L, e2)
    }

    @Test
    fun `synced lyric resolution picks active line inside hook window`() {
        val lines = listOf(
            SyncedLyricLine(12_000L, "Opening line"),
            SyncedLyricLine(42_000L, "Chorus begins now"),
            SyncedLyricLine(48_000L, "Second phrase lands"),
            SyncedLyricLine(55_000L, "Final resolve")
        )
        assertEquals("Chorus begins now", SwaaraStoryExporter.resolveLyricAtTime(lines, 44_500L)?.text)
        assertEquals("Second phrase lands", SwaaraStoryExporter.resolveLyricAtTime(lines, 48_000L)?.text)
        assertNull(SwaaraStoryExporter.resolveLyricAtTime(emptyList(), 44_500L))
    }
}
