package com.varshudev.a1swaara.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class SwaaraWidgetManagerTest {

    @Test
    fun `widget progress scales and clamps to track bounds`() {
        assertEquals(0, SwaaraWidgetManager.computeProgress(positionMs = 15_000L, durationMs = 0L))
        assertEquals(0, SwaaraWidgetManager.computeProgress(positionMs = -500L, durationMs = 120_000L))
        assertEquals(500, SwaaraWidgetManager.computeProgress(positionMs = 60_000L, durationMs = 120_000L))
        assertEquals(1000, SwaaraWidgetManager.computeProgress(positionMs = 150_000L, durationMs = 120_000L))
    }

    @Test
    fun `elapsed and remaining timestamps match figma formatting`() {
        assertEquals("0:00", SwaaraWidgetManager.formatElapsedTime(-1_000L))
        assertEquals("2:46", SwaaraWidgetManager.formatElapsedTime(166_000L))
        assertEquals("-1:22", SwaaraWidgetManager.formatRemainingTime(positionMs = 166_000L, durationMs = 248_000L))
        assertEquals("-0:00", SwaaraWidgetManager.formatRemainingTime(positionMs = 10_000L, durationMs = 0L))
    }
}
