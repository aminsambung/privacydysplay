package com.aminsambung.privacydisplay

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class PrivacyAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: PrivacyAccessibilityService? = null
        private val ignored = listOf("inputmethod", "keyboard", "honeyboard", "systemui")
    }

    override fun onServiceConnected() {
        instance = this
        PrivacyOverlayService.refresh()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        PrivacyOverlayService.refresh()
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = e.packageName?.toString() ?: return
                if (pkg == packageName || ignored.any { pkg.contains(it, true) }) return
                if (pkg != PrivacyOverlayService.currentPkg) {
                    PrivacyOverlayService.currentPkg = pkg
                    PrivacyOverlayService.sensitive = false
                }
                PrivacyOverlayService.refresh()
            }
            AccessibilityEvent.TYPE_VIEW_FOCUSED -> {
                PrivacyOverlayService.sensitive = e.isPassword
                PrivacyOverlayService.refresh()
            }
        }
    }

    override fun onInterrupt() {}
}
