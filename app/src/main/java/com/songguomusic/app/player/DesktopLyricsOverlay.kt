package com.songguomusic.app.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.songguomusic.app.data.prefs.DesktopLyricsStyle

/** Draggable transparent desktop lyric owned by the playback service. */
internal class DesktopLyricsOverlay(
    private val context: Context,
    private val onMoved: (Int, Int) -> Unit,
) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density
    private var desktop: LinearLayout? = null
    private var main: TextView? = null
    private var second: TextView? = null
    private var desktopLayout: WindowManager.LayoutParams? = null
    private fun px(dp: Int) = (dp * density).toInt()

    @SuppressLint("ClickableViewAccessibility")
    fun showDesktop(line: String, secondary: String?, style: DesktopLyricsStyle) {
        if (line.isBlank() || !Settings.canDrawOverlays(context)) { hideDesktop(); return }
        main?.apply { text = line; textSize = style.fontSizeSp; setTextColor(style.textColor.toInt()) }
        second?.apply {
            text = secondary.orEmpty(); textSize = style.fontSizeSp * .68f
            visibility = if (!style.showSecondary || secondary.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        if (desktop != null) {
            val layout = desktopLayout
            if (layout != null && (layout.x != px(style.xDp) || layout.y != px(style.yDp))) {
                layout.x = px(style.xDp); layout.y = px(style.yDp)
                try { windows.updateViewLayout(desktop, layout) } catch (_: IllegalArgumentException) { }
            }
        }
        if (desktop != null) return
        val first = TextView(context).apply {
            text = line; textSize = style.fontSizeSp; setTextColor(style.textColor.toInt()); gravity = Gravity.CENTER
            maxWidth = context.resources.displayMetrics.widthPixels - px(40)
            setShadowLayer(3f * density, 0f, density, Color.BLACK)
        }
        val following = TextView(context).apply {
            text = secondary.orEmpty(); textSize = style.fontSizeSp * .68f
            setTextColor(style.textColor.toInt()); alpha = .8f; gravity = Gravity.CENTER
            maxWidth = context.resources.displayMetrics.widthPixels - px(40)
            visibility = if (!style.showSecondary || secondary.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        val view = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(px(8), px(6), px(8), px(6)); background = null
            addView(first); addView(following)
        }
        val layout = params(Gravity.TOP or Gravity.START, px(style.yDp)).apply {
            x = px(style.xDp)
        }
        var lastX = 0f
        var lastY = 0f
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lastX = event.rawX; lastY = event.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    layout.x = (layout.x + (event.rawX - lastX).toInt())
                        .coerceIn(0, (context.resources.displayMetrics.widthPixels - view.width).coerceAtLeast(0))
                    layout.y = (layout.y + (event.rawY - lastY).toInt())
                        .coerceIn(0, (context.resources.displayMetrics.heightPixels - view.height).coerceAtLeast(0))
                    lastX = event.rawX; lastY = event.rawY
                    try { windows.updateViewLayout(view, layout) } catch (_: IllegalArgumentException) { }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    onMoved((layout.x / density).toInt(), (layout.y / density).toInt())
                    view.performClick(); true
                }
                else -> false
            }
        }
        try {
            windows.addView(view, layout); desktop = view; main = first; second = following
            desktopLayout = layout
        }
        catch (error: Exception) { Log.w("SongLyricsOverlay", "Desktop lyric unavailable", error) }
    }

    private fun params(gravityValue: Int, yValue: Int) = WindowManager.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = gravityValue; y = yValue }

    fun hideDesktop() {
        desktop?.let { try { windows.removeView(it) } catch (_: IllegalArgumentException) { } }
        desktop = null; main = null; second = null; desktopLayout = null
    }
    fun hide() { hideDesktop() }
}
