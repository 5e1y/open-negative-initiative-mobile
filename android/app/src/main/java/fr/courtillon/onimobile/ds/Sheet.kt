package fr.courtillon.onimobile.ds

import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * RESTING over the strip, a card a hand drags between its rests (see `Resting`); SIDE, docked down a screen's end,
 * square; FLOATING, a dialog's card; DOCKED, a bottom sheet the width of its place, its top corners alone rounded.
 */
enum class SheetKind { RESTING, SIDE, FLOATING, DOCKED }

/**
 * A sheet: its title beside the close keycap (if `closed`, held while not `closable`), its `actions` under it, then its
 * body a `Stack` at the gutters scrolling between faded edges, never ruled, its `foot` under it (at its own foot if
 * `pinned`, the body then `centred` in its room if asked). A `resting` one is dragged by its head, its handle shown if
 * `handle`. A `cut` title stays on one line, its middle given up when too long.
 */
@Composable
fun Sheet(
    title: String,
    modifier: Modifier = Modifier,
    kind: SheetKind = SheetKind.RESTING,
    closed: (() -> Unit)? = null,
    closable: Boolean = true,
    actions: (@Composable RowScope.() -> Unit)? = null,
    foot: (@Composable () -> Unit)? = null,
    resting: Resting? = null,
    handle: Boolean = false,
    pinned: Boolean = false,
    cut: Boolean = false,
    centred: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    Frame(title, modifier, kind, closed, closable, actions, foot, scroll, resting, handle, pinned, cut = cut) { body ->
        val middle = if (centred) Modifier.centredIn() else Modifier
        Stack(body.verticalScroll(scroll).gutters().padding(top = DS.SheetStyle.headFade).then(end(kind, foot != null)).then(middle)) { content() }
    }
}

/** Laid in the middle of the least height it is given, as tall as itself where it is taller. */
private fun Modifier.centredIn(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    val tall = maxOf(placeable.height, constraints.minHeight)
    layout(placeable.width, tall) { placeable.place(0, (tall - placeable.height) / 2) }
}

/** Where a lifted sheet rests: up over the screen, or gone under its foot. */
private enum class Lift { UP, DOWN }

