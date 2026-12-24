package com.xylon.todo.core.ui.theme

import android.animation.ValueAnimator
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Motion tokens. Animations are short and directional: they explain where content came from
 * and confirm an action. Nothing decorative, nothing longer than 400ms.
 */
@Immutable
data class TodoMotion(
    /** Micro feedback: checkbox, ripple, icon tone change. */
    val fast: Int = 120,
    /** Standard enter/exit of small surfaces (banner, chip). */
    val short: Int = 180,
    /** List item insertion, content cross-fade. */
    val medium: Int = 260,
    /** Screen-level and shared-element transitions. */
    val long: Int = 380,
    val standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
    val decelerate: Easing = CubicBezierEasing(0f, 0f, 0f, 1f),
    val accelerate: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f),
)

internal val LocalMotion = staticCompositionLocalOf { TodoMotion() }

/**
 * Whether animations should run. Respects the system "Remove animations" / animator
 * duration scale setting so motion-sensitive users get instant state changes instead.
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = ValueAnimator.areAnimatorsEnabled()
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return enabled
}
