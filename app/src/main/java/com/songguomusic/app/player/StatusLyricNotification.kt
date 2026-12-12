package com.songguomusic.app.player

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TtsSpan
import android.text.style.TypefaceSpan
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.songguomusic.app.R
import java.lang.ref.WeakReference

/**
 * Media3 owns the only notification ID, foreground lifecycle, session token and action intents.
 * MediaStyle cannot be promoted, so use a live BigText card only during opted-in playback.
 */
@UnstableApi
internal class StatusLyricNotification(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var frame: StatusLyricFrame? = null
    private var source = WeakReference<Bitmap>(null)
    private var thumbnail: Icon? = null

    // HyperOS uses the RGB pixels for the compact cover and the alpha channel for
    // the expanded notification badge. Sample the supplied artwork once per service.
    private val badge by lazy {
        val image = BitmapFactory.decodeResource(context.resources, R.drawable.song_astronaut,
            BitmapFactory.Options().apply { inSampleSize = 8 })
        val mask = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val crop = Rect(image.width * 15 / 100, image.height * 14 / 100,
            image.width * 85 / 100, image.height * 85 / 100)
        Canvas(mask).drawBitmap(image, crop, Rect(0, 0, 112, 112), Paint(Paint.FILTER_BITMAP_FLAG))
        image.recycle()
        val pixels = IntArray(112 * 112)
        mask.getPixels(pixels, 0, 112, 0, 0, 112, 112)
        for (i in pixels.indices) {
            // HyperOS applies dark ink over the accent. Let more of the light blue
            // show through the suit and notes while keeping the cover visible.
            val red = android.graphics.Color.red(pixels[i])
            val alpha = (175 - (red - 145) * 2).coerceIn(62, 182)
            pixels[i] = (alpha shl 24) or 0xFFFFFF
        }
        mask.setPixels(pixels, 0, 112, 0, 0, 112, 112)
        mask
    }

    fun update(next: StatusLyricFrame?): Boolean {
        if (Build.VERSION.SDK_INT < 36 || frame == next) return false
        frame = next
        if (next == null) {
            source.clear()
            thumbnail = null
        }
        return true
    }

    private fun coverIcon(art: Icon?): Icon? {
        val bitmap = (art?.loadDrawable(context) as? BitmapDrawable)?.bitmap ?: return null
        if (bitmap.isRecycled) return null
        if (source.get() !== bitmap) {
            val pixels = if (bitmap.config == Bitmap.Config.HARDWARE)
                bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null else bitmap
            val scale = 112f / minOf(pixels.width, pixels.height)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(pixels, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(Matrix().apply {
                        setScale(scale, scale)
                        postTranslate(56f - pixels.width * scale / 2, 56f - pixels.height * scale / 2)
                    })
                }
            }
            val icon = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
            with(Canvas(icon)) {
                drawRoundRect(0f, 0f, 112f, 112f, 26f, 26f, fill)
                drawBitmap(badge, 0f, 0f, Paint().apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                })
            }
            thumbnail = Icon.createWithBitmap(icon)
            source = WeakReference(bitmap)
        }
        return thumbnail
    }

    fun decorate(
        original: MediaNotification,
        session: MediaSession,
        actions: MediaNotification.ActionFactory,
    ): MediaNotification {
        val lyric = frame ?: return original
        if (Build.VERSION.SDK_INT < 36 || !session.player.isPlaying || !manager.canPostPromotedNotifications())
            return original

        val media = original.notification
        val metadata = session.player.mediaMetadata
        val cover = coverIcon(media.getLargeIcon())
        val title = metadata.title?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: context.getString(R.string.app_name)
        val artist = metadata.artist?.toString()?.trim().orEmpty()
        val copy = islandCopy(title, artist, lyric.line)
        val heading = SpannableStringBuilder(copy.heading).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (length > title.length) {
                setSpan(TypefaceSpan("sans-serif-light"), title.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val body = SpannableStringBuilder(copy.body).apply {
            if (copy.hasLyric) {
                setSpan(ForegroundColorSpan(0xFF39BC9A.toInt()), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(StyleSpan(Typeface.BOLD), 2, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val builder = Notification.Builder(context, media.channelId)
            .setContentTitle(heading)
            .setContentText(body)
            .setSubText(copy.subtitle)
            .setStyle(Notification.BigTextStyle().setBigContentTitle(heading).bigText(body))
            .setShortCriticalText(statusChipText(lyric.chip))
            .setContentIntent(media.contentIntent ?: session.sessionActivity)
            .setDeleteIntent(media.deleteIntent)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setColor(0xFFCEE8FF.toInt())
            .setVisibility(media.visibility)
            .setShowWhen(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setRequestPromotedOngoing(true)
        if (cover != null) builder.setSmallIcon(cover).setLargeIcon(media.getLargeIcon())
        else builder.setSmallIcon(R.drawable.ic_stat_song)
        if (Build.VERSION.SDK_INT >= 37) {
            builder.extras.putBoolean(Notification.EXTRA_PREFER_SMALL_ICON, false)
        }
        // Media3 can reorder or omit default actions when the active queue changes.
        // Bind each label directly to its command, independently of the custom heart.
        fun transport(command: Int, icon: Int, symbol: String, description: String) {
            val intent = actions.createMediaActionPendingIntent(session, command)
            val label = SpannableStringBuilder(symbol).apply {
                setSpan(TtsSpan.TextBuilder(description).build(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            builder.addAction(Notification.Action.Builder(Icon.createWithResource(context, icon), label, intent).build())
        }
        // HyperOS renders U+23F8 as an orange emoji even with VS15. Two sans-serif
        // bold bars match the skip glyphs and inherit the system button tint.
        transport(Player.COMMAND_SEEK_TO_PREVIOUS, android.R.drawable.ic_media_previous, "⏮︎", "上一首")
        transport(Player.COMMAND_PLAY_PAUSE, android.R.drawable.ic_media_pause, "𝗜𝗜", "暂停")
        transport(Player.COMMAND_SEEK_TO_NEXT, android.R.drawable.ic_media_next, "⏭︎", "下一首")
        val combined = builder.build()
        if (!combined.hasPromotableCharacteristics()) return original
        return MediaNotification(original.notificationId, combined)
    }
}
