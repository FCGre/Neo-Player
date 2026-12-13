package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.get
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class ExtractedNeonColors(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val darkTint: Color
)

/**
 * Pure-Kotlin high-speed album cover neon color extractor.
 * Downscales artwork to ~48x48 and scores HSV buckets to pick vibrant cyberpunk
 * primary/secondary neon highlights + a deep tinted chassis base.
 */
object DynamicPaletteExtractor {

    suspend fun extractFromTrack(
        context: Context,
        artworkUri: String?,
        @DrawableRes fallbackResId: Int
    ): ExtractedNeonColors? = withContext(Dispatchers.IO) {
        val bitmap = decodeSmallBitmap(context, artworkUri, fallbackResId) ?: return@withContext null
        try {
            extractFromBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeSmallBitmap(
        context: Context,
        artworkUri: String?,
        @DrawableRes fallbackResId: Int
    ): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val decodeOpts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        if (!artworkUri.isNullOrBlank()) {
            try {
                val uri = artworkUri.toUri()
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
                if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                    decodeOpts.inSampleSize = computeSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 48)
                    context.contentResolver.openInputStream(uri)?.use {
                        val bmp = BitmapFactory.decodeStream(it, null, decodeOpts)
                        if (bmp != null) return bmp
                    }
                }
            } catch (_: Exception) {
                // Fall back to bundled drawable
            }
        }

        return try {
            BitmapFactory.decodeResource(context.resources, fallbackResId, boundsOpts)
            decodeOpts.inSampleSize = computeSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 48)
            BitmapFactory.decodeResource(context.resources, fallbackResId, decodeOpts)
        } catch (_: Exception) {
            null
        }
    }

    private fun computeSampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        val maxDim = maxOf(width, height)
        while (maxDim / (sample * 2) >= target) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun extractFromBitmap(bitmap: Bitmap): ExtractedNeonColors {
        val bucketWeight = FloatArray(18) // 20-degree hue buckets
        val bucketHueSum = FloatArray(18)
        val bucketSatSum = FloatArray(18)
        val bucketValSum = FloatArray(18)
        val hsv = FloatArray(3)

        val stepX = (bitmap.width / 24).coerceAtLeast(1)
        val stepY = (bitmap.height / 24).coerceAtLeast(1)

        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val px = bitmap[x, y]
                if (AndroidColor.alpha(px) >= 180) {
                    AndroidColor.colorToHSV(px, hsv)
                    val s = hsv[1]
                    val v = hsv[2]
                    if (s > 0.22f && v > 0.18f) {
                        val bIdx = ((hsv[0] / 20f).toInt()).coerceIn(0, 17)
                        val score = (s * s * 1.5f) * (0.4f + v)
                        bucketWeight[bIdx] += score
                        bucketHueSum[bIdx] += hsv[0] * score
                        bucketSatSum[bIdx] += s * score
                        bucketValSum[bIdx] += v * score
                    }
                }
                x += stepX
            }
            y += stepY
        }

        var primaryIdx = -1
        var bestPrimary = 0f
        for (i in 0 until 18) {
            if (bucketWeight[i] > bestPrimary) {
                bestPrimary = bucketWeight[i]
                primaryIdx = i
            }
        }

        if (primaryIdx < 0 || bestPrimary <= 0.01f) {
            return ExtractedNeonColors(
                primary = Color(0xFFFF6A00),
                secondary = Color(0xFFFFB020),
                accent = Color(0xFFFF2424),
                darkTint = Color(0xFF140C0A)
            )
        }

        val primaryHue = (bucketHueSum[primaryIdx] / bestPrimary).coerceIn(0f, 360f)
        val primarySat = (bucketSatSum[primaryIdx] / bestPrimary).coerceIn(0.75f, 1f)

        // Pick a contrasting secondary bucket at least 40 degrees away
        var secondaryIdx = -1
        var bestSecondary = 0f
        for (i in 0 until 18) {
            val dist = minOf(abs(i - primaryIdx), 18 - abs(i - primaryIdx))
            if (dist >= 2 && bucketWeight[i] > bestSecondary) {
                bestSecondary = bucketWeight[i]
                secondaryIdx = i
            }
        }

        val secondaryHue = if (secondaryIdx >= 0 && bestSecondary > bestPrimary * 0.12f) {
            (bucketHueSum[secondaryIdx] / bestSecondary).coerceIn(0f, 360f)
        } else {
            (primaryHue + 38f) % 360f
        }
        val accentHue = (primaryHue + 330f) % 360f

        val primaryColor = Color(AndroidColor.HSVToColor(floatArrayOf(primaryHue, primarySat, 1.0f)))
        val secondaryColor = Color(AndroidColor.HSVToColor(floatArrayOf(secondaryHue, 0.85f, 1.0f)))
        val accentColor = Color(AndroidColor.HSVToColor(floatArrayOf(accentHue, 0.92f, 0.96f)))
        val darkTint = Color(AndroidColor.HSVToColor(floatArrayOf(primaryHue, 0.45f, 0.09f)))

        return ExtractedNeonColors(
            primary = primaryColor,
            secondary = secondaryColor,
            accent = accentColor,
            darkTint = darkTint
        )
    }
}
