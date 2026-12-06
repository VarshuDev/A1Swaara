package com.varshudev.a1swaara.player

import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Sovereign Loop Counter & A-B Hook Window Engine for A1 Swaara.
 * Handles exact song repeat counts (e.g. 1x..10x) AND 15s/30s A-B Hook looping.
 */
object SwaaraLoopCounter {
    private val _targetCount = MutableStateFlow(0)
    val targetCount: StateFlow<Int> = _targetCount.asStateFlow()

    private val _remainingCount = MutableStateFlow(0)
    val remainingCount: StateFlow<Int> = _remainingCount.asStateFlow()

    private val _abStartMs = MutableStateFlow<Long?>(null)
    val abStartMs: StateFlow<Long?> = _abStartMs.asStateFlow()

    private val _abEndMs = MutableStateFlow<Long?>(null)
    val abEndMs: StateFlow<Long?> = _abEndMs.asStateFlow()

    private val _abLoopActive = MutableStateFlow(false)
    val abLoopActive: StateFlow<Boolean> = _abLoopActive.asStateFlow()

    private var hookMonitorJob: Job? = null

    val isActive: Boolean
        get() = _targetCount.value > 0

    fun setLoopCount(count: Int, player: Player?) {
        if (count <= 0) {
            clear(player)
        } else {
            _targetCount.value = count
            _remainingCount.value = count
            player?.repeatMode = Player.REPEAT_MODE_ONE
        }
    }

    fun clear(player: Player? = null) {
        _targetCount.value = 0
        _remainingCount.value = 0
        if (player != null && player.repeatMode == Player.REPEAT_MODE_ONE) {
            player.repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    fun onRepeatCycle(player: Player?) {
        if (_targetCount.value > 0) {
            val next = _remainingCount.value - 1
            if (next <= 0) {
                clear(player)
            } else {
                _remainingCount.value = next
            }
        }
    }

    fun clampHookWindow(
        startMs: Long,
        windowMs: Long,
        totalDurationMs: Long
    ): Pair<Long, Long> {
        val safeWindow = windowMs.coerceAtLeast(1000L)
        if (totalDurationMs <= 0L) {
            val s = startMs.coerceAtLeast(0L)
            return s to (s + safeWindow)
        }
        val cappedWindow = safeWindow.coerceAtMost(totalDurationMs)
        val maxStart = (totalDurationMs - cappedWindow).coerceAtLeast(0L)
        val clampedStart = startMs.coerceIn(0L, maxStart)
        return clampedStart to (clampedStart + cappedWindow)
    }

    fun setHookWindow(
        startMs: Long,
        endMs: Long,
        totalDurationMs: Long = Long.MAX_VALUE,
        player: Player? = null
    ) {
        val (clampedStart, clampedEnd) = if (totalDurationMs in 1L until Long.MAX_VALUE) {
            clampHookWindow(startMs, (endMs - startMs).coerceAtLeast(1000L), totalDurationMs)
        } else {
            val s = startMs.coerceAtLeast(0L)
            s to endMs.coerceAtLeast(s + 1000L)
        }
        _abStartMs.value = clampedStart
        _abEndMs.value = clampedEnd
        _abLoopActive.value = true

        if (player != null) {
            runCatching {
                val pos = player.currentPosition
                if (pos < clampedStart || pos >= clampedEnd) {
                    player.seekTo(clampedStart)
                }
                if (!player.isPlaying) {
                    player.play()
                }
            }
        }
    }

    fun clearHookWindow() {
        _abLoopActive.value = false
        _abStartMs.value = null
        _abEndMs.value = null
    }

    /** Runs on Dispatchers.Main so all ExoPlayer property reads and seeks stay on the main thread. */
    fun startHookMonitor(scope: CoroutineScope, player: Player) {
        hookMonitorJob?.cancel()
        hookMonitorJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val active = _abLoopActive.value
                val start = _abStartMs.value
                val end = _abEndMs.value
                if (active && start != null && end != null && end > start && player.isPlaying) {
                    if (player.currentPosition >= end) {
                        player.seekTo(start)
                    }
                    delay(150L)
                } else {
                    delay(350L)
                }
            }
        }
    }

    fun stopHookMonitor() {
        hookMonitorJob?.cancel()
        hookMonitorJob = null
    }
}
