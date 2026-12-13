package com.av.movie.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ==========================================
// Brand Primary Gradient (Cyan90 -> Blue90)
// Màu chủ đạo của ứng dụng
// ==========================================
val Cyan90 = Color(0xFF4AB9FF)
val Blue90 = Color(0xFF0084F3)
val BrandGradient = Brush.linearGradient(listOf(Cyan90, Blue90))

val BrandPrimary = Blue90
val BrandSecondary = Cyan90

// ==========================================
// Dark Mode Palette (Dựa trên Movix Dark Theme)
// ==========================================
val DarkBackground = Color(0xFF181A20)
val DarkSurface = Color(0xFF1F222A)
val DarkSurfaceSecondary = Color(0xFF35383F)
val DarkDivider = Color(0xFF35383F)
val DarkTextPrimary = Color(0xFFFFFFFF)
val DarkTextSecondary = Color(0xFFE0E0E0)
val DarkTextMuted = Color(0xFF9E9E9E)

// ==========================================
// Light Mode Palette (Dựa trên Movix Light Theme)
// ==========================================
val LightBrandPrimary = Color(0xFFE21221)
val LightBrandSecondary = Color(0xFFFF4D5A)
val LightBrandTint = Color(0xFFFFE5DE)

val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceSecondary = Color(0xFFF5F5F5)
val LightDivider = Color(0xFFEEEEEE)
val LightTextPrimary = Color(0xFF212121)
val LightTextSecondary = Color(0xFF616161)
val LightTextMuted = Color(0xFF9E9E9E)

// ==========================================
// Status & Feedback Colors
// ==========================================
val Success = Color(0xFF4CAF50)
val Error = Color(0xFFF75555)

// ==========================================
// Backward Compatibility
// ==========================================
val White = Color(0xFFFFFFFF)
val Grey10 = Color(0xFF090E17)
val LightGrey30 = Color(0xFF303D4F)
val LightGrey50 = Color(0xFF4C5158)
val LightGrey10 = Color(0xFF5C6169)