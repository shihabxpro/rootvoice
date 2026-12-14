package io.github.shihabxpro.rootvoice.access

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import io.github.shihabxpro.rootvoice.actions.GlobalActions
import io.github.shihabxpro.rootvoice.actions.GlobalTarget

/**
 * Gives the assistant the three system gestures a normal app cannot perform
 * (back, home, recents) plus notification shade, quick settings and typing
 * into the focused field. Everything else works without it.
 */
class RootVoiceAccessibility : AccessibilityService(), GlobalActions {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun perform(target: GlobalTarget): Boolean {
        val action = when (target) {
            GlobalTarget.BACK -> GLOBAL_ACTION_BACK
            GlobalTarget.HOME -> GLOBAL_ACTION_HOME
            GlobalTarget.RECENTS -> GLOBAL_ACTION_RECENTS
            GlobalTarget.NOTIFICATIONS -> GLOBAL_ACTION_NOTIFICATIONS
            GlobalTarget.QUICK_SETTINGS ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    GLOBAL_ACTION_QUICK_SETTINGS
                } else {
                    GLOBAL_ACTION_NOTIFICATIONS
                }
        }
        return performGlobalAction(action)
    }

    override fun typeText(text: String): Boolean {
        val node = rootInActiveWindow
            ?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return false
        val arguments = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                text,
            )
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    companion object {
        @Volatile
        var instance: RootVoiceAccessibility? = null
            private set

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
            return manager
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
        }
    }
}
