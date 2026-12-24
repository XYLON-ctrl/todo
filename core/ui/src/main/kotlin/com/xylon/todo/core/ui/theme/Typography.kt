package com.xylon.todo.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/**
 * Type scale tuned for a task-centric product: Roboto for a native Android feel, tighter
 * letter-spacing on display sizes, comfortable line heights for body copy, and a medium
 * weight on labels so small text stays legible.
 *
 * A brand font can be introduced in one place by swapping [TodoFontFamily].
 */
private val TodoFontFamily = FontFamily.Default

private val centeredLineHeight = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

internal val TodoTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp,
        lineHeightStyle = centeredLineHeight,
    ),
    displayMedium = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    displaySmall = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    headlineLarge = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    headlineMedium = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    headlineSmall = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    titleLarge = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    titleMedium = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    titleSmall = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    bodyLarge = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    bodyMedium = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    bodySmall = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    labelLarge = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    labelMedium = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        lineHeightStyle = centeredLineHeight,
    ),
    labelSmall = TextStyle(
        fontFamily = TodoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        lineHeightStyle = centeredLineHeight,
    ),
)

/**
 * Tabular figures keep dashboard numbers from shifting as values change. Apply to any
 * text that shows a live metric.
 */
fun TextStyle.tabularFigures(): TextStyle = copy(fontFeatureSettings = "tnum")
