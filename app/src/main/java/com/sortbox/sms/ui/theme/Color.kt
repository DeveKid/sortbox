package com.sortbox.sms.ui.theme

import androidx.compose.ui.graphics.Color
import com.sortbox.sms.data.model.SmsCategory

// Core Brand Palette
val BrandIndigo = Color(0xFF4F46E5)
val BrandIndigoLight = Color(0xFF818CF8)
val BrandIndigoContainerDark = Color(0xFF1E224A)
val BrandIndigoContainerLight = Color(0xFFE0E7FF)

// Light Surfaces
val LightBackground = Color(0xFFF5F7FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFECF0F7)
val LightBorder = Color(0xFFE2E8F0)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF526077)

// Dark Surfaces
val DarkBackground = Color(0xFF0B1120)
val DarkSurface = Color(0xFF121A2B)
val DarkSurfaceVariant = Color(0xFF1B253A)
val DarkBorder = Color(0xFF26324B)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextSecondary = Color(0xFF94A3B8)

// AMOLED Surfaces
val AmoledBackground = Color(0xFF000000)
val AmoledSurface = Color(0xFF0B0F17)
val AmoledSurfaceVariant = Color(0xFF141B29)

// Semantic
val SuccessGreen = Color(0xFF10B981)
val DangerRed = Color(0xFFEF4444)
val WarningAmber = Color(0xFFF59E0B)

fun SmsCategory.accentColor(isDark: Boolean): Color = when (this) {
    SmsCategory.PERSONAL -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    SmsCategory.TRANSACTION -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    SmsCategory.OTP -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    SmsCategory.SHOPPING -> if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
    SmsCategory.REMINDER -> if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    SmsCategory.PROMOTION -> if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
    SmsCategory.SPAM -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
}

fun SmsCategory.tintBackground(isDark: Boolean): Color =
    accentColor(isDark).copy(alpha = if (isDark) 0.16f else 0.12f)
