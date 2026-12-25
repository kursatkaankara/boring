package com.kursatkaankara.boring.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockLaunchPolicyTest {

    @Test
    fun launchesOncePerUnlockCycleAndResetsAfterScreenOff() {
        val policy = UnlockLaunchPolicy(debounceMs = 1_500L)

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

        // Duplicate USER_PRESENT burst within debounceMs -> must not relaunch
        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 3_000L,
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
                nowElapsedMs = 3_200L,
            ),
        )

        // Next unlock -> should launch again even shortly after previous launch
        assertTrue(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 3_300L,
            ),
        )
    }

    @Test
    fun quickLockAndUnlockWithinDebounceStillLaunches() {
        val policy = UnlockLaunchPolicy(debounceMs = 1_500L)

        assertTrue(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 5_000L,
            ),
        )

        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.SCREEN_OFF,
                isAutoOpenEnabled = true,
                isKeyguardLocked = true,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 5_200L,
            ),
        )

        assertTrue(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 5_400L,
            ),
        )
    }

    @Test
    fun userPresentAfterDebounceWithoutScreenOffRecoversAndLaunches() {
        val policy = UnlockLaunchPolicy(debounceMs = 1_500L)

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

        // AOD quirk: SCREEN_OFF missed, overlay was dismissed, new USER_PRESENT arrives after debounce
        assertTrue(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 4_000L,
                isOverlayShowing = false,
            ),
        )
    }

    @Test
    fun doesNotLaunchWhenOverlayIsAlreadyShowing() {
        val policy = UnlockLaunchPolicy(debounceMs = 1_500L)

        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.USER_PRESENT,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 2_000L,
                isOverlayShowing = true,
            ),
        )

        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.SCREEN_ON,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 5_000L,
                isOverlayShowing = true,
            ),
        )
    }

    @Test
    fun launchesOnScreenOnWhenDeviceHasNoLockScreen() {
        val policy = UnlockLaunchPolicy(debounceMs = 1_500L)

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

        // Subsequent SCREEN_ON without SCREEN_OFF is still suppressed
        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.SCREEN_ON,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 5_000L,
            ),
        )
    }

    @Test
    fun quickScreenOffAndOnWithinDebounceStillLaunchesWithoutKeyguard() {
        val policy = UnlockLaunchPolicy(debounceMs = 1_500L)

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

        assertFalse(
            policy.shouldLaunch(
                event = ScreenEvent.SCREEN_OFF,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 1_400L,
            ),
        )

        // Still inside the lock grace period, so no USER_PRESENT will follow this SCREEN_ON
        assertTrue(
            policy.shouldLaunch(
                event = ScreenEvent.SCREEN_ON,
                isAutoOpenEnabled = true,
                isKeyguardLocked = false,
                isCallActive = false,
                canDrawOverlays = true,
                nowElapsedMs = 1_900L,
            ),
        )
    }

    @Test
    fun doesNotLaunchWhenDisabledOrMissingOverlayOrInCall() {
        val policy = UnlockLaunchPolicy(debounceMs = 1_500L)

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
