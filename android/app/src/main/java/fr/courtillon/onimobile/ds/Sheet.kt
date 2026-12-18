package fr.courtillon.onimobile.ds

import androidx.compose.foundation.ScrollState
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R

/**
 * RESTING over the strip, a card a hand drags between its rests (see `Resting`); SIDE, docked down a screen's end,
 * square; FLOATING, a dialog's card.
 */
enum class SheetKind { RESTING, SIDE, FLOATING }

/**
 * A sheet: its title beside the close keycap (if `closed`, held while not `closable`), its `actions` under it, then its
 * body a `Stack` at the gutters scrolling between faded edges, never ruled, its `foot` under it (at its own foot if
 * `pinned`). A `resting` one is dragged by its head, its handle shown if `handle`.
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
    content: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    Frame(title, modifier, kind, closed, closable, actions, foot, scroll, resting, handle, pinned) { body ->
        Stack(body.verticalScroll(scroll).gutters().padding(top = DS.SheetStyle.headFade).then(end(kind, foot != null))) { content() }
    }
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
    kind.floats -> Modifier.padding(bottom = DS.Rhythm.foot)
    else -> Modifier.safeBottom().padding(bottom = DS.Rhythm.keyFoot)
}

/** A card standing clear of the screen's edges, rounded whole: the strip, not the system's bar, lies under it. */
private val SheetKind.floats: Boolean get() = this != SheetKind.SIDE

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
    body: @Composable ColumnScope.(Modifier) -> Unit,
) {
    val radius = if (kind == SheetKind.SIDE) DS.Corner.none else DS.Corner.sheet
    val surface = when (kind) {
        SheetKind.RESTING -> Modifier.veil(radius).clip(RoundedCornerShape(radius))
        SheetKind.FLOATING -> Modifier.veil(radius)
        SheetKind.SIDE -> Modifier.veil(radius, docked = true)
    }
    // Docked down the end, a sheet lies away from a cutout at the start: only the one on its own side is kept.
    val away = if (kind == SheetKind.SIDE) Modifier.consumeWindowInsets(cutout().only(WindowInsetsSides.Start)) else Modifier
    // Nothing under a sheet takes a touch that lands on it.
    Column(modifier.then(surface).then(away).pointerInput(Unit) { detectTapGestures { } }) {
        // Its wells round alike whether it rises or docks: at a sheet's corner less the narrowest gutter.
        CompositionLocalProvider(LocalGround provides Ground.RAISED) {
            Nested(DS.Corner.sheet, DS.SheetStyle.nest) {
                // Its head, and the band over it its handle lies in, drag a resting sheet.
                Box(Modifier.fillMaxWidth().then(resting?.let { Modifier.grip(it) } ?: Modifier)) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().gutters().padding(top = DS.SheetStyle.top),
                            horizontalArrangement = Arranged.inline,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // A sheet names itself in the display face, what it is about under it; a dialog asks in words.
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
                                Label(title, role = if (kind == SheetKind.FLOATING) TextRole.HEADING else TextRole.Z_TITLE, wrap = true)
                                if (subtitle != null) Label(subtitle, role = TextRole.CAPTION, tone = Tone.SECONDARY)
                            }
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
                    }
                    if (resting != null && handle) Handle(resting, Modifier.align(Alignment.TopCenter))
                }
                val scrolls = resting?.takeIf { it.vertical }?.let { Modifier.nestedScroll(it.scrolls) } ?: Modifier
                body(Modifier.weight(1f, fill = pinned).fillMaxWidth().then(scrolls).fades(scrolled))
                if (foot != null) Box(
                    Modifier
                        .fillMaxWidth()
                        .gutters()
                        .padding(top = DS.Rhythm.foot)
                        .then(if (kind.floats) Modifier.padding(bottom = DS.Rhythm.foot) else Modifier.safeBottom().padding(bottom = DS.Rhythm.keyFoot)),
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
