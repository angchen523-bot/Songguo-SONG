package com.songguomusic.app.player

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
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
        val (first, second) = splitStatusLyric(line)
        if (left == null || right == null) {
            hideViews()
            val screenWidth = resources.displayMetrics.widthPixels
            val density = resources.displayMetrics.density
            val sideWidth = (screenWidth * .345f).toInt()
            val leftX = (screenWidth * .015f).toInt()
            val rightX = (screenWidth * .645f).toInt()
            val height = (36 * density).toInt()
            val y = (2 * density).toInt()
            val leftView = lyricView(Gravity.END)
            val rightView = lyricView(Gravity.START)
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
        left?.text = first
        right?.text = second
        return true
    }

    private fun lyricView(alignment: Int) = TextView(this).apply {
        gravity = alignment or Gravity.CENTER_VERTICAL
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setSingleLine(true)
        ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
        isSelected = true
        marqueeRepeatLimit = -1
        setAutoSizeTextTypeUniformWithConfiguration(8, 13, 1, TypedValue.COMPLEX_UNIT_SP)
        setPadding((4 * resources.displayMetrics.density).toInt(), 0,
            (4 * resources.displayMetrics.density).toInt(), 0)
        setShadowLayer(2f * resources.displayMetrics.density, 0f, 0f, Color.BLACK)
        background = GradientDrawable().apply {
            setColor(Color.BLACK)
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
    ).apply { gravity = Gravity.TOP or Gravity.START; this.x = x; this.y = y }

    private fun hideViews() {
        left?.let(::safeRemove)
        right?.let(::safeRemove)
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

/** Split once, preferring a nearby word or punctuation boundary. */
internal fun splitStatusLyric(line: String): Pair<String, String> {
    val normalized = line.trim()
    if (normalized.isEmpty()) return "" to ""
    val midpoint = normalized.offsetByCodePoints(0,
        (normalized.codePointCount(0, normalized.length) + 1) / 2)
    val boundary = normalized.indices
        .filter { index -> normalized[index].isWhitespace() || normalized[index] in "，。！？、,!?/" }
        .map { index ->
            if (normalized[index].isWhitespace()) index else index + 1
        }
        .filter { index -> index >= 2 && normalized.length - index >= 2 &&
            kotlin.math.abs(index - midpoint) <= 3 }
        .minByOrNull { kotlin.math.abs(it - midpoint) } ?: midpoint
    return normalized.substring(0, boundary).trimEnd() to
        normalized.substring(boundary).trimStart()
}