/**
 * A sheet that rises over the screen while `open`, docked at the foot over a scrim; it goes by a drag past
 * a quarter of its height, a fling, a tap on its scrim, its × or Back, each saying `onClose`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Sheet(
    open: Boolean,
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHaptics.current
    val close by rememberUpdatedState(onClose)
    val opened by rememberUpdatedState(open)
    val state = remember {
        AnchoredDraggableState(
            initialValue = if (open) Lift.UP else Lift.DOWN,
            positionalThreshold = { distance -> distance * DS.SheetStyle.away },
            velocityThreshold = { with(density) { DS.SheetStyle.fling.dp.toPx() } },
            snapAnimationSpec = sheetSpec(),
            decayAnimationSpec = sheetDecay(),
        )
    }
    LaunchedEffect(open) {
        // The anchors are laid with the sheet's first measure: it rises from closed once they are.
        snapshotFlow { state.anchors.size }.first { it > 0 }
        state.animateTo(if (open) Lift.UP else Lift.DOWN)
    }
    // Sent away by the hand: whoever holds `open` hears it.
    LaunchedEffect(state) { snapshotFlow { state.settledValue }.drop(1).collect { if (it == Lift.DOWN && opened) close() } }
    if (!open && state.settledValue == Lift.DOWN && !state.isAnimationRunning) return
    // Back, its swipe followed: the card shrinks with it and goes once it is let go.
    val swiping = remember { mutableFloatStateOf(0f) }
    val swiped by animateChrome(swiping.floatValue)
    if (open && LocalOnBackPressedDispatcherOwner.current != null) PredictiveBackHandler { progress ->
        try {
            progress.collect { swiping.floatValue = it.progress }
            close()
        } finally {
            swiping.floatValue = 0f
        }
    }
    val reduced = reducedMotion()

    val scope = rememberCoroutineScope()
    val drag = Modifier.draggable(
        rememberDraggableState { state.dispatchRawDelta(it) },
        Orientation.Vertical,
        onDragStopped = { velocity ->
            scope.launch {
                state.settle(velocity)
            }
        },
    )
    // Its offset from the open rest, its anchors laid from its own height: the whole of it below the screen's foot.
    val moving = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        state.updateAnchors(DraggableAnchors { Lift.UP at 0f; Lift.DOWN at placeable.height.toFloat() })
        layout(placeable.width, placeable.height) {
            val y = state.offset.takeIf { !it.isNaN() } ?: if (open) 0f else placeable.height.toFloat()
            placeable.place(IntOffset(0, y.roundToInt()))
        }
    }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        // The scrim follows the sheet: dark as it is open, clear as it is gone.
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val closed = state.anchors.positionOf(Lift.DOWN)
                    alpha = if (closed.isNaN() || closed <= 0f || state.offset.isNaN()) (if (open) 1f else 0f) else (1f - state.offset / closed).coerceIn(0f, 1f)
                }
                .background(DS.SheetStyle.scrim)
                .pointerInput(Unit) { detectTapGestures { close() } },
        )
        Box(
            // Docked at the foot, top corners alone rounded, its fill under the gesture bar and its rows clear of it.
            Modifier.inCardLane().then(moving).padding(top = DS.SheetStyle.margin).tallest().widthIn(max = DS.SheetStyle.width).fillMaxWidth().then(drag)
                .graphicsLayer {
                    if (reduced) return@graphicsLayer
                    val k = 1f - (1f - DS.SheetStyle.backScale) * swiped
                    scaleX = k
                    scaleY = k
                },
        ) {
            Frame(title, modifier.fillMaxWidth(), SheetKind.DOCKED, close, true, null, null, scroll, null, false, false, trailing = trailing) { body ->
                Column(body.verticalScroll(scroll).padding(top = DS.SheetStyle.headFade).safeBottom(), content = content)
            }
            // The handle says the card can be drawn down.
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = DS.SheetStyle.handleTop)
                    .size(DS.SheetStyle.handleWidth, DS.SheetStyle.handleHeight)
                    .background(DS.SheetStyle.handleInk, RoundedCornerShape(DS.SheetStyle.handleHeight / 2)),
            )
        }
    }
}

/** No taller than the window's share a sheet may take: upright, and more of it on its side. */
internal fun Modifier.tallest(): Modifier = layout { measurable, constraints ->
    val wide = constraints.maxWidth > constraints.maxHeight
    val tall = constraints.maxHeight.takeIf { it != Constraints.Infinity }
        ?.let { (it * if (wide) DS.SheetStyle.maxShareWide else DS.SheetStyle.maxShare).roundToInt() } ?: constraints.maxHeight
    val placeable = measurable.measure(constraints.copy(maxHeight = tall, minHeight = minOf(constraints.minHeight, tall)))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/**
 * A sheet whose body is a lazy list at the gutters, for one too long to compose whole (see `Sheet`); its `subtitle`,
 * if any, says under the title what the sheet is about.
 */
@Composable
fun LazySheet(
    title: String,
    modifier: Modifier = Modifier,
    kind: SheetKind = SheetKind.RESTING,
    closed: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    resting: Resting? = null,
    handle: Boolean = false,
    subtitle: String? = null,
    content: LazyListScope.() -> Unit,
) {
    val side = gutter()
    Frame(title, modifier, kind, closed, true, actions, null, state, resting, handle, false, subtitle) { body ->
        LazyColumn(body.clearsCutout(), state, PaddingValues(start = side, end = side, top = DS.SheetStyle.headFade)) {
            content()
            item { Spacer(Modifier.fillMaxWidth().then(end(kind, false))) }
        }
    }
}

/**
 * `items` laid in a `LazySheet` as one `Stack` would lay them: each item's air above follows from its `first` part and
 * the `last` part of the item before it, so no call site writes a gap.
 */
fun <T> LazyListScope.stacked(
    items: List<T>,
    key: (T) -> Any,
    first: (T) -> Part,
    last: (T) -> Part,
    content: @Composable (T) -> Unit,
) {
    itemsIndexed(items, key = { _, it -> key(it) }) { i, item ->
        val above = if (i == 0) 0.dp else between(last(items[i - 1]), first(item))
        Stack(Modifier.fillMaxWidth().padding(top = above)) { content(item) }
    }
}

/** Under a sheet's last content: a little air above its foot's keys; without them, the screen's foot cleared. */
@Composable
private fun end(kind: SheetKind, footed: Boolean): Modifier = when {
    footed -> Modifier
    kind.floats -> Modifier.padding(bottom = DS.Rhythm.content)
    else -> Modifier.safeBottom().padding(bottom = DS.Rhythm.keyFoot)
}

/** A card standing clear of the screen's edges, rounded whole: the strip, not the system's bar, lies under it. */
private val SheetKind.floats: Boolean get() = this != SheetKind.SIDE && this != SheetKind.DOCKED

@Composable
private fun Frame(
    title: String,
    modifier: Modifier,
    kind: SheetKind,
    closed: (() -> Unit)?,
    closable: Boolean,
    actions: (@Composable RowScope.() -> Unit)?,
    foot: (@Composable () -> Unit)?,
    scrolled: ScrollableState,
    resting: Resting?,
    handle: Boolean,
    pinned: Boolean,
    subtitle: String? = null,
    cut: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.(Modifier) -> Unit,
) {
    val radius = if (kind == SheetKind.SIDE) DS.Corner.none else DS.Corner.sheet
    // In a side sheet the pane is the one surface: the sheet fills its height and draws no ground of its own.
    val surface = if (LocalSidePane.current) Modifier.fillMaxHeight() else when (kind) {
        SheetKind.RESTING -> Modifier.veil(radius).clip(RoundedCornerShape(radius))
        SheetKind.FLOATING -> Modifier.veil(radius)
        SheetKind.SIDE -> Modifier.veil(radius, docked = true)
        SheetKind.DOCKED -> Modifier.veil(radius, docked = true).clip(RoundedCornerShape(topStart = radius, topEnd = radius))
    }
    // Docked down the end, a sheet lies away from a cutout at the start; a floating card stands clear of both, so its
    // head and rows keep one edge.
    val away = when (kind) {
        SheetKind.SIDE -> Modifier.consumeWindowInsets(cutout().only(WindowInsetsSides.Start))
        SheetKind.FLOATING, SheetKind.DOCKED -> Modifier.consumeWindowInsets(cutout().only(WindowInsetsSides.Horizontal))
        SheetKind.RESTING -> Modifier
    }
    // Nothing under a sheet takes a touch that lands on it.
    Column(modifier.then(surface).then(away).pointerInput(Unit) { detectTapGestures { } }) {
        // Its wells round alike whether it rises or docks: at a sheet's corner less the narrowest gutter.
        CompositionLocalProvider(LocalGround provides Ground.RAISED) {
            Nested(DS.Corner.sheet, DS.SheetStyle.nest) {
                // Its head, and the band over it its handle lies in, drag a resting sheet.
                Box(Modifier.fillMaxWidth().then(resting?.let { Modifier.grip(it) } ?: Modifier)) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = DS.SheetStyle.head).clearsCutout().padding(start = DS.SheetStyle.padding, end = DS.SheetStyle.padding - (DS.Touch.target - DS.Touch.compact) / 2),
                            horizontalArrangement = Arranged.inline,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // A sheet names itself in the display face, what it is about under it; a dialog asks in words.
                            // A title on several lines keeps air above and under it, as one line has in the head.
                            Column(Modifier.weight(1f).padding(vertical = if (cut) DS.Space.none else DS.Space.s), verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
                                val role = TextRole.TITLE
                                if (cut) CutLine(title, textStyle(role)) else Label(title, role = role, wrap = true)
                                if (subtitle != null) Label(subtitle, role = TextRole.CAPTION, tone = Tone.INK2)
                            }
                            if (trailing != null) trailing()
                            if (closed != null) CloseDisc(enabled = closable, closed = closed)
                        }
                        if (actions != null) {
                            Row(Modifier.gutters().padding(top = DS.SheetStyle.actions), horizontalArrangement = Arranged.keys, content = actions)
                        }
                    }
                    if (resting != null && handle) Handle(resting, Modifier.align(Alignment.TopCenter))
                }
                val scrolls = resting?.takeIf { it.vertical }?.let { Modifier.nestedScroll(it.scrolls) } ?: Modifier
                body(Modifier.weight(1f, fill = pinned).fillMaxWidth().then(scrolls).fades(scrolled))
                if (foot != null) Box(
                    Modifier
                        .fillMaxWidth()
                        .gutters()
                        .padding(top = DS.Rhythm.content)
                        .then(if (kind.floats) Modifier.padding(bottom = DS.Rhythm.content) else Modifier.safeBottom().padding(bottom = DS.Rhythm.keyFoot)),
                ) { foot() }
            }
        }
    }
}

