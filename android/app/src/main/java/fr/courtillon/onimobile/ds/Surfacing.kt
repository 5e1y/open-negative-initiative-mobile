package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf

/** A cover's share held still, for a picture of its hand-over; none on a phone. */
val LocalSurfacingHeld = staticCompositionLocalOf<Float?> { null }

/** A cover's share: whole the moment it is `laid`, then dissolving to nothing over `DevelopStyle.surfaceMs`; cut when reduced. */
@Composable
fun surfacing(laid: Boolean): State<Float> {
    LocalSurfacingHeld.current?.let { held -> return remember(held) { mutableFloatStateOf(held) } }
    val reduced = LocalMotion.current.reduced
    val share = remember { Animatable(if (laid) 1f else 0f) }
    LaunchedEffect(laid) {
        if (laid) share.snapTo(1f)
        else if (reduced) share.snapTo(0f)
        else share.animateTo(0f, tween(DevelopStyle.surfaceMs, easing = LinearEasing))
    }
    // Whole in the very frame it is laid, before the effect above has run.
    val now = rememberUpdatedState(laid)
    return remember { derivedStateOf { if (now.value) 1f else share.value } }
}
