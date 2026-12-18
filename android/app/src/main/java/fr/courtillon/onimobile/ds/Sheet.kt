package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R

/** RISEN from the screen's foot, its top corners round; SIDE, docked down a screen's end, square; FLOATING, a dialog's card. */
enum class SheetKind { RISEN, SIDE, FLOATING }

/**
 * A sheet: its title beside the close keycap (if `closed`, held while not `closable`), its `actions` under it, then its
 * body a `Stack` at the gutters scrolling between faded edges, never ruled, its `foot` under it. With `handle`, a
 * floating card's title is one line cut in its middle, under a handle that drags it down to close.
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
    handle: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    Frame(title, modifier, kind, closed, closable, actions, foot, scroll, handle) { body ->
        Stack(body.verticalScroll(scroll).gutters().padding(top = DS.SheetStyle.headFade).then(end(kind, foot != null))) { content() }
    }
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
    handle: Boolean = false,
    body: @Composable ColumnScope.(Modifier) -> Unit,
) {
    val radius = if (kind == SheetKind.SIDE) DS.Corner.none else DS.Corner.sheet
    val surface = if (kind == SheetKind.FLOATING) Modifier.veil(radius) else {
        Modifier.veil(radius, docked = true).clip(RoundedCornerShape(topStart = radius, topEnd = radius))
    }
    // Docked down the end, a sheet lies away from a cutout at the start: only the one on its own side is kept.
    val away = if (kind == SheetKind.SIDE) Modifier.consumeWindowInsets(cutout().only(WindowInsetsSides.Start)) else Modifier
    val drag = remember { Animatable(0f) }
    val held = if (handle) Modifier.offset { IntOffset(0, drag.value.roundToInt()) } else Modifier
    // Nothing under a sheet takes a touch that lands on it.
    Column(modifier.then(held).then(surface).then(away).pointerInput(Unit) { detectTapGestures { } }) {
        if (handle) Handle(drag, if (closable) closed else null)
        // Its wells round alike whether it rises or docks: at a sheet's corner less the narrowest gutter.
        CompositionLocalProvider(LocalGround provides Ground.RAISED) {
            Nested(DS.Corner.sheet, DS.SheetStyle.nest) {
                Row(
                    Modifier.fillMaxWidth().gutters().padding(top = if (handle) DS.Corner.none else DS.SheetStyle.top),
                    horizontalArrangement = Arranged.inline,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (handle) MiddleLine(title, Modifier.weight(1f)) else Label(title, Modifier.weight(1f), role = TextRole.HEADING, wrap = true)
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

/**
 * A floating card's handle in its drag band: dragged down past `closeDistance`, or flung, it closes the card; up, it
 * gives a little and springs back. Held (no `closed`), it neither drags nor closes. A tap on it closes too.
 */
@Composable
private fun Handle(drag: Animatable<Float, AnimationVector1D>, closed: (() -> Unit)?) {
    val s = DS.SheetStyle
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var raw by remember { mutableFloatStateOf(0f) }
    val shut by rememberUpdatedState(closed)
    val state = rememberDraggableState { d ->
        raw += d
        val most = with(density) { s.rubberMost.toPx() }
        val to = if (raw >= 0f) raw else maxOf(-most, raw * s.rubber)
        scope.launch { drag.snapTo(to) }
    }
    val name = stringResource(R.string.close)
    Box(
        Modifier
            .fillMaxWidth()
            .height(s.handleTouch)
            .draggable(
                state,
                Orientation.Vertical,
                enabled = closed != null,
                onDragStopped = { velocity ->
                    val far = raw > with(density) { s.closeDistance.toPx() } || velocity > with(density) { s.closeVelocity.toPx() }
                    raw = 0f
                    if (far) shut?.invoke()
                    drag.animateTo(0f, spring(s.sizeDamping, s.sizeStiffness))
                },
            )
            .semantics {
                role = Role.Button
                contentDescription = name
                if (closed == null) disabled()
            }
            .pointerInput(closed) { detectTapGestures { closed?.invoke() } },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(s.handle, s.handleHeight).background(s.handleInk, DS.Corner.full))
    }
}

/** A title on one line, its middle given up for an ellipsis when it is too long, so its start and its end both read. */
@Composable
private fun MiddleLine(text: String, modifier: Modifier = Modifier) = CutLine(text, textStyle(TextRole.HEADING), modifier)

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
    if (start) return "\u2026" + text.takeLast(n)
    val head = (n + 1) / 2
    return text.take(head) + "\u2026" + text.takeLast(n - head)
}

/**
 * A body that changes with `phase`: the old fades out, then the new fades in, the sheet's height following on a soft
 * spring; `key` says which phases are one, so a phase that only moves on (a count) is not faded.
 */
@Composable
fun <P> Phased(phase: P, key: (P) -> Any?, modifier: Modifier = Modifier, content: @Composable (P) -> Unit) {
    val s = DS.SheetStyle
    AnimatedContent(
        phase,
        modifier,
        transitionSpec = {
            (fadeIn(tween(s.phaseInMs, delayMillis = s.phaseOutMs)) togetherWith fadeOut(tween(s.phaseOutMs)))
                .using(SizeTransform(clip = false) { _, _ -> spring(s.sizeDamping, s.sizeStiffness, IntSize.VisibilityThreshold) })
        },
        contentKey = key,
        label = "phase",
    ) { content(it) }
}
