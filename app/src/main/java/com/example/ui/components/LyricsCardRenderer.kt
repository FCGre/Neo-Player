package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Generates a high-resolution 1080x1350 themed Cyber Lyrics Card PNG using pure Android Canvas
 * and shares it via FileProvider with zero storage permissions required.
 */
object LyricsCardRenderer {

    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350

    data class CardPalette(
        val bg: Color,
        val panel: Color,
        val primary: Color,
        val secondary: Color,
        val text: Color,
        val muted: Color,
        val border: Color
    )

    suspend fun renderAndShareCard(
        context: Context,
        track: AudioTrack,
        selectedLines: List<String>,
        palette: CardPalette
    ): Boolean {
        val pngFile = withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = renderBitmap(context, track, selectedLines.take(4), palette)
                val outDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
                val outFile = File(outDir, "walkman_lyrics_card.png")
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
                }
                bitmap.recycle()
                outFile
            }.getOrNull()
        } ?: return false

        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pngFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share Lyrics Card").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun renderBitmap(
        context: Context,
        track: AudioTrack,
        lines: List<String>,
        palette: CardPalette
    ): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgArgb = palette.bg.toArgb()
        val panelArgb = palette.panel.toArgb()
        val primaryArgb = palette.primary.toArgb()
        val secondaryArgb = palette.secondary.toArgb()
        val textArgb = palette.text.toArgb()
        val mutedArgb = palette.muted.toArgb()
        val borderArgb = palette.border.toArgb()

        // 1. Deep dark atmospheric gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(),
                intArrayOf(bgArgb, panelArgb, bgArgb),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

        // Subtle tactical CRT grid
        val gridPaint = Paint().apply {
            color = borderArgb
            alpha = 34
            strokeWidth = 1.5f
        }
        var gx = 60f
        while (gx < CARD_WIDTH) {
            canvas.drawLine(gx, 0f, gx, CARD_HEIGHT.toFloat(), gridPaint)
            gx += 60f
        }
        var gy = 60f
        while (gy < CARD_HEIGHT) {
            canvas.drawLine(0f, gy, CARD_WIDTH.toFloat(), gy, gridPaint)
            gy += 60f
        }

        // 2. Chamfered outer hardware chassis frame
        val framePath = chamferedRectPath(56f, 56f, CARD_WIDTH - 56f, CARD_HEIGHT - 56f, 38f)
        val panelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = panelArgb
            alpha = 232
            style = Paint.Style.FILL
        }
        canvas.drawPath(framePath, panelFill)

        val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            alpha = 180
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
        }
        canvas.drawPath(framePath, frameStroke)

        // Top hardware status bar
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText("WALKMAN // LYRICS TELEMETRY", 104f, 128f, monoPaint)

        val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryArgb
            textSize = 23f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(track.techSpecSummary.take(26), CARD_WIDTH - 104f, 128f, specPaint)

        // Accent divider
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            alpha = 110
            strokeWidth = 2.5f
        }
        canvas.drawLine(104f, 152f, CARD_WIDTH - 104f, 152f, divPaint)

        // 3. Album Art Header Row
        val artLeft = 104f
        val artTop = 192f
        val artSize = 186f
        val coverBmp = loadCoverBitmap(context, track.artworkUri)
        val artRect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize)
        val artClipPath = chamferedRectPath(artRect.left, artRect.top, artRect.right, artRect.bottom, 18f)
        canvas.save()
        canvas.clipPath(artClipPath)
        if (coverBmp != null) {
            val src = centerCropRect(coverBmp.width, coverBmp.height)
            canvas.drawBitmap(coverBmp, src, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
            coverBmp.recycle()
        } else {
            val fallbackPaint = Paint().apply { color = bgArgb }
            canvas.drawRect(artRect, fallbackPaint)
        }
        canvas.restore()
        canvas.drawPath(
            artClipPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryArgb
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        )

        val metaLeft = artLeft + artSize + 34f
        val metaWidth = (CARD_WIDTH - 104f - metaLeft).toInt().coerceAtLeast(240)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder.obtain(
            track.title.uppercase(), 0, track.title.length, titlePaint, metaWidth
        ).setMaxLines(2).build()
        canvas.save()
        canvas.translate(metaLeft, artTop + 14f)
        titleLayout.draw(canvas)
        canvas.restore()

        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryArgb
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val artistText = track.artist.uppercase().take(36)
        canvas.drawText(artistText, metaLeft, artTop + 132f, artistPaint)

        val albumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedArgb
            textSize = 23f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        canvas.drawText(track.album.uppercase().take(40), metaLeft, artTop + 168f, albumPaint)

        // 4. Lyrics Quote Chamber
        val lyricsBoxTop = 428f
        val lyricsBoxBottom = 1140f
        val quotePath = chamferedRectPath(104f, lyricsBoxTop, CARD_WIDTH - 104f, lyricsBoxBottom, 26f)
        canvas.drawPath(
            quotePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgArgb
                alpha = 215
            }
        )
        canvas.drawPath(
            quotePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderArgb
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
        )

        // Left luminous accent bar
        canvas.drawRect(
            132f,
            lyricsBoxTop + 48f,
            142f,
            lyricsBoxBottom - 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryArgb }
        )

        val displayLines = lines.ifEmpty { listOf(track.title) }
        val fontSize = when {
            displayLines.size <= 2 && displayLines.sumOf { it.length } < 80 -> 54f
            displayLines.size <= 3 -> 46f
            else -> 40f
        }
        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val textMaxWidth = (CARD_WIDTH - 104f - 178f - 44f).toInt().coerceAtLeast(300)
        val joined = displayLines.joinToString("\n\n") { "“$it”" }
        val lyricsLayout = StaticLayout.Builder.obtain(
            joined, 0, joined.length, lyricPaint, textMaxWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(12f, 1.0f)
            .setMaxLines(12)
            .build()

        val verticalCenterY = lyricsBoxTop + ((lyricsBoxBottom - lyricsBoxTop) - lyricsLayout.height) * 0.5f
        canvas.save()
        canvas.translate(178f, verticalCenterY.coerceAtLeast(lyricsBoxTop + 44f))
        lyricsLayout.draw(canvas)
        canvas.restore()

        // 5. Footer Strip
        canvas.drawLine(104f, 1184f, CARD_WIDTH - 104f, 1184f, divPaint)

        val footerLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("WALKMAN AUDIO ENGINE", 104f, 1244f, footerLeft)

        val footerRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedArgb
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("64-BIT FLOAT DSP // HI-RES TAPE", CARD_WIDTH - 104f, 1244f, footerRight)

        return bmp
    }

    private fun loadCoverBitmap(context: Context, artworkUri: String?): Bitmap? {
        if (!artworkUri.isNullOrBlank()) {
            val loaded = runCatching {
                val uri = Uri.parse(artworkUri)
                if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    BitmapFactory.decodeFile(uri.path)
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
            }.getOrNull()
            if (loaded != null) return loaded
        }
        return runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_walkman_cover_hd)
        }.getOrNull()
    }

    private fun centerCropRect(width: Int, height: Int): Rect {
        val side = minOf(width, height)
        val left = (width - side) / 2
        val top = (height - side) / 2
        return Rect(left, top, left + side, top + side)
    }

    private fun chamferedRectPath(left: Float, top: Float, right: Float, bottom: Float, cut: Float): Path {
        return Path().apply {
            moveTo(left, top)
            lineTo(right - cut, top)
            lineTo(right, top + cut)
            lineTo(right, bottom)
            lineTo(left + cut, bottom)
            lineTo(left, bottom - cut)
            close()
        }
    }
}
