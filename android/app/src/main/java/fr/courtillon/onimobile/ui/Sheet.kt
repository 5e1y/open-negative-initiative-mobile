package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.offset
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import androidx.compose.animation.core.spring
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PullStyle
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Where a sheet rests. */
internal enum class Rest { CLOSED, OPEN }

/**
 * How far a sheet stands above its closed place: one state the finger, the keys and the photo share. A drag moves it,
 * a release keeps its speed and lands on a rest; `fling` is the speed, in pixels a second, that opens or closes alone.
 */
@OptIn(ExperimentalFoundationApi::class)
@Stable
internal class Lift(initial: Rest, fling: () -> Float, private var start: Float? = null, share: Float = PullStyle.share) {
    val state = AnchoredDraggableState(
        initialValue = initial,
        positionalThreshold = { way -> way * share },
        velocityThreshold = fling,
        snapAnimationSpec = DS.Spring.sheet,
        decayAnimationSpec = exponentialDecay(),
    )

    /** The hand's drags on the band, and whether one holds it now. */
    val hands = MutableInteractionSource()
    var pulled by mutableStateOf(false)

    /** Whether a sheet is laid to rise here: where none is, a phone on its side, a move lands at once. */
    private var laid = false

    /** The sheet's whole way up, in pixels; none before it is laid. */
    val span: Float get() = state.anchors.positionOf(Rest.OPEN).let { if (it.isNaN()) 0f else it }

    val offset: Float get() = state.offset.let { if (it.isNaN()) 0f else it }

    /** The share of its way the sheet has risen. */
    val share: Float get() = span.let { if (it > 0f) offset / it else 0f }

    /** Whether the sheet shows, on its way or bound to open. */
    val shown by derivedStateOf { offset > 0f || state.targetValue == Rest.OPEN }

    /** The rest the sheet stands on, none while a hand or a spring moves it. */
    val rest: Rest?
        get() {
            val at = offset
            if (pulled || state.isAnimationRunning || (at != 0f && at != span)) return null
            return if (at > 0f) Rest.OPEN else Rest.CLOSED
        }

    val settled: Boolean get() = rest != null

    /** The sheet is `px` tall, or none is laid (null); a picture's starting share is taken once the way is known. */
    fun span(px: Float?) {
        if (laid == (px != null) && (px == null || px == span)) return
        laid = px != null
        if (px == null) return
        state.updateAnchors(DraggableAnchors { Rest.CLOSED at 0f; Rest.OPEN at px }, state.targetValue)
        start?.let { drag(it * px - offset) }
        start = null
    }

    /** The hand's travel, in pixels up, taken as far as the sheet's way allows. */
    fun drag(by: Float) {
        state.dispatchRawDelta(by)
    }

    /** To `rest` on the sheet's spring, as a key asks. */
    suspend fun go(rest: Rest) = if (laid) state.animateTo(rest) else state.snapTo(rest)

    /** Let go at `velocity`, in pixels a second up: the sheet lands on the rest the release chose. */
    suspend fun settle(velocity: Float) {
        state.settle(velocity)
    }
}

/** A lift a screen keeps; `start` lays an open one at that share of its way, for a picture of a pull. */
@Composable
internal fun rememberLift(initial: Rest, start: Float? = null): Lift {
    val density by rememberUpdatedState(LocalDensity.current)
    return remember { Lift(initial, { with(density) { PullStyle.fling.toPx() } }, start) }
}

/** A pull as the hand feels it: a hold where a release would now open the sheet, a tick as the pulled sheet lands open. */
internal class PullFelt(private val haptics: Grammar) {
    private var past: Boolean? = null
    private var drawn = false

    fun at(pulled: Boolean, share: Float, rest: Rest?) {
        if (pulled) {
            val now = share >= PullStyle.share
            if (past == false && now) haptics.hold()
            past = now
            drawn = true
        } else {
            past = null
            if (drawn && rest != null) {
                if (rest == Rest.OPEN) haptics.tick()
                drawn = false
            }
        }
    }
}

/**
 * The strip as the Settings sheet's handle: its grab pill in the middle of the band's top air, a drag up anywhere on the
 * band drawing `lift` under the finger, a sideways one left to the roll. `back` steps the pill back with the band.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Pull(lift: Lift, enabled: Boolean, back: Boolean, open: () -> Unit, band: @Composable () -> Unit) {
    val haptics = LocalHaptics.current
    LaunchedEffect(lift) {
        lift.hands.interactions.collect {
            when (it) {
                is DragInteraction.Start -> lift.pulled = true
                is DragInteraction.Stop -> lift.pulled = false
                // A drag taken away mid-pull, the band locked under it, leaves no sheet half up.
                is DragInteraction.Cancel -> {
                    lift.pulled = false
                    launch { lift.settle(0f) }
                }
            }
        }
    }
    LaunchedEffect(lift, haptics) {
        val felt = PullFelt(haptics)
        snapshotFlow { Triple(lift.pulled, lift.share, lift.rest) }.collect { (pulled, share, rest) -> felt.at(pulled, share, rest) }
    }
    Box(
        Modifier.fillMaxWidth().anchoredDraggable(
            state = lift.state,
            reverseDirection = true,
            orientation = Orientation.Vertical,
            enabled = enabled,
            interactionSource = lift.hands,
        ),
    ) {
        band()
        Grip(lift, back, Modifier.align(Alignment.TopCenter), open)
    }
}

/** The grab pill, wider while the hand holds the band; to a screen reader, a key that opens the sheet. */
@Composable
private fun Grip(lift: Lift, back: Boolean, modifier: Modifier, open: () -> Unit) {
    val word = stringResource(R.string.settings_pull)
    val width by animateDpAsState(if (lift.pulled) PullStyle.handleHeld else PullStyle.handle, spring(DS.Spring.grab.dampingRatio, DS.Spring.grab.stiffness), label = "grip")
    val ink by animateFloatAsState(
        if (back) DS.StripStyle.back else 1f,
        tween(if (back) DS.Motion.fadeOutMs else DS.Motion.fadeInMs),
        label = "grip back",
    )
    Box(
        modifier
            .width(DS.Touch.target)
            // The band's air down to the gate's pad, the pill in its middle.
            .height(DS.StripStyle.air - DS.StripStyle.rim)
            .graphicsLayer { alpha = ink }
            .semantics {
                contentDescription = word
                role = Role.Button
                onClick {
                    open()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width, PullStyle.handleHeight).background(PullStyle.handleInk, CircleShape))
    }
}

/** What it holds laid above `inset` pixels of its foot, read as it is measured: a moving sheet composes nothing again. */
internal fun Modifier.above(inset: () -> Float): Modifier = layout { measurable, constraints ->
    val cut = inset().roundToInt().coerceIn(0, constraints.maxHeight)
    val held = measurable.measure(constraints.offset(vertical = -cut))
    layout(held.width, constraints.constrainHeight(held.height + cut)) { held.place(0, 0) }
}
