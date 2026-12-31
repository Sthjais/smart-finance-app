package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Register only FontWeight.Normal for each static TTF so Android synthesizes
// crisp Medium/SemiBold/Bold weight contrast instead of rendering headings flat.
val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
)

val InterFont = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
)

/** Tabular numerals so currency digits align vertically in lists, cards, and charts. */
val TabularMoneyStyle = TextStyle(
    fontFamily = InterFont,
    fontFeatureSettings = "tnum",
)

/**
 * Upgraded readability scale matching unified mobile design spec:
 * - Hero numbers: 32sp Bold (Plus Jakarta Sans / tabular nums)
 * - Section headers: 18sp SemiBold/Bold (Plus Jakarta Sans)
 * - Body / Merchant names: 15sp Medium (Inter)
 * - Timestamps / Labels: 12sp Regular/Medium (Inter)
 */
val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
)

/** Returns AppTypography smoothly scaled by the user's in-app Font Size slider (0.85f..1.32f). */
fun scaledTypography(scale: Float): Typography {
    val s = scale.coerceIn(0.85f, 1.32f)
    if (s == 1.0f) return AppTypography
    fun TextStyle.scaleBy(f: Float) = copy(
        fontSize = (fontSize.value * f).sp,
        lineHeight = (lineHeight.value * f).sp,
    )
    return Typography(
        displayLarge = AppTypography.displayLarge.scaleBy(s),
        displayMedium = AppTypography.displayMedium.scaleBy(s),
        displaySmall = AppTypography.displaySmall.scaleBy(s),
        headlineLarge = AppTypography.headlineLarge.scaleBy(s),
        headlineMedium = AppTypography.headlineMedium.scaleBy(s),
        headlineSmall = AppTypography.headlineSmall.scaleBy(s),
        titleLarge = AppTypography.titleLarge.scaleBy(s),
        titleMedium = AppTypography.titleMedium.scaleBy(s),
        titleSmall = AppTypography.titleSmall.scaleBy(s),
        bodyLarge = AppTypography.bodyLarge.scaleBy(s),
        bodyMedium = AppTypography.bodyMedium.scaleBy(s),
        bodySmall = AppTypography.bodySmall.scaleBy(s),
        labelLarge = AppTypography.labelLarge.scaleBy(s),
        labelMedium = AppTypography.labelMedium.scaleBy(s),
        labelSmall = AppTypography.labelSmall.scaleBy(s),
    )
}

