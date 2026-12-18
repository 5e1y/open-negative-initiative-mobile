package fr.courtillon.onimobile.ui

import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.*
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.ValueWords
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.id
import fr.courtillon.onimobile.roll.valueOf
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Glyph as EngineGlyph
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The air before effect `i` in the row: none first or inside a section, a section's gap at a change of section. */
internal fun gapBefore(effects: List<Effect>, i: Int): Dp {
    val prev = effects.getOrNull(i - 1) ?: return DS.EditorStyle.flush
    return if (prev.category != effects[i].category) ToolsStyle.groupGap else DS.EditorStyle.flush
}

/**
 * How far past the list's middle an item laid from `start`, `size` long with `gap` of air first, has its anchor: `at` px
 * into its body, its body's middle by default.
 */
internal fun pastMiddle(start: Int, size: Int, gap: Float, viewport: Int, at: Float? = null): Float =
    start + gap + (at ?: ((size - gap) / 2f)) - viewport / 2f

/** Item `i`'s anchor in its body `size - gap` long, or none for its body's middle. */
private fun anchorOf(anchor: ((Int, Int) -> Int)?, i: Int, size: Int, gap: Float): Float? =
    anchor?.invoke(i, (size - gap).toInt())?.toFloat()

/** The item nearest the list's middle among `items` (index, start, size): the open one; none while nothing is laid. */
internal fun centredOf(items: List<Triple<Int, Int, Int>>, gap: (Int) -> Float, viewport: Int, anchor: ((Int, Int) -> Int)? = null): Int? =
    items.minByOrNull { (i, start, size) -> abs(pastMiddle(start, size, gap(i), viewport, anchorOf(anchor, i, size, gap(i)))) }?.first

/** The viewport's length along the list's axis. */
private fun LazyListLayoutInfo.along(): Int = if (orientation == Orientation.Vertical) viewportSize.height else viewportSize.width

/** The item under the list's fixed ring, read off the laid list along its axis. */
internal fun LazyListState.centred(gap: (Int) -> Float, anchor: ((Int, Int) -> Int)? = null): Int? {
    val info = layoutInfo
    return centredOf(info.visibleItemsInfo.map { Triple(it.index, it.offset - info.viewportStartOffset, it.size) }, gap, info.along(), anchor)
}

/** The travel from item `key`'s anchor to the list's middle, in px; none while the item is out of view. */
internal fun LazyListState.toCentre(key: String, gap: (Int) -> Float, anchor: ((Int, Int) -> Int)? = null): Float? {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    val g = gap(item.index)
    return pastMiddle(item.offset - info.viewportStartOffset, item.size, g, info.along(), anchorOf(anchor, item.index, item.size, g))
}

/** The standing column's anchor: an item's ring centre, `ringTop + ring / 2` below its body's top, in px. */
internal fun ringAnchor(size: ToolsSize, density: Density): (Int, Int) -> Int {
    val at = with(density) { (ToolsStyle.ringTop + size.ring / 2).roundToPx() }
    return { _, _ -> at }
}

/**
 * Whether the open control follows the centred item at once: the row at rest, or a finger dragging slowly (the last
 * item crossed `crossed` ms ago or more). A fling, or a fast drag, waits for the row to rest on one.
 */
internal fun followsNow(moving: Boolean, finger: Boolean, crossed: Long): Boolean =
    !moving || (finger && crossed >= ToolsStyle.crossSlow)

/**
 * The row's settled item, the one whose control shows: it follows `centred` as [followsNow] says, and after a fast drag
 * once the finger holds an item [ToolsStyle.crossSlow] ms. The overline and labels follow `centred` itself.
 */
@Composable
internal fun rememberSettled(list: LazyListState, centred: () -> Int?): State<Int?> {
    val settled = remember(list) { mutableStateOf(centred()) }
    val dragged = list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(list) {
        var crossedAt = 0L
        var was: Int? = settled.value
        snapshotFlow { Triple(centred(), list.isScrollInProgress, dragged.value) }.collectLatest { (c, moving, finger) ->
            val now = System.nanoTime() / 1_000_000
            val crossed = if (c != was) now - crossedAt else Long.MAX_VALUE
            if (c != was) { crossedAt = now; was = c }
            if (c == null) return@collectLatest
            if (followsNow(moving, finger, crossed)) settled.value = c
            else if (finger) { delay(ToolsStyle.crossSlow); settled.value = c }
        }
    }
    return settled
}

