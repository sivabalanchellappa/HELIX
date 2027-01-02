package com.tcprivatelimited.hitlerai.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Color
import android.graphics.Typeface
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

/**
 * Optional, user-enabled accessibility bridge for explicit Mobius commands.
 * It never runs commands from camera frames by itself; the app must request each action.
 */
class MobiusAccessibilityService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var mobiusOrb: MobiusOrbView? = null
    private var orbParams: WindowManager.LayoutParams? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
        showFloatingOrb()
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onDestroy() {
        removeFloatingOrb()
        if (active === this) active = null
        super.onDestroy()
    }

    /**
     * A small, draggable system-wide entry point. It uses Android's accessibility-overlay
     * window type, so no separate "draw over other apps" permission is requested.
     * Tap returns the user to HELIX; it does not perform actions in the foreground app.
     */
    private fun showFloatingOrb() {
        if (mobiusOrb != null) return
        val manager = getSystemService(WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val size = (62 * density).toInt()
        val view = MobiusOrbView(this) {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (launch != null) startActivity(launch)
        }
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.BOTTOM
            x = (12 * density).toInt()
            y = (150 * density).toInt()
        }
        view.setOnTouchListener(object : View.OnTouchListener {
            private var downX = 0f
            private var downY = 0f
            private var startX = 0
            private var startY = 0
            private var dragged = false
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX; downY = event.rawY
                        startX = params.x; startY = params.y; dragged = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downX).toInt()
                        val dy = (event.rawY - downY).toInt()
                        if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > 8) dragged = true
                        if (dragged) {
                            params.x = (startX - dx).coerceAtLeast(0)
                            params.y = (startY - dy).coerceAtLeast(0)
                            manager.updateViewLayout(view, params)
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!dragged) view.openHelix()
                        return true
                    }
                }
                return true
            }
        })
        try {
            manager.addView(view, params)
            windowManager = manager
            mobiusOrb = view
            orbParams = params
        } catch (_: RuntimeException) {
            // Android can revoke the service window during lifecycle transitions.
        }
    }

    private fun removeFloatingOrb() {
        val view = mobiusOrb ?: return
        try { windowManager?.removeView(view) } catch (_: RuntimeException) { }
        mobiusOrb = null
        orbParams = null
        windowManager = null
    }

    private class MobiusOrbView(context: Context, private val onOpen: () -> Unit) : View(context) {
        private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
        private val core = Paint(Paint.ANTI_ALIAS_FLAG)
        private val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = 24f * resources.displayMetrics.density
        }
        init { contentDescription = "Open HELIX Mobius assistant"; isClickable = true }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f; val cy = height / 2f
            val radius = width * .43f
            halo.shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(0x995FE8FF.toInt(), 0x555A8BFF, 0x223D1C72, Color.TRANSPARENT),
                floatArrayOf(0f, .48f, .78f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius, halo)
            halo.shader = null
            core.color = 0xEE101A2C.toInt()
            core.style = Paint.Style.FILL
            canvas.drawCircle(cx, cy, width * .29f, core)
            core.color = 0xFF79E8F2.toInt()
            core.style = Paint.Style.STROKE
            core.strokeWidth = 2.2f * resources.displayMetrics.density
            canvas.drawCircle(cx, cy, width * .29f, core)
            canvas.drawText("M", cx, cy + mark.textSize * .34f, mark)
        }
        fun openHelix() = onOpen()
    }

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
        @Volatile private var active: MobiusAccessibilityService? = null
        fun isEnabledAndConnected() = active != null
        fun execute(action: String, x: Float = .5f, y: Float = .5f, endX: Float = x, endY: Float = y): Boolean =
            active?.perform(action, x, y, endX, endY) ?: false
    }
}
