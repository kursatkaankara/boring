package com.kursatkaankara.boring.domain

enum class ScreenEvent {
    SCREEN_OFF,
    SCREEN_ON,
    USER_PRESENT,
}

/**
 * Decides whether Boring should automatically open in response to screen lock/unlock events.
 * Ensures at most one launch per wake cycle and avoids interrupting active phone calls.
 */
class UnlockLaunchPolicy(
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
) {
    private var launchedForCurrentWake = false
    private var lastLaunchElapsedMs = -debounceMs

    @Synchronized
    fun shouldLaunch(
        event: ScreenEvent,
        isAutoOpenEnabled: Boolean,
        isKeyguardLocked: Boolean,
        isCallActive: Boolean,
        canDrawOverlays: Boolean,
        nowElapsedMs: Long,
        isOverlayShowing: Boolean = false,
    ): Boolean {
        if (event == ScreenEvent.SCREEN_OFF) {
            launchedForCurrentWake = false
            return false
        }

        if (!isAutoOpenEnabled || !canDrawOverlays || isCallActive || isOverlayShowing) {
            return false
        }

        return when (event) {
            ScreenEvent.SCREEN_ON -> {
                if (isKeyguardLocked || launchedForCurrentWake) {
                    return false
                }
                if (nowElapsedMs - lastLaunchElapsedMs < debounceMs) {
                    return false
                }
                launchedForCurrentWake = true
                lastLaunchElapsedMs = nowElapsedMs
                true
            }

            ScreenEvent.USER_PRESENT -> {
                if (launchedForCurrentWake && (nowElapsedMs - lastLaunchElapsedMs < debounceMs)) {
                    return false
                }
                launchedForCurrentWake = true
                lastLaunchElapsedMs = nowElapsedMs
                true
            }

            ScreenEvent.SCREEN_OFF -> false
        }
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 1_500L
    }
}
