package com.songguomusic.app.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/** Compact top lyric and draggable desktop lyric owned by the playback service. */
internal class DesktopLyricsOverlay(private val context: Context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density
    private var top: TextView? = null
    private var desktop: LinearLayout? = null
    private var main: TextView? = null
    private var second: TextView? = null
    private fun px(dp: Int) = (dp * density).toInt()

    fun showTop(line: String) {
        if (line.isBlank() || !Settings.canDrawOverlays(context)) { hideTop(); return }
        top?.let { it.text = line; return }
        val view = TextView(context).apply {
            text = line
            textSize = 13f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(px(14), px(7), px(14), px(7))
            background = rounded(0xE9B82434.toInt())
        }
        val layout = params(Gravity.TOP or Gravity.CENTER_HORIZONTAL, px(4)).apply {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            width = context.resources.displayMetrics.widthPixels - px(48)
        }
        try { windows.addView(view, layout); top = view }
        catch (error: Exception) { Log.w("SongLyricsOverlay", "Top lyric unavailable", error) }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showDesktop(line: String, secondary: String?) {
        if (line.isBlank() || !Settings.canDrawOverlays(context)) { hideDesktop(); return }
        main?.text = line
        second?.apply { text = secondary.orEmpty(); visibility = if (secondary.isNullOrBlank()) View.GONE else View.VISIBLE }
        if (desktop != null) return
        val first = TextView(context).apply {
            text = line; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setShadowLayer(3f * density, 0f, density, Color.BLACK)
        }
        val following = TextView(context).apply {
            text = secondary.orEmpty(); textSize = 14f; setTextColor(0xFFFFCDD2.toInt()); gravity = Gravity.CENTER
            visibility = if (secondary.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        val view = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(px(20), px(10), px(20), px(10)); background = rounded(0xDC16151C.toInt())
            addView(first); addView(following)
        }
        val layout = params(Gravity.TOP or Gravity.CENTER_HORIZONTAL, px(115)).apply {
            width = context.resources.displayMetrics.widthPixels - px(40)
        }
        var lastX = 0f
        var lastY = 0f
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lastX = event.rawX; lastY = event.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    layout.x += (event.rawX - lastX).toInt(); layout.y += (event.rawY - lastY).toInt()
                    lastX = event.rawX; lastY = event.rawY
                    try { windows.updateViewLayout(view, layout) } catch (_: IllegalArgumentException) { }
                    true
                }
                MotionEvent.ACTION_UP -> { view.performClick(); true }
                else -> false
            }
        }
        try { windows.addView(view, layout); desktop = view; main = first; second = following }
        catch (error: Exception) { Log.w("SongLyricsOverlay", "Desktop lyric unavailable", error) }
    }

    private fun rounded(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = px(18).toFloat() }
    private fun params(gravityValue: Int, yValue: Int) = WindowManager.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = gravityValue; y = yValue }

    fun hideTop() { top?.let { try { windows.removeView(it) } catch (_: IllegalArgumentException) { } }; top = null }
    fun hideDesktop() {
        desktop?.let { try { windows.removeView(it) } catch (_: IllegalArgumentException) { } }
        desktop = null; main = null; second = null
    }
    fun hide() { hideTop(); hideDesktop() }
}
