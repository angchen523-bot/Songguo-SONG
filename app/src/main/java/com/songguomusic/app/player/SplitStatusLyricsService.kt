package com.songguomusic.app.player

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView

/** Draws one lyric line across the two sides of the native media island. */
internal class SplitStatusLyricsService : AccessibilityService() {
    private val windows by lazy { getSystemService(WindowManager::class.java) }
    private var left: TextView? = null
    private var right: TextView? = null
    private var rendered: String? = null
    private var availableWidth = 0

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        hideViews()
        onAvailabilityChanged?.invoke()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
        requestedLine?.let(::show)
        onAvailabilityChanged?.invoke()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        hideViews()
        if (active === this) active = null
        onAvailabilityChanged?.invoke()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        hideViews()
        if (active === this) active = null
        onAvailabilityChanged?.invoke()
        super.onDestroy()
    }

    private fun show(line: String): Boolean {
        if (line.isBlank()) { hideViews(); return false }
        if (rendered == line) return true
        if (left == null || right == null) {
            hideViews()
            val metrics = resources.displayMetrics
            val screenWidth = metrics.widthPixels
            val density = metrics.density
            // Reserve the centre for the native media island, even when the camera is smaller.
            val gap = maxOf(screenWidth * .285f, 100 * density).toInt()
            val leftX = (6 * density).toInt()
            val sideWidth = (screenWidth - gap) / 2 - leftX
            if (sideWidth < 56 * density) return false
            val rightX = screenWidth - leftX - sideWidth
            val inset = if (Build.VERSION.SDK_INT >= 30) {
                windows.currentWindowMetrics.windowInsets
                    .getInsetsIgnoringVisibility(android.view.WindowInsets.Type.statusBars()).top
            } else 0
            val barHeight = if (inset > 0) inset else (38 * density).toInt()
            val height = minOf((32 * density).toInt(), barHeight)
            val y = (barHeight - height) / 2
            val leftView = lyricView()
            val rightView = lyricView()
            availableWidth = sideWidth - leftView.paddingLeft - leftView.paddingRight
            try {
                windows.addView(leftView, layout(leftX, y, sideWidth, height))
                windows.addView(rightView, layout(rightX, y, sideWidth, height))
                left = leftView
                right = rightView
            } catch (error: Exception) {
                Log.w("SongSplitLyrics", "Status overlay unavailable", error)
                safeRemove(leftView)
                safeRemove(rightView)
                return false
            }
        }
        val firstView = left ?: return false
        val secondView = right ?: return false
        val paint = firstView.paint
        val advances = FloatArray(line.length)
        paint.getTextWidths(line, advances)
        val (first, second) = splitStatusLyric(line, advances)
        // Use the same optical size on both sides. Never run two independent marquees.
        val density = resources.displayMetrics.density
        val longest = maxOf(paint.measureText(first), paint.measureText(second), 1f)
        val sizePx = (paint.textSize * availableWidth / longest).coerceIn(8f * density, 13f * density)
        fun bind(view: TextView, value: String) {
            view.visibility = if (value.isBlank()) View.INVISIBLE else View.VISIBLE
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx)
            view.text = value
        }
        bind(firstView, first)
        bind(secondView, second)
        rendered = line
        return true
    }

    private fun lyricView() = TextView(this).apply {
        gravity = Gravity.CENTER
        includeFontPadding = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(Color.WHITE)
        setSingleLine(true)
        ellipsize = android.text.TextUtils.TruncateAt.END
        setPadding((4 * resources.displayMetrics.density).toInt(), 0,
            (4 * resources.displayMetrics.density).toInt(), 0)
        background = GradientDrawable().apply {
            setColor(0xFF090E0D.toInt())
            setStroke(1, 0x38FFFFFF)
            cornerRadius = 20f * resources.displayMetrics.density
        }
    }

    private fun layout(x: Int, y: Int, width: Int, height: Int) = WindowManager.LayoutParams(
        width, height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        if (Build.VERSION.SDK_INT >= 30) {
            setFitInsetsTypes(0)
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        this.x = x
        this.y = y
    }

    private fun hideViews() {
        left?.let(::safeRemove)
        right?.let(::safeRemove)
        rendered = null
        left = null
        right = null
    }

    private fun safeRemove(view: View) {
        try { windows.removeView(view) } catch (_: IllegalArgumentException) { }
    }

    companion object {
        private var active: SplitStatusLyricsService? = null
        private var requestedLine: String? = null
        var onAvailabilityChanged: (() -> Unit)? = null

        fun showIfAvailable(line: String): Boolean {
            requestedLine = line
            return active?.show(line) == true
        }

        fun hide() {
            requestedLine = null
            active?.hideViews()
        }
    }
}
