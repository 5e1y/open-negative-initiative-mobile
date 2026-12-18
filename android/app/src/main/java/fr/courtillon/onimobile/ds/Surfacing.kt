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
