package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Oxanium — Main headings & section titles
val OxaniumFontFamily = FontFamily(
    Font(R.font.oxanium, FontWeight.Normal),
    Font(R.font.oxanium, FontWeight.Bold)
)

// Michroma — Track names & artists
val MichromaFontFamily = FontFamily(
    Font(R.font.michroma, FontWeight.Normal),
    Font(R.font.michroma, FontWeight.Bold)
)

// Silkscreen — Sharp, industrial square-pixel hardware typeface for buttons, menus, chips & HUD
val MinecraftPixelFontFamily = FontFamily(
    Font(R.font.silkscreen, FontWeight.Normal),
    Font(R.font.silkscreen, FontWeight.Medium),
    Font(R.font.silkscreen, FontWeight.Bold)
)

// Silkscreen — Razor-crisp micro-pixel HUD badges & slot labels
val MinecraftHudFontFamily = FontFamily(
    Font(R.font.silkscreen, FontWeight.Normal),
    Font(R.font.silkscreen, FontWeight.Bold)
)

// VT323 — Authentic retro CRT terminal pixel font for readable body copy & status lines
val TerminalPixelFontFamily = FontFamily(
    Font(R.font.vt323, FontWeight.Normal),
    Font(R.font.vt323, FontWeight.Medium),
    Font(R.font.vt323, FontWeight.Bold)
)

// Press Start 2P — Classic 8-bit arcade pixel accent font
val ArcadePixelFontFamily = FontFamily(
    Font(R.font.press_start_2p, FontWeight.Normal)
)

// Rajdhani — Secondary compact body text
val RajdhaniFontFamily = FontFamily(
    Font(R.font.rajdhani, FontWeight.Normal),
    Font(R.font.rajdhani, FontWeight.Medium),
    Font(R.font.rajdhani, FontWeight.Bold)
)

// Share Tech Mono — Playback timecodes & technical audio specs (ASCII numeric telemetry)
val ShareTechMonoFontFamily = FontFamily(
    Font(R.font.share_tech_mono, FontWeight.Normal),
    Font(R.font.share_tech_mono, FontWeight.Bold)
)

// Unixel — Authentic retro Persian pixel font (static TTF with full Persian glyph table)
val UnixelFontFamily = FontFamily(
    Font(R.font.unixel, FontWeight.Normal),
    Font(R.font.unixel, FontWeight.Medium),
    Font(R.font.unixel, FontWeight.Bold)
)

// Sorena Pixel — Crisp square-pixel Persian display font (static TTF with full Persian glyph table)
val SorenaPixelFontFamily = FontFamily(
    Font(R.font.sorena_pixel, FontWeight.Normal),
    Font(R.font.sorena_pixel, FontWeight.Medium),
    Font(R.font.sorena_pixel, FontWeight.Bold)
)

// Sahel Bold — Sharp modern geometric Persian display font (static TTF)
val SahelFontFamily = FontFamily(
    Font(R.font.sahel_bold, FontWeight.Normal),
    Font(R.font.sahel_bold, FontWeight.Medium),
    Font(R.font.sahel_bold, FontWeight.Bold)
)

