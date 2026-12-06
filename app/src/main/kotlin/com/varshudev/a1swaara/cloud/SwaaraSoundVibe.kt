package com.varshudev.a1swaara.cloud

import androidx.media3.common.Player
import com.varshudev.a1swaara.audio.SwaaraAudioEngine
import com.varshudev.a1swaara.preferences.PlayerPreferences
import com.varshudev.a1swaara.utils.setPlaybackPitch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SoundVibeSnapshot(
    val presetName: String,
    val speed: Float,
    val pitch: Float,
    val reverbName: String,
    val eqPresetIndex: Int,
    val bassBoost: Float,
    val tubeWarmth: Boolean
)

/**
 * "Steal the Exact Vibe" Engine.
 * Captures, serializes, applies, and cleanly reverts full audio DSP states
 * (Tempo, Vocal Pitch, Reverb Room, 5-Band EQ Preset, Sub-Bass, Tube Warmth)
 * across Community Pulse cards and Live Jam rooms.
 */
object SwaaraSoundVibe {
    private val _previousBackup = MutableStateFlow<SoundVibeSnapshot?>(null)
    val previousBackup: StateFlow<SoundVibeSnapshot?> = _previousBackup.asStateFlow()

    private val _activeStolenLabel = MutableStateFlow<String?>(null)
    val activeStolenLabel: StateFlow<String?> = _activeStolenLabel.asStateFlow()

    fun captureCurrent(): SoundVibeSnapshot {
        val speed = PlayerPreferences.speed
        val pitch = PlayerPreferences.pitch
        val reverb = PlayerPreferences.reverb
        val eqIdx = SwaaraAudioEngine.presetIndex.value
        val bass = SwaaraAudioEngine.bassBoostLevel.value
        val tube = SwaaraAudioEngine.isTubeWarmthActive.value

        return SoundVibeSnapshot(
            presetName = inferVibeLabel(speed, pitch, reverb, eqIdx, bass, tube),
            speed = speed,
            pitch = pitch,
            reverbName = reverb.name,
            eqPresetIndex = eqIdx,
            bassBoost = bass,
            tubeWarmth = tube
        )
    }

    fun inferVibeLabel(
        speed: Float,
        pitch: Float,
        reverb: PlayerPreferences.Reverb,
        eqPresetIndex: Int,
        bassBoost: Float,
        tubeWarmth: Boolean
    ): String {
        return when {
            speed <= 0.89f && reverb != PlayerPreferences.Reverb.None -> "Slowed + Reverb"
            speed <= 0.89f -> "Slowed Late-Night"
            speed >= 1.18f && pitch >= 1.10f -> "Nightcore"
            speed >= 1.18f -> "Sped Up"
            tubeWarmth -> "Tube Warmth"
            eqPresetIndex == 1 || bassBoost >= 750f -> "Bass Heavy"
            eqPresetIndex in SwaaraAudioEngine.DEFAULT_PRESETS.indices && eqPresetIndex > 0 ->
                SwaaraAudioEngine.DEFAULT_PRESETS[eqPresetIndex].name
            reverb != PlayerPreferences.Reverb.None -> "Hall Acoustic"
            else -> "Studio Original"
        }
    }

    fun applyVibe(
        vibe: SoundVibeSnapshot,
        player: Player? = null,
        saveRestorePoint: Boolean = true
    ) {
        if (saveRestorePoint && _previousBackup.value == null) {
            _previousBackup.value = captureCurrent()
        }

        val safeSpeed = vibe.speed.coerceIn(0.50f, 2.00f)
        val safePitch = vibe.pitch.coerceIn(0.70f, 1.35f)
        val safeReverb = runCatching { PlayerPreferences.Reverb.valueOf(vibe.reverbName) }
            .getOrDefault(PlayerPreferences.Reverb.None)

        PlayerPreferences.speed = safeSpeed
        PlayerPreferences.pitch = safePitch
        PlayerPreferences.reverb = safeReverb

        player?.setPlaybackSpeed(safeSpeed)
        player?.setPlaybackPitch(safePitch)

        SwaaraAudioEngine.setPreset(vibe.eqPresetIndex.coerceIn(0, SwaaraAudioEngine.DEFAULT_PRESETS.lastIndex))
        SwaaraAudioEngine.setBassBoost(vibe.bassBoost.coerceIn(0f, 1000f))
        SwaaraAudioEngine.setTubeWarmthActive(vibe.tubeWarmth)

        _activeStolenLabel.value = if (saveRestorePoint) vibe.presetName else null
    }

    fun restorePrevious(player: Player? = null): Boolean {
        val backup = _previousBackup.value ?: return false
        _previousBackup.value = null
        _activeStolenLabel.value = null
        applyVibe(backup, player = player, saveRestorePoint = false)
        return true
    }

    fun toFirestoreMap(vibe: SoundVibeSnapshot): Map<String, Any?> = mapOf(
        "presetName" to vibe.presetName,
        "speed" to vibe.speed.toDouble(),
        "pitch" to vibe.pitch.toDouble(),
        "reverbName" to vibe.reverbName,
        "eqPresetIndex" to vibe.eqPresetIndex,
        "bassBoost" to vibe.bassBoost.toDouble(),
        "tubeWarmth" to vibe.tubeWarmth
    )

    fun fromFirestoreMap(raw: Map<*, *>?): SoundVibeSnapshot? {
        raw ?: return null
        val preset = (raw["presetName"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val speed = (raw["speed"] as? Number)?.toFloat() ?: 1.0f
        val pitch = (raw["pitch"] as? Number)?.toFloat() ?: 1.0f
        val reverbName = raw["reverbName"] as? String ?: PlayerPreferences.Reverb.None.name
        val eqIdx = (raw["eqPresetIndex"] as? Number)?.toInt() ?: 0
        val bass = (raw["bassBoost"] as? Number)?.toFloat() ?: 500f
        val tube = (raw["tubeWarmth"] as? Boolean) ?: false
        return SoundVibeSnapshot(
            presetName = preset,
            speed = speed.coerceIn(0.50f, 2.00f),
            pitch = pitch.coerceIn(0.70f, 1.35f),
            reverbName = reverbName,
            eqPresetIndex = eqIdx.coerceIn(0, SwaaraAudioEngine.DEFAULT_PRESETS.lastIndex),
            bassBoost = bass.coerceIn(0f, 1000f),
            tubeWarmth = tube
        )
    }
}
