package com.worddaily.worddaily_video_exporter

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Bounded quality targets; never changes frame dimensions or playback speed. */
internal object ExportQuality {
    fun bitrate(width: Int, height: Int, frameRate: Double?, sourceBitrate: Int?): Int {
        require(width > 0 && height > 0)
        val fps = frameRate?.takeIf { it.isFinite() && it > 0 }?.coerceIn(1.0, 120.0) ?: 30.0
        // Media3's medium-motion H.264 estimate, used as a floor when a
        // low-bitrate source would otherwise be reused for the new overlay.
        val floor = (width.toDouble() * height * fps * 0.14).roundToInt()
        return max(floor, sourceBitrate ?: 0).coerceIn(256_000, 100_000_000)
    }

    fun logoSampleSize(width: Int, height: Int): Int {
        require(width > 0 && height > 0)
        var sample = 1
        // Retain 1024px artwork (the app's original), not the former 512px cap.
        while (max(width, height) / sample > 2048) sample *= 2
        return sample
    }
}

internal data class LogoPixelBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

internal object LogoContentBounds {
    fun find(pixels: IntArray, width: Int, height: Int): LogoPixelBounds {
        require(width > 0 && height > 0 && pixels.size == width * height)
        fun white(c: Int): Boolean {
            val r = (c ushr 16) and 255; val g = (c ushr 8) and 255; val b = c and 255
            // The actual official RGB asset has neutral off-white paper margins.
            // Keep colored highlights; do not mistake pale colored art for paper.
            return (c ushr 24) >= 247 && min(r, min(g, b)) >= 224 &&
                max(r, max(g, b)) - min(r, min(g, b)) <= 16
        }
        // Only trim white margins when every corner establishes a white canvas.
        // Do not turn interior white artwork transparent or rewrite the source.
        val trimWhite = listOf(0, width - 1, (height - 1) * width, pixels.lastIndex).all { white(pixels[it]) }
        var left = width; var top = height; var right = 0; var bottom = 0
        for (y in 0 until height) for (x in 0 until width) {
            val c = pixels[y * width + x]
            if ((c ushr 24) > 8 && (!trimWhite || !white(c))) {
                left = min(left, x); top = min(top, y)
                right = max(right, x + 1); bottom = max(bottom, y + 1)
            }
        }
        return if (right > left && bottom > top) LogoPixelBounds(left, top, right, bottom)
        else LogoPixelBounds(0, 0, width, height)
    }
}
