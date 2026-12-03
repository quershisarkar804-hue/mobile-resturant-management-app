package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldVibrant,
    onPrimary = CharcoalDeep,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldContainerLight,
    secondary = GoldBright,
    onSecondary = CharcoalDeep,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldContainerLight,
    tertiary = GoldAccent,
    background = CharcoalDeep,
    onBackground = TextWhite,
    surface = CharcoalSurface,
    onSurface = TextWhite,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = TextMutedDark,
    outline = CharcoalBorder,
    error = CrimsonErrorDark
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhiteSurface,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldDeep,
    secondary = GoldAccent,
    onSecondary = CharcoalDeep,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = CharcoalDeep,
    tertiary = CharcoalSurface,
    background = IvoryBackground,
    onBackground = TextInk,
    surface = PureWhiteSurface,
    onSurface = TextInk,
    surfaceVariant = SoftMistSurface,
    onSurfaceVariant = TextMutedLight,
    outline = LightBorder,
    error = CrimsonError
)

private val RestaurantFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RestaurantFlowTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = RestaurantFlowTypography,
        shapes = RestaurantFlowShapes,
        content = content
    )
}
