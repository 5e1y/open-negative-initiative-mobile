package fr.courtillon.onimobile.ds

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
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
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** RISEN from the screen's foot, its top corners round; SIDE, docked down a screen's end, square; FLOATING, a dialog's card. */
enum class SheetKind { RISEN, SIDE, FLOATING }

/**
 * A sheet: its title beside the close keycap (if `closed`, held while not `closable`), its `actions` under it, then its
 * body a `Stack` at the gutters scrolling between faded edges, never ruled, its `foot` under it.
 */
@Composable
fun Sheet(
    title: String,
    modifier: Modifier = Modifier,
    kind: SheetKind = SheetKind.RISEN,
    closed: (() -> Unit)? = null,
    closable: Boolean = true,
    actions: (@Composable RowScope.() -> Unit)? = null,
    foot: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    Frame(title, modifier, kind, closed, closable, actions, foot, scroll) { body ->
        Stack(body.verticalScroll(scroll).gutters().padding(top = DS.SheetStyle.headFade).then(end(kind, foot != null))) { content() }
    }
}

private enum class Rest { OPEN, CLOSED }

/**
 * A sheet that rises over the screen while `open`, a dialog's card above the foot over a scrim; it goes by a drag past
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
            initialValue = if (open) Rest.OPEN else Rest.CLOSED,
            positionalThreshold = { distance -> distance * DS.SheetStyle.away },
            velocityThreshold = { with(density) { DS.SheetStyle.fling.dp.toPx() } },
            snapAnimationSpec = DS.Motion.SHEET.spec(),
            decayAnimationSpec = exponentialDecay(),
        )
    }
    LaunchedEffect(open) {
        // The anchors are laid with the sheet's first measure: it rises from closed once they are.
        snapshotFlow { state.anchors.size }.first { it > 0 }
        state.animateTo(if (open) Rest.OPEN else Rest.CLOSED)
    }
    // Sent away by the hand: whoever holds `open` hears it.
    LaunchedEffect(state) { snapshotFlow { state.settledValue }.drop(1).collect { if (it == Rest.CLOSED && opened) close() } }
    if (!open && state.settledValue == Rest.CLOSED && !state.isAnimationRunning) return
    if (open && LocalOnBackPressedDispatcherOwner.current != null) BackHandler { close() }

    val scope = rememberCoroutineScope()
    val drag = Modifier.draggable(
        rememberDraggableState { state.dispatchRawDelta(it) },
        Orientation.Vertical,
        onDragStopped = { velocity ->
            scope.launch {
                state.settle(velocity)
                // Caught back on its rest by the hand: a light landing. A sheet opened or closed by a key is silent.
                if (state.currentValue == Rest.OPEN) haptics.land()
            }
        },
    )
    // Its offset from the open rest, its anchors laid from its own height: the whole of it below the screen's foot.
    val moving = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        state.updateAnchors(DraggableAnchors { Rest.OPEN at 0f; Rest.CLOSED at placeable.height.toFloat() })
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
                    val closed = state.anchors.positionOf(Rest.CLOSED)
                    alpha = if (closed.isNaN() || closed <= 0f || state.offset.isNaN()) (if (open) 1f else 0f) else (1f - state.offset / closed).coerceIn(0f, 1f)
                }
                .background(DS.SheetStyle.scrim)
                .pointerInput(Unit) { detectTapGestures { close() } },
        )
        Box(moving.safeBottom().padding(DS.SheetStyle.margin).tallest().widthIn(max = DS.SheetStyle.width).fillMaxWidth().then(drag)) {
            Frame(title, modifier.fillMaxWidth(), SheetKind.FLOATING, close, true, null, null, scroll, trailing) { body ->
                Column(body.verticalScroll(scroll).padding(top = DS.SheetStyle.headFade), content = content)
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
private fun Modifier.tallest(): Modifier = layout { measurable, constraints ->
    val wide = constraints.maxWidth > constraints.maxHeight
    val tall = constraints.maxHeight.takeIf { it != Constraints.Infinity }
        ?.let { (it * if (wide) DS.SheetStyle.maxShareWide else DS.SheetStyle.maxShare).roundToInt() } ?: constraints.maxHeight
    val placeable = measurable.measure(constraints.copy(maxHeight = tall, minHeight = minOf(constraints.minHeight, tall)))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** A sheet whose body is a lazy list at the gutters, for one too long to compose whole (see `Sheet`). */
