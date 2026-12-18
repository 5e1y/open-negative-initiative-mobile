package fr.courtillon.onimobile.ds

import android.provider.Settings
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** The only tweens: opacity and the like, never a place. */
object Tweens {
    fun <T> fadeIn(): TweenSpec<T> = tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing)
    fun <T> fadeOut(): TweenSpec<T> = tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing)
    fun <T> handover(): TweenSpec<T> = tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing)
    fun <T> roll(): TweenSpec<T> = tween(DS.Motion.rollMs, easing = FastOutSlowInEasing)
}

/** Whether the phone asks for no animation: then places snap and fades cut. */
@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}
