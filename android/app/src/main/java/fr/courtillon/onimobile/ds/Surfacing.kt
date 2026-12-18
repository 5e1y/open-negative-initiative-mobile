package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf

// stand-in for w1-06
/** Whether what moves in space cuts at once behind a crossfade: the system's "Remove animations". */
data class MotionPolicy(val reduced: Boolean)

// stand-in for w1-06
val LocalMotion = staticCompositionLocalOf { MotionPolicy(false) }

// stand-in for w1-06
/** A skeleton's breath, 0 to 1 and back on BREATH. */
@Composable
fun breath(): State<Float> = rememberInfiniteTransition(label = "breath")
    .animateFloat(0f, 1f, infiniteRepeatable(tween(DevelopStyle.breathMs, easing = EaseInOut), RepeatMode.Reverse), label = "breath")

/** A cover's share: whole the moment it is `laid`, then to nothing on SURFACE, on the crossfade when motion is reduced. */
@Composable
fun surfacing(laid: Boolean): State<Float> {
    val reduced = LocalMotion.current.reduced
    val share = remember { Animatable(if (laid) 1f else 0f) }
    LaunchedEffect(laid) {
        if (laid) share.snapTo(1f)
        else share.animateTo(0f, tween(if (reduced) DevelopStyle.crossfadeMs else DevelopStyle.surfaceMs, easing = FastOutSlowInEasing))
    }
    // Whole in the very frame it is laid, before the effect above has run.
    val now = rememberUpdatedState(laid)
    return remember { derivedStateOf { if (now.value) 1f else share.value } }
}
