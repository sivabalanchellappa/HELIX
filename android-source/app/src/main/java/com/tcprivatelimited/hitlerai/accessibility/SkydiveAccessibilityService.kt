package com.tcprivatelimited.hitlerai.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

/**
 * Optional, user-enabled accessibility bridge for explicit Skydive commands.
 * It never runs commands from camera frames by itself; the app must request each action.
 */
class SkydiveAccessibilityService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())

    override fun onServiceConnected() { super.onServiceConnected(); active = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onDestroy() { if (active === this) active = null; super.onDestroy() }

    fun perform(action: String, x: Float = .5f, y: Float = .5f, endX: Float = x, endY: Float = y): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post { perform(action, x, y, endX, endY) }
            return true
        }
        return when (action) {
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "notifications" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            "quick_settings" -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            "lock_screen" -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) else false
            "tap", "swipe" -> dispatchTouch(action, x, y, endX, endY)
            "tap_center" -> dispatchTouch("tap", .5f, .5f, .5f, .5f)
            "swipe_up" -> dispatchTouch("swipe", .5f, .82f, .5f, .18f)
            "swipe_down" -> dispatchTouch("swipe", .5f, .18f, .5f, .82f)
            "swipe_left" -> dispatchTouch("swipe", .82f, .5f, .18f, .5f)
            "swipe_right" -> dispatchTouch("swipe", .18f, .5f, .82f, .5f)
            "scroll_up" -> rootInActiveWindow?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) ?: false
            "scroll_down" -> rootInActiveWindow?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) ?: false
            else -> false
        }
    }

    private fun dispatchTouch(action: String, x: Float, y: Float, endX: Float, endY: Float): Boolean {
        val metrics = resources.displayMetrics
        val sx = (x.coerceIn(0f, 1f) * metrics.widthPixels)
        val sy = (y.coerceIn(0f, 1f) * metrics.heightPixels)
        val ex = (endX.coerceIn(0f, 1f) * metrics.widthPixels)
        val ey = (endY.coerceIn(0f, 1f) * metrics.heightPixels)
        val path = Path().apply { moveTo(sx, sy); if (action == "swipe") lineTo(ex, ey) }
        val duration = if (action == "tap") 90L else 380L
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, duration)).build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile private var active: SkydiveAccessibilityService? = null
        fun isEnabledAndConnected() = active != null
        fun execute(action: String, x: Float = .5f, y: Float = .5f, endX: Float = x, endY: Float = y): Boolean =
            active?.perform(action, x, y, endX, endY) ?: false
    }
}
