package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * Disciplined 8dp Android Layout Grid & Shape Tokens.
 */
object Grid {
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space20 = 20.dp
    val Space24 = 24.dp
    val Hairline = 0.75.dp
    val CardRadius = 20.dp
    val InnerRadius = 14.dp
    val SheetRadius = 24.dp
}

private val LensLinkLightColorScheme = lightColorScheme(
    primary = SoftNeonBlue,
    onPrimary = OnSoftNeonBlue,
    primaryContainer = SoftNeonBlueTint,
    onPrimaryContainer = OnSoftNeonBlueTint,
    secondary = SoftNeonGreen,
    onSecondary = OnSoftNeonGreen,
    secondaryContainer = SoftNeonGreenTint,
    onSecondaryContainer = OnSoftNeonGreenTint,
    tertiary = SoftIceCyan,
    onTertiary = PureWhite,
    tertiaryContainer = SoftIceCyanTint,
    onTertiaryContainer = OnSoftIceCyanTint,
    error = SoftCrimson,
    onError = OnSoftCrimson,
    errorContainer = SoftCrimsonTint,
    onErrorContainer = OnSoftCrimsonTint,
    background = SoftCanvas,
    onBackground = UberInk,
    surface = PureWhite,
    onSurface = UberInk,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = UberInkSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SoftCanvas,
    surfaceContainer = PureWhite,
    surfaceContainerHigh = SurfaceMuted,
    surfaceContainerHighest = SurfacePill,
    outline = StrongBorder,
    outlineVariant = HairlineBorder,
)

private val LensLinkShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun LensLinkTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = LensLinkLightColorScheme,
        typography = LensLinkTypography,
        shapes = LensLinkShapes,
        content = content,
    )
}
