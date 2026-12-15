package com.desktouchpad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SurfaceDeep = Color(0xFF0B0E14)
val SurfacePad = Color(0xFF131822)
val SurfaceButton = Color(0xFF1A2230)
val SurfaceButtonPressed = Color(0xFF26354D)
val AccentBlue = Color(0xFF60A5FA)
val AccentGreen = Color(0xFF34D399)
val AccentAmber = Color(0xFFFBBF24)
val AccentRed = Color(0xFFF87171)
val BorderSubtle = Color(0xFF242D3D)

private val DeskDarkColors = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color(0xFF0A192F),
    secondary = Color(0xFF94A3B8),
    background = SurfaceDeep,
    surface = SurfacePad,
    surfaceVariant = SurfaceButton,
    onBackground = Color(0xFFE2E8F0),
    onSurface = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = BorderSubtle,
)

@Composable
fun DeskTouchpadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DeskDarkColors,
        content = content,
    )
}
