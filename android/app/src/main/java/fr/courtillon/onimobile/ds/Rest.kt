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

/**
 * `hold`'s sheet in this orientation (`key`): a state made at the rest asked, so a turn of the phone lays it where it
 * was; `settled` told each rest a hand leaves it on, and whether that hand is still on it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberResting(
    hold: SheetHold,
    key: Any?,
    vertical: Boolean = true,
    draggable: Boolean = true,
    confirm: (Rest) -> Boolean = { true },
    settled: (Rest, Boolean) -> Unit = { _, _ -> },
): Resting {
    val state = rememberSheetState(hold.asked, key, confirm)
    val scope = rememberCoroutineScope()
    val dragged = remember(key) { MutableInteractionSource() }
    val told by rememberUpdatedState(settled)
    SideEffect {
        hold.state = state
        hold.scope = scope
    }
    val resting = remember(state) { Resting(state, hold, dragged, scope, vertical) }
    SideEffect { resting.draggable = draggable }
    LaunchedEffect(resting) {
        dragged.interactions.collect {
            resting.held = it is DragInteraction.Start
            if (resting.held) hold.handled = true
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.settledValue }.drop(1).collect {
            hold.settled(it)
            told(it, hold.handled)
            hold.handled = false
        }
    }
    return resting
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

/**
 * A resting sheet laid in its slot, `float` in from its sides and above its foot, its top where its state holds it:
 * as tall as its content when `byContent` (its one rest OPEN), else down to the slot's foot from its top, never less
 * than a peek, sliding out below it rather than squashing; the slot clips what slides out.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.restingIn(sheet: Resting, byContent: Boolean, float: Dp, least: Dp, air: Dp, gone: Dp): Modifier = layout { measurable, c ->
    val room = c.maxHeight.toFloat()
    val (f, l, a, g) = listOf(float.toPx(), least.toPx(), air.toPx(), gone.toPx())
    val width = max(0, c.maxWidth - 2 * f.roundToInt())
    val spare = max(0f, if (room < g) room - f else room - f - a - l).roundToInt()
    val natural = if (byContent) measurable.measure(Constraints(width, width, 0, spare)) else null
    val anchors = rests(room, natural?.height?.toFloat(), l, a, f, g)
    sheet.anchor(anchors)
    val top = sheet.edge(room)
    val placeable = natural ?: run {
        val peek = room - f - anchors.positionOf(Rest.PEEK)
        measurable.measure(Constraints.fixed(width, max(peek, room - f - top).roundToInt().coerceAtLeast(0)))
    }
    layout(c.maxWidth, c.maxHeight) { placeable.place(f.roundToInt(), top.roundToInt()) }
}

/**
 * A resting card standing down a slot's end on a phone on its side, `width` wide, `inset` from the slot's top and foot
 * and `end` from its end edge; its left edge where its state holds it, the slot's width once gone (its one rest OPEN).
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.restingBeside(sheet: Resting, width: Dp, inset: Dp, end: () -> Float): Modifier = layout { measurable, c ->
    val room = c.maxWidth.toFloat()
    val (w, i) = width.toPx() to inset.toPx()
    val open = room - end() - w
    sheet.anchor(DraggableAnchors { Rest.CLOSED at room; Rest.OPEN at open })
    val placeable = measurable.measure(Constraints.fixed(w.roundToInt(), max(0, c.maxHeight - 2 * i.roundToInt())))
    layout(c.maxWidth, c.maxHeight) { placeable.place(sheet.edge(room).roundToInt(), i.roundToInt()) }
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
