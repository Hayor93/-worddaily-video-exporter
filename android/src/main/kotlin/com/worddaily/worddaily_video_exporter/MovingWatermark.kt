package com.worddaily.worddaily_video_exporter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextUtils
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.min
import kotlin.math.roundToInt

@UnstableApi
internal class MovingWatermark(private val logo: Bitmap, private val username: String) : BitmapOverlay() {
    private var card: Bitmap? = null

    override fun configure(videoSize: Size) {
        super.configure(videoSize)
        // Bitmap pixel dimensions are in the video's displayed coordinate space.
        val shortSide = min(videoSize.width, videoSize.height).toFloat()
        // Size against the short side so landscape exports do not get an oversized banner.
        val height = (shortSide * 0.085f).roundToInt().coerceAtLeast(1)
        val padding = height * 0.12f
        val icon = height - 2 * padding
        val x = padding * 2 + icon
        val label = "@" + username.removePrefix("@").replace(Regex("\\s+"), " ").trim()
        val website = "worddailyapp.com"
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = height * 0.29f
        val nameWidth = paint.measureText(label)
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        paint.textSize = height * 0.23f
        val textWidth = maxOf(nameWidth, paint.measureText(website))
        val endPadding = height * 0.28f
        val maxWidth = (shortSide * 0.80f).roundToInt().coerceAtLeast(1)
        val width = (x + textWidth + endPadding).roundToInt().coerceIn(1, maxWidth)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        paint.color = Color.argb(170, 18, 18, 18)
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()),
            height / 2f, height / 2f, paint)

        val centerX = padding + icon / 2f
        val centerY = height / 2f
        paint.color = Color.WHITE
        canvas.drawCircle(centerX, centerY, icon / 2f, paint)
        val logoSize = icon * 0.72f
        val scale = min(logoSize / logo.width, logoSize / logo.height)
        val lw = logo.width * scale
        val lh = logo.height * scale
        canvas.drawBitmap(logo, null,
            RectF(centerX - lw / 2, centerY - lh / 2,
                centerX + lw / 2, centerY + lh / 2), paint)

        val available = (width - x - endPadding).coerceAtLeast(1f)
        paint.color = Color.WHITE
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = height * 0.29f
        canvas.drawText(TextUtils.ellipsize(label, android.text.TextPaint(paint), available,
            TextUtils.TruncateAt.END).toString(), x, height * 0.43f, paint)

        paint.color = Color.rgb(190, 200, 210)
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        paint.textSize = height * 0.23f
        canvas.drawText(TextUtils.ellipsize(website, android.text.TextPaint(paint), available,
            TextUtils.TruncateAt.END).toString(), x, height * 0.75f, paint)
        card?.recycle()
        card = bitmap
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap = checkNotNull(card)

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val (x, y) = CornerSchedule.anchor(presentationTimeUs)
        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(x * 0.94f, y * 0.94f)
            .setOverlayFrameAnchor(x, y)
            .build()
    }

    override fun release() {
        try { super.release() } finally {
            card?.recycle()
            card = null
            logo.recycle()
        }
    }
}