/** Each effect's item width in the row (§4.1, §4.2), measured in Caption Medium so opening never widens one. */
@Composable
private fun itemWidths(names: List<String>, compact: Boolean, lines: Int): List<Dp> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = rowLabel(textStyle(TextRole.CAPTION, emphasis = true))
    return remember(names, compact, lines, density, style) {
        with(density) {
            val pad = ToolsStyle.labelPad * 2
            names.map { label ->
                // Its lines (two, one under large type): grown in steps until the name and its longest word fit, ellipsized past the most.
                val word = label.split(' ').maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }.toDp() + pad
                var w = if (compact) ToolsStyle.itemLeastCompact else ToolsStyle.item
                while (w < ToolsStyle.itemMost) {
                    val inner = (w - pad).roundToPx().coerceAtLeast(1)
                    val fits = !measurer.measure(label, style, maxLines = lines, constraints = Constraints(maxWidth = inner)).hasVisualOverflow
                    if (fits && w >= word) break
                    w += ToolsStyle.itemStep
                }
                minOf(w, ToolsStyle.itemMost)
            }
        }
    }
}

/** A row label breaks for balance, so a long name never reads as cut. */
private fun rowLabel(style: TextStyle): TextStyle = style.copy(lineBreak = LineBreak.Heading)

/** An effect's name as its item reads it. */
@Composable
internal fun nameOf(e: Effect): String = when (e) {
    is Effect.Live -> e.control.tileName()
    is Effect.KeysOf -> e.slider.label
    is Effect.IdleBlock -> e.block.name
    Effect.Base -> stringResource(R.string.base_tile)
    is Effect.Geometry -> geometryName(e.mirror)
}

/**
 * The effects row (owner's one row): every effect in the engine's order, its sections apart by a divider, the centred
 * item open under a ring fixed at the middle. The row snaps items to the ring; a tap brings one there (`tapped`).
 */
@Composable
internal fun Carousel(
    m: RollModel,
    effects: List<Effect>,
    centred: Int?,
    list: LazyListState,
    size: ToolsSize,
    tapped: (Effect) -> Unit,
    stepped: (Int) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    across: Dp = Dp.Unspecified,
    head: (@Composable () -> Unit)? = null,
    held: ((Effect) -> Unit)? = null,
) {
    if (vertical) return StandingCarousel(m, effects, centred, list, size, tapped, stepped, modifier, across, head, held)
    val density = LocalDensity.current
    val gaps = remember(effects, density) { effects.indices.map { with(density) { gapBefore(effects, it).roundToPx() } } }
    val names = effects.map { nameOf(it) }
    val widths = itemWidths(names, size.compact, size.labelLines)
    val section = centred?.let { effects.getOrNull(it) }?.category
    val n = effects.size
    val next = stringResource(R.string.effect_next)
    val previous = stringResource(R.string.effect_previous)
    val gatePath = remember { Path() }
    // Locked while the row rests, loose while it moves, as the strip's gate.
    val lock = fade(!list.isScrollInProgress)
    EdgeFelt(list)
    BoxWithConstraints(modifier.fillMaxWidth().height(size.carousel)) {
        // Half the row less half its own item at each end: the first effect and the last reach the ring too.
        val lead = ((maxWidth - (widths.firstOrNull() ?: ToolsStyle.item)) / 2).coerceAtLeast(DS.EditorStyle.flush)
        val trail = ((maxWidth - (widths.lastOrNull() ?: ToolsStyle.item)) / 2).coerceAtLeast(DS.EditorStyle.flush)
        val ringSide = size.ring
        LazyRow(
            Modifier
                .fillMaxWidth()
                .height(size.carousel)
                .semantics {
                    collectionInfo = CollectionInfo(1, n)
                    isTraversalGroup = true
                    customActions = listOf(
                        CustomAccessibilityAction(next) { stepped(1); true },
                        CustomAccessibilityAction(previous) { stepped(-1); true },
                    )
                }
                .retargets(list, vertical = false) { effects.getOrNull(it)?.let(tapped) }
                .drawWithContent {
                    // The strip's gate, fixed at the middle round the open item's glyph box.
                    val r = ringSide.toPx() / 2
                    gate(Rect(Offset(this.size.width / 2, ToolsStyle.ringTop.toPx() + r), r), lock.value, gatePath)
                    // No effects yet (a restored roll): quiet glyph and label blanks at the items' places, as the zone's.
                    if (effects.isEmpty()) blanks(ringSide, size.compact)
                    drawContent()
                },
            state = list,
            contentPadding = PaddingValues(start = lead, end = trail),
            verticalAlignment = Alignment.Top,
            flingBehavior = centreFling(list, { gaps.getOrElse(it) { 0 } }),
        ) {
            itemsIndexed(effects, key = { _, e -> e.key }) { i, e ->
                val ink = when {
                    i == centred -> Lit.OPEN
                    e.category == section -> Lit.SECTION
                    else -> Lit.DIM
                }
                EffectItem(m, e, names[i], i, n, ink, size, widths[i], with(density) { gaps[i].toDp() }, shown = { list.shownAt(i, gaps) }, held = held?.let { h -> { h(e) } }) { tapped(e) }
            }
        }
    }
}