/**
 * The body's edges faded out, never ruled: `headFade` under the head once the body has scrolled, `footFade` over the
 * foot while more lies under it, each coming and going over a fade's time.
 */
@Composable
internal fun Modifier.fades(state: ScrollableState, headFade: Dp = DS.SheetStyle.headFade, footFade: Dp = DS.SheetStyle.footFade): Modifier {
    val back by remember(state) { derivedStateOf { state.canScrollBackward } }
    // A scroll not yet measured holds its most as unknown, not as more to come: the foot opens unfaded.
    val on by remember(state) { derivedStateOf { state.canScrollForward && (state as? ScrollState)?.maxValue != Int.MAX_VALUE } }
    val head by fade(back)
    val foot by fade(on)
    return graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        // What the content keeps is the mask's opacity: whole, but toward the faded edge.
        val (h, f) = headFade.toPx() to footFade.toPx()
        if (head > 0f) drawRect(
            Brush.verticalGradient(0f to Color.Black.copy(alpha = 1f - head), 1f to Color.Black, startY = 0f, endY = h),
            size = Size(size.width, h),
            blendMode = BlendMode.DstIn,
        )
        if (foot > 0f) drawRect(
            Brush.verticalGradient(0f to Color.Black, 1f to Color.Black.copy(alpha = 1f - foot), startY = size.height - f, endY = size.height),
            topLeft = Offset(0f, size.height - f),
            size = Size(size.width, f),
            blendMode = BlendMode.DstIn,
        )
    }
}

