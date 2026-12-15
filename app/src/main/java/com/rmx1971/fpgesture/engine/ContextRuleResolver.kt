package com.rmx1971.fpgesture.engine

import com.rmx1971.fpgesture.data.ActionType
import com.rmx1971.fpgesture.data.DeviceContext
import com.rmx1971.fpgesture.data.FpGestureSettings
import com.rmx1971.fpgesture.data.GestureAction
import com.rmx1971.fpgesture.data.GestureType

object ContextRuleResolver {

    fun resolveAction(
        settings: FpGestureSettings,
        gesture: GestureType,
        isInteractive: Boolean,
        isKeyguardLocked: Boolean,
        foregroundPackage: String?,
    ): GestureAction? {
        if (!settings.masterEnabled) return null

        val context = when {
            !isInteractive -> DeviceContext.SCREEN_OFF
            isKeyguardLocked -> DeviceContext.LOCK_SCREEN
            else -> DeviceContext.UNLOCKED
        }

        if (context == DeviceContext.UNLOCKED && !foregroundPackage.isNullOrBlank()) {
            val appRule = settings.appOverrides.firstOrNull {
                it.enabled && it.packageName == foregroundPackage
            }
            val overrideAction = appRule?.bindings?.get(gesture)
            if (overrideAction != null && overrideAction.type != ActionType.NONE) {
                return overrideAction
            }
        }

        val contextAction = settings.contextBindings[context]?.get(gesture)
        return contextAction?.takeIf { it.type != ActionType.NONE }
    }
}
