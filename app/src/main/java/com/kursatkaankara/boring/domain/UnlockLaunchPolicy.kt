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
    private var lastLaunchElapsedMs = -DEFAULT_DEBOUNCE_MS

    @Synchronized
    fun shouldLaunch(
        event: ScreenEvent,
        isAutoOpenEnabled: Boolean,
        isKeyguardLocked: Boolean,
        isCallActive: Boolean,
        canDrawOverlays: Boolean,
        nowElapsedMs: Long,
    ): Boolean {
        if (event == ScreenEvent.SCREEN_OFF) {
            launchedForCurrentWake = false
            return false
        }

        if (!isAutoOpenEnabled || !canDrawOverlays || isCallActive) {
            return false
        }

        if (event == ScreenEvent.SCREEN_ON && isKeyguardLocked) {
            // Wait for ACTION_USER_PRESENT once the user unlocks the keyguard.
            return false
        }

        if (launchedForCurrentWake) {
            return false
        }

        if (nowElapsedMs - lastLaunchElapsedMs < debounceMs) {
            return false
        }

        launchedForCurrentWake = true
        lastLaunchElapsedMs = nowElapsedMs
        return true
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 500L
    }
}
