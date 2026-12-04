// Curated Material 3 Expressive violet-indigo dusk & warm alabaster palette for TVFreedom,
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

// Light — calm warm alabaster (#FAF9FC) with royal violet-indigo accents
private val primaryLight = Color(0xFF524CA4)
private val onPrimaryLight = Color(0xFFFCFAFF)
private val primaryContainerLight = Color(0xFFDFDCFF)
private val onPrimaryContainerLight = Color(0xFF1A1264)
private val inversePrimaryLight = Color(0xFFC4BFFF)
private val secondaryLight = Color(0xFF5C5875)
private val onSecondaryLight = Color(0xFFFFFFFF)
private val secondaryContainerLight = Color(0xFFE3DFF9)
private val onSecondaryContainerLight = Color(0xFF1A172F)
private val tertiaryLight = Color(0xFF1A6B54)
private val onTertiaryLight = Color(0xFFF2FFF9)
private val tertiaryContainerLight = Color(0xFFC2F2DF)
private val onTertiaryContainerLight = Color(0xFF002117)
private val backgroundLight = Color(0xFFFAF9FC)
private val onBackgroundLight = Color(0xFF1D1A2B)
private val surfaceLight = Color(0xFFFAF9FC)
private val onSurfaceLight = Color(0xFF1D1A2B)
private val surfaceVariantLight = Color(0xFFE5E1F2)
private val onSurfaceVariantLight = Color(0xFF49455A)
private val surfaceTintLight = Color(0xFF524CA4)
private val inverseSurfaceLight = Color(0xFF312E40)
private val inverseOnSurfaceLight = Color(0xFFF4EFFC)
private val errorLight = Color(0xFFAC3149)
private val onErrorLight = Color(0xFFFFF7F7)
private val errorContainerLight = Color(0xFFFFD9DE)
private val onErrorContainerLight = Color(0xFF40000F)
private val outlineLight = Color(0xFF7A758C)
private val outlineVariantLight = Color(0xFFCAC4DA)
private val scrimLight = Color(0xFF000000)
private val surfaceBrightLight = Color(0xFFFDFAFF)
private val surfaceContainerLowestLight = Color(0xFFFFFFFF)
private val surfaceContainerLowLight = Color(0xFFF3F1F8)
private val surfaceContainerLight = Color(0xFFEDEAF4)
private val surfaceContainerHighLight = Color(0xFFE7E3EE)
private val surfaceContainerHighestLight = Color(0xFFE1DCE9)
private val surfaceDimLight = Color(0xFFDAD4E3)
private val primaryFixedLight = Color(0xFFDFDCFF)
private val primaryFixedDimLight = Color(0xFFC4BFFF)
private val onPrimaryFixedLight = Color(0xFF1A1264)
private val onPrimaryFixedVariantLight = Color(0xFF3B358B)
private val secondaryFixedLight = Color(0xFFE3DFF9)
private val secondaryFixedDimLight = Color(0xFFC7C2DC)
private val onSecondaryFixedLight = Color(0xFF1A172F)
private val onSecondaryFixedVariantLight = Color(0xFF44415C)
private val tertiaryFixedLight = Color(0xFFC2F2DF)
private val tertiaryFixedDimLight = Color(0xFFA6D6C3)
private val onTertiaryFixedLight = Color(0xFF002117)
private val onTertiaryFixedVariantLight = Color(0xFF00513D)

// Dark — warm violet-indigo dusk (#13101F, #0D0B16 lowest, #1B172B..#2C2642 containers)
private val primaryDark = Color(0xFFC6BFFF)
private val onPrimaryDark = Color(0xFF282173)
private val primaryContainerDark = Color(0xFF3E3888)
private val onPrimaryContainerDark = Color(0xFFE3DFFF)
private val inversePrimaryDark = Color(0xFF524CA4)
private val secondaryDark = Color(0xFFC7C2DC)
private val onSecondaryDark = Color(0xFF302C46)
private val secondaryContainerDark = Color(0xFF322D48)
private val onSecondaryContainerDark = Color(0xFFE4DFFA)
private val tertiaryDark = Color(0xFF8AD8BA)
private val onTertiaryDark = Color(0xFF003829)
private val tertiaryContainerDark = Color(0xFF163B2D)
private val onTertiaryContainerDark = Color(0xFFB5F4DA)
private val backgroundDark = Color(0xFF13101F)
private val onBackgroundDark = Color(0xFFECE6FA)
private val surfaceDark = Color(0xFF13101F)
private val onSurfaceDark = Color(0xFFECE6FA)
private val surfaceVariantDark = Color(0xFF2E2845)
private val onSurfaceVariantDark = Color(0xFFC5BDD9)
private val surfaceTintDark = Color(0xFFC6BFFF)
private val inverseSurfaceDark = Color(0xFFECE6FA)
private val inverseOnSurfaceDark = Color(0xFF2F2A40)
private val errorDark = Color(0xFFFFB2BC)
private val onErrorDark = Color(0xFF66001D)
private val errorContainerDark = Color(0xFF8A1632)
private val onErrorContainerDark = Color(0xFFFFD9DE)
private val outlineDark = Color(0xFF938BA8)
private val outlineVariantDark = Color(0xFF47405C)
private val scrimDark = Color(0xFF000000)
private val surfaceBrightDark = Color(0xFF362F50)
private val surfaceContainerLowestDark = Color(0xFF0D0B16)
private val surfaceContainerLowDark = Color(0xFF1B172B)
private val surfaceContainerDark = Color(0xFF201C33)
private val surfaceContainerHighDark = Color(0xFF26213B)
private val surfaceContainerHighestDark = Color(0xFF2C2642)
private val surfaceDimDark = Color(0xFF100D1B)
private val primaryFixedDark = Color(0xFFDFDCFF)
private val primaryFixedDimDark = Color(0xFFC4BFFF)
private val onPrimaryFixedDark = Color(0xFF1A1264)
private val onPrimaryFixedVariantDark = Color(0xFF3B358B)
private val secondaryFixedDark = Color(0xFFE3DFF9)
private val secondaryFixedDimDark = Color(0xFFC7C2DC)
private val onSecondaryFixedDark = Color(0xFF1A172F)
private val onSecondaryFixedVariantDark = Color(0xFF44415C)
private val tertiaryFixedDark = Color(0xFFC2F2DF)
private val tertiaryFixedDimDark = Color(0xFFA6D6C3)
private val onTertiaryFixedDark = Color(0xFF002117)
private val onTertiaryFixedVariantDark = Color(0xFF00513D)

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
