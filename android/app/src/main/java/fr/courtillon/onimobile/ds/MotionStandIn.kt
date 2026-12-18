// stand-in for w1-06
package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/** A timed run for what is not a place: an opacity, a colour. */
class Fade(val ms: Int, val easing: Easing) {
    fun <T> spec(): FiniteAnimationSpec<T> = tween(ms, easing = easing)
}

/** The named springs and fades the bar's keys move on. */
object Motion {
    @Composable @ReadOnlyComposable
    fun <T> press(threshold: T? = null): FiniteAnimationSpec<T> = spring(0.62f, 3263f, threshold)

    @Composable @ReadOnlyComposable
    fun <T> pop(threshold: T? = null): FiniteAnimationSpec<T> = spring(0.55f, 1542f, threshold)

    @Composable @ReadOnlyComposable
    fun <T> fadeIn(): FiniteAnimationSpec<T> = tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing)

    @Composable @ReadOnlyComposable
    fun <T> fadeOut(): FiniteAnimationSpec<T> = tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing)
}
