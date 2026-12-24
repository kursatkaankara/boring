package com.kursatkaankara.boring.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockLaunchPolicyTest {

    @Test
    fun launchesOncePerUnlockCycleAndResetsAfterScreenOff() {
        val policy = UnlockLaunchPolicy(debounceMs = 500L)

        // Screen wakes while locked -> wait for unlock
        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.SCREEN_ON,
                isAutoOpenEnabled = true,
                isKeyguardLocked = true,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 1_000L,
            ),
        )

        // User unlocks -> should launch
        assertTrue(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 2_000L,
            ),
        )

        // Duplicate USER_PRESENT before screen off -> must not relaunch
        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 5_000L,
            ),
        )

        // Screen turns off -> resets state
        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.SCREEN_OFF,
                isAutoOpenEnabled = true,
                isKeyguardLocked = true,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 6_000L,
            ),
        )

        // Next unlock -> should launch again
        assertTrue(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 7_000L,
            ),
        )
    }

    @Test
    fun launchesOnScreenOnWhenDeviceHasNoLockScreen() {
        val policy = UnlockLaunchPolicy(debounceMs = 500L)

        assertTrue(
            policy.shouldLaunch(
                event = ScreenEvent.SCREEN_ON,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 1_000L,
            ),
        )
    }

    @Test
    fun doesNotLaunchWhenDisabledOrMissingOverlayOrInCall() {
        val policy = UnlockLaunchPolicy(debounceMs = 500L)

        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = false,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 1_000L,
            ),
        )

        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = false,
                nowElapsedMs = 2_000L,
            ),
        )

        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = true,
                canDrawOverlays = true,
                nowElapsedMs = 3_000L,
            ),
        )
    }
}
