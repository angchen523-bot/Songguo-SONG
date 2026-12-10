package com.songguomusic.app.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView

/** A small draggable overlay owned by the active playback service. */
internal class DesktopLyricsOverlay(private val context: Context) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var label: TextView? = null

    @SuppressLint("ClickableViewAccessibility")
    fun show(line: String) {
        if (line.isBlank() || !Settings.canDrawOverlays(context)) {
            hide()
            return
        }
        label?.let {
            it.text = line
            return
        }
        val density = context.resources.displayMetrics.density
        val view = TextView(context).apply {
            text = line
            textSize = 18f
            setTextColor(Color.WHITE)
            setShadowLayer(4f * density, 1f * density, 2f * density, Color.BLACK)
            setPadding((16 * density).toInt(), (9 * density).toInt(),
                (16 * density).toInt(), (9 * density).toInt())
            background = GradientDrawable().apply {
                setColor(0xB9000000.toInt())
                cornerRadius = 16 * density
            }
        }
        val layout = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (24 * density).toInt()
            y = (110 * density).toInt()
        }
        var lastX = 0f
        var lastY = 0f
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    layout.x += (event.rawX - lastX).toInt()
                    layout.y += (event.rawY - lastY).toInt()
                    lastX = event.rawX
                    lastY = event.rawY
                    windowManager.updateViewLayout(view, layout)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    view.performClick()
                    true
                }
                else -> false
            }
        }
        try {
            windowManager.addView(view, layout)
            label = view
        } catch (_: SecurityException) {
            // Permission can be revoked while the settings screen is open.
        } catch (_: WindowManager.BadTokenException) {
            // The window may be unavailable during service shutdown.
        }
    }

    fun hide() {
        val view = label ?: return
        label = null
        try {
            windowManager.removeView(view)
        } catch (_: IllegalArgumentException) {
            // Already detached.
        }
    }
}
