package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

object ThemePaletteIds {
    const val NEOBANK = "neobank"
    const val DARK_FINTECH = "dark_fintech"
    const val PASTEL = "pastel"
    const val ROYAL_INDIGO = "royal_indigo"
    const val EMERALD_FOREST = "emerald_forest"
    const val GLASS = "glass"
    const val SUNSET_TERRACOTTA = "sunset_terracotta"
    const val OCEAN_TEAL = "ocean_teal"
}

data class ThemePaletteMeta(
    val id: String,
    val title: String,
    val subtitle: String,
    val previewBg: Color,
    val previewCard: Color,
    val previewAccent: Color,
    val previewAccent2: Color,
    val defaultDark: Boolean,
)

val AVAILABLE_THEME_PALETTES = listOf(
    ThemePaletteMeta(
        id = ThemePaletteIds.NEOBANK,
        title = "Crisp Neobank",
        subtitle = "Royal Blue, Emerald & crisp white cards (Revolut / Monarch style)",
        previewBg = NeoLightBg,
        previewCard = NeoLightSurface,
        previewAccent = NeoLightPrimary,
        previewAccent2 = NeoLightPositive,
        defaultDark = false,
    ),
    ThemePaletteMeta(
        id = ThemePaletteIds.DARK_FINTECH,
        title = "Sleek Dark Fintech",
        subtitle = "Obsidian canvas, charcoal cards, vibrant Lime & Electric Mint",
        previewBg = FinDarkBg,
        previewCard = FinDarkSurface,
        previewAccent = FinDarkLime,
        previewAccent2 = FinDarkMint,
        defaultDark = true,
    ),
    ThemePaletteMeta(
        id = ThemePaletteIds.PASTEL,
        title = "Friendly Pastel",
        subtitle = "Warm alabaster, oversized 24dp cards & calming pastel badges",
        previewBg = PasLightBg,
        previewCard = PasLightSurface,
        previewAccent = PasLightPrimary,
        previewAccent2 = PastelMint,
        defaultDark = false,
    ),
    ThemePaletteMeta(
        id = ThemePaletteIds.ROYAL_INDIGO,
        title = "Royal Indigo & Gold",
        subtitle = "Executive deep indigo & champagne gold wealth aesthetic",
        previewBg = Color(0xFFF6F7FB),
        previewCard = Color(0xFFFFFFFF),
        previewAccent = Color(0xFF4338CA),
        previewAccent2 = Color(0xFFD97706),
        defaultDark = false,
    ),
    ThemePaletteMeta(
        id = ThemePaletteIds.EMERALD_FOREST,
        title = "Emerald Forest",
        subtitle = "Classic deep pine & sage harmony for long-term wealth",
        previewBg = Color(0xFFF2F7F4),
        previewCard = Color(0xFFFFFFFF),
        previewAccent = Color(0xFF047857),
        previewAccent2 = Color(0xFF0D9488),
        defaultDark = false,
    ),
    ThemePaletteMeta(
        id = ThemePaletteIds.GLASS,
        title = "Glassmorphism",
        subtitle = "Frosted translucent cards over ambient cyan-indigo gradients",
        previewBg = Color(0xFFDCEBFF),
        previewCard = Color(0xB8FFFFFF),
        previewAccent = Color(0xFF0891B2),
        previewAccent2 = Color(0xFF6366F1),
        defaultDark = false,
    ),
)

/** Extra semantic design tokens that vary per palette & light/dark mode. */
data class SffExtraTokens(
    val paletteId: String = ThemePaletteIds.NEOBANK,
    val isDark: Boolean = false,
    val isGlass: Boolean = false,
    val cardCornerRadius: Dp = 20.dp,
    val positive: Color = NeoLightPositive,
    val warning: Color = NeoLightWarning,
    val alert: Color = NeoLightAlert,
    val barPrimary: Color = NeoLightPositive,
    val barSecondary: Color = NeoLightAlert,
    val heroStart: Color = Color(0xFF1E3A8A),
    val heroMid: Color = Color(0xFF2563EB),
    val heroEnd: Color = Color(0xFF0EA5E9),
    val heroText: Color = Color.White,
    val heroSubText: Color = Color(0xFFDBEAFE),
    val fontScale: Float = 1.0f,
)

val LocalSffTokens = staticCompositionLocalOf { SffExtraTokens() }

