package com.xylon.todo.core.ui.theme

import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Shape scale. Cards use [Shapes.large] (16dp), dialogs and sheets use extraLarge (28dp),
 * text fields use small (8dp). Buttons and chips are fully rounded per Material 3.
 */
internal val TodoShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * 4dp spacing grid. Screen gutters are 20dp; section gaps 28dp. Using tokens instead of
 * literal values keeps vertical rhythm consistent across screens.
 */
@Immutable
data class Spacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val xxxl: Dp = 32.dp,
    val huge: Dp = 40.dp,
    val giant: Dp = 48.dp,
    val screenGutter: Dp = 20.dp,
    val sectionGap: Dp = 28.dp,
)

/**
 * Elevation is expressed through surface-container tones rather than shadows, matching
 * Material 3. These values exist only for the few places that need a real shadow
 * (FAB, bottom sheet, dialog) and are intentionally subtle.
 */
object TodoElevation {
    val level0: Dp = 0.dp
    val level1: Dp = 1.dp
    val level2: Dp = 3.dp
    val level3: Dp = 6.dp
    val level4: Dp = 8.dp
    val level5: Dp = 12.dp
}

/** Minimum interactive size required by accessibility guidance. */
val MinimumTouchTarget: Dp = 48.dp

internal val LocalSpacing = staticCompositionLocalOf { Spacing() }
