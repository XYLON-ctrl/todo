package com.xylon.todo.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Root theme. Dynamic color is opt-in (default off) so the product keeps its indigo identity
 * on every device; it can be enabled later per user preference.
 */
@Composable
fun TodoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> TodoDarkColorScheme
        else -> TodoLightColorScheme
    }
    val todoColors = if (darkTheme) DarkTodoColors else LightTodoColors

    CompositionLocalProvider(
        LocalTodoColors provides todoColors,
        LocalSpacing provides Spacing(),
        LocalMotion provides TodoMotion(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TodoTypography,
            shapes = TodoShapes,
            content = content,
        )
    }
}

/** Accessors for product-specific tokens, used alongside [MaterialTheme]. */
object TodoTheme {
    val colors: TodoColors
        @Composable @ReadOnlyComposable get() = LocalTodoColors.current

    val spacing: Spacing
        @Composable @ReadOnlyComposable get() = LocalSpacing.current

    val motion: TodoMotion
        @Composable @ReadOnlyComposable get() = LocalMotion.current

    val typography: Typography
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography

    /** Fully rounded shape used by buttons, chips and FABs. */
    val pill = RoundedCornerShape(percent = 50)

    /** Card corner radius, matching [MaterialTheme.shapes.large]. */
    val cardCorner = RoundedCornerShape(16.dp)
}
