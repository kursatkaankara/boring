package com.kursatkaankara.boring.domain

/**
 * Tracks whether the current visible session of the clock screen has already been counted as
 * dismissed, preventing double counting and ignoring screen-off or Settings navigation.
 */
class DismissSessionTracker(
    initialHasCounted: Boolean = false,
) {
    var hasCountedCurrentSession: Boolean = initialHasCounted
        private set

    var isNavigatingToSettings: Boolean = false
        private set

    fun onOpenSettings() {
        isNavigatingToSettings = true
    }

    fun onResume() {
        isNavigatingToSettings = false
    }

    fun onNewSession() {
        hasCountedCurrentSession = false
        isNavigatingToSettings = false
    }

    fun tryCountExplicitDismiss(): Boolean {
        if (hasCountedCurrentSession) return false
        hasCountedCurrentSession = true
        return true
    }

    fun tryCountUserLeave(isScreenInteractive: Boolean): Boolean {
        if (hasCountedCurrentSession || isNavigatingToSettings || !isScreenInteractive) {
            return false
        }
        hasCountedCurrentSession = true
        return true
    }
}
