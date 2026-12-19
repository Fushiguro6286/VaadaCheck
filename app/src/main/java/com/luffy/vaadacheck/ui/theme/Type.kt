package com.luffy.vaadacheck.ui.theme

import android.content.Context
import android.graphics.Typeface as PlatformTypeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily as PlatformFontFamily
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.sp
import com.luffy.vaadacheck.R

/**
 * Anek Latin first, then Anek Devanagari (Hindi, Marathi), Bangla and Kannada for their letters.
 * Compose can't chain font files by script, so we build one platform Typeface with a
 * custom fallback (API 29+) for each weight/width we use.
 */
private fun anek(context: Context, weight: Int, width: Int): FontFamily = FontFamily(Typeface(anekTypeface(context, weight, width)))

/** The same font as a plain Android Typeface, for drawing the receipt PDF. */
fun anekTypeface(context: Context, weight: Int, width: Int): PlatformTypeface {
    fun family(res: Int) = PlatformFontFamily.Builder(
        Font.Builder(context.resources, res)
            .setFontVariationSettings("'wght' $weight, 'wdth' $width")
            .setWeight(weight)
            .build()
    ).build()
    return PlatformTypeface.CustomFallbackBuilder(family(R.font.anek_latin))
        .addCustomFallback(family(R.font.anek_devanagari))
        .addCustomFallback(family(R.font.anek_bangla))
        .addCustomFallback(family(R.font.anek_kannada))
        .build()
}

class AnekFonts(val heavyCondensed: FontFamily, val semiBold: FontFamily, val regular: FontFamily)

@Composable
fun rememberAnekFonts(): AnekFonts {
    val context = LocalContext.current
    return remember(context) {
        AnekFonts(
            heavyCondensed = anek(context, weight = 800, width = 75),
            semiBold = anek(context, weight = 600, width = 100),
            regular = anek(context, weight = 400, width = 100),
        )
    }
}

/**
 * Spec sizes: body >= 20sp, captions 28sp, main answer >= 40sp.
 * displayLarge = main answer, headlineMedium = screen title, titleLarge = section,
 * bodyLarge = body, labelLarge = buttons. Captions use [captionStyle].
 */
fun vaadaTypography(f: AnekFonts): Typography {
    // Each family already has its weight baked in; stop Compose from faking bold on top.
    fun style(family: FontFamily, size: Int, line: Int) = TextStyle(
        fontFamily = family,
        fontSize = size.sp,
        lineHeight = line.sp,
        fontSynthesis = FontSynthesis.None,
        color = Ink,
    )
    return Typography(
        displayLarge = style(f.heavyCondensed, 48, 50),
        headlineLarge = style(f.heavyCondensed, 40, 44),
        headlineMedium = style(f.heavyCondensed, 32, 36),
        titleLarge = style(f.semiBold, 24, 30),
        bodyLarge = style(f.regular, 20, 28),
        bodyMedium = style(f.regular, 20, 28),
        labelLarge = style(f.semiBold, 22, 26),
    )
}

/** Live captions while listening (spec: 28sp). */
fun captionStyle(f: AnekFonts) = TextStyle(
    fontFamily = f.regular, fontSize = 28.sp, lineHeight = 36.sp,
    fontSynthesis = FontSynthesis.None, color = Ink,
)
