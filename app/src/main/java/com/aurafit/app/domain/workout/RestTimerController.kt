package com.aurafit.app.domain.workout

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RestTimerState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 90,
    val finishedTick: Long = 0L
)

class RestTimerController(
    private val scope: CoroutineScope,
    private val onFinished: () -> Unit = {}
) {
    private val _state = MutableStateFlow(RestTimerState())
    val state: StateFlow<RestTimerState> = _state.asStateFlow()

    private var job: Job? = null

    fun start(seconds: Int) {
        if (seconds <= 0) {
            skip()
            return
        }
        job?.cancel()
        _state.value = RestTimerState(
            isActive = true,
            isPaused = false,
            remainingSeconds = seconds,
            totalSeconds = seconds,
            finishedTick = _state.value.finishedTick
        )
        launchTicker()
    }

    fun pause() {
        if (!_state.value.isActive || _state.value.isPaused) return
        job?.cancel()
        _state.value = _state.value.copy(isPaused = true)
    }

    fun resume() {
        if (!_state.value.isActive || !_state.value.isPaused) return
        _state.value = _state.value.copy(isPaused = false)
        launchTicker()
    }

    fun adjustSeconds(delta: Int) {
        val current = _state.value
        if (!current.isActive) return
        val next = (current.remainingSeconds + delta).coerceIn(0, 600)
        val nextTotal = maxOf(current.totalSeconds, next)
        if (next == 0) {
            finishNow()
        } else {
            _state.value = current.copy(remainingSeconds = next, totalSeconds = nextTotal)
        }
    }

    fun skip() {
        job?.cancel()
        _state.value = RestTimerState(finishedTick = _state.value.finishedTick)
    }

    private fun launchTicker() {
        job?.cancel()
        job = scope.launch {
            while (_state.value.isActive && !_state.value.isPaused && _state.value.remainingSeconds > 0) {
                delay(1000L)
                val next = _state.value.remainingSeconds - 1
                if (next <= 0) {
                    finishNow()
                } else {
                    _state.value = _state.value.copy(remainingSeconds = next)
                }
            }
        }
    }

    private fun finishNow() {
        job?.cancel()
        _state.value = RestTimerState(
            isActive = false,
            isPaused = false,
            remainingSeconds = 0,
            totalSeconds = _state.value.totalSeconds,
            finishedTick = _state.value.finishedTick + 1
        )
        onFinished()
    }
}