// Vazirmatn — Static weights with full Persian/Arabic + Latin/Digit coverage
val VazirmatnFontFamily = FontFamily(
    Font(R.font.vazirmatn, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

// Lalezar — Bold Persian cyberpunk display font with full Arabic/Persian glyph table
val LalezarFontFamily = FontFamily(
    Font(R.font.lalezar, FontWeight.Normal),
    Font(R.font.lalezar, FontWeight.Bold)
)

// Geometric Persian/Latin hybrid backed by static Vazirmatn weights (avoids variable-font OEM/Skia crashes)
val RubikFontFamily = FontFamily(
    Font(R.font.vazirmatn, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

enum class PersianFontStyle(val id: String) {
    AUTO("auto"),
    PIXEL("pixel"),
    MODERN("modern");

    companion object {
        fun fromId(id: String?): PersianFontStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

val KuroDeckTypography = Typography(
    // Main headers -> Oxanium
    displayLarge = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 33.sp,
        letterSpacing = 1.1.sp
    ),
    displayMedium = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.9.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.8.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.5.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.65.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.5.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.55.sp
    ),
    // Track titles & artist names -> Michroma (balanced optical width to reduce truncation)
    titleLarge = TextStyle(
        fontFamily = MichromaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.35.sp
    ),
    titleMedium = TextStyle(
        fontFamily = MichromaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 16.5.sp,
        letterSpacing = 0.25.sp
    ),
    titleSmall = TextStyle(
        fontFamily = MichromaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.5.sp,
        letterSpacing = 0.2.sp
    ),
    // Menus, UI descriptions & terminal body -> Crisp CRT VT323 + clean Rajdhani subtitles
    bodyLarge = TextStyle(
        fontFamily = TerminalPixelFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 19.5.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.35.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = TerminalPixelFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 17.5.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.3.sp
    ),
    bodySmall = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.3.sp
    ),
    // Buttons, tabs, filter chips & nav labels -> Silkscreen scaled so boxy glyphs don't clip
    labelLarge = TextStyle(
        fontFamily = MinecraftPixelFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp,
        lineHeight = 13.5.sp,
        letterSpacing = 0.2.sp
    ),
    // Playback timecodes & technical specs -> Share Tech Mono
    labelMedium = TextStyle(
        fontFamily = ShareTechMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.5.sp
    ),
    // Badges & HUD tags -> Readable Silkscreen Pixel
    labelSmall = TextStyle(
        fontFamily = MinecraftHudFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 9.5.sp,
        lineHeight = 12.5.sp,
        letterSpacing = 0.2.sp
    )
)

/**
 * Persian tactical typography backed by verified static local `.ttf` fonts with zero letter-spacing
 * so Persian cursive ligatures remain completely unbroken across all Android versions and OEM ROMs.
 */
fun kuroDeckPersianTypography(style: PersianFontStyle = PersianFontStyle.AUTO): Typography {
    val displayFamily = when (style) {
        PersianFontStyle.AUTO -> LalezarFontFamily
        PersianFontStyle.PIXEL -> SorenaPixelFontFamily
        PersianFontStyle.MODERN -> SahelFontFamily
    }
    val titleFamily = when (style) {
        PersianFontStyle.AUTO -> SahelFontFamily
        PersianFontStyle.PIXEL -> SorenaPixelFontFamily
        PersianFontStyle.MODERN -> SahelFontFamily
    }
    val labelFamily = when (style) {
        PersianFontStyle.AUTO -> UnixelFontFamily
        PersianFontStyle.PIXEL -> UnixelFontFamily
        PersianFontStyle.MODERN -> VazirmatnFontFamily
    }
    val bodyFamily = when (style) {
        PersianFontStyle.AUTO -> VazirmatnFontFamily
        PersianFontStyle.PIXEL -> UnixelFontFamily
        PersianFontStyle.MODERN -> VazirmatnFontFamily
    }
    val pixelBody = style == PersianFontStyle.PIXEL

    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (pixelBody) 26.sp else 29.sp,
            lineHeight = 35.sp,
            letterSpacing = 0.sp
        ),
        displayMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (pixelBody) 22.sp else 24.sp,
            lineHeight = 29.sp,
            letterSpacing = 0.sp
        ),
        headlineLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (pixelBody) 19.sp else 21.sp,
            lineHeight = 26.sp,
            letterSpacing = 0.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (pixelBody) 16.5.sp else 17.5.sp,
            lineHeight = 23.sp,
            letterSpacing = 0.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (pixelBody) 15.sp else 15.5.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp
        ),
        titleLarge = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (pixelBody) 15.sp else 16.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.sp
        ),
        titleMedium = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.sp
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (pixelBody) 13.sp else 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (pixelBody) 16.5.sp else 15.5.sp,
            lineHeight = 23.sp,
            letterSpacing = 0.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (pixelBody) 15.sp else 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (pixelBody) 13.sp else 12.sp,
            lineHeight = 17.sp,
            letterSpacing = 0.sp
        ),
        labelLarge = TextStyle(
            fontFamily = labelFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (style == PersianFontStyle.MODERN) 11.5.sp else 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp
        ),
        labelMedium = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = labelFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (style == PersianFontStyle.MODERN) 10.sp else 10.5.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.sp
        )
    )
}

val KuroDeckPersianTypography: Typography = kuroDeckPersianTypography(PersianFontStyle.AUTO)

fun kuroDeckTypography(
    isPersian: Boolean,
    persianFontStyle: PersianFontStyle = PersianFontStyle.AUTO
): Typography =
    if (isPersian) kuroDeckPersianTypography(persianFontStyle) else KuroDeckTypography
