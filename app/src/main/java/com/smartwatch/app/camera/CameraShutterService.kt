package com.smartwatch.app.camera

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Selfie-stick style shutter: injects VOLUME_DOWN into the focused app
 * (stock camera maps volume → shutter). User must enable this service once
 * in Settings → Accessibility.
 */
class CameraShutterService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        private var instance: CameraShutterService? = null

        val isActive: Boolean get() = instance != null

        /** Inject volume-down press+release. Returns false if service not enabled. */
        fun injectShutter(): Boolean {
            val svc = instance ?: return false
            return try {
                val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN)
                val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_DOWN)
                val okDown = svc.dispatchKeyEvent(down)
                val okUp = svc.dispatchKeyEvent(up)
                okDown && okUp
            } catch (_: Exception) {
                false
            }
        }
    }
}
