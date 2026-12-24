package com.kursatkaankara.boring.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DismissSessionTrackerTest {

    @Test
    fun explicitDismissCountsOnceAndPreventsDoubleCountOnLeave() {
        val tracker = DismissSessionTracker()

        assertTrue(tracker.tryCountExplicitDismiss())
        assertFalse(tracker.tryCountExplicitDismiss())
        assertFalse(tracker.tryCountUserLeave(isScreenInteractive = true))
    }

    @Test
    fun navigatingToSettingsDoesNotCountAsDismissing() {
        val tracker = DismissSessionTracker()

        tracker.onOpenSettings()
        assertFalse(tracker.tryCountUserLeave(isScreenInteractive = true))

        // Returning from Settings allows counting when user actually closes later
        tracker.onResume()
        assertTrue(tracker.tryCountExplicitDismiss())
    }

    @Test
    fun lockingScreenDoesNotCountAsDismissing() {
        val tracker = DismissSessionTracker()

        assertFalse(tracker.tryCountUserLeave(isScreenInteractive = false))
        assertFalse(tracker.hasCountedCurrentSession)
    }

    @Test
    fun leavingToHomeWhileScreenIsOnCountsOnceAndResetsOnNewSession() {
        val tracker = DismissSessionTracker()

        assertTrue(tracker.tryCountUserLeave(isScreenInteractive = true))
        assertFalse(tracker.tryCountUserLeave(isScreenInteractive = true))

        tracker.onNewSession()
        assertTrue(tracker.tryCountUserLeave(isScreenInteractive = true))
    }
}
