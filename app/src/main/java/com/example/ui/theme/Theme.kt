package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = OnCobalt,
    primaryContainer = SkyContainer,
    onPrimaryContainer = OnSkyContainer,
    secondary = JadeSecondary,
    onSecondary = OnJade,
    secondaryContainer = JadeContainer,
    onSecondaryContainer = OnJadeContainer,
    tertiary = TerracottaTertiary,
    onTertiary = OnTerracotta,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = AlabasterBackground,
    onBackground = InkOnBackground,
    surface = SurfaceWhite,
    onSurface = InkOnBackground,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHighest,
    outline = OutlineSubtle,
    outlineVariant = OutlineHairline,
    error = ErrorRed,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColors = darkColorScheme(
    primary = DarkCobaltPrimary,
    onPrimary = DarkOnCobalt,
    primaryContainer = DarkSkyContainer,
    onPrimaryContainer = DarkOnSkyContainer,
    secondary = DarkJadeSecondary,
    onSecondary = DarkOnJade,
    secondaryContainer = DarkJadeContainer,
    onSecondaryContainer = DarkOnJadeContainer,
    tertiary = DarkTerracottaTertiary,
    onTertiary = DarkOnTerracotta,
    tertiaryContainer = DarkTerracottaContainer,
    onTertiaryContainer = DarkOnTerracottaContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutlineSubtle,
    outlineVariant = DarkOutlineHairline,
    error = DarkErrorRed,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

val BuscadorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BuscadorMxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BuscadorTypography,
        shapes = BuscadorShapes,
        content = content
    )
}
