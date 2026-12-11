package com.av.movie.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext

@Immutable
data class AVMovieExtendedColors(
    val isDark: Boolean,
    val accentGradient: Brush,
    val accentVerticalGradient: Brush,
    val accentSoftTint: Color,
    val textMuted: Color
)

private val DarkExtendedColors = AVMovieExtendedColors(
    isDark = true,
    accentGradient = BrandGradient,
    accentVerticalGradient = Brush.verticalGradient(listOf(Cyan90, Blue90)),
    accentSoftTint = LightGrey30,
    textMuted = DarkTextMuted
)

private val LightExtendedColors = AVMovieExtendedColors(
    isDark = false,
    accentGradient = SolidColor(LightBrandPrimary),
    accentVerticalGradient = SolidColor(LightBrandPrimary),
    accentSoftTint = LightBrandTint,
    textMuted = LightTextMuted
)

val LocalAVMovieColors = staticCompositionLocalOf { LightExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = BrandPrimary,
    secondary = BrandSecondary,
    tertiary = Cyan90,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceSecondary,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = DarkTextPrimary,
    onSurface = DarkTextPrimary,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkDivider
)

private val LightColorScheme = lightColorScheme(
    primary = LightBrandPrimary,
    secondary = LightBrandSecondary,
    tertiary = LightBrandPrimary,
    primaryContainer = LightBrandTint,
    onPrimaryContainer = LightBrandPrimary,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceSecondary,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = LightTextPrimary,
    onSurface = LightTextPrimary,
    onSurfaceVariant = LightTextSecondary,
    outline = LightDivider
)

@Composable
fun AVMovieTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Mặc định false để giữ màu sắc nhận diện thương hiệu của ứng dụng thay vì lấy theo hình nền máy (Material You)
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalAVMovieColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}