package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestGreenPrimary,
    onPrimary = PureWhite,
    primaryContainer = LeafGreenSoft,
    onPrimaryContainer = ForestGreenDark,
    secondary = EmeraldGreen,
    onSecondary = PureWhite,
    secondaryContainer = LeafGreenSoft,
    onSecondaryContainer = ForestGreenPrimary,
    tertiary = LeafGreenAccent,
    onTertiary = PureWhite,
    background = MintMistSurface,
    onBackground = DeepSlateText,
    surface = PureWhite,
    onSurface = DeepSlateText,
    surfaceVariant = LeafGreenSoft,
    onSurfaceVariant = MutedSlateText,
    outline = SoftOutline,
    error = AlertCrimson,
    onError = PureWhite,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = LeafGreenBright,
    onPrimary = ForestGreenDark,
    primaryContainer = ForestGreenPrimary,
    onPrimaryContainer = LeafGreenSoft,
    secondary = LeafGreenAccent,
    onSecondary = ForestGreenDark,
    secondaryContainer = DarkCard,
    onSecondaryContainer = LeafGreenBright,
    tertiary = HarvestGold,
    onTertiary = ForestGreenDark,
    background = DarkSurface,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceVariant,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkCard,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    error = AlertCrimson,
    onError = PureWhite,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson
)

private val HdTaniShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HdTaniTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = HdTaniShapes,
        content = content
    )
}
