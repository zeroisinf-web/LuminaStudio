package com.lumina.media.core.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lumina.media.R

enum class AppFont(val label: String, val tagline: String) {
    GOOGLE_SANS("Google Sans", "Clean geometric sans"),
    MUKTA("Mukta", "Modern Latin & Devanagari"),
    ONEPLUS_SANS("OnePlus Sans", "Crisp neo-grotesque (Manrope)"),
    NOTHING_OS("Nothing OS", "Dot-matrix headers (Doto + Space)"),
    SYSTEM("System", "Device default font")
}

enum class AppFontScale(val label: String, val factor: Float) {
    COMPACT("Compact", 0.88f),
    DEFAULT("Default", 1.00f),
    LARGE("Large", 1.12f),
    XL("XL", 1.24f)
}

@OptIn(ExperimentalTextApi::class)
private fun variableFamily(resId: Int, vararg extraAxes: FontVariation.Setting): FontFamily = FontFamily(
    Font(resId = resId, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400), *extraAxes)),
    Font(resId = resId, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500), *extraAxes)),
    Font(resId = resId, weight = FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600), *extraAxes)),
    Font(resId = resId, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700), *extraAxes))
)

private val MuktaFamily: FontFamily by lazy {
    FontFamily(
        Font(R.font.mukta_regular, FontWeight.Normal),
        Font(R.font.mukta_regular, FontWeight.Medium),
        Font(R.font.mukta_semibold, FontWeight.SemiBold),
        Font(R.font.mukta_bold, FontWeight.Bold)
    )
}

private val GoogleSansFamily: FontFamily by lazy { variableFamily(R.font.google_sans) }
private val OnePlusSansFamily: FontFamily by lazy { variableFamily(R.font.oneplus_sans_like) }
private val NothingDisplayFamily: FontFamily by lazy { variableFamily(R.font.nothing_dot, FontVariation.Setting("ROND", 100f)) }
private val NothingBodyFamily: FontFamily by lazy { variableFamily(R.font.space_grotesk) }

fun resolveFontPair(appFont: AppFont): Pair<FontFamily, FontFamily> = when (appFont) {
    AppFont.GOOGLE_SANS -> GoogleSansFamily to GoogleSansFamily
    AppFont.MUKTA -> MuktaFamily to MuktaFamily
    AppFont.ONEPLUS_SANS -> OnePlusSansFamily to OnePlusSansFamily
    AppFont.NOTHING_OS -> NothingDisplayFamily to NothingBodyFamily
    AppFont.SYSTEM -> FontFamily.SansSerif to FontFamily.SansSerif
}

fun buildTypography(appFont: AppFont = AppFont.GOOGLE_SANS, scale: Float = 1f): Typography {
    val (display, body) = resolveFontPair(appFont)
    val s = scale.coerceIn(0.82f, 1.32f)
    val isDot = appFont == AppFont.NOTHING_OS
    return Typography(
        displaySmall = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = (31f * s).sp,
            lineHeight = (36f * s).sp,
            letterSpacing = if (isDot) 0.4.sp else (-0.9).sp,
            fontFeatureSettings = "tnum"
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = (25f * s).sp,
            lineHeight = (30f * s).sp,
            letterSpacing = if (isDot) 0.3.sp else (-0.7).sp,
            fontFeatureSettings = "tnum"
        ),
        headlineSmall = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f * s).sp,
            lineHeight = (25f * s).sp,
            letterSpacing = if (isDot) 0.2.sp else (-0.3).sp,
            fontFeatureSettings = "tnum"
        ),
        titleLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * s).sp,
            lineHeight = (23f * s).sp,
            letterSpacing = if (isDot) 0.2.sp else (-0.25).sp
        ),
        titleMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = (-0.1).sp
        ),
        titleSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = (13f * s).sp,
            lineHeight = (18f * s).sp,
            fontFeatureSettings = "tnum"
        ),
        bodyLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * s).sp,
            lineHeight = (21f * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = (13f * s).sp,
            lineHeight = (18f * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = (11f * s).sp,
            lineHeight = (15f * s).sp,
            fontFeatureSettings = "tnum"
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * s).sp,
            lineHeight = (17f * s).sp,
            fontFeatureSettings = "tnum"
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * s).sp,
            lineHeight = (14f * s).sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = (10f * s).sp,
            lineHeight = (12f * s).sp,
            letterSpacing = 0.3.sp,
            fontFeatureSettings = "tnum"
        )
    )
}

val LuminaTypography: Typography = buildTypography(AppFont.GOOGLE_SANS, 1f)