@Composable
fun SmartFamilyFinanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    paletteId: String = ThemePaletteIds.NEOBANK,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit,
) {
    val (colors, extras) = when (paletteId) {
        ThemePaletteIds.DARK_FINTECH -> {
            if (darkTheme) {
                darkColorScheme(
                    primary = FinDarkLime, onPrimary = Color(0xFF0F172A),
                    primaryContainer = FinDarkPrimaryContainer, onPrimaryContainer = FinDarkOnPrimaryContainer,
                    secondary = FinDarkMint, onSecondary = Color(0xFF022C22),
                    secondaryContainer = FinDarkSecondaryContainer, onSecondaryContainer = Color(0xFFA7F3D0),
                    tertiary = FinDarkWarning, onTertiary = Color(0xFF451A03),
                    tertiaryContainer = Color(0xFF3F2B08), onTertiaryContainer = Color(0xFFFDE68A),
                    background = FinDarkBg, onBackground = FinDarkText,
                    surface = FinDarkSurface, onSurface = FinDarkText,
                    surfaceVariant = FinDarkSurfaceVariant, onSurfaceVariant = FinDarkMuted,
                    outline = Color(0xFF334155), outlineVariant = FinDarkBorder,
                    error = FinDarkAlert, errorContainer = Color(0xFF4C0519),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = true, cardCornerRadius = 20.dp,
                    positive = FinDarkMint, warning = FinDarkWarning, alert = FinDarkAlert,
                    barPrimary = FinDarkLime, barSecondary = FinDarkMint,
                    heroStart = Color(0xFF0F172A), heroMid = Color(0xFF132A23), heroEnd = Color(0xFF1C3820),
                    heroText = FinDarkText, heroSubText = Color(0xFFBEF264),
                )
            } else {
                lightColorScheme(
                    primary = FinLightPrimary, onPrimary = Color.White,
                    primaryContainer = FinLightPrimaryContainer, onPrimaryContainer = FinLightOnPrimaryContainer,
                    secondary = FinLightPositive, onSecondary = Color.White,
                    secondaryContainer = FinLightSecondaryContainer, onSecondaryContainer = Color(0xFF064E3B),
                    tertiary = FinLightWarning, onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF78350F),
                    background = FinLightBg, onBackground = FinLightText,
                    surface = FinLightSurface, onSurface = FinLightText,
                    surfaceVariant = FinLightSurfaceVariant, onSurfaceVariant = FinLightMuted,
                    outline = Color(0xFF9CA3AF), outlineVariant = FinLightBorder,
                    error = FinLightAlert, errorContainer = Color(0xFFFFE4E6),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = false, cardCornerRadius = 20.dp,
                    positive = FinLightPositive, warning = FinLightWarning, alert = FinLightAlert,
                    barPrimary = FinLightPrimary, barSecondary = FinLightPositive,
                    heroStart = Color(0xFF1A2E05), heroMid = Color(0xFF365314), heroEnd = Color(0xFF065F46),
                    heroText = Color.White, heroSubText = Color(0xFFECFCCB),
                )
            }
        }

        ThemePaletteIds.PASTEL -> {
            if (darkTheme) {
                darkColorScheme(
                    primary = PasDarkPrimary, onPrimary = Color(0xFF2E1065),
                    primaryContainer = PasDarkPrimaryContainer, onPrimaryContainer = PasDarkOnPrimaryContainer,
                    secondary = PasDarkPositive, onSecondary = Color(0xFF022C22),
                    secondaryContainer = PasDarkSecondaryContainer, onSecondaryContainer = Color(0xFFA7F3D0),
                    tertiary = PasDarkWarning, onTertiary = Color(0xFF451A03),
                    tertiaryContainer = Color(0xFF3F2B08), onTertiaryContainer = Color(0xFFFDE68A),
                    background = PasDarkBg, onBackground = PasDarkText,
                    surface = PasDarkSurface, onSurface = PasDarkText,
                    surfaceVariant = PasDarkSurfaceVariant, onSurfaceVariant = PasDarkMuted,
                    outline = Color(0xFF524770), outlineVariant = PasDarkBorder,
                    error = PasDarkAlert, errorContainer = Color(0xFF4C1D35),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = true, cardCornerRadius = 24.dp,
                    positive = PasDarkPositive, warning = PasDarkWarning, alert = PasDarkAlert,
                    barPrimary = PasDarkPositive, barSecondary = PasDarkAlert,
                    heroStart = Color(0xFF2E1065), heroMid = Color(0xFF4C1D95), heroEnd = Color(0xFF115E59),
                    heroText = Color(0xFFF5F3FF), heroSubText = Color(0xFFDDD6FE),
                )
            } else {
                lightColorScheme(
                    primary = PasLightPrimary, onPrimary = Color.White,
                    primaryContainer = PasLightPrimaryContainer, onPrimaryContainer = PasLightOnPrimaryContainer,
                    secondary = PasLightPositive, onSecondary = Color.White,
                    secondaryContainer = PasLightSecondaryContainer, onSecondaryContainer = Color(0xFF065F46),
                    tertiary = PasLightWarning, onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFFFEDD5), onTertiaryContainer = Color(0xFF9A3412),
                    background = PasLightBg, onBackground = PasLightText,
                    surface = PasLightSurface, onSurface = PasLightText,
                    surfaceVariant = PasLightSurfaceVariant, onSurfaceVariant = PasLightMuted,
                    outline = Color(0xFFCBD5E1), outlineVariant = PasLightBorder,
                    error = PasLightAlert, errorContainer = Color(0xFFFFE4E6),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = false, cardCornerRadius = 24.dp,
                    positive = PasLightPositive, warning = PasLightWarning, alert = PasLightAlert,
                    barPrimary = PasLightPositive, barSecondary = PasLightAlert,
                    heroStart = Color(0xFF5B21B6), heroMid = Color(0xFF7C3AED), heroEnd = Color(0xFF0D9488),
                    heroText = Color.White, heroSubText = Color(0xFFEDE9FE),
                )
            }
        }

        ThemePaletteIds.ROYAL_INDIGO -> {
            if (darkTheme) {
                darkColorScheme(
                    primary = Color(0xFFA5B4FC), onPrimary = Color(0xFF1E1B4B),
                    primaryContainer = Color(0xFF312E81), onPrimaryContainer = Color(0xFFE0E7FF),
                    secondary = Color(0xFFFBBF24), onSecondary = Color(0xFF451A03),
                    secondaryContainer = Color(0xFF28204A), onSecondaryContainer = Color(0xFFFDE68A),
                    tertiary = Color(0xFF34D399), onTertiary = Color(0xFF022C22),
                    tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
                    background = Color(0xFF0B1021), onBackground = Color(0xFFF1F5F9),
                    surface = Color(0xFF141B33), onSurface = Color(0xFFF1F5F9),
                    surfaceVariant = Color(0xFF1E2747), onSurfaceVariant = Color(0xFF9AA5C7),
                    outline = Color(0xFF394674), outlineVariant = Color(0xFF253057),
                    error = Color(0xFFFB7185), errorContainer = Color(0xFF4C0519),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = true, cardCornerRadius = 20.dp,
                    positive = Color(0xFF34D399), warning = Color(0xFFFBBF24), alert = Color(0xFFFB7185),
                    barPrimary = Color(0xFFA5B4FC), barSecondary = Color(0xFFFBBF24),
                    heroStart = Color(0xFF1E1B4B), heroMid = Color(0xFF312E81), heroEnd = Color(0xFF78350F),
                    heroText = Color(0xFFF8FAFC), heroSubText = Color(0xFFFDE68A),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF4338CA), onPrimary = Color.White,
                    primaryContainer = Color(0xFFE0E7FF), onPrimaryContainer = Color(0xFF1E1B4B),
                    secondary = Color(0xFFD97706), onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFEF3C7), onSecondaryContainer = Color(0xFF78350F),
                    tertiary = Color(0xFF059669), onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF064E3B),
                    background = Color(0xFFF6F7FB), onBackground = Color(0xFF111827),
                    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF111827),
                    surfaceVariant = Color(0xFFECEEF6), onSurfaceVariant = Color(0xFF525E75),
                    outline = Color(0xFFC5CBE0), outlineVariant = Color(0xFFE2E6F2),
                    error = Color(0xFFE11D48), errorContainer = Color(0xFFFFE4E6),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = false, cardCornerRadius = 20.dp,
                    positive = Color(0xFF059669), warning = Color(0xFFD97706), alert = Color(0xFFE11D48),
                    barPrimary = Color(0xFF4338CA), barSecondary = Color(0xFFD97706),
                    heroStart = Color(0xFF1E1B4B), heroMid = Color(0xFF4338CA), heroEnd = Color(0xFFB45309),
                    heroText = Color.White, heroSubText = Color(0xFFFEF3C7),
                )
            }
        }

        ThemePaletteIds.EMERALD_FOREST -> {
            if (darkTheme) {
                darkColorScheme(
                    primary = Color(0xFF34D399), onPrimary = Color(0xFF022C22),
                    primaryContainer = Color(0xFF064E3B), onPrimaryContainer = Color(0xFFA7F3D0),
                    secondary = Color(0xFF2DD4BF), onSecondary = Color(0xFF042F2E),
                    secondaryContainer = Color(0xFF132E28), onSecondaryContainer = Color(0xFF99F6E4),
                    tertiary = Color(0xFFFBBF24), onTertiary = Color(0xFF451A03),
                    tertiaryContainer = Color(0xFF3F2B08), onTertiaryContainer = Color(0xFFFDE68A),
                    background = Color(0xFF0A1410), onBackground = Color(0xFFECFDF5),
                    surface = Color(0xFF11201A), onSurface = Color(0xFFECFDF5),
                    surfaceVariant = Color(0xFF192E26), onSurfaceVariant = Color(0xFF8EB0A1),
                    outline = Color(0xFF2E4D40), outlineVariant = Color(0xFF1E362C),
                    error = Color(0xFFFB7185), errorContainer = Color(0xFF4C0519),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = true, cardCornerRadius = 20.dp,
                    positive = Color(0xFF34D399), warning = Color(0xFFFBBF24), alert = Color(0xFFFB7185),
                    barPrimary = Color(0xFF34D399), barSecondary = Color(0xFF2DD4BF),
                    heroStart = Color(0xFF022C22), heroMid = Color(0xFF065F46), heroEnd = Color(0xFF0F766E),
                    heroText = Color(0xFFECFDF5), heroSubText = Color(0xFFA7F3D0),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF047857), onPrimary = Color.White,
                    primaryContainer = Color(0xFFD1FAE5), onPrimaryContainer = Color(0xFF064E3B),
                    secondary = Color(0xFF0D9488), onSecondary = Color.White,
                    secondaryContainer = Color(0xFFE6F4EE), onSecondaryContainer = Color(0xFF115E59),
                    tertiary = Color(0xFFD97706), onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF78350F),
                    background = Color(0xFFF2F7F4), onBackground = Color(0xFF0F1F18),
                    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0F1F18),
                    surfaceVariant = Color(0xFFE4EEE8), onSurfaceVariant = Color(0xFF476256),
                    outline = Color(0xFFB7CFC3), outlineVariant = Color(0xFFD8E7DF),
                    error = Color(0xFFE11D48), errorContainer = Color(0xFFFFE4E6),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = false, cardCornerRadius = 20.dp,
                    positive = Color(0xFF059669), warning = Color(0xFFD97706), alert = Color(0xFFE11D48),
                    barPrimary = Color(0xFF047857), barSecondary = Color(0xFF0D9488),
                    heroStart = Color(0xFF064E3B), heroMid = Color(0xFF047857), heroEnd = Color(0xFF0F766E),
                    heroText = Color.White, heroSubText = Color(0xFFD1FAE5),
                )
            }
        }

        ThemePaletteIds.GLASS -> {
            if (darkTheme) {
                darkColorScheme(
                    primary = Color(0xFF38BDF8), onPrimary = Color(0xFF06263B),
                    primaryContainer = Color(0xFF163A5F), onPrimaryContainer = Color(0xFFE0F2FE),
                    secondary = Color(0xFFA5B4FC), onSecondary = Color(0xFF1E1B4B),
                    secondaryContainer = Color(0xFF28275D), onSecondaryContainer = Color(0xFFE0E7FF),
                    tertiary = Color(0xFF34D399), onTertiary = Color(0xFF022C22),
                    tertiaryContainer = Color(0xFF0A3E32), onTertiaryContainer = Color(0xFFA7F3D0),
                    background = Color(0xFF06101F), onBackground = Color(0xFFF8FAFC),
                    surface = Color(0xFF10213A), onSurface = Color(0xFFF8FAFC),
                    surfaceVariant = Color(0xFF1A2F4E), onSurfaceVariant = Color(0xFFCBD5E1),
                    surfaceContainerLowest = Color(0xFF081426),
                    surfaceContainerLow = Color(0xFF0C1A30),
                    surfaceContainer = Color(0xFF11223D),
                    surfaceContainerHigh = Color(0xFF162A4A),
                    surfaceContainerHighest = Color(0xFF1C355C),
                    outline = Color(0xFF5D7699), outlineVariant = Color(0xFF2B4160),
                    error = Color(0xFFFB7185), onError = Color(0xFF4C0519),
                    errorContainer = Color(0xFF5F1426), onErrorContainer = Color(0xFFFFE4E6),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = true, isGlass = true, cardCornerRadius = 24.dp,
                    positive = Color(0xFF34D399), warning = Color(0xFFFBBF24), alert = Color(0xFFFB7185),
                    barPrimary = Color(0xFF38BDF8), barSecondary = Color(0xFFA5B4FC),
                    heroStart = Color(0xE60B1D3A), heroMid = Color(0xE61D4ED8), heroEnd = Color(0xE60E7490),
                    heroText = Color(0xFFF8FAFC), heroSubText = Color(0xFFBAE6FD),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0369A1), onPrimary = Color.White,
                    primaryContainer = Color(0xFFD0EAFF), onPrimaryContainer = Color(0xFF082F49),
                    secondary = Color(0xFF4F46E5), onSecondary = Color.White,
                    secondaryContainer = Color(0xFFE0E7FF), onSecondaryContainer = Color(0xFF1E1B4B),
                    tertiary = Color(0xFF047857), onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFCCFBF1), onTertiaryContainer = Color(0xFF064E3B),
                    background = Color(0xFFDCEBFF), onBackground = Color(0xFF0F172A),
                    surface = Color(0xFFF5F9FF), onSurface = Color(0xFF0F172A),
                    surfaceVariant = Color(0xFFE1EEFF), onSurfaceVariant = Color(0xFF334155),
                    surfaceContainerLowest = Color(0xFFFFFFFF),
                    surfaceContainerLow = Color(0xFFF3F8FF),
                    surfaceContainer = Color(0xFFEAF3FF),
                    surfaceContainerHigh = Color(0xFFE0ECFF),
                    surfaceContainerHighest = Color(0xFFD3E4FC),
                    outline = Color(0xFF64748B), outlineVariant = Color(0xFFBFD7F5),
                    error = Color(0xFFBE123C), onError = Color.White,
                    errorContainer = Color(0xFFFFE4E6), onErrorContainer = Color(0xFF881337),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = false, isGlass = true, cardCornerRadius = 24.dp,
                    positive = Color(0xFF047857), warning = Color(0xFFB45309), alert = Color(0xFFBE123C),
                    barPrimary = Color(0xFF0369A1), barSecondary = Color(0xFF4F46E5),
                    heroStart = Color(0xEB0369A1), heroMid = Color(0xEB4338CA), heroEnd = Color(0xEB0F766E),
                    heroText = Color.White, heroSubText = Color(0xFFE0F2FE),
                )
            }
        }

        ThemePaletteIds.SUNSET_TERRACOTTA -> {
            if (darkTheme) {
                darkColorScheme(
                    primary = Color(0xFFFB923C), onPrimary = Color(0xFF431407),
                    primaryContainer = Color(0xFF7C2D12), onPrimaryContainer = Color(0xFFFFEDD5),
                    secondary = Color(0xFFFBBF24), onSecondary = Color(0xFF451A03),
                    secondaryContainer = Color(0xFF3A2418), onSecondaryContainer = Color(0xFFFDE68A),
                    tertiary = Color(0xFF34D399), onTertiary = Color(0xFF022C22),
                    tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
                    background = Color(0xFF16100C), onBackground = Color(0xFFFFF7ED),
                    surface = Color(0xFF231914), onSurface = Color(0xFFFFF7ED),
                    surfaceVariant = Color(0xFF32241C), onSurfaceVariant = Color(0xFFC4A795),
                    outline = Color(0xFF573E31), outlineVariant = Color(0xFF3D2B22),
                    error = Color(0xFFFCA5A5), errorContainer = Color(0xFF450A0A),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = true, cardCornerRadius = 22.dp,
                    positive = Color(0xFF34D399), warning = Color(0xFFFBBF24), alert = Color(0xFFF87171),
                    barPrimary = Color(0xFFFB923C), barSecondary = Color(0xFF34D399),
                    heroStart = Color(0xFF431407), heroMid = Color(0xFF9A3412), heroEnd = Color(0xFFB45309),
                    heroText = Color(0xFFFFF7ED), heroSubText = Color(0xFFFED7AA),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFEA580C), onPrimary = Color.White,
                    primaryContainer = Color(0xFFFFEDD5), onPrimaryContainer = Color(0xFF7C2D12),
                    secondary = Color(0xFFD97706), onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFEF3C7), onSecondaryContainer = Color(0xFF78350F),
                    tertiary = Color(0xFF059669), onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF064E3B),
                    background = Color(0xFFFDF8F3), onBackground = Color(0xFF291A12),
                    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF291A12),
                    surfaceVariant = Color(0xFFF5ECE3), onSurfaceVariant = Color(0xFF7A5F50),
                    outline = Color(0xFFDFCBBB), outlineVariant = Color(0xFFEDE1D6),
                    error = Color(0xFFDC2626), errorContainer = Color(0xFFFEE2E2),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = false, cardCornerRadius = 22.dp,
                    positive = Color(0xFF059669), warning = Color(0xFFD97706), alert = Color(0xFFDC2626),
                    barPrimary = Color(0xFFEA580C), barSecondary = Color(0xFF059669),
                    heroStart = Color(0xFF7C2D12), heroMid = Color(0xFFEA580C), heroEnd = Color(0xFFD97706),
                    heroText = Color.White, heroSubText = Color(0xFFFFEDD5),
                )
            }
        }

        ThemePaletteIds.OCEAN_TEAL -> {
            if (darkTheme) {
                darkColorScheme(
                    primary = Color(0xFF38BDF8), onPrimary = Color(0xFF082F49),
                    primaryContainer = Color(0xFF0C4A6E), onPrimaryContainer = Color(0xFFE0F2FE),
                    secondary = Color(0xFF2DD4BF), onSecondary = Color(0xFF042F2E),
                    secondaryContainer = Color(0xFF0F2933), onSecondaryContainer = Color(0xFF99F6E4),
                    tertiary = Color(0xFFFBBF24), onTertiary = Color(0xFF451A03),
                    tertiaryContainer = Color(0xFF3F2B08), onTertiaryContainer = Color(0xFFFDE68A),
                    background = Color(0xFF07131A), onBackground = Color(0xFFF0F9FF),
                    surface = Color(0xFF0E202B), onSurface = Color(0xFFF0F9FF),
                    surfaceVariant = Color(0xFF16303F), onSurfaceVariant = Color(0xFF8FB0C2),
                    outline = Color(0xFF2A4E63), outlineVariant = Color(0xFF1B384A),
                    error = Color(0xFFFB7185), errorContainer = Color(0xFF4C0519),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = true, cardCornerRadius = 20.dp,
                    positive = Color(0xFF2DD4BF), warning = Color(0xFFFBBF24), alert = Color(0xFFFB7185),
                    barPrimary = Color(0xFF38BDF8), barSecondary = Color(0xFF2DD4BF),
                    heroStart = Color(0xFF082F49), heroMid = Color(0xFF0369A1), heroEnd = Color(0xFF0F766E),
                    heroText = Color(0xFFF0F9FF), heroSubText = Color(0xFFBAE6FD),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0284C7), onPrimary = Color.White,
                    primaryContainer = Color(0xFFE0F2FE), onPrimaryContainer = Color(0xFF0C4A6E),
                    secondary = Color(0xFF0D9488), onSecondary = Color.White,
                    secondaryContainer = Color(0xFFCCFBF1), onSecondaryContainer = Color(0xFF115E59),
                    tertiary = Color(0xFFD97706), onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF78350F),
                    background = Color(0xFFF0F9FF), onBackground = Color(0xFF0C1E2C),
                    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0C1E2C),
                    surfaceVariant = Color(0xFFE1F1FA), onSurfaceVariant = Color(0xFF48667A),
                    outline = Color(0xFFB5D6E8), outlineVariant = Color(0xFFD4E9F5),
                    error = Color(0xFFE11D48), errorContainer = Color(0xFFFFE4E6),
                ) to SffExtraTokens(
                    paletteId = paletteId, isDark = false, cardCornerRadius = 20.dp,
                    positive = Color(0xFF0D9488), warning = Color(0xFFD97706), alert = Color(0xFFE11D48),
                    barPrimary = Color(0xFF0284C7), barSecondary = Color(0xFF0D9488),
                    heroStart = Color(0xFF0C4A6E), heroMid = Color(0xFF0284C7), heroEnd = Color(0xFF0D9488),
                    heroText = Color.White, heroSubText = Color(0xFFE0F2FE),
                )
            }
        }

        else -> { // Crisp Neobank (default)
            if (darkTheme) {
                darkColorScheme(
                    primary = NeoDarkPrimary, onPrimary = Color(0xFF0B1F44),
                    primaryContainer = NeoDarkPrimaryContainer, onPrimaryContainer = NeoDarkOnPrimaryContainer,
                    secondary = NeoDarkPositive, onSecondary = Color(0xFF022C22),
                    secondaryContainer = NeoDarkSecondaryContainer, onSecondaryContainer = Color(0xFFBFDBFE),
                    tertiary = NeoDarkWarning, onTertiary = Color(0xFF451A03),
                    tertiaryContainer = Color(0xFF3F2B08), onTertiaryContainer = Color(0xFFFDE68A),
                    background = NeoDarkBg, onBackground = NeoDarkText,
                    surface = NeoDarkSurface, onSurface = NeoDarkText,
                    surfaceVariant = NeoDarkSurfaceVariant, onSurfaceVariant = NeoDarkMuted,
                    outline = Color(0xFF334155), outlineVariant = NeoDarkBorder,
                    error = NeoDarkAlert, errorContainer = Color(0xFF450A0A),
                ) to SffExtraTokens(
                    paletteId = ThemePaletteIds.NEOBANK, isDark = true, cardCornerRadius = 20.dp,
                    positive = NeoDarkPositive, warning = NeoDarkWarning, alert = NeoDarkAlert,
                    barPrimary = NeoDarkPositive, barSecondary = NeoDarkAlert,
                    heroStart = Color(0xFF0F172A), heroMid = Color(0xFF1E3A8A), heroEnd = Color(0xFF0F766E),
                    heroText = NeoDarkText, heroSubText = Color(0xFFBFDBFE),
                )
            } else {
                lightColorScheme(
                    primary = NeoLightPrimary, onPrimary = Color.White,
                    primaryContainer = NeoLightPrimaryContainer, onPrimaryContainer = NeoLightOnPrimaryContainer,
                    secondary = NeoLightPositive, onSecondary = Color.White,
                    secondaryContainer = NeoLightSecondaryContainer, onSecondaryContainer = Color(0xFF1E3A8A),
                    tertiary = NeoLightWarning, onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF78350F),
                    background = NeoLightBg, onBackground = NeoLightText,
                    surface = NeoLightSurface, onSurface = NeoLightText,
                    surfaceVariant = NeoLightSurfaceVariant, onSurfaceVariant = NeoLightMuted,
                    outline = Color(0xFFCBD5E1), outlineVariant = NeoLightBorder,
                    error = NeoLightAlert, errorContainer = Color(0xFFFEE2E2),
                ) to SffExtraTokens(
                    paletteId = ThemePaletteIds.NEOBANK, isDark = false, cardCornerRadius = 20.dp,
                    positive = NeoLightPositive, warning = NeoLightWarning, alert = NeoLightAlert,
                    barPrimary = NeoLightPositive, barSecondary = NeoLightAlert,
                    heroStart = Color(0xFF1E3A8A), heroMid = Color(0xFF2563EB), heroEnd = Color(0xFF0284C7),
                    heroText = Color.White, heroSubText = Color(0xFFDBEAFE),
                )
            }
        }
    }

    val shapes = Shapes(
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(extras.cardCornerRadius),
        large = RoundedCornerShape(extras.cardCornerRadius + 4.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

    val clampedScale = fontScale.coerceIn(0.85f, 1.32f)
    val extrasWithScale = extras.copy(fontScale = clampedScale)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity()
            if (activity != null) {
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalSffTokens provides extrasWithScale) {
        MaterialTheme(
            colorScheme = colors,
            typography = scaledTypography(clampedScale),
            shapes = shapes,
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
                content()
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
