package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = OceanTeal,
    onPrimary = Color.White,
    primaryContainer = OceanTealContainer,
    onPrimaryContainer = OnOceanTealContainer,
    secondary = Terracotta,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = SageGreen,
    onTertiary = Color.White,
    tertiaryContainer = SageGreenContainer,
    onTertiaryContainer = OnSageGreenContainer,
    background = WashiIvory,
    onBackground = InkCharcoal,
    surface = WashiSurface,
    onSurface = InkCharcoal,
    surfaceVariant = WashiSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = WashiOutline,
    outlineVariant = WashiOutlineVariant,
    error = Color(0xFFB83227),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = CoastalAqua,
    onPrimary = OnCoastalAqua,
    primaryContainer = CoastalAquaContainer,
    onPrimaryContainer = OnCoastalAquaContainer,
    secondary = ApricotCoral,
    onSecondary = OnApricotCoral,
    secondaryContainer = ApricotCoralContainer,
    onSecondaryContainer = OnApricotCoralContainer,
    tertiary = MintSage,
    onTertiary = OnMintSage,
    tertiaryContainer = MintSageContainer,
    onTertiaryContainer = OnMintSageContainer,
    background = MidnightSlate,
    onBackground = PaperLight,
    surface = MidnightSurface,
    onSurface = PaperLight,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = PaperMuted,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineVariant,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TabijitakuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
