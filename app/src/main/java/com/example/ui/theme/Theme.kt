package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CartridgeColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = InkOutline,
    primaryContainer = CartridgeSlateRaised,
    onPrimaryContainer = BrassHighlight,
    secondary = CeruleanSky,
    onSecondary = InkOutline,
    secondaryContainer = CartridgeSlate,
    onSecondaryContainer = CeruleanHighlight,
    tertiary = EmeraldJade,
    onTertiary = InkOutline,
    tertiaryContainer = CartridgeSlateRaised,
    onTertiaryContainer = EmeraldHighlight,
    background = CartridgeSlateDeep,
    onBackground = ParchmentIvory,
    surface = CartridgeSlate,
    onSurface = ParchmentIvory,
    surfaceVariant = CartridgeSlateRaised,
    onSurfaceVariant = ParchmentMuted,
    outline = CartridgeSlateBorder,
    error = TerracottaRed,
    onError = ParchmentIvory
)

val CartridgeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun PixelFlapTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CartridgeColorScheme,
        typography = ArcadeTypography,
        shapes = CartridgeShapes,
        content = content
    )
}
