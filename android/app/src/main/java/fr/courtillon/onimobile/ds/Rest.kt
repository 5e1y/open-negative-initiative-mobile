package fr.courtillon.onimobile.ds

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.R
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Where a resting sheet lies: gone, a peek, half the room, or as tall as what it holds. */
enum class Rest { CLOSED, PEEK, HALF, OPEN }

/**
 * A resting sheet's tops in a slot `room` high, in pixels: closed at its foot; a peek and a half of the room, or a
 * `content` that tall, each left `float` above the foot and capped so the photo keeps `least` and its `air`; under
 * `gone` of room the photo gives way and the sheet takes it all. A half no taller than the peek is the peek.
 */
@OptIn(ExperimentalFoundationApi::class)
fun rests(
    room: Float,
    content: Float?,
    least: Float,
    air: Float,
    float: Float,
    gone: Float,
    peek: Float = DS.SheetStyle.peek,
    half: Float = DS.SheetStyle.half,
): DraggableAnchors<Rest> {
    val spare = max(0f, if (room < gone) room - float else room - float - air - least)
    val top = { h: Float -> room - float - min(h, spare) }
    return DraggableAnchors {
        Rest.CLOSED at room
        if (content != null) Rest.OPEN at top(content)
        else {
            val (p, h) = top(peek * room) to top(half * room)
            Rest.PEEK at p
            if (h < p) Rest.HALF at h
        }
    }
}

/**
 * One sheet the screen may rest: the rest it was `asked`, kept across a turn of the phone while each orientation lays
 * it with its own state; whether a hand moved it last, so only a hand's settling is felt.
 */
@OptIn(ExperimentalFoundationApi::class)
@Stable
class SheetHold(initial: Rest) {
    var asked by mutableStateOf(initial)
        private set
    internal var handled = false
    internal var state: AnchoredDraggableState<Rest>? = null
    internal var scope: CoroutineScope? = null
    private var going: Job? = null

    val open: Boolean get() = asked != Rest.CLOSED

    /** Laid on the screen, opening, open or closing. */
    val shown: Boolean get() = open || state?.let { it.currentValue != Rest.CLOSED || it.isAnimationRunning } == true

    fun open(rest: Rest) = go(rest)

    fun close() = go(Rest.CLOSED)

    /** Its rest told by the state as a hand left it. */
    internal fun settled(rest: Rest) {
        asked = rest
    }

    /** To `rest` on SHEET, once the sheet laid has a place for it; at once where nothing lays it. */
    private fun go(rest: Rest) {
        asked = rest
        handled = false
        going?.cancel()
        val s = state ?: return
        going = scope?.launch {
            if (rest == Rest.CLOSED) return@launch s.animateTo(rest)
            snapshotFlow { s.anchors.size > 1 }.first { it }
            // A half no taller than the peek was laid as the peek.
            s.animateTo(listOf(rest, Rest.PEEK, Rest.OPEN).first { s.anchors.hasAnchorFor(it) })
        }
    }
}

/** A resting sheet as its scaffold drags it: its state, its hold, the drags its grip takes. */
@OptIn(ExperimentalFoundationApi::class)
@Stable
class Resting internal constructor(
    val state: AnchoredDraggableState<Rest>,
    val hold: SheetHold,
    val dragged: MutableInteractionSource,
    private val scope: CoroutineScope,
    val vertical: Boolean,
) {
    /** Whether a hand may drag it now: an export being written holds its card. */
    var draggable by mutableStateOf(true)
        internal set

    /** Its top or left edge in its slot, `room` while it has no place yet. */
    fun edge(room: Float): Float = state.offset.takeUnless { it.isNaN() } ?: room

    /** Still: no hand on it and no spring carrying it. */
    var held by mutableStateOf(false)
        internal set

    val still: Boolean get() = !state.isAnimationRunning && !held

    /** Between a peek and a half, the handle's tap. */
    fun toggle() = hold.open(if (state.targetValue == Rest.HALF) Rest.PEEK else Rest.HALF)

    /**
     * Its rests laid anew: at once where it had none or a hand or a spring holds it (a spring then carries on toward the
     * new place), else on SHEET from where it lies, so a sheet changing height never jumps.
     */
    internal fun anchor(anchors: DraggableAnchors<Rest>) {
        if (state.anchors == anchors) return
        val target = state.targetValue
        val moves = state.anchors.size > 0 && !state.isAnimationRunning && !held && state.anchors.hasAnchorFor(target) && anchors.hasAnchorFor(target)
        if (moves) scope.launch(start = CoroutineStart.UNDISPATCHED) { state.animateTo(target) }
        state.updateAnchors(anchors, target)
    }

    /** Whether the list inside it has moved it during this drag, which its fling then settles. */
    private var moving = false

    /** A list inside it: a drag down from the list's top, or a fling down, moves the sheet; up, it rises first. */
    val scrolls = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y
            if (dy >= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
            return Offset(0f, moved(dy))
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            return Offset(0f, moved(available.y))
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            val top = state.anchors.minAnchor()
            if (moving && available.y < 0f && !state.offset.isNaN() && state.offset > top) {
                moving = false
                state.settle(available.y)
                return available
            }
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (!moving || state.offset.isNaN()) return Velocity.Zero
            moving = false
            state.settle(available.y)
            return available
        }
    }

    private fun moved(dy: Float): Float {
        if (state.offset.isNaN() || dy == 0f) return 0f
        val by = state.dispatchRawDelta(dy)
        if (by != 0f) {
            moving = true
            hold.handled = true
        }
        return by
    }
}

/** What drags a resting sheet: its head and the band its handle lies in, along its own axis. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.grip(r: Resting): Modifier =
    anchoredDraggable(r.state, if (r.vertical) Orientation.Vertical else Orientation.Horizontal, enabled = r.draggable, interactionSource = r.dragged)

/** The handle at a resting sheet's top, wider while a hand holds it; told, a tap takes it between a peek and a half. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Handle(r: Resting, modifier: Modifier) {
    val held by r.dragged.collectIsDraggedAsState()
    val grow by animatePress(held)
    val name = stringResource(R.string.sheet_handle)
    val turn = stringResource(if (r.state.targetValue == Rest.HALF) R.string.sheet_collapse else R.string.sheet_expand)
    val toggles = r.state.anchors.hasAnchorFor(Rest.HALF)
    Box(
        modifier
            .width(DS.SheetStyle.handleHeld + DS.SheetStyle.grip * 2)
            .height(DS.SheetStyle.grip)
            .semantics {
                contentDescription = name
                if (toggles) onClick(turn) { r.toggle(); true }
            }
            .drawBehind {
                val w = lerp(DS.SheetStyle.handle.toPx(), DS.SheetStyle.handleHeld.toPx(), grow)
                val h = DS.SheetStyle.handleThick.toPx()
                drawRoundRect(
                    DS.Colour.chosen,
                    topLeft = androidx.compose.ui.geometry.Offset((size.width - w) / 2, DS.SheetStyle.handleTop.toPx()),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(h / 2),
                )
            },
    )
}
