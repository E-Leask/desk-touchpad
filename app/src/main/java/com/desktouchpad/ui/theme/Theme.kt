package com.desktouchpad.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.desktouchpad.R
import com.desktouchpad.model.AppTheme

private val DosFontFamily = FontFamily(
    Font(R.font.vt323_regular, FontWeight.Normal),
    Font(R.font.vt323_regular, FontWeight.Medium),
    Font(R.font.vt323_regular, FontWeight.SemiBold),
    Font(R.font.vt323_regular, FontWeight.Bold),
)

private val DefaultTypography = Typography()

// VT323 has a compact retro glyph height, so scale styles slightly upward for crisp legibility.
private val RetroDosTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.5.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.5.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.6.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.4.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.4.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.3.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.5.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = DosFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Immutable
data class TouchpadPalette(
    val theme: AppTheme,
    val isLight: Boolean,
    val surfaceDeep: Color,
    val surfacePad: Color,
    val surfaceButton: Color,
    val surfaceButtonPressed: Color,
    val borderSubtle: Color,
    val borderHighlight: Color?,
    val accent: Color,
    val statusGreen: Color,
    val statusAmber: Color,
    val statusRed: Color,
    val statusDisconnected: Color,
    val gridDot: Color,
    val touchOuter: Color,
    val touchInner: Color,
    val padCornerRadius: Dp,
    val buttonCornerRadius: Dp,
    val colorScheme: ColorScheme,
    val typography: Typography,
)

private val MidnightPalette = TouchpadPalette(
    theme = AppTheme.MIDNIGHT,
    isLight = false,
    surfaceDeep = Color(0xFF0B0E14),
    surfacePad = Color(0xFF131822),
    surfaceButton = Color(0xFF1A2230),
    surfaceButtonPressed = Color(0xFF26354D),
    borderSubtle = Color(0xFF242D3D),
    borderHighlight = null,
    accent = Color(0xFF60A5FA),
    statusGreen = Color(0xFF34D399),
    statusAmber = Color(0xFFFBBF24),
    statusRed = Color(0xFFF87171),
    statusDisconnected = Color(0xFF64748B),
    gridDot = Color(0x1AFFFFFF),
    touchOuter = Color(0x3360A5FA),
    touchInner = Color(0xCC93C5FD),
    padCornerRadius = 18.dp,
    buttonCornerRadius = 16.dp,
    colorScheme = darkColorScheme(
        primary = Color(0xFF60A5FA),
        onPrimary = Color(0xFF0A192F),
        secondary = Color(0xFF94A3B8),
        background = Color(0xFF0B0E14),
        surface = Color(0xFF131822),
        surfaceVariant = Color(0xFF1A2230),
        onBackground = Color(0xFFE2E8F0),
        onSurface = Color(0xFFE2E8F0),
        onSurfaceVariant = Color(0xFF94A3B8),
        outline = Color(0xFF242D3D),
    ),
    typography = DefaultTypography,
)

// Classic 1990s off-white / warm putty beige desktop computer mouse aesthetic.
private val RetroBeigePalette = TouchpadPalette(
    theme = AppTheme.RETRO_BEIGE,
    isLight = true,
    surfaceDeep = Color(0xFFC9C1AE),
    surfacePad = Color(0xFFE6E0D1),
    surfaceButton = Color(0xFFDAD2BF),
    surfaceButtonPressed = Color(0xFFC1B7A1),
    borderSubtle = Color(0xFF9E9580),
    borderHighlight = Color(0xFFF5F1E6),
    accent = Color(0xFF2F6487),
    statusGreen = Color(0xFF2E7D4F),
    statusAmber = Color(0xFFB4690E),
    statusRed = Color(0xFFB9382C),
    statusDisconnected = Color(0xFF7B7364),
    gridDot = Color(0x335A5243),
    touchOuter = Color(0x332F6487),
    touchInner = Color(0xCC2F6487),
    padCornerRadius = 10.dp,
    buttonCornerRadius = 8.dp,
    colorScheme = lightColorScheme(
        primary = Color(0xFF2F6487),
        onPrimary = Color(0xFFF9F6EE),
        secondary = Color(0xFF6E6556),
        background = Color(0xFFC9C1AE),
        surface = Color(0xFFEAE4D6),
        surfaceVariant = Color(0xFFDAD2BF),
        onBackground = Color(0xFF2B2721),
        onSurface = Color(0xFF2B2721),
        onSurfaceVariant = Color(0xFF5D5547),
        outline = Color(0xFF9E9580),
    ),
    typography = RetroDosTypography,
)

// Dark & Light Salmon theme with subtle salmon-scale and water-ripple accents.
private val SalmonPalette = TouchpadPalette(
    theme = AppTheme.SALMON,
    isLight = false,
    surfaceDeep = Color(0xFF3A1D1C),
    surfacePad = Color(0xFF562B28),
    surfaceButton = Color(0xFF733A35),
    surfaceButtonPressed = Color(0xFFE9967A), // DarkSalmon
    borderSubtle = Color(0xFF9E5850),
    borderHighlight = null,
    accent = Color(0xFFFFA07A), // LightSalmon
    statusGreen = Color(0xFF7AD6B0),
    statusAmber = Color(0xFFFFC085),
    statusRed = Color(0xFFFF7A7A),
    statusDisconnected = Color(0xFFA87670),
    gridDot = Color(0x22FFA07A),
    touchOuter = Color(0x3DFFA07A),
    touchInner = Color(0xE6FA8072), // Salmon
    padCornerRadius = 20.dp,
    buttonCornerRadius = 16.dp,
    colorScheme = darkColorScheme(
        primary = Color(0xFFFFA07A),
        onPrimary = Color(0xFF3A1614),
        secondary = Color(0xFFE9967A),
        background = Color(0xFF3A1D1C),
        surface = Color(0xFF4B2523),
        surfaceVariant = Color(0xFF733A35),
        onBackground = Color(0xFFFFF1EC),
        onSurface = Color(0xFFFFF1EC),
        onSurfaceVariant = Color(0xFFF5BCAE),
        outline = Color(0xFF9E5850),
    ),
    typography = DefaultTypography,
)

val LocalTouchpadPalette = staticCompositionLocalOf { MidnightPalette }

fun paletteFor(theme: AppTheme): TouchpadPalette = when (theme) {
    AppTheme.MIDNIGHT -> MidnightPalette
    AppTheme.RETRO_BEIGE -> RetroBeigePalette
    AppTheme.SALMON -> SalmonPalette
}

@Composable
fun DeskTouchpadTheme(
    appTheme: AppTheme = AppTheme.MIDNIGHT,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(appTheme)
    CompositionLocalProvider(LocalTouchpadPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.colorScheme,
            typography = palette.typography,
            content = content,
        )
    }
}
