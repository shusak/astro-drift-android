package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AstroDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnCyan,
    primaryContainer = HudSurfaceElevated,
    onPrimaryContainer = CyanGlow,
    secondary = SolarAmber,
    onSecondary = OnAmber,
    secondaryContainer = ColorTokens.AmberContainer,
    onSecondaryContainer = AmberGlow,
    tertiary = VioletChrono,
    onTertiary = StarlightWhite,
    background = VoidBlack,
    onBackground = StarlightWhite,
    surface = HudSurface,
    onSurface = StarlightWhite,
    surfaceVariant = HudSurfaceElevated,
    onSurfaceVariant = TelemetryMuted,
    outline = HudBorder,
    error = CrimsonAlert,
    onError = StarlightWhite,
    errorContainer = CrimsonContainer,
    onErrorContainer = StarlightWhite
)

private object ColorTokens {
    val AmberContainer = androidx.compose.ui.graphics.Color(0xFF3B2305)
}

val AstroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun AstroDriftTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AstroDarkColorScheme,
        typography = AstroTypography,
        shapes = AstroShapes,
        content = content
    )
}
