package com.xylon.todo.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Brand palette: a calm indigo primary (focus), muted slate neutrals (long reading sessions),
 * teal tertiary (progress/statistics) and amber for attention states. Tones follow the
 * Material 3 tonal-palette model so roles can be re-derived if the seed hue changes.
 */
private object Tone {
    // Primary — indigo
    val P10 = Color(0xFF00105C)
    val P20 = Color(0xFF0F2382)
    val P30 = Color(0xFF2B3F9E)
    val P40 = Color(0xFF4457B9)
    val P70 = Color(0xFF95A5FF)
    val P80 = Color(0xFFBBC3FF)
    val P90 = Color(0xFFDEE0FF)

    // Secondary — desaturated indigo
    val S10 = Color(0xFF141A2E)
    val S20 = Color(0xFF2A3045)
    val S30 = Color(0xFF41475D)
    val S40 = Color(0xFF585E75)
    val S80 = Color(0xFFC1C6E0)
    val S90 = Color(0xFFDDE1F9)

    // Tertiary — teal
    val T10 = Color(0xFF00201E)
    val T20 = Color(0xFF003733)
    val T30 = Color(0xFF004F49)
    val T40 = Color(0xFF006A62)
    val T80 = Color(0xFF55D9CB)
    val T90 = Color(0xFF76F6E7)

    // Neutral — slate
    val N4 = Color(0xFF0B0E14)
    val N6 = Color(0xFF10131A)
    val N10 = Color(0xFF1A1C22)
    val N12 = Color(0xFF1F2127)
    val N17 = Color(0xFF292C33)
    val N20 = Color(0xFF2E3138)
    val N22 = Color(0xFF33363D)
    val N50 = Color(0xFF767982)
    val N60 = Color(0xFF8E9099)
    val N70 = Color(0xFFAAADB6)
    val N80 = Color(0xFFC4C6D0)
    val N87 = Color(0xFFDCDDE6)
    val N90 = Color(0xFFE2E4EC)
    val N92 = Color(0xFFE7E8F0)
    val N94 = Color(0xFFEDEEF6)
    val N95 = Color(0xFFF0F1F8)
    val N96 = Color(0xFFF3F4FA)
    val N98 = Color(0xFFF8F8FE)
    val N99 = Color(0xFFFCFCFF)
    val N100 = Color(0xFFFFFFFF)

    // Neutral variant
    val NV30 = Color(0xFF44474F)
    val NV50 = Color(0xFF74767F)
    val NV60 = Color(0xFF8E9099)
    val NV80 = Color(0xFFC4C6D0)
    val NV90 = Color(0xFFE0E2EC)

    // Error
    val E10 = Color(0xFF410002)
    val E20 = Color(0xFF690005)
    val E30 = Color(0xFF93000A)
    val E40 = Color(0xFFBA1A1A)
    val E80 = Color(0xFFFFB4AB)
    val E90 = Color(0xFFFFDAD6)
}

internal val TodoLightColorScheme = lightColorScheme(
    primary = Tone.P40,
    onPrimary = Tone.N100,
    primaryContainer = Tone.P90,
    onPrimaryContainer = Tone.P10,
    inversePrimary = Tone.P80,
    secondary = Tone.S40,
    onSecondary = Tone.N100,
    secondaryContainer = Tone.S90,
    onSecondaryContainer = Tone.S10,
    tertiary = Tone.T40,
    onTertiary = Tone.N100,
    tertiaryContainer = Tone.T90,
    onTertiaryContainer = Tone.T10,
    error = Tone.E40,
    onError = Tone.N100,
    errorContainer = Tone.E90,
    onErrorContainer = Tone.E10,
    background = Tone.N99,
    onBackground = Tone.N10,
    surface = Tone.N99,
    onSurface = Tone.N10,
    surfaceVariant = Tone.NV90,
    onSurfaceVariant = Tone.NV30,
    surfaceTint = Tone.P40,
    inverseSurface = Tone.N20,
    inverseOnSurface = Tone.N95,
    outline = Tone.NV50,
    outlineVariant = Tone.NV80,
    scrim = Color(0xFF000000),
    surfaceBright = Tone.N99,
    surfaceDim = Tone.N87,
    surfaceContainerLowest = Tone.N100,
    surfaceContainerLow = Tone.N98,
    surfaceContainer = Tone.N96,
    surfaceContainerHigh = Tone.N94,
    surfaceContainerHighest = Tone.N92,
)

