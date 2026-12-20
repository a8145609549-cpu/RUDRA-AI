package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RudraLightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = OnTerracottaPrimary,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = OnTerracottaContainer,
    secondary = IndigoTealSecondary,
    onSecondary = OnIndigoTealSecondary,
    secondaryContainer = IndigoTealContainer,
    onSecondaryContainer = OnIndigoTealContainer,
    tertiary = WarmGoldTertiary,
    onTertiary = OnWarmGoldTertiary,
    tertiaryContainer = WarmGoldContainer,
    onTertiaryContainer = OnWarmGoldContainer,
    background = IvoryBackground,
    onBackground = CharcoalInk,
    surface = IvorySurface,
    onSurface = CharcoalInk,
    surfaceVariant = SoftClaySurface,
    onSurfaceVariant = WarmStoneText,
    surfaceContainerLowest = AlabasterCard,
    surfaceContainerLow = IvorySurface,
    surfaceContainer = SoftClaySurface,
    surfaceContainerHigh = IvorySurfaceDim,
    outline = WarmBorder,
    outlineVariant = WarmBorderSubtle,
    error = ErrorCrimson,
    onError = OnErrorCrimson,
    errorContainer = ErrorContainerWarm,
    onErrorContainer = OnErrorContainerWarm,
)

private val RudraDarkColorScheme = darkColorScheme(
    primary = DarkTerracottaPrimary,
    onPrimary = DarkOnTerracottaPrimary,
    primaryContainer = DarkTerracottaContainer,
    onPrimaryContainer = DarkOnTerracottaContainer,
    secondary = DarkIndigoTealSecondary,
    onSecondary = DarkOnIndigoTealSecondary,
    secondaryContainer = DarkIndigoTealContainer,
    onSecondaryContainer = DarkOnIndigoTealContainer,
    tertiary = DarkGoldTertiary,
    onTertiary = DarkOnGoldTertiary,
    tertiaryContainer = DarkGoldContainer,
    onTertiaryContainer = DarkOnGoldContainer,
    background = DarkEspressoBackground,
    onBackground = DarkParchmentText,
    surface = DarkEspressoSurface,
    onSurface = DarkParchmentText,
    surfaceVariant = DarkElevatedSurface,
    onSurfaceVariant = DarkWarmMutedText,
    surfaceContainerLowest = DarkCardSurface,
    surfaceContainerLow = DarkCardSurface,
    surfaceContainer = DarkElevatedSurface,
    surfaceContainerHigh = DarkBorder,
    outline = DarkBorder,
    outlineVariant = DarkElevatedSurface,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

private val RudraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RudraAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Use our intentional warm terracotta & ivory editorial palette across all Android versions
    val colorScheme = if (darkTheme) RudraDarkColorScheme else RudraLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RudraTypography,
        shapes = RudraShapes,
        content = content,
    )
}