/** How whole item `i` stands at an end: 1 inside `from` to `to` (px, the viewport's), gone once [ToolsStyle.edgeShare] of it is out. */
internal fun shownIn(start: Float, end: Float, from: Float, to: Float): Float {
    val out = maxOf(from - start, end - to, 0f)
    return (1f - out / ((end - start) * ToolsStyle.edgeShare).coerceAtLeast(1f)).coerceIn(0f, 1f)
}

/** Item `i`'s strength read off the laid list (draw phase only): its body past its gap against the viewport, `head` px under its top. */
internal fun LazyListState.shownAt(i: Int, gaps: List<Int>, head: Float = 0f): Float {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return 1f
    val start = (item.offset - info.viewportStartOffset + gaps.getOrElse(i) { 0 }).toFloat()
    return shownIn(start, (item.offset - info.viewportStartOffset + item.size).toFloat(), head, info.along().toFloat())
}

/** The item laid across `at` px along the list's axis (from its viewport's start), its gap's air included. */
internal fun LazyListLayoutInfo.indexAt(at: Float): Int? =
    visibleItemsInfo.firstOrNull { at >= it.offset - viewportStartOffset && at < it.offset - viewportStartOffset + it.size }?.index

/**
 * A tap on the list while it moves (a glide, a fling) goes to the item under it at once: the list's own scrolling would
 * take that touch to stop itself and the item's click would never come.
 */
internal fun Modifier.retargets(list: LazyListState, vertical: Boolean, tapped: (Int) -> Unit): Modifier = composed {
    val tap by rememberUpdatedState(tapped)
    pointerInput(list, vertical) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!list.isScrollInProgress) return@awaitEachGesture
            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    if (!change.pressed) return@withTimeoutOrNull change
                }
                null
            } ?: return@awaitEachGesture
            up.consume()
            list.layoutInfo.indexAt(if (vertical) up.position.y else up.position.x)?.let(tap)
        }
    }
}

/**
 * The effects standing (on its side): the same effects and state as the row, glyph over name, the ring fixed at the
 * column's vertical middle; `head` lies over the column's top without taking height.
 */