@Composable
fun LazySheet(
    title: String,
    modifier: Modifier = Modifier,
    kind: SheetKind = SheetKind.RISEN,
    closed: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val side = gutter()
    Frame(title, modifier, kind, closed, true, actions, null, state) { body ->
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
    kind == SheetKind.FLOATING -> Modifier.padding(bottom = DS.Rhythm.foot)
    else -> Modifier.safeBottom().padding(bottom = DS.Rhythm.keyFoot)
}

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
    trailing: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.(Modifier) -> Unit,
) {
    val radius = if (kind == SheetKind.SIDE) DS.Corner.none else DS.Corner.sheet
    val surface = if (kind == SheetKind.FLOATING) Modifier.veil(radius) else {
        Modifier.veil(radius, docked = true).clip(RoundedCornerShape(topStart = radius, topEnd = radius))
    }
    // Docked down the end, a sheet lies away from a cutout at the start: only the one on its own side is kept.
    val away = if (kind == SheetKind.SIDE) Modifier.consumeWindowInsets(cutout().only(WindowInsetsSides.Start)) else Modifier
    // Nothing under a sheet takes a touch that lands on it.
    Column(modifier.then(surface).then(away).pointerInput(Unit) { detectTapGestures { } }) {
        // Its wells round alike whether it rises or docks: at a sheet's corner less the narrowest gutter.
        CompositionLocalProvider(LocalGround provides Ground.RAISED) {
            Nested(DS.Corner.sheet, DS.SheetStyle.nest) {
                Row(
                    Modifier.fillMaxWidth().gutters().padding(top = DS.SheetStyle.top),
                    horizontalArrangement = Arranged.inline,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label(title, Modifier.weight(1f), role = TextRole.HEADING, wrap = true)
                    if (trailing != null) trailing()
                    if (closed != null) Button(
                        "",
                        help = stringResource(R.string.close),
                        icon = Icons.cross,
                        kind = ButtonKind.KEYCAP,
                        size = ButtonSize.COMPACT,
                        enabled = closable,
                        clicked = closed,
                    )
                }
                if (actions != null) {
                    Row(Modifier.gutters().padding(top = DS.SheetStyle.actions), horizontalArrangement = Arranged.keys, content = actions)
                }
                body(Modifier.weight(1f, fill = false).fillMaxWidth().fades(scrolled))
                if (foot != null) Box(
                    Modifier
                        .fillMaxWidth()
                        .gutters()
                        .padding(top = DS.Rhythm.foot)
                        .then(if (kind == SheetKind.FLOATING) Modifier.padding(bottom = DS.Rhythm.foot) else Modifier.safeBottom().padding(bottom = DS.Rhythm.keyFoot)),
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
private fun Modifier.fades(state: ScrollableState): Modifier {
    val back by remember(state) { derivedStateOf { state.canScrollBackward } }
    // A scroll not yet measured holds its most as unknown, not as more to come: the foot opens unfaded.
    val on by remember(state) { derivedStateOf { state.canScrollForward && (state as? ScrollState)?.maxValue != Int.MAX_VALUE } }
    val head by animateFloatAsState(if (back) 1f else 0f, tween(DS.Motion.fadeInMs), label = "head")
    val foot by animateFloatAsState(if (on) 1f else 0f, tween(DS.Motion.fadeInMs), label = "foot")
    return graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        // What the content keeps is the mask's opacity: whole, but toward the faded edge.
        val (h, f) = DS.SheetStyle.headFade.toPx() to DS.SheetStyle.footFade.toPx()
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
