package com.smartwatch.app.camera

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Selfie-stick style shutter for the SYSTEM camera.
 *
 * Strategy (in order):
 *  1. Inject VOLUME_DOWN via InputManager (hidden API — works on many OEMs;
 *     matches physical volume-as-shutter behaviour).
 *  2. Accessibility: find and click the shutter / capture control.
 *
 * User must enable this service once in Settings → Accessibility.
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

    @SuppressLint("SoonBlockedPrivateApi", "PrivateApi", "DiscouragedPrivateApi")
    private fun injectVolumeDown(): Boolean {
        return try {
            val clazz = Class.forName("android.hardware.input.InputManager")
            val getInstance = clazz.getMethod("getInstance")
            val im = getInstance.invoke(null)
            val inject = clazz.getMethod(
                "injectInputEvent",
                android.view.InputEvent::class.java,
                Int::class.javaPrimitiveType,
            )
            val down = KeyEvent(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(),
                KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN, 0)
            val up = KeyEvent(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(),
                KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_DOWN, 0)
            // MODE_ASYNC = 0
            val ok1 = inject.invoke(im, down, 0) as Boolean
            val ok2 = inject.invoke(im, up, 0) as Boolean
            ok1 && ok2
        } catch (_: Throwable) {
            false
        }
    }

    private fun clickShutter(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        val label = buildString {
            node.contentDescription?.let { append(it).append(' ') }
            node.text?.let { append(it).append(' ') }
            node.viewIdResourceName?.let { append(it) }
        }.lowercase()
        val hit = label.contains("shutter") ||
            label.contains("take photo") ||
            label.contains("take picture") ||
            label.contains("capture") ||
            label.contains("拍照") ||
            label.contains("快门") ||
            label.contains("btn_shutter") ||
            label.contains("camera_shutter")
        if (hit && node.isClickable) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        if (hit) {
            // walk up for clickable parent
            var p = node.parent
            while (p != null) {
                if (p.isClickable) return p.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                p = p.parent
            }
        }
        for (i in 0 until node.childCount) {
            if (clickShutter(node.getChild(i))) return true
        }
        return false
    }

    private fun clickShutterInTree(): Boolean {
        val root = rootInActiveWindow ?: return false
        return clickShutter(root)
    }

    companion object {
        @Volatile
        private var instance: CameraShutterService? = null

        val isActive: Boolean get() = instance != null

        /** Fire one shutter press into the focused app. Returns true if injected. */
        fun injectShutter(): Boolean {
            val svc = instance ?: return false
            return try {
                if (svc.injectVolumeDown()) true
                else svc.clickShutterInTree()
            } catch (_: Exception) {
                false
            }
        }
    }
}
