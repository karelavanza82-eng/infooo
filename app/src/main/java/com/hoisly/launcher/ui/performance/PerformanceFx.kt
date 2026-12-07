package com.hoisly.launcher.ui.performance

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide channel of the Performance mode switch-on effect. The launcher, the settings and
 * the status bar overlay (an accessibility window) all live in one process, so they share it:
 * the screen hosts play the shockwave on [play], the status bar overlay follows [statusBarHidden].
 */
object PerformanceFx {
    private val _plays = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val _statusBarHidden = MutableStateFlow(false)

    /** Emits once each time Performance mode is switched on. */
    val plays: SharedFlow<Unit> = _plays.asSharedFlow()

    /** True while the shockwave runs: the status bar is out of the way and slides back afterwards. */
    val statusBarHidden: StateFlow<Boolean> = _statusBarHidden.asStateFlow()

    fun play() {
        _plays.tryEmit(Unit)
    }

    internal fun setStatusBarHidden(hidden: Boolean) {
        _statusBarHidden.value = hidden
    }
}
