package com.kanzati.prescriptioneye.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Prescription Eye colour scheme.
 *
 * Design goals:
 *  - High-contrast primary teal for clear button visibility
 *  - Warm background to reduce eye strain during low-light reading
 *  - Accessible text contrast ratio ≥ 4.5:1 (WCAG AA)
 *
 * Dynamic colour (Monet) is intentionally disabled: the app needs a
 * consistent medical-looking palette regardless of wallpaper.
 */
private val LightColorScheme = lightColorScheme(
    primary          = Teal40,
    onPrimary        = SurfaceWhite,
    primaryContainer = Teal80,
    onPrimaryContainer = Teal20,
    secondary        = Amber40,
    onSecondary      = SurfaceWhite,
    secondaryContainer = Amber80,
    background       = NeutralGray,
    surface          = SurfaceWhite,
    onBackground     = Teal20,
    onSurface        = Teal20,
    error            = Color(0xFFC62828),
)

private val DarkColorScheme = darkColorScheme(
    primary          = Teal90Dark,
    onPrimary        = SurfaceDark,
    primaryContainer = Teal60,
    onPrimaryContainer = SurfaceWhite,
    secondary        = Amber80,
    onSecondary      = SurfaceDark,
    background       = SurfaceDark,
    surface          = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
    onBackground     = SurfaceWhite,
    onSurface        = SurfaceWhite,
)

@Composable
fun PrescriptionEyeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