@Composable
private fun StandingCarousel(
    m: RollModel,
    effects: List<Effect>,
    centred: Int?,
    list: LazyListState,
    size: ToolsSize,
    tapped: (Effect) -> Unit,
    stepped: (Int) -> Unit,
    modifier: Modifier,
    across: Dp,
    head: (@Composable () -> Unit)?,
    held: ((Effect) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val gaps = remember(effects, density) { effects.indices.map { with(density) { gapBefore(effects, it).roundToPx() } } }
    val names = effects.map { nameOf(it) }
    val section = centred?.let { effects.getOrNull(it) }?.category
    val n = effects.size
    val next = stringResource(R.string.effect_next)
    val previous = stringResource(R.string.effect_previous)
    val lines = 1
    val anchor = remember(size, density) { ringAnchor(size, density) }
    val headSolidPx = with(density) { ToolsStyle.headSolid.toPx() }
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.CAPTION, emphasis = true)
    val gatePath = remember { Path() }
    // Locked while the row rests, loose while it moves, as the strip's gate.
    val lock = fade(!list.isScrollInProgress)
    EdgeFelt(list)
    // The head's laid height: its ground stays solid under every line it takes (two at most).
    var headTall by remember { mutableIntStateOf(0) }
    // The head rides just over the first effect while that shows, and rests at the column's top once it leaves.
    val headAt by remember(list) {
        derivedStateOf {
            val info = list.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()?.takeIf { it.index == 0 }
            first?.let { (it.offset - info.viewportStartOffset - headTall).coerceAtLeast(0) } ?: 0
        }
    }
    BoxWithConstraints(modifier.then(if (across == Dp.Unspecified) Modifier.fillMaxWidth() else Modifier.width(across)).fillMaxHeight()) {
        val wide = maxWidth
        val ringSide = size.ring
        val ringAt = ToolsStyle.ringTop + ringSide / 2
        // The last item's height, so the last effect reaches the ring as the first does.
        val lastTall = names.lastOrNull()?.let { name ->
            val inner = with(density) { (wide - ToolsStyle.labelPad * 2).roundToPx().coerceAtLeast(1) }
            val text = with(density) { measurer.measure(name, style, maxLines = lines, constraints = Constraints(maxWidth = inner)).size.height.toDp() }
            ToolsStyle.ringTop + ringSide + ToolsStyle.labelGap + text + ToolsStyle.sideItemFoot
        } ?: ringAt
        val lead = (maxHeight / 2 - ringAt).coerceAtLeast(DS.EditorStyle.flush)
        val trail = (maxHeight / 2 - (lastTall - ringAt)).coerceAtLeast(DS.EditorStyle.flush)
        LazyColumn(
            Modifier
                .fillMaxSize()
                .semantics {
                    collectionInfo = CollectionInfo(n, 1)
                    isTraversalGroup = true
                    customActions = listOf(
                        CustomAccessibilityAction(next) { stepped(1); true },
                        CustomAccessibilityAction(previous) { stepped(-1); true },
                    )
                }
                .retargets(list, vertical = true) { effects.getOrNull(it)?.let(tapped) }
                .drawWithContent {
                    // The strip's gate, fixed at the column's middle round the open item's glyph box.
                    val r = ringSide.toPx() / 2
                    val middle = Offset(this.size.width / 2, (this.size.height.toInt() / 2).toFloat())
                    gate(Rect(middle, r), lock.value, gatePath)
                    if (effects.isEmpty()) standingBlanks(ringSide, size.compact, middle.y)
                    drawContent()
                    // The head's ground over the items, solid: an item passing under fades whole before it reaches it.
                    if (head != null) drawRect(DS.Colour.ground, size = Size(this.size.width, headAt + maxOf(ToolsStyle.headSolid.toPx(), headTall.toFloat())))
                },
            state = list,
            contentPadding = PaddingValues(top = lead, bottom = trail),
            horizontalAlignment = Alignment.CenterHorizontally,
            flingBehavior = centreFling(list, { gaps.getOrElse(it) { 0 } }, anchor),
        ) {
            itemsIndexed(effects, key = { _, e -> e.key }) { i, e ->
                val ink = when {
                    i == centred -> Lit.OPEN
                    e.category == section -> Lit.SECTION
                    else -> Lit.DIM
                }
                EffectItem(m, e, names[i], i, n, ink, size, wide, with(density) { gaps[i].toDp() }, standing = lines, shown = {
                    list.shownAt(i, gaps, if (head != null) headAt + maxOf(headSolidPx, headTall.toFloat()) else 0f)
                }, held = held?.let { h -> { h(e) } }) { tapped(e) }
            }
        }
        if (head != null) Box(Modifier.matchParentSize()) { Box(Modifier.fillMaxWidth().offset { IntOffset(0, headAt) }.onSizeChanged { headTall = it.height }) { head() } }
    }
}

