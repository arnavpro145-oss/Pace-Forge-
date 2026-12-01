package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val PaceForgeDarkColorScheme = darkColorScheme(
    primary = ForgeEmber,
    onPrimary = Color.White,
    primaryContainer = ForgeEmberSoft,
    onPrimaryContainer = Color(0xFFFFB59C),
    secondary = ElectricVolt,
    onSecondary = ObsidianCarbon,
    secondaryContainer = ElectricVoltSoft,
    onSecondaryContainer = ElectricVolt,
    tertiary = CyanPulse,
    onTertiary = ObsidianCarbon,
    tertiaryContainer = CyanPulseSoft,
    onTertiaryContainer = CyanPulse,
    background = ObsidianCarbon,
    onBackground = FrostWhite,
    surface = ForgedSlate,
    onSurface = FrostWhite,
    surfaceVariant = SteelSurface,
    onSurfaceVariant = SlateMuted,
    outline = SteelBorder,
    outlineVariant = Color(0xFF222B3B),
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonAlertSoft,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val PaceForgeLightColorScheme = lightColorScheme(
    primary = ForgeEmber,
    onPrimary = Color.White,
    secondary = Color(0xFF3F6212),
    onSecondary = Color.White,
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightOnCanvas,
    surface = LightSurface,
    onSurface = LightOnCanvas,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = CrimsonAlert,
    onError = Color.White
)

val PaceForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PaceForgeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PaceForgeDarkColorScheme else PaceForgeLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = PaceForgeTypography,
        shapes = PaceForgeShapes,
        content = content
    )
}
