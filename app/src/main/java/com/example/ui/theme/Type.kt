package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val base = Typography()

// A Noto Serif já vem no Android, então não aumenta o app
private val Title = FontFamily.Serif

/** Títulos com serifa e texto sem. Hierarquia por tamanho e peso: títulos compactos, entrelinhas curtas, texto de apoio regular. */
val Typography = Typography(
    displayMedium = base.displayMedium.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = base.headlineMedium.copy(fontFamily = Title,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = base.headlineSmall.copy(fontFamily = Title, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = base.titleLarge.copy(fontFamily = Title,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = base.titleMedium.copy(fontFamily = Title, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleSmall = base.titleSmall.copy(fontFamily = Title, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    bodyLarge = base.bodyLarge.copy(lineHeight = 21.sp, letterSpacing = 0.sp),
    bodyMedium = base.bodyMedium.copy(lineHeight = 18.sp, letterSpacing = 0.sp),
    bodySmall = base.bodySmall.copy(fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.sp),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    labelMedium = base.labelMedium.copy(letterSpacing = 0.sp),
    labelSmall = base.labelSmall.copy(letterSpacing = 0.sp)
)
