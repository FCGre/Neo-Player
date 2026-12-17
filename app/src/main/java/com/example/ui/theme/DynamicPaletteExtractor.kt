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
import kotlin.math.pow

data class ExtractedNeonColors(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val darkTint: Color,
    val isMonochrome: Boolean = false
)

/**
 * Pure-Kotlin high-speed album cover palette extractor.
 * Supports every kind of cover art cleanly:
 * - **Black & White / Monochrome / Grayscale Noir covers**: automatically switches AUTO theme
 *   into crisp silver-white & obsidian Monochrome Noir rather than falling back to orange.
 * - **Dark / Moody / Low-key covers**: lifts luminance safely while preserving authentic hue.
 * - **Vibrant / Duotone / Pastel covers**: scores 24 hue buckets (15° resolution) with
 *   center-weighted importance and picks a legible complementary/analogous secondary highlight.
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
                    decodeOpts.inSampleSize = computeSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 96)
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
            decodeOpts.inSampleSize = computeSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 96)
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

    /**
     * Exposed internally for deterministic JVM / unit testing as well as runtime extraction.
     */
    internal fun extractFromPixels(pixels: IntArray, width: Int, height: Int): ExtractedNeonColors {
        val bucketCount = 36 // 10-degree hue buckets for razor-accurate artwork color fidelity
        val bucketWeight = FloatArray(bucketCount)
        val bucketHueSum = FloatArray(bucketCount)
        val bucketSatSum = FloatArray(bucketCount)
        val bucketValSum = FloatArray(bucketCount)
        val hsv = FloatArray(3)

        val stepX = (width / 36).coerceAtLeast(1)
        val stepY = (height / 36).coerceAtLeast(1)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val maxDist = (cx + cy).coerceAtLeast(1f)

        var totalOpaque = 0
        var chromaticPixels = 0
        var totalSat = 0f
        var totalVal = 0f
        var warmGrayCount = 0

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val px = pixels[y * width + x]
                val alpha = (px ushr 24) and 0xFF
                if (alpha >= 180) {
                    totalOpaque++
                    argbToHsv(px, hsv)
                    val h = hsv[0]
                    val s = hsv[1]
                    val v = hsv[2]
                    totalSat += s
                    totalVal += v

                    // Center-weighted importance with gentle border falloff
                    val distFrac = (abs(x - cx) + abs(y - cy)) / maxDist
                    val spatialWeight = 1.30f - distFrac * 0.45f

                    if (s > 0.12f && v > 0.10f) {
                        chromaticPixels++
                        if (s < 0.24f && h in 18f..52f) warmGrayCount++
                        val bIdx = ((h / 10f).toInt()).coerceIn(0, bucketCount - 1)
                        // Balance dominance + vibrancy so subtle pastels & dark jewel tones both register cleanly
                        val vibrancyBoost = 0.25f + s * 0.85f + s * s * 0.90f
                        val lumWeight = 0.30f + v * 0.85f
                        val score = vibrancyBoost * lumWeight * spatialWeight
                        bucketWeight[bIdx] += score
                        bucketHueSum[bIdx] += h * score
                        bucketSatSum[bIdx] += s * score
                        bucketValSum[bIdx] += v * score
                    }
                }
                x += stepX
            }
            y += stepY
        }

        if (totalOpaque == 0) {
            return monochromeNoirPalette(highKey = false)
        }

        val avgSat = totalSat / totalOpaque
        val avgVal = totalVal / totalOpaque
        val chromaticRatio = chromaticPixels.toFloat() / totalOpaque.toFloat()

        // Detect Black & White / Grayscale / Silver-Noir / Minimalist Monochrome album covers
        val isMonochromeCover = avgSat < 0.105f ||
            chromaticRatio < 0.08f ||
            (avgSat < 0.14f && warmGrayCount.toFloat() / chromaticPixels.coerceAtLeast(1) > 0.85f)

        if (isMonochromeCover) {
            return monochromeNoirPalette(highKey = avgVal > 0.62f)
        }

        // Smooth 3-bucket circular kernel when picking dominant cluster center so split edge hues stay tight
        var primaryIdx = -1
        var bestPrimary = 0f
        for (i in 0 until bucketCount) {
            if (bucketWeight[i] > bestPrimary) {
                bestPrimary = bucketWeight[i]
                primaryIdx = i
            }
        }

        if (primaryIdx < 0 || bestPrimary <= 0.01f) {
            return monochromeNoirPalette(highKey = avgVal > 0.62f)
        }

        fun circularDist(a: Int, b: Int): Int = minOf(abs(a - b), bucketCount - abs(a - b))

        val primaryHue = (bucketHueSum[primaryIdx] / bestPrimary).coerceIn(0f, 360f)
        val rawPrimarySat = bucketSatSum[primaryIdx] / bestPrimary
        val rawPrimaryVal = bucketValSum[primaryIdx] / bestPrimary

        val isPastelCover = rawPrimarySat in 0.14f..0.44f && rawPrimaryVal > 0.62f
        val isMoodyCover = rawPrimaryVal < 0.42f && avgVal < 0.38f

        val primarySat = when {
            isPastelCover -> rawPrimarySat.coerceIn(0.32f, 0.56f)
            rawPrimarySat < 0.35f -> rawPrimarySat.coerceIn(0.34f, 0.62f)
            else -> rawPrimarySat.coerceIn(0.64f, 0.96f)
        }
        val primaryVal = when {
            isPastelCover -> 1.0f
            isMoodyCover -> 0.88f
            rawPrimaryVal < 0.58f -> 0.94f
            else -> 1.0f
        }

        // Pick genuinely contrasting secondary color >= 40° away from primary
        var secondaryIdx = -1
        var bestSecondary = 0f
        for (i in 0 until bucketCount) {
            if (circularDist(i, primaryIdx) >= 4 && bucketWeight[i] > bestSecondary) {
                bestSecondary = bucketWeight[i]
                secondaryIdx = i
            }
        }

        val hasStrongSecondary = secondaryIdx >= 0 && bestSecondary > bestPrimary * 0.08f
        val secondaryHue = if (hasStrongSecondary) {
            (bucketHueSum[secondaryIdx] / bestSecondary).coerceIn(0f, 360f)
        } else {
            // Harmonious analogous shift tailored to warm vs cool artwork
            val warmArtwork = primaryHue < 75f || primaryHue > 300f
            (primaryHue + if (warmArtwork) 38f else 320f) % 360f
        }
        val rawSecondarySat = if (hasStrongSecondary) (bucketSatSum[secondaryIdx] / bestSecondary) else primarySat * 0.88f
        val secondarySat = when {
            isPastelCover -> rawSecondarySat.coerceIn(0.30f, 0.58f)
            hasStrongSecondary -> rawSecondarySat.coerceIn(0.52f, 0.94f)
            else -> rawSecondarySat.coerceIn(0.42f, 0.88f)
        }

        // Authentic 3rd hue bucket when present in cover art (>= 40° from primary & secondary),
        // otherwise balanced split-harmonic accent instead of flat 180° flip.
        var tertiaryIdx = -1
        var bestTertiary = 0f
        for (i in 0 until bucketCount) {
            val d1 = circularDist(i, primaryIdx)
            val d2 = if (secondaryIdx >= 0) circularDist(i, secondaryIdx) else 99
            if (d1 >= 4 && d2 >= 4 && bucketWeight[i] > bestTertiary) {
                bestTertiary = bucketWeight[i]
                tertiaryIdx = i
            }
        }
        val hasStrongTertiary = tertiaryIdx >= 0 && bestTertiary > bestPrimary * 0.055f
        val accentHue = if (hasStrongTertiary) {
            (bucketHueSum[tertiaryIdx] / bestTertiary).coerceIn(0f, 360f)
        } else if (hasStrongSecondary) {
            (primaryHue + 150f) % 360f
        } else {
            (primaryHue + 312f) % 360f
        }
        val accentSat = if (isPastelCover) 0.62f else 0.88f

        // Lift dark deep-blue/violet primary/secondary luminance safely on dark OLED surfaces
        val safePrimarySat = if (primaryHue in 215f..278f) primarySat.coerceAtMost(0.76f) else primarySat
        val safeSecondarySat = if (secondaryHue in 215f..278f) secondarySat.coerceAtMost(0.74f) else secondarySat
        val safeAccentSat = if (accentHue in 215f..278f) accentSat.coerceAtMost(0.78f) else accentSat

        val tintSat = when {
            isMoodyCover -> (primarySat * 0.50f).coerceIn(0.20f, 0.48f)
            isPastelCover -> (primarySat * 0.34f).coerceIn(0.14f, 0.30f)
            else -> (primarySat * 0.45f).coerceIn(0.16f, 0.44f)
        }
        val tintVal = if (isMoodyCover) 0.070f else 0.092f
        val darkTint = hsvToComposeColor(primaryHue, tintSat, tintVal)

        val primaryColor = ensureMinContrast(
            foreground = hsvToComposeColor(primaryHue, safePrimarySat, primaryVal),
            background = darkTint,
            minRatio = 4.5
        )
        val secondaryColor = ensureMinContrast(
            foreground = hsvToComposeColor(secondaryHue, safeSecondarySat, if (isMoodyCover) 0.92f else 1.0f),
            background = darkTint,
            minRatio = 4.5
        )
        val accentColor = ensureMinContrast(
            foreground = hsvToComposeColor(accentHue, safeAccentSat, 0.98f),
            background = darkTint,
            minRatio = 4.5
        )

        return ExtractedNeonColors(
            primary = primaryColor,
            secondary = secondaryColor,
            accent = accentColor,
            darkTint = darkTint,
            isMonochrome = false
        )
    }

    /**
     * WCAG 2.1 sRGB relative luminance in `[0.0, 1.0]`.
     */
    fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble().coerceIn(0.0, 1.0)
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    /**
     * WCAG 2.1 contrast ratio in `[1.0, 21.0]`.
     */
    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Automatically brightens (on dark surfaces) or darkens (on light surfaces) [foreground]
     * toward white/ink while preserving hue until [contrastRatio] >= [minRatio].
     */
    fun ensureMinContrast(
        foreground: Color,
        background: Color,
        minRatio: Double = 4.5
    ): Color {
        if (contrastRatio(foreground, background) >= minRatio) return foreground
        val bgLum = relativeLuminance(background)
        val lighten = bgLum < 0.5
        val target = if (lighten) Color.White else Color(0xFF0A0D14)
        var lo = 0f
        var hi = 1f
        var best = target
        for (step in 0 until 12) {
            val mid = (lo + hi) * 0.5f
            val candidate = Color(
                red = foreground.red + (target.red - foreground.red) * mid,
                green = foreground.green + (target.green - foreground.green) * mid,
                blue = foreground.blue + (target.blue - foreground.blue) * mid,
                alpha = foreground.alpha
            )
            if (contrastRatio(candidate, background) >= minRatio) {
                best = candidate
                hi = mid
            } else {
                lo = mid
            }
        }
        return best
    }

    private fun argbToHsv(argb: Int, out: FloatArray) {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxC = maxOf(r, maxOf(g, b))
        val minC = minOf(r, minOf(g, b))
        val delta = maxC - minC
        val hue = when {
            delta <= 1e-6f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        out[0] = if (hue < 0f) hue + 360f else hue
        out[1] = if (maxC <= 1e-6f) 0f else delta / maxC
        out[2] = maxC
    }

    private fun hsvToComposeColor(hueDeg: Float, sat: Float, value: Float): Color {
        val h = ((hueDeg % 360f) + 360f) % 360f
        val s = sat.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    private fun extractFromBitmap(bitmap: Bitmap): ExtractedNeonColors {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return extractFromPixels(pixels, w, h)
    }

    private fun monochromeNoirPalette(highKey: Boolean): ExtractedNeonColors {
        return if (highKey) {
            // Crisp high-key B&W cover (white-dominant artwork): bright chalk-white & silver titanium
            ExtractedNeonColors(
                primary = Color(0xFFFFFFFF),
                secondary = Color(0xFFC8D0D8),
                accent = Color(0xFFE2E6EC),
                darkTint = Color(0xFF0E0F12),
                isMonochrome = true
            )
        } else {
            // Classic Dark Noir B&W cover: luminous platinum-white & brushed steel silver
            ExtractedNeonColors(
                primary = Color(0xFFF2F4F7),
                secondary = Color(0xFFB4BDC8),
                accent = Color(0xFFD6DCE4),
                darkTint = Color(0xFF0A0B0D),
                isMonochrome = true
            )
        }
    }
}