/** The column's skeleton: a glyph disc and a label bar at each item's place, one in the ring at `middle`. */
private fun DrawScope.standingBlanks(ringSide: Dp, compact: Boolean, middle: Float) {
    val caption = DS.Type.caption.lineHeight.toPx()
    val step = (ToolsStyle.ringTop + ringSide + ToolsStyle.labelGap + ToolsStyle.sideItemFoot).toPx() + caption
    val glyph = (if (compact) ToolsStyle.glyphCompact else ToolsStyle.glyph).toPx()
    val bar = DS.Space.s.toPx()
    val below = ringSide.toPx() / 2 + ToolsStyle.labelGap.toPx() + caption / 2
    val labelWide = size.width * BLANK_LABEL / 2
    val reach = (size.height / 2 / step).toInt() + 1
    for (k in -reach..reach) {
        val y = middle + k * step
        drawCircle(DS.Colour.surface, glyph / 2, Offset(size.width / 2, y))
        drawRoundRect(DS.Colour.surface, Offset(size.width / 2 - labelWide / 2, y + below - bar / 2), Size(labelWide, bar), CornerRadius(bar / 2))
    }
}

/** The row's skeleton: a glyph-sized disc and a label bar at each item's place, one centred in the ring. */
private fun DrawScope.blanks(ringSide: Dp, compact: Boolean) {
    val step = ToolsStyle.item.toPx()
    val glyph = (if (compact) ToolsStyle.glyphCompact else ToolsStyle.glyph).toPx()
    val y = ToolsStyle.ringTop.toPx() + ringSide.toPx() / 2
    val bar = DS.Space.s.toPx()
    val label = ToolsStyle.ringTop.toPx() + ringSide.toPx() + ToolsStyle.labelGap.toPx() + DS.Type.caption.lineHeight.toPx() / 2
    val labelWide = step * BLANK_LABEL
    val reach = (size.width / 2 / step).toInt() + 1
    for (k in -reach..reach) {
        val x = size.width / 2 + k * step
        drawCircle(DS.Colour.surface, glyph / 2, Offset(x, y))
        drawRoundRect(DS.Colour.surface, Offset(x - labelWide / 2, label - bar / 2), Size(labelWide, bar), CornerRadius(bar / 2))
    }
}

/** A blank label's share of an item's width. */
private const val BLANK_LABEL = 0.6f

/** How an item is lit: open under the ring, in the open section, or in another section. */
private enum class Lit { OPEN, SECTION, DIM }

/** The row or a list reaching its first or last item under a fling: `edge`, once. */
@Composable
internal fun EdgeFelt(list: LazyListState) {
    val haptics = LocalHaptics.current
    LaunchedEffect(list) {
        var was = list.canScrollBackward to list.canScrollForward
        snapshotFlow { list.canScrollBackward to list.canScrollForward }.collect { now ->
            val reached = (was.first && !now.first) || (was.second && !now.second)
            if (reached && list.isScrollInProgress) haptics.edge()
            was = now
        }
    }
}

/** What an item says: its name and section, its value, changed or idle, its place among the effects. */
@Composable
private fun said(e: Effect, name: String, i: Int, n: Int): String {
    val words = ValueWords(stringResource(R.string.switch_on), stringResource(R.string.switch_off), stringResource(R.string.keys_by_hand))
    val position = stringResource(R.string.effect_position, i + 1, n)
    val section = e.block?.name
    val parts = when (e) {
        is Effect.Live -> listOfNotNull(
            name,
            section,
            valueOf(e.control, words),
            if (e.control.why() != null) stringResource(R.string.effect_idle) else null,
            if (!e.control.atRest()) stringResource(R.string.effect_modified) else null,
        )
        is Effect.KeysOf -> listOfNotNull(name, section, e.slider.keys.firstOrNull { it.pressed }?.label ?: words.byHand)
        is Effect.IdleBlock -> listOf(name, stringResource(R.string.effect_idle), e.idle.said)
        Effect.Base -> listOf(name, stringResource(R.string.base_note_short))
        is Effect.Geometry -> listOf(name)
    }
    return (parts + position).joinToString(", ")
}

