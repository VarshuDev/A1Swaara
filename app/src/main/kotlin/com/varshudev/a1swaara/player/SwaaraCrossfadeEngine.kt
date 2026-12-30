package com.varshudev.a1swaara.player

import androidx.media3.common.Player
import com.varshudev.a1swaara.audio.SwaaraAudioEngine
import com.varshudev.a1swaara.preferences.PlayerPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.pow

data class DjBlendFrame(
    val volume: Float,
    val lowCutDb: Float,
    val playbackSpeed: Float
)

/**
 * High-fidelity DJ crossfade & Auto-Blend engine for seamless track transitions.
 * Combines exponential volume tapering with sub-bass (60 Hz) ducking and subtle
 * tempo nudging when Live DJ Auto-Blend is enabled.
 */
object SwaaraCrossfadeEngine {
    private var fadeJob: Job? = null
    private var fadeInJob: Job? = null
    private var isFadingOut = false
    private var isFadingIn = false

    fun startCrossfadeMonitor(scope: CoroutineScope, player: Player) {
        fadeJob?.cancel()
        fadeJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val crossfadeSeconds = PlayerPreferences.crossfadeDurationSeconds
                val djEnabled = PlayerPreferences.djAutoBlendEnabled
                val baseSpeed = PlayerPreferences.speed.coerceAtLeast(0.01f)
                if (crossfadeSeconds <= 0 || !player.isPlaying || isFadingIn) {
                    if (!isFadingIn && crossfadeSeconds <= 0) {
                        if (player.volume < 1.0f) player.volume = 1.0f
                        SwaaraAudioEngine.clearTransientTransitionEq()
                    }
                    delay(500)
                    continue
                }

                val duration = player.duration
                val currentPosition = player.currentPosition

                if (duration > 0 && currentPosition > 0) {
                    val remainingMs = duration - currentPosition
                    val requestedFadeMs = crossfadeSeconds * 1000L
                    // Never consume more than 40% of a short track/jingle with a fade-out.
                    val fadeDurationMs = minOf(requestedFadeMs, (duration * 0.40f).toLong().coerceAtLeast(1000L))

                    if (remainingMs in 1..fadeDurationMs) {
                        isFadingOut = true
                        val frame = computeDjBlendFrame(
                            remainingMs = remainingMs,
                            fadeDurationMs = fadeDurationMs,
                            baseSpeed = baseSpeed,
                            djEnabled = djEnabled && PlayerPreferences.djAutoBlendPresetBlend
                        )
                        player.volume = frame.volume
                        if (djEnabled) {
                            SwaaraAudioEngine.setTransientTransitionEq(frame.lowCutDb)
                            if (PlayerPreferences.djAutoBlendPresetBlend) {
                                player.setPlaybackSpeed(frame.playbackSpeed)
                            }
                        }
                        delay(60)
                        continue
                    } else if (remainingMs > fadeDurationMs && isFadingOut) {
                        // User seeked backwards or interrupted transition
                        isFadingOut = false
                        player.volume = 1.0f
                        player.setPlaybackSpeed(baseSpeed)
                        SwaaraAudioEngine.clearTransientTransitionEq()
                    }
                }

                delay(250)
            }
        }
    }

    /**
     * Invoked when ExoPlayer transitions to a new media item.
     * Clears outgoing sub-bass ducking and smoothly ramps volume + baseline tempo.
     */
    fun onTrackTransition(scope: CoroutineScope, player: Player) {
        fadeInJob?.cancel()
        fadeInJob = null
        val crossfadeSeconds = PlayerPreferences.crossfadeDurationSeconds
        val djEnabled = PlayerPreferences.djAutoBlendEnabled
        val baseSpeed = PlayerPreferences.speed.coerceAtLeast(0.01f)
        SwaaraAudioEngine.clearTransientTransitionEq()

        if (crossfadeSeconds <= 0) {
            isFadingOut = false
            isFadingIn = false
            player.volume = 1.0f
            player.setPlaybackSpeed(baseSpeed)
            return
        }

        isFadingOut = false
        isFadingIn = true
        player.volume = if (djEnabled) 0.10f else 0.05f

        fadeInJob = scope.launch(Dispatchers.Main) {
            try {
                val fadeInDurationMs = (crossfadeSeconds * 420L).coerceIn(500L, 2800L)
                val steps = 25
                val stepDelay = fadeInDurationMs / steps
                val entrySpeed = if (djEnabled && PlayerPreferences.djAutoBlendPresetBlend) {
                    (baseSpeed * 1.035f).coerceIn(0.50f, 2.00f)
                } else {
                    baseSpeed
                }

                for (step in 1..steps) {
                    if (!isActive || !player.playWhenReady) break
                    val t = step.toFloat() / steps
                    val targetVolume = (t.coerceIn(0.05f, 1.0f)).pow(1.2f)
                    player.volume = targetVolume
                    if (djEnabled && PlayerPreferences.djAutoBlendPresetBlend) {
                        val blendedSpeed = entrySpeed + (baseSpeed - entrySpeed) * t
                        player.setPlaybackSpeed(blendedSpeed.coerceIn(0.50f, 2.00f))
                    }
                    delay(stepDelay)
                }
                player.volume = 1.0f
                player.setPlaybackSpeed(baseSpeed)
                SwaaraAudioEngine.clearTransientTransitionEq()
            } finally {
                isFadingIn = false
            }
        }
    }

    fun stop() {
        fadeJob?.cancel()
        fadeJob = null
        fadeInJob?.cancel()
        fadeInJob = null
        isFadingOut = false
        isFadingIn = false
        SwaaraAudioEngine.clearTransientTransitionEq()
    }

    internal fun computeDjBlendFrame(
        remainingMs: Long,
        fadeDurationMs: Long,
        baseSpeed: Float,
        djEnabled: Boolean
    ): DjBlendFrame {
        val safeDuration = fadeDurationMs.coerceAtLeast(1L)
        val fraction = (remainingMs.toFloat() / safeDuration.toFloat()).coerceIn(0.02f, 1.0f)
        val volume = fraction.pow(1.4f)
        if (!djEnabled) {
            return DjBlendFrame(volume = volume, lowCutDb = 0f, playbackSpeed = baseSpeed)
        }
        val progress = (1.0f - fraction).coerceIn(0f, 1f)
        val lowCutDb = -6.5f * progress
        val tempoNudge = if (progress > 0.35f) {
            val tempoFraction = ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f)
            1.0f + 0.035f * tempoFraction
        } else {
            1.0f
        }
        val playbackSpeed = (baseSpeed * tempoNudge).coerceIn(0.50f, 2.00f)
        return DjBlendFrame(volume = volume, lowCutDb = lowCutDb, playbackSpeed = playbackSpeed)
    }
}
