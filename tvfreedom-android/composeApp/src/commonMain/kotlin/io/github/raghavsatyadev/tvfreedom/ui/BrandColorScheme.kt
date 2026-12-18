// Plum and ember palette taken from the TVFreedom logo (plum TV, coral-orange wing),
// plus semantic Safe / Caution / Blocked package badge tones.

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class BadgeTone(
    val container: Color,
    val onContainer: Color,
    val accent: Color,
)

@Immutable
data class PackageBadgeTones(
    val safe: BadgeTone,
    val caution: BadgeTone,
    val blocked: BadgeTone,
)

enum class PackageSafetyKind { SAFE, CAUTION, BLOCKED }

internal val DarkPackageBadgeTones = PackageBadgeTones(
    safe = BadgeTone(
        container = Color(0xFF163829),
        onContainer = Color(0xFFA8F2CC),
        accent = Color(0xFF4ADE94),
    ),
    caution = BadgeTone(
        container = Color(0xFF3D2E12),
        onContainer = Color(0xFFFDE09D),
        accent = Color(0xFFF6BE4F),
    ),
    blocked = BadgeTone(
        container = Color(0xFF421A26),
        onContainer = Color(0xFFFFC2CE),
        accent = Color(0xFFFF7A93),
    ),
)

internal val LightPackageBadgeTones = PackageBadgeTones(
    safe = BadgeTone(
        container = Color(0xFFD8F5E6),
        onContainer = Color(0xFF0B3B24),
        accent = Color(0xFF186B43),
    ),
    caution = BadgeTone(
        container = Color(0xFFFEF0CA),
        onContainer = Color(0xFF422C00),
        accent = Color(0xFF8C5E00),
    ),
    blocked = BadgeTone(
        container = Color(0xFFFFDDE3),
        onContainer = Color(0xFF4B091B),
        accent = Color(0xFFAB2946),
    ),
)

val LocalPackageBadgeTones = staticCompositionLocalOf { DarkPackageBadgeTones }

// Light
private val primaryLight = Color(0xFF832E5C)
private val onPrimaryLight = Color(0xFFFFFFFF)
private val primaryContainerLight = Color(0xFFFFD8E7)
private val onPrimaryContainerLight = Color(0xFF4C0030)
private val inversePrimaryLight = Color(0xFFFFAFD3)
private val secondaryLight = Color(0xFF735666)
private val onSecondaryLight = Color(0xFFFFFFFF)
private val secondaryContainerLight = Color(0xFFFED8EB)
private val onSecondaryContainerLight = Color(0xFF331D2A)
private val tertiaryLight = Color(0xFFAD3301)
private val onTertiaryLight = Color(0xFFFFFFFF)
private val tertiaryContainerLight = Color(0xFFFFDBD0)
private val onTertiaryContainerLight = Color(0xFF481000)
private val backgroundLight = Color(0xFFFFF8F8)
private val onBackgroundLight = Color(0xFF231B1F)
private val surfaceLight = Color(0xFFFFF8F8)
private val onSurfaceLight = Color(0xFF231B1F)
private val surfaceVariantLight = Color(0xFFF4E0E7)
private val onSurfaceVariantLight = Color(0xFF504348)
private val surfaceTintLight = Color(0xFF832E5C)
private val inverseSurfaceLight = Color(0xFF372E32)
private val inverseOnSurfaceLight = Color(0xFFF9EEF0)
private val errorLight = Color(0xFFBB152B)
private val onErrorLight = Color(0xFFFFFFFF)
private val errorContainerLight = Color(0xFFFFDAD8)
private val onErrorContainerLight = Color(0xFF50000A)
private val outlineLight = Color(0xFF827379)
private val outlineVariantLight = Color(0xFFD4C2C8)
private val scrimLight = Color(0xFF000000)
private val surfaceBrightLight = Color(0xFFFFF8F8)
private val surfaceContainerLowestLight = Color(0xFFFFFFFF)
private val surfaceContainerLowLight = Color(0xFFFCF1F3)
private val surfaceContainerLight = Color(0xFFF7EBEE)
private val surfaceContainerHighLight = Color(0xFFF2E5E8)
private val surfaceContainerHighestLight = Color(0xFFEDDFE3)
private val surfaceDimLight = Color(0xFFE4D7DA)
private val primaryFixedLight = Color(0xFFFFD8E7)
private val primaryFixedDimLight = Color(0xFFFFAFD3)
private val onPrimaryFixedLight = Color(0xFF3D0026)
private val onPrimaryFixedVariantLight = Color(0xFF7A2755)
private val secondaryFixedLight = Color(0xFFFED8EB)
private val secondaryFixedDimLight = Color(0xFFE1BDCF)
private val onSecondaryFixedLight = Color(0xFF2A1422)
private val onSecondaryFixedVariantLight = Color(0xFF593F4E)
private val tertiaryFixedLight = Color(0xFFFFDBD0)
private val tertiaryFixedDimLight = Color(0xFFFFB59E)
private val onTertiaryFixedLight = Color(0xFF3A0B00)
private val onTertiaryFixedVariantLight = Color(0xFF842500)

