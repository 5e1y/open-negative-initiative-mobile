package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import kotlin.math.PI

// The verbs of the photo's motion. Its first part repeats the subset of ds/Motion.kt's verbs the photo calls, the
// second adds the photo's own: once Motion.kt is here, the first part goes and the second moves into it.

private const val FLOAT = 0.001f

/** A spring from the desktop's pair: `response` the seconds of one swing. */
private fun physics(response: Float, damping: Float) = (2 * PI / response).let { spring(damping, (it * it).toFloat(), FLOAT) }

private val REVEAL = physics(Tokens.Motion.revealResponse, Tokens.Motion.revealDamping)
private val GRAB = physics(Tokens.Motion.grabResponse, Tokens.Motion.grabDamping)
private val SHEET = spring(SHEET_DAMPING, SHEET_STIFFNESS, FLOAT)
private const val SHEET_DAMPING = 0.88f
private const val SHEET_STIFFNESS = 380f
private const val HANDOVER_MS = 160
private const val DISSOLVE_MS = 220
private const val CROSSFADE_MS = 90

/** A clock at its own pace whatever the system's animator scale. */
object Motion {
    val Driven: MotionDurationScale = object : MotionDurationScale {
        override val scaleFactor = 1f
    }
}

/** Caught on `to` from `from` at `velocity` a second, critically, on REVEAL. */
suspend fun catchOn(from: Float, to: Float, velocity: Float, each: (Float) -> Unit) {
    animate(from, to, velocity, REVEAL) { value, _ -> each(value) }
}

/** A sheet and what it moves, on SHEET. */
@Composable
fun animateSheet(target: Float): State<Float> = animateFloatAsState(target, SHEET, label = "sheet")

/** `content` while `shown`, FADE_IN as it comes and FADE_OUT as it leaves, held until it has gone. */
@Composable
internal fun Appear(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(shown) {
        alpha.animateTo(
            if (shown) 1f else 0f,
            if (shown) tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing) else tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing),
        )
    }
    val there by remember { derivedStateOf { alpha.value > 0f } }
    if (!shown && !there) return
    Box(modifier.graphicsLayer { this.alpha = alpha.value }, propagateMinConstraints = true) { content() }
}

/** An opacity crossfaded from `from` to `to`, linear on CROSSFADE, at its own pace even when animations are off. */
suspend fun crossfade(from: Float, to: Float, each: (Float) -> Unit) = withContext(Motion.Driven) {
    animate(from, to, animationSpec = tween(CROSSFADE_MS, easing = LinearEasing)) { value, _ -> each(value) }
}

/**
 * A resting sheet's state, made again for each `key` from `initial`: let go past `closeShare` of the way to its next
 * rest, or flung past `flingClose`, it goes on there, settling on SHEET; `confirm` may hold it where it is.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberSheetState(initial: Rest, key: Any?, confirm: (Rest) -> Boolean = { true }): AnchoredDraggableState<Rest> {
    val density = LocalDensity.current
    val decay = rememberSplineBasedDecay<Float>()
    val confirmed by rememberUpdatedState(confirm)
    return remember(key, density) {
        AnchoredDraggableState(
            initialValue = initial,
            positionalThreshold = { it * DS.SheetStyle.closeShare },
            velocityThreshold = { with(density) { DS.SheetStyle.flingClose.toPx() } },
            snapAnimationSpec = SHEET,
            decayAnimationSpec = decay,
            confirmValueChange = { confirmed(it) },
        )
    }
}

/** The chrome's opacity, stepping back to `receded` on HANDOVER while `on`, back whole on DISSOLVE. */
@Composable
fun animateRecede(on: Boolean): State<Float> {
    val alpha = remember { Animatable(if (on) DS.State.receded else 1f) }
    LaunchedEffect(on) {
        if (on) alpha.animateTo(DS.State.receded, tween(HANDOVER_MS, easing = LinearOutSlowInEasing))
        else alpha.animateTo(1f, tween(DISSOLVE_MS, easing = FastOutSlowInEasing))
    }
    return alpha.asState()
}

/** 0 at rest to 1 held, on GRAB: a handle widening under the thumb. */
@Composable
fun animateGrab(held: Boolean): State<Float> = animateFloatAsState(if (held) 1f else 0f, GRAB, label = "grab")

/**
 * 1 while what `moves` reads holds still, 0 the moment it changes, back on FADE_IN once it has held `stillMs`: a line
 * drawn over the engine's surface lands a frame behind it, so it never trails a moving print.
 */
@Composable
fun stillness(moves: () -> Any?): State<Float> {
    val alpha = remember { Animatable(1f) }
    val read by rememberUpdatedState(moves)
    LaunchedEffect(Unit) {
        snapshotFlow { read() }.drop(1).collectLatest {
            alpha.snapTo(0f)
            delay(DS.PrintStyle.stillMs)
            alpha.animateTo(1f, tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing))
        }
    }
    return alpha.asState()
}
