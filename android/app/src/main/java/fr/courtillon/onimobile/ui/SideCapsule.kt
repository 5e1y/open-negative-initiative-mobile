package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import fr.courtillon.onimobile.ds.CarouselFit
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.OnItsSide
import fr.courtillon.onimobile.ds.ReadoutFit
import kotlin.math.max
import kotlin.math.roundToInt

/** Where a share of the slide may stop. */
private const val SETTLED = 0.001f

/** The least a foot control keeps above the screen's foot, in pixels: the foot keys' own, the gesture zone where it is taller. */
@Composable
internal fun footFloor(): Float = with(LocalDensity.current) {
    gestureFloor(OnItsSide.keyFoot.toPx(), WindowInsets.mandatorySystemGestures.getBottom(this).toFloat())
}

/**
 * The half the thumb turns in as the capsule follows it, -1 to 1: sprung there when a turn starts on a capsule shown,
 * set at once on one coming in, and back to the middle only once it has faded, so it never travels while fading.
 */
@Composable
internal fun thumbSide(hand: Hand, visible: MutableTransitionState<Boolean>): () -> Float {
    val reduced = reducedMotion()
    val side = remember { Animatable(hand.turnSide.toFloat()) }
    val hidden = visible.isIdle && !visible.currentState
    LaunchedEffect(hand.turnSide, hidden) {
        val to = hand.turnSide.toFloat()
        when {
            hidden -> {
                side.snapTo(0f)
                hand.turnSide = 0
            }
            !visible.currentState || reduced -> side.snapTo(to)
            else -> side.animateTo(to, Motion.settle(SETTLED))
        }
    }
    return { side.value }
}

/**
 * The capsule on a phone on its side: its width fitted to the stage it is laid in, lifted `floor` pixels at least off
 * the foot, slid away from `side`, the half the thumb turns in.
 */
internal fun Modifier.sideCapsule(floor: Float, side: () -> Float): Modifier = layout { measurable, constraints ->
    val st = ReadoutFit
    val stage = constraints.maxWidth.toFloat()
    val width = readoutWidth(stage, st.widest.toPx(), st.sideGutter.toPx(), st.narrow.toPx(), st.narrowGutter.toPx()).roundToInt()
    val lift = readoutLift(st.liftSide.toPx(), floor).roundToInt()
    val capsule = measurable.measure(Constraints(width, width, 0, max(0, constraints.maxHeight - lift)))
    val reach = readoutReach(stage, width.toFloat(), st.sideGutter.toPx(), st.thumbSlide.toPx())
    layout(width, capsule.height + lift) { capsule.placeWithLayer(0, 0) { translationX = -side() * reach } }
}

/** The rows the column shows on a stage `height` pixels tall, its eyebrow's slot kept clear above them. */
internal fun Density.sideRows(height: Float): Int = carouselRows(
    height,
    DS.DialStyle.item.toPx(),
    2 * DS.Space.m.toPx() + DS.Type.caption.lineHeight.toPx(),
    CarouselFit.margin.toPx(),
    CarouselFit.windowMax,
    CarouselFit.windowMin,
)
