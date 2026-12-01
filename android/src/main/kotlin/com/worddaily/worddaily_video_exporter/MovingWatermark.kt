package com.worddaily.worddaily_video_exporter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

@UnstableApi
internal class MovingWatermark(private val logo: Bitmap, private val username: String) : BitmapOverlay() {
    companion object {
        // Draw at double resolution for antialiased glyphs and scale back to video pixels.
        // Keep this in sync with StaticOverlaySettings.setScale below.
        private const val RASTER_SCALE = 2f
    }

    private var card: Bitmap? = null

    override fun configure(videoSize: Size) {
        super.configure(videoSize)

        val shortSide = min(videoSize.width, videoSize.height).toFloat()
        val unit = (shortSide / 1080f).coerceIn(0.45f, 2.5f)
        val horizontalPadding = 8f * unit
        val verticalPadding = 6f * unit
        val logoBox = 66f * unit
        val logoGap = 9f * unit
        val lineGap = 2f * unit

        fun textPaint(size: Float, colorValue: Int, weight: Int): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = colorValue
                typeface = Typeface.create(Typeface.SANS_SERIF, weight)
                textSize = size * unit
            }

        val creatorPaint = textPaint(24f, Color.WHITE, Typeface.BOLD)
        val sitePaint = textPaint(20f, Color.rgb(190, 200, 210), Typeface.NORMAL)

        // Cap long usernames without reserving a large empty rectangle for short ones.
        val maxCardWidth = shortSide * 0.80f
        val textBudget = (maxCardWidth - 2f * horizontalPadding - logoBox - logoGap)
            .coerceAtLeast(1f)
        fun fit(value: String, paint: TextPaint): String =
            TextUtils.ellipsize(value, paint, textBudget, TextUtils.TruncateAt.END).toString()

        val creator = fit("@" + username.trim().removePrefix("@").replace(Regex("\\s+"), " ").trim(), creatorPaint)
        val site = fit("worddailyapp.com", sitePaint)

        val measuredTextWidth = max(
            creatorPaint.measureText(creator), sitePaint.measureText(site)
        )
        val paints = listOf(creatorPaint, sitePaint)
        val labels = listOf(creator, site)
        val lineHeights = paints.map { it.fontMetrics.descent - it.fontMetrics.ascent }
        val textHeight = lineHeights.sum() + lineGap
        val contentHeight = max(logoBox, textHeight)
        val logicalWidth = 2f * horizontalPadding + logoBox + logoGap + measuredTextWidth
        val logicalHeight = 2f * verticalPadding + contentHeight

        val bitmap = Bitmap.createBitmap(
            ceil(logicalWidth * RASTER_SCALE).toInt().coerceAtLeast(1),
            ceil(logicalHeight * RASTER_SCALE).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        bitmap.density = Bitmap.DENSITY_NONE
        val canvas = Canvas(bitmap)
        canvas.scale(RASTER_SCALE, RASTER_SCALE)

        // A subtle background follows the actual logo and text bounds.
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(137, 12, 20, 32)
        }
        val cornerRadius = logicalHeight / 2f
        canvas.drawRoundRect(
            RectF(0f, 0f, logicalWidth, logicalHeight),
            cornerRadius, cornerRadius, background
        )

        // Trim transparent padding from the supplied logo when drawing, without
        // modifying the source bitmap or distorting its visible aspect ratio.
        canvas.drawCircle(horizontalPadding + logoBox / 2f, logicalHeight / 2f,
            logoBox / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val logoBounds = visibleLogoBounds(logo)
        val artworkBox = logoBox * 0.70f
        val aspect = logoBounds.width().toFloat() / logoBounds.height().toFloat()
        val logoWidth = if (aspect >= 1f) artworkBox else artworkBox * aspect
        val logoHeight = if (aspect >= 1f) artworkBox / aspect else artworkBox
        val logoLeft = horizontalPadding + (logoBox - logoWidth) / 2f
        val logoTop = (logicalHeight - logoHeight) / 2f
        canvas.drawBitmap(
            logo,
            logoBounds,
            RectF(logoLeft, logoTop, logoLeft + logoWidth, logoTop + logoHeight),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )

        val textX = horizontalPadding + logoBox + logoGap
        var textTop = (logicalHeight - textHeight) / 2f
        for (index in paints.indices) {
            val paint = paints[index]
            canvas.drawText(labels[index], textX, textTop - paint.fontMetrics.ascent, paint)
            textTop += lineHeights[index] + lineGap
        }

        card?.recycle()
        card = bitmap
    }

    /** Ignore transparent or verified white exterior margins without resampling. */
    private fun visibleLogoBounds(bitmap: Bitmap): Rect {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val bounds = LogoContentBounds.find(pixels, width, height)
        return Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap = checkNotNull(card)

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val (x, y) = CornerSchedule.anchor(presentationTimeUs)
        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(x * 0.94f, y * 0.94f)
            .setOverlayFrameAnchor(x, y)
            .setScale(1f / RASTER_SCALE, 1f / RASTER_SCALE)
            .setAlphaScale(CornerSchedule.alphaScale(presentationTimeUs))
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