// Dark
private val primaryDark = Color(0xFFFFAFD3)
private val onPrimaryDark = Color(0xFF520235)
private val primaryContainerDark = Color(0xFF742250)
private val onPrimaryContainerDark = Color(0xFFFFDCE9)
private val inversePrimaryDark = Color(0xFF832E5C)
private val secondaryDark = Color(0xFFE1BDCF)
private val onSecondaryDark = Color(0xFF38212F)
private val secondaryContainerDark = Color(0xFF543A49)
private val onSecondaryContainerDark = Color(0xFFFFDCED)
private val tertiaryDark = Color(0xFFFFB59E)
private val onTertiaryDark = Color(0xFF4F1200)
private val tertiaryContainerDark = Color(0xFF7C2200)
private val onTertiaryContainerDark = Color(0xFFFFDED5)
private val backgroundDark = Color(0xFF1B1216)
private val onBackgroundDark = Color(0xFFEFE2E6)
private val surfaceDark = Color(0xFF1B1216)
private val onSurfaceDark = Color(0xFFEFE2E6)
private val surfaceVariantDark = Color(0xFF44353C)
private val onSurfaceVariantDark = Color(0xFFCEBCC3)
private val surfaceTintDark = Color(0xFFFFAFD3)
private val inverseSurfaceDark = Color(0xFFEFE2E6)
private val inverseOnSurfaceDark = Color(0xFF362B30)
private val errorDark = Color(0xFFFFB3B0)
private val onErrorDark = Color(0xFF58000C)
private val errorContainerDark = Color(0xFF811921)
private val onErrorContainerDark = Color(0xFFFFDEDC)
private val outlineDark = Color(0xFF97878D)
private val outlineVariantDark = Color(0xFF504047)
private val scrimDark = Color(0xFF000000)
private val surfaceBrightDark = Color(0xFF43353B)
private val surfaceContainerLowestDark = Color(0xFF130C0F)
private val surfaceContainerLowDark = Color(0xFF22181C)
private val surfaceContainerDark = Color(0xFF281C22)
private val surfaceContainerHighDark = Color(0xFF31242A)
private val surfaceContainerHighestDark = Color(0xFF3A2D33)
private val surfaceDimDark = Color(0xFF190F14)
private val primaryFixedDark = Color(0xFFFFD8E7)
private val primaryFixedDimDark = Color(0xFFFFAFD3)
private val onPrimaryFixedDark = Color(0xFF3D0026)
private val onPrimaryFixedVariantDark = Color(0xFF7A2755)
private val secondaryFixedDark = Color(0xFFFED8EB)
private val secondaryFixedDimDark = Color(0xFFE1BDCF)
private val onSecondaryFixedDark = Color(0xFF2A1422)
private val onSecondaryFixedVariantDark = Color(0xFF593F4E)
private val tertiaryFixedDark = Color(0xFFFFDBD0)
private val tertiaryFixedDimDark = Color(0xFFFFB59E)
private val onTertiaryFixedDark = Color(0xFF3A0B00)
private val onTertiaryFixedVariantDark = Color(0xFF842500)

internal val BrandLightScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    inversePrimary = inversePrimaryLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    surfaceTint = surfaceTintLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceDim = surfaceDimLight,
    primaryFixed = primaryFixedLight,
    primaryFixedDim = primaryFixedDimLight,
    onPrimaryFixed = onPrimaryFixedLight,
    onPrimaryFixedVariant = onPrimaryFixedVariantLight,
    secondaryFixed = secondaryFixedLight,
    secondaryFixedDim = secondaryFixedDimLight,
    onSecondaryFixed = onSecondaryFixedLight,
    onSecondaryFixedVariant = onSecondaryFixedVariantLight,
    tertiaryFixed = tertiaryFixedLight,
    tertiaryFixedDim = tertiaryFixedDimLight,
    onTertiaryFixed = onTertiaryFixedLight,
    onTertiaryFixedVariant = onTertiaryFixedVariantLight,
)

internal val BrandDarkScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    inversePrimary = inversePrimaryDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    surfaceTint = surfaceTintDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceDim = surfaceDimDark,
    primaryFixed = primaryFixedDark,
    primaryFixedDim = primaryFixedDimDark,
    onPrimaryFixed = onPrimaryFixedDark,
    onPrimaryFixedVariant = onPrimaryFixedVariantDark,
    secondaryFixed = secondaryFixedDark,
    secondaryFixedDim = secondaryFixedDimDark,
    onSecondaryFixed = onSecondaryFixedDark,
    onSecondaryFixedVariant = onSecondaryFixedVariantDark,
    tertiaryFixed = tertiaryFixedDark,
    tertiaryFixedDim = tertiaryFixedDimDark,
    onTertiaryFixed = onTertiaryFixedDark,
    onTertiaryFixedVariant = onTertiaryFixedVariantDark,
)