/**
 * `text` on one line in `style`, given up for an ellipsis where it is too long: in its middle, or at its start where
 * `start`, so what ends it (a folder's last name) always reads.
 */
@Composable
fun CutLine(text: String, style: TextStyle, modifier: Modifier = Modifier, start: Boolean = false) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val room = constraints.maxWidth
        val shown = remember(text, room, style, start) {
            val fits = { t: String -> measurer.measure(t, style, maxLines = 1, softWrap = false).size.width <= room }
            if (fits(text)) text else {
                // The most characters kept that still fit with the ellipsis.
                var (lo, hi) = 0 to text.length
                while (lo < hi) {
                    val mid = (lo + hi + 1) / 2
                    if (fits(cut(text, mid, start))) lo = mid else hi = mid - 1
                }
                cut(text, lo, start)
            }
        }
        BasicText(shown, style = style, maxLines = 1, softWrap = false)
    }
}

/** `text` kept to `n` characters, an ellipsis for the rest: half from each end, or its end alone where `start`. */
internal fun cut(text: String, n: Int, start: Boolean = false): String {
    if (n >= text.length) return text
    if (start) return "…" + text.takeLast(n)
    val head = (n + 1) / 2
    return text.take(head) + "…" + text.takeLast(n - head)
}

/**
 * A body that changes with `phase`: the old handed over to the new, the sheet's height following on SETTLE; `key`
 * says which phases are one, so a phase that only moves on (a count) is drawn as it goes, not handed over.
 */
@Composable
fun <P> Phased(phase: P, key: (P) -> Any?, modifier: Modifier = Modifier, content: @Composable (P) -> Unit) {
    // The latest phase seen under each key: the one shown under it, whether it stays or leaves.
    val latest = remember { HashMap<Any?, Any?>() }
    val k = key(phase)
    latest[k] = phase
    @Suppress("UNCHECKED_CAST")
    Handover(k, modifier.settleSize()) { shown -> content((latest[shown] ?: phase) as P) }
}
