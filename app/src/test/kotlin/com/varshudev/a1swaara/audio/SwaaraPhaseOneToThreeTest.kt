package com.varshudev.a1swaara.audio

import com.varshudev.a1swaara.cloud.SoundVibeSnapshot
import com.varshudev.a1swaara.cloud.SwaaraSoundVibe
import com.varshudev.a1swaara.player.SwaaraCrossfadeEngine
import com.varshudev.a1swaara.preferences.PlayerPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwaaraPhaseOneToThreeTest {

    @Test
    fun `stage tilt normalization and clamping stay bounded`() {
        val (nx, ny) = SwaaraStageTiltEngine.computeNormalizedTilt(
            rawRollRad = 1.0f,
            rawPitchRad = -0.26f,
            baseRoll = 0f,
            basePitch = 0f,
            maxTiltRad = 0.52f
        )
        assertEquals(1f, nx, 0.001f)
        assertEquals(-0.5f, ny, 0.01f)

        val smoothed = SwaaraStageTiltEngine.smoothAxis(previous = 0f, target = 1f, alpha = 0.25f)
        assertEquals(0.25f, smoothed, 0.001f)

        val boost = SwaaraStageTiltEngine.computeStageBoost(tiltX = -1f, tiltY = 0f, maxBoost = 280f)
        assertEquals(238f, boost, 0.5f)
    }

    @Test
    fun `dj auto blend ducks bass and nudges tempo smoothly`() {
        val late = SwaaraCrossfadeEngine.computeDjBlendFrame(
            remainingMs = 800L,
            fadeDurationMs = 8000L,
            baseSpeed = 1.0f,
            djEnabled = true
        )
        assertTrue(late.volume < 0.08f)
        assertTrue(late.lowCutDb <= -5.5f)
        assertTrue(late.playbackSpeed > 1.02f)

        val plainFade = SwaaraCrossfadeEngine.computeDjBlendFrame(
            remainingMs = 800L,
            fadeDurationMs = 8000L,
            baseSpeed = 1.0f,
            djEnabled = false
        )
        assertEquals(0f, plainFade.lowCutDb, 0.001f)
        assertEquals(1.0f, plainFade.playbackSpeed, 0.001f)
    }

    @Test
    fun `sound vibe inference and firestore serialization round trip`() {
        val labelSlowed = SwaaraSoundVibe.inferVibeLabel(
            speed = 0.85f,
            pitch = 0.90f,
            reverb = PlayerPreferences.Reverb.LargeHall,
            eqPresetIndex = 0,
            bassBoost = 500f,
            tubeWarmth = false
        )
        assertEquals("Slowed + Reverb", labelSlowed)

        val snap = SoundVibeSnapshot(
            presetName = labelSlowed,
            speed = 0.85f,
            pitch = 0.90f,
            reverbName = PlayerPreferences.Reverb.LargeHall.name,
            eqPresetIndex = 2,
            bassBoost = 820f,
            tubeWarmth = true
        )
        val rawMap = SwaaraSoundVibe.toFirestoreMap(snap)
        val parsed = SwaaraSoundVibe.fromFirestoreMap(rawMap)
        assertNotNull(parsed)
        assertEquals(snap.presetName, parsed?.presetName)
        assertEquals(snap.speed, parsed!!.speed, 0.001f)
        assertEquals(snap.eqPresetIndex, parsed.eqPresetIndex)
        assertEquals(snap.tubeWarmth, parsed.tubeWarmth)
    }
}