internal val TodoDarkColorScheme = darkColorScheme(
    primary = Tone.P80,
    onPrimary = Tone.P20,
    primaryContainer = Tone.P30,
    onPrimaryContainer = Tone.P90,
    inversePrimary = Tone.P40,
    secondary = Tone.S80,
    onSecondary = Tone.S20,
    secondaryContainer = Tone.S30,
    onSecondaryContainer = Tone.S90,
    tertiary = Tone.T80,
    onTertiary = Tone.T20,
    tertiaryContainer = Tone.T30,
    onTertiaryContainer = Tone.T90,
    error = Tone.E80,
    onError = Tone.E20,
    errorContainer = Tone.E30,
    onErrorContainer = Tone.E90,
    background = Tone.N6,
    onBackground = Tone.N90,
    surface = Tone.N6,
    onSurface = Tone.N90,
    surfaceVariant = Tone.NV30,
    onSurfaceVariant = Tone.NV80,
    surfaceTint = Tone.P80,
    inverseSurface = Tone.N90,
    inverseOnSurface = Tone.N20,
    outline = Tone.NV60,
    outlineVariant = Tone.NV30,
    scrim = Color(0xFF000000),
    surfaceBright = Tone.N22,
    surfaceDim = Tone.N6,
    surfaceContainerLowest = Tone.N4,
    surfaceContainerLow = Tone.N10,
    surfaceContainer = Tone.N12,
    surfaceContainerHigh = Tone.N17,
    surfaceContainerHighest = Tone.N22,
)

/**
 * Semantic colors that Material 3 does not model: priority, status, sync state and the
 * categorical palette used by categories and dashboard charts.
 *
 * Priority is encoded by color *and* label/icon at every call site, never by color alone.
 */
@Immutable
data class TodoColors(
    val priorityNone: Color,
    val priorityLow: Color,
    val priorityMedium: Color,
    val priorityHigh: Color,
    val priorityUrgent: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val overdue: Color,
    val overdueContainer: Color,
    val onOverdueContainer: Color,
    val syncPending: Color,
    val syncConflict: Color,
    val syncOk: Color,
    val categoryPalette: List<Color>,
    val chartPalette: List<Color>,
)

internal val LightTodoColors = TodoColors(
    priorityNone = Tone.NV50,
    priorityLow = Color(0xFF2F7D68),
    priorityMedium = Color(0xFF2F5EA8),
    priorityHigh = Color(0xFF8A5300),
    priorityUrgent = Color(0xFFB3261E),
    success = Color(0xFF1B6B44),
    successContainer = Color(0xFFC6F0D8),
    onSuccessContainer = Color(0xFF00210F),
    warning = Color(0xFF8A5300),
    warningContainer = Color(0xFFFFDFA8),
    onWarningContainer = Color(0xFF2A1700),
    overdue = Color(0xFFB3261E),
    overdueContainer = Color(0xFFFFDAD6),
    onOverdueContainer = Color(0xFF410002),
    syncPending = Color(0xFF8A5300),
    syncConflict = Color(0xFFB3261E),
    syncOk = Color(0xFF1B6B44),
    categoryPalette = listOf(
        Color(0xFF2F5EA8),
        Color(0xFF2F7D68),
        Color(0xFF8A5300),
        Color(0xFF9A3F6B),
        Color(0xFF6A4FB3),
        Color(0xFF0B6F80),
        Color(0xFFA64B00),
        Color(0xFF4B5C6B),
    ),
    chartPalette = listOf(
        Color(0xFF4457B9),
        Color(0xFF006A62),
        Color(0xFFB26A00),
        Color(0xFF9A3F6B),
        Color(0xFF6A4FB3),
    ),
)

internal val DarkTodoColors = TodoColors(
    priorityNone = Tone.N70,
    priorityLow = Color(0xFF6FD3B4),
    priorityMedium = Color(0xFF9FB6F5),
    priorityHigh = Color(0xFFF5BF48),
    priorityUrgent = Color(0xFFFFB4AB),
    success = Color(0xFF7ED9A6),
    successContainer = Color(0xFF0C3B26),
    onSuccessContainer = Color(0xFFC6F0D8),
    warning = Color(0xFFF5BF48),
    warningContainer = Color(0xFF4A2F00),
    onWarningContainer = Color(0xFFFFDFA8),
    overdue = Color(0xFFFFB4AB),
    overdueContainer = Color(0xFF5C120D),
    onOverdueContainer = Color(0xFFFFDAD6),
    syncPending = Color(0xFFF5BF48),
    syncConflict = Color(0xFFFFB4AB),
    syncOk = Color(0xFF7ED9A6),
    categoryPalette = listOf(
        Color(0xFF9FB6F5),
        Color(0xFF6FD3B4),
        Color(0xFFF5BF48),
        Color(0xFFE39CBB),
        Color(0xFFBFA8F0),
        Color(0xFF7FD4E3),
        Color(0xFFF0A46B),
        Color(0xFFB8C4D0),
    ),
    chartPalette = listOf(
        Color(0xFFBBC3FF),
        Color(0xFF55D9CB),
        Color(0xFFF5BF48),
        Color(0xFFE39CBB),
        Color(0xFFBFA8F0),
    ),
)

internal val LocalTodoColors = staticCompositionLocalOf { LightTodoColors }
