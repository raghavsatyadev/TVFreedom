package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.tvfreedom.resources.Res
import io.github.raghavsatyadev.tvfreedom.resources.gflex_variable
import org.jetbrains.compose.resources.Font

private const val TabularNumerals = "tnum"
private const val ExpressiveRond = 55f
private const val BodyRond = 20f

@OptIn(ExperimentalTextApi::class)
@Composable
private fun tvFreedomFontFamily(
    opsz: Float,
    rond: Float,
    wdth: Float = 100f,
    isDark: Boolean = true,
): FontFamily {
    val grade = if (isDark) -25 else 0
    val weights = listOf(
        FontWeight.Light,
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.SemiBold,
        FontWeight.Bold,
    )
    return FontFamily(
        weights.map { weight ->
            Font(
                resource = Res.font.gflex_variable,
                weight = weight,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(weight.weight),
                    FontVariation.width(wdth),
                    FontVariation.grade(grade),
                    FontVariation.Setting("opsz", opsz),
                    FontVariation.Setting("ROND", rond),
                )
            )
        }
    )
}

@Composable
internal fun tvFreedomTypography(isDark: Boolean): Typography {
    val displayFamily = tvFreedomFontFamily(opsz = 84f, rond = ExpressiveRond, wdth = 104f, isDark = isDark)
    val headlineFamily = tvFreedomFontFamily(opsz = 32f, rond = ExpressiveRond, wdth = 102f, isDark = isDark)
    val titleFamily = tvFreedomFontFamily(opsz = 20f, rond = ExpressiveRond, wdth = 100f, isDark = isDark)
    val bodyFamily = tvFreedomFontFamily(opsz = 16f, rond = BodyRond, wdth = 100f, isDark = isDark)
    val labelFamily = tvFreedomFontFamily(opsz = 14f, rond = 40f, wdth = 100f, isDark = isDark)

    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 54.sp,
            lineHeight = 60.sp,
            letterSpacing = (-1.1).sp,
            fontFeatureSettings = TabularNumerals,
        ),
        displayMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 42.sp,
            lineHeight = 48.sp,
            letterSpacing = (-0.7).sp,
            fontFeatureSettings = TabularNumerals,
        ),
        displaySmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = TabularNumerals,
        ),
        headlineLarge = TextStyle(
            fontFamily = headlineFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = TabularNumerals,
        ),
        headlineMedium = TextStyle(
            fontFamily = headlineFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.25).sp,
            fontFeatureSettings = TabularNumerals,
        ),
        headlineSmall = TextStyle(
            fontFamily = headlineFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.15).sp,
            fontFeatureSettings = TabularNumerals,
        ),
        titleLarge = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = 0.sp,
            fontFeatureSettings = TabularNumerals,
        ),
        titleMedium = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.1.sp,
            fontFeatureSettings = TabularNumerals,
        ),
        titleSmall = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            fontFeatureSettings = TabularNumerals,
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.2.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.15.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.2.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = labelFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            fontFeatureSettings = TabularNumerals,
        ),
        labelMedium = TextStyle(
            fontFamily = labelFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
            fontFeatureSettings = TabularNumerals,
        ),
        labelSmall = TextStyle(
            fontFamily = labelFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.3.sp,
            fontFeatureSettings = TabularNumerals,
        ),
    )
}

/** Material 3 Expressive theme with Google Sans Flex variable typography and violet-indigo dusk palette. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TvFreedomTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) BrandDarkScheme else BrandLightScheme
    val badgeTones = if (darkTheme) DarkPackageBadgeTones else LightPackageBadgeTones
    CompositionLocalProvider(LocalPackageBadgeTones provides badgeTones) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = tvFreedomTypography(isDark = darkTheme),
            content = content,
        )
    }
}
