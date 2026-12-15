package com.rmx1971.fpgesture.engine

import com.rmx1971.fpgesture.data.ActionType
import com.rmx1971.fpgesture.data.AppOverrideRule
import com.rmx1971.fpgesture.data.DeviceContext
import com.rmx1971.fpgesture.data.FpGestureSettings
import com.rmx1971.fpgesture.data.GestureAction
import com.rmx1971.fpgesture.data.GestureType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContextRuleResolverTest {

    @Test
    fun resolvesUnlockedLockScreenAndScreenOffContexts() {
        val settings = FpGestureSettings()

        assertEquals(
            ActionType.TOGGLE_NOTIFICATIONS,
            ContextRuleResolver.resolveAction(settings, GestureType.DOUBLE_TAP, isInteractive = true, isKeyguardLocked = false, foregroundPackage = "com.android.launcher3")?.type,
        )
        assertEquals(
            ActionType.MEDIA_PLAY_PAUSE,
            ContextRuleResolver.resolveAction(settings, GestureType.DOUBLE_TAP, isInteractive = true, isKeyguardLocked = true, foregroundPackage = "com.spotify.music")?.type,
        )
        assertEquals(
            ActionType.TOGGLE_FLASHLIGHT,
            ContextRuleResolver.resolveAction(settings, GestureType.DOUBLE_TAP, isInteractive = false, isKeyguardLocked = true, foregroundPackage = "com.spotify.music")?.type,
        )
    }

    @Test
    fun perAppOverrideAppliesOnlyWhenUnlocked() {
        val settings = FpGestureSettings(
            appOverrides = listOf(
                AppOverrideRule(
                    packageName = "com.spotify.music",
                    appLabel = "Spotify",
                    enabled = true,
                    bindings = mapOf(GestureType.DOUBLE_TAP to GestureAction(ActionType.MEDIA_NEXT)),
                )
            )
        )

        assertEquals(
            ActionType.MEDIA_NEXT,
            ContextRuleResolver.resolveAction(settings, GestureType.DOUBLE_TAP, isInteractive = true, isKeyguardLocked = false, foregroundPackage = "com.spotify.music")?.type,
        )
        // Lock screen must not use unlocked per-app override
        assertEquals(
            ActionType.MEDIA_PLAY_PAUSE,
            ContextRuleResolver.resolveAction(settings, GestureType.DOUBLE_TAP, isInteractive = true, isKeyguardLocked = true, foregroundPackage = "com.spotify.music")?.type,
        )
    }

    @Test
    fun masterDisableReturnsNull() {
        val settings = FpGestureSettings(masterEnabled = false)
        assertNull(
            ContextRuleResolver.resolveAction(settings, GestureType.DOUBLE_TAP, isInteractive = true, isKeyguardLocked = false, foregroundPackage = null)
        )
    }
}