/**
 * One effect: a bare glyph over its label, top-aligned, the item's box only its target. A dot on the ring's circle while
 * off its rest, a lock while idle; `ink` and Medium while open, `ink2` in the open section, dim in the others.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EffectItem(
    m: RollModel, e: Effect, name: String, i: Int, n: Int, lit: Lit, size: ToolsSize, wide: Dp, gap: Dp, standing: Int = 0, shown: () -> Float = { 1f }, held: (() -> Unit)? = null, tapped: () -> Unit,
) {
    // `standing`: 1 in the column on its side, 0 in the upright row.
    val vertical = standing > 0
    val compact = size.compact
    val idle = e is Effect.IdleBlock || (e is Effect.Live && e.control.why() != null)
    val changed = when (e) {
        is Effect.Live -> !e.control.atRest() && !idle
        is Effect.KeysOf -> e.slider.keys.any { it.departed }
        is Effect.IdleBlock -> false
        Effect.Base -> m.photo?.awaitingBase == true
        is Effect.Geometry -> false
    }
    val open = fade(lit == Lit.OPEN)
    val near = fade(lit != Lit.DIM)
    val dot = fade(changed)
    // Inks resolved in the draw phase, so a fade redraws its item without recomposing it.
    val labelInk = { if (idle) ToolsStyle.idleLabel else lerp(lerp(ToolsStyle.dimLabel, DS.Colour.ink2, near.value), DS.Colour.ink, open.value) }
    val glyphInk = {
        if (idle) lerp(ToolsStyle.dim, DS.Colour.inkOff, near.value).let { it.copy(alpha = it.alpha * ToolsStyle.idleGlyph) }
        else lerp(lerp(ToolsStyle.dim, DS.Colour.ink2, near.value), DS.Colour.ink, open.value)
    }
    val markInk = { lerp(ToolsStyle.dim, DS.Colour.ink, near.value) }
    val idleSaid = when (e) { is Effect.IdleBlock -> e.idle.said; is Effect.Live -> e.control.why()?.said; else -> null }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    val description = said(e, name, i, n)
    val reset = stringResource(R.string.effect_reset)
    val ringSide = size.ring
    val glyph = if (compact) ToolsStyle.glyphCompact else ToolsStyle.glyph
    Box(
        Modifier
            .drawBehind {
                if (gap.value <= 0f || i == 0) return@drawBehind
                val tall = ToolsStyle.divider.toPx()
                val hair = DS.Stroke.hairline.toPx()
                if (vertical) {
                    drawRect(ToolsStyle.dividerInk, Offset(this.size.width / 2 - tall / 2, gap.toPx() / 2), Size(tall, hair))
                    return@drawBehind
                }
                val middle = ToolsStyle.ringTop.toPx() + ringSide.toPx() / 2
                drawRect(ToolsStyle.dividerInk, Offset(gap.toPx() / 2, middle - tall / 2), Size(hair, tall))
            }
            .then(if (vertical) Modifier.padding(top = gap) else Modifier.padding(start = gap))
            // At an end the whole item fades as one, glyph and name: no half word, no nameless glyph.
            .graphicsLayer { alpha = shown() },
    ) {
        Box(
            Modifier
                .width(wide)
                .then(if (vertical) Modifier else Modifier.height(size.carousel))
                .drawWithContent {
                    val r = ringSide.toPx() / 2
                    val c = Offset(this.size.width / 2, ToolsStyle.ringTop.toPx() + r)
                    if (press.veil > 0f) {
                        val v = r * press.grown
                        drawRoundRect(BarKeyStyle.pressVeil.copy(alpha = BarKeyStyle.pressVeil.alpha * press.veil), Offset(c.x - v, c.y - v), Size(2 * v, 2 * v), CornerRadius(DS.StripStyle.radius.toPx()))
                    }
                    // The lock on the ring's circle, up and right, on a ground disc; the dot at the glyph box's top-end corner.
                    val a = Math.toRadians(ToolsStyle.markAngle.toDouble())
                    val at = Offset(c.x + r * cos(a).toFloat(), c.y - r * sin(a).toFloat())
                    val half = glyph.toPx() / 2
                    val corner = Offset(c.x + half, c.y - half)
                    if (idle) drawCircle(DS.Colour.ground, ToolsStyle.lockDisc.toPx() / 2, at)
                    drawContent()
                    val dot = dot.value
                    if (!idle && dot > 0f) {
                        val keyline = ToolsStyle.markKeyline.toPx()
                        val inner = ToolsStyle.mark.toPx() / 2
                        drawCircle(DS.Colour.ground.copy(alpha = dot), inner + keyline, corner)
                        drawCircle(markInk().copy(alpha = dot), inner, corner)
                    }
                }
                .combinedClickable(interaction, null, onLongClick = held) { tapped() }
                .clearAndSetSemantics {
                    role = Role.Tab
                    selected = lit == Lit.OPEN
                    contentDescription = description
                    if (idleSaid != null) stateDescription = idleSaid
                    collectionItemInfo = if (vertical) CollectionItemInfo(i, 1, 0, 1) else CollectionItemInfo(0, 1, i, 1)
                    onClick { tapped(); true }
                    if (e is Effect.Live && changed) customActions = listOf(CustomAccessibilityAction(reset) { m.rest(e.control.id()); true })
                },
        ) {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = ToolsStyle.ringTop).size(ringSide).graphicsLayer { scaleX = press.held; scaleY = press.held },
                contentAlignment = Alignment.Center,
            ) {
                val control = when (e) {
                    Effect.Base, is Effect.Geometry -> null
                    is Effect.Live -> e.control
                    is Effect.KeysOf -> Control.Keys(e.slider.id, e.slider.label, e.slider.keys, true, false)
                    is Effect.IdleBlock -> e.block.controls.first()
                }
                val named = control?.let { m.glyphs[it.id()] }
                val canister = if (compact) ToolsStyle.canisterCompact else ToolsStyle.canister
                when {
                    named == CANISTER && control is Control.Choice ->
                        CanisterArt(rememberCanister(control.chosen, null, canister), !idle, Modifier.size(canister))
                    else -> {
                        val vector = when {
                            e is Effect.IdleBlock -> categoryIcon(m.blockGlyphs[e.category], glyph)
                            e is Effect.Base -> baseIcon(glyph)
                            e is Effect.Geometry -> geometryIcon(e.mirror, glyph)
                            else -> named?.let(::effectIcon) ?: kindIcon(kindOf(control), glyph)
                        }
                        Glyph(vector, Modifier.size(glyph), ink = glyphInk)
                    }
                }
            }
            if (idle) {
                val r = ringSide / 2
                val off = r * cos(Math.toRadians(ToolsStyle.markAngle.toDouble())).toFloat()
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(start = off * 2, bottom = off * 2, top = ToolsStyle.ringTop + r - off - ToolsStyle.lock / 2)
                        .size(ToolsStyle.lock),
                ) { Glyph(lockIcon(ToolsStyle.lock), Modifier.size(ToolsStyle.lock), ink = markInk) }
            }
            val lines = if (vertical) 1 else size.labelLines
            val foot = if (vertical) ToolsStyle.sideItemFoot else DS.EditorStyle.flush
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = ToolsStyle.ringTop + ringSide + ToolsStyle.labelGap, start = ToolsStyle.labelPad, end = ToolsStyle.labelPad, bottom = foot),
            ) {
                BasicText(
                    name,
                    style = rowLabel(textStyle(TextRole.CAPTION, Tone.INK, centred = true, emphasis = lit == Lit.OPEN)),
                    color = { labelInk() },
                    maxLines = lines,
                    softWrap = !vertical,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A control's kind as the glyph pipeline names it, for a glyph the engine has not named yet. */
private fun kindOf(c: Control?): String = when (c) {
    is Control.Slider, null -> "SLIDER"
    is Control.Choice -> "CHOICE"
    is Control.Switch -> "SWITCH"
    is Control.Keys -> "KEYS"
}

/** A control's name as its item reads it. */
private fun Control.tileName(): String = when (this) {
    is Control.Slider -> label
    is Control.Choice -> label
    is Control.Switch -> label
    is Control.Keys -> label
}

/** The glyph the engine gives a film stock choice: its item and list rows show the stock's canister. */
internal val CANISTER = EngineGlyph.CANISTER.name
