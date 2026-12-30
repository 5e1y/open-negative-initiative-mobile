package fr.courtillon.onimobile.ui

import androidx.compose.runtime.setValue
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.ds.motionShare
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import fr.courtillon.onimobile.ds.squircle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.*
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.conversionName
import fr.courtillon.onimobile.roll.kindName
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.id
import fr.courtillon.onimobile.roll.valueOf
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Glyph as EngineGlyph
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The air before effect `i` in the row: none first or inside a section, a section's gap at a change of section. */
internal fun gapBefore(effects: List<Effect>, i: Int): Dp {
    val prev = effects.getOrNull(i - 1) ?: return DS.EditorStyle.flush
    return if (prev.category != effects[i].category) ToolsStyle.groupGap else DS.EditorStyle.flush
}

/** How far a list moves so an item laid from `start` to `end` shows whole between `from` and `to`, in px: none when it does. */
internal fun revealBy(start: Int, end: Int, from: Int, to: Int): Int = when {
    start < from -> start - from
    end > to -> minOf(end - to, start - from)
    else -> 0
}

/** Item `index` shown whole, `beside` px of its neighbours with it, the list moved just enough, gliding on CHROME or at once; never centred. */
internal suspend fun LazyListState.reveal(index: Int, glide: Boolean, beside: Int = 0) {
    if (index < 0) return
    val seen = layoutInfo.visibleItemsInfo
    val ahead = seen.lastOrNull()?.let { index > it.index } ?: false
    if (seen.none { it.index == index }) scrollToItem(index)
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val start = item.offset - info.viewportStartOffset - beside
    val end = start + item.size + 2 * beside
    val along = if (info.orientation == Orientation.Vertical) info.viewportSize.height else info.viewportSize.width
    val pad = info.beforeContentPadding
    // Come from past the end, it rests at the end; else the least move.
    val by = (if (ahead) end + info.afterContentPadding - along else revealBy(start, end, pad, along - info.afterContentPadding)).toFloat()
    if (by == 0f) return
    scroll { if (!glide) scrollBy(by) else glideBy(by) { scrollBy(it) } }
}

/** Each effect's swatch width in the row: one token whatever its name (owner's list). */
internal fun swatchOf(size: ToolsSize): Dp = size.carousel

private const val VOWELS = "aàâeéèêëiîïoôuùûüyœæ"
/** Two consonants French never parts: they open a syllable together. */
private val opening = Regex("[bcdfgptv][rl]|[cpt]h|gn|qu")

/** `name` in French, each word marked where a syllable may part it: a word wider than its swatch breaks there, never between two letters. */
internal fun hyphenated(name: String): String = name.replace(Regex("\\p{L}+")) { m ->
    val word = m.value
    fun vowel(i: Int) = word[i].lowercaseChar() in VOWELS
    fun together(i: Int) = opening.matches(word.substring(i, i + 2).lowercase())
    buildString {
        for (i in word.indices) {
            // A syllable of two letters at least before the hyphen, four letters after: no mute ending stands alone.
            val within = i >= 2 && i <= word.length - 4 && (0 until i).any(::vowel)
            if (within && !vowel(i) && !together(i - 1) && (vowel(i + 1) || together(i))) append('\u00AD')
            append(word[i])
        }
    }
}

/** A row label breaks for balance, a word too long for the swatch hyphenated at a syllable, never cut anywhere. */
internal fun rowLabel(style: TextStyle): TextStyle = style.copy(lineBreak = LineBreak.Heading, hyphens = Hyphens.Auto)

/** An effect's name as its item reads it. */
@Composable
internal fun nameOf(e: Effect): String = when (e) {
    is Effect.Live -> e.control.label()
    is Effect.KeysOf -> e.slider.label
    is Effect.IdleBlock -> e.block.name
    Effect.Kind -> stringResource(R.string.kind_tile)
    Effect.Base -> stringResource(R.string.base_tile)
    Effect.Frame -> stringResource(R.string.frame_tile)
    Effect.Dust -> stringResource(R.string.dust_tile)
    Effect.Lab -> stringResource(R.string.lab_tile)
    Effect.Conversion -> stringResource(R.string.conversion_tile)
    Effect.Stock -> stringResource(R.string.stock)
    Effect.Crop -> stringResource(R.string.crop_tool)
    Effect.Mirror -> stringResource(R.string.mirror)
}

/**
 * The effects row (owner's list): every effect in the engine's order as equal swatches, its sections apart by
 * a divider; the list scrolls freely, a tap opens a swatch, the open one ringed all round. Scrolling never opens anything.
 */
@Composable
internal fun Carousel(
    m: RollModel,
    effects: List<Effect>,
    open: Int?,
    list: LazyListState,
    size: ToolsSize,
    tapped: (Effect) -> Unit,
    stepped: (Int) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    across: Dp = Dp.Unspecified,
    at: SwatchHeld? = null,
    held: ((Effect) -> Unit)? = null,
    parted: Parted? = null,
) {
    if (vertical) return StandingCarousel(m, effects, open, list, size, tapped, stepped, modifier, across, at, held)
    val density = LocalDensity.current
    val gaps = remember(effects, density) { effects.indices.map { with(density) { gapBefore(effects, it).roundToPx() } } }
    val names = effects.map { nameOf(it) }
    val wide = swatchOf(size)
    val n = effects.size
    val next = stringResource(R.string.effect_next)
    val previous = stringResource(R.string.effect_previous)
    val ringSide = size.ring
    val ring = rememberRingTravel(open, list)
    EdgeFelt(list)
    LazyRow(
        modifier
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
            .drawWithContent {
                // No effects yet (a restored roll): quiet glyph and label blanks at the swatches' places, as the zone's.
                if (effects.isEmpty() && m.unmeasured == null) blanks(ringSide, size.compact, wide, size.carousel, vertical = false)
                drawContent()
                travellingRing(ring, list, wide.toPx(), size.carousel.toPx(), vertical = false)
            },
        state = list,
        contentPadding = PaddingValues(horizontal = ToolsStyle.swatchEnds),
        verticalAlignment = Alignment.Top,
    ) {
        itemsIndexed(effects, key = { _, e -> e.key }) { i, e ->
            val ink = if (i == open) Lit.OPEN else Lit.SECTION
            EffectItem(m, e, names[i], i, n, ink, size, wide, size.carousel, with(density) { gaps[i].toDp() }, ringed = { !ring.travelling }, at = at, held = held?.let { h -> { h(e) } }, parted = parted?.let { p -> { p.moved(this, effects, i) } }) { tapped(e) }
        }
    }
}

/**
 * The row making way as one of its effects opens in its place: the swatch `key` is the face's own meanwhile, the others part
 * from it and fade, by `share`; none `key` parts them from nothing, and where `still` they fade alone.
 */
internal class Parted(private val key: () -> String?, private val still: Boolean, private val share: () -> Float) {
    fun moved(layer: GraphicsLayerScope, effects: List<Effect>, i: Int) {
        val u = share()
        if (u <= 0f) return
        val from = key()?.let { k -> effects.indexOfFirst { it.key == k } } ?: -1
        if (i == from) {
            layer.alpha = 0f
            return
        }
        layer.alpha = (1f - u * ToolsStyle.partFade).coerceIn(0f, 1f)
        if (from >= 0 && !still) layer.translationX = (if (i < from) -1 else 1) * u * with(layer) { ToolsStyle.part.toPx() }
    }
}

/** The effects standing (on its side): the same swatches and state as the row, glyph over name, scrolling freely. */
@Composable
private fun StandingCarousel(
    m: RollModel,
    effects: List<Effect>,
    open: Int?,
    list: LazyListState,
    size: ToolsSize,
    tapped: (Effect) -> Unit,
    stepped: (Int) -> Unit,
    modifier: Modifier,
    across: Dp,
    at: SwatchHeld? = null,
    held: ((Effect) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val gaps = remember(effects, density) { effects.indices.map { with(density) { gapBefore(effects, it).roundToPx() } } }
    val names = effects.map { nameOf(it) }
    val n = effects.size
    val next = stringResource(R.string.effect_next)
    val previous = stringResource(R.string.effect_previous)
    val ringSide = size.ring
    val ring = rememberRingTravel(open, list)
    EdgeFelt(list)
    BoxWithConstraints(modifier.then(if (across == Dp.Unspecified) Modifier.fillMaxWidth() else Modifier.width(across)).fillMaxHeight()) {
        // The column's end off the screen's side, as the row's ends are: the open ring never on the glass.
        val wide = maxWidth - ToolsStyle.swatchEnds
        // On its side a swatch is a square of the column's width, as upright it is one of the row's height.
        val tall = wide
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
                .drawWithContent {
                    if (effects.isEmpty() && m.unmeasured == null) blanks(ringSide, size.compact, wide, tall, vertical = true)
                    drawContent()
                    travellingRing(ring, list, wide.toPx(), tall.toPx(), vertical = true)
                },
            state = list,
            contentPadding = PaddingValues(end = ToolsStyle.swatchEnds, top = ToolsStyle.swatchEnds, bottom = ToolsStyle.swatchEnds),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(effects, key = { _, e -> e.key }) { i, e ->
                val ink = if (i == open) Lit.OPEN else Lit.SECTION
                EffectItem(m, e, names[i], i, n, ink, size, wide, tall, with(density) { gaps[i].toDp() }, standing = 1, ringed = { !ring.travelling }, at = at, held = held?.let { h -> { h(e) } }) { tapped(e) }
            }
        }
    }
}

/** Every swatch's ground: the ring's superellipse filled, its edge at the inset, the same open or not. */
internal fun DrawScope.swatchGround(swatch: Size) {
    val inset = ToolsStyle.swatchInset.toPx()
    val box = Rect(inset, inset, swatch.width - inset, swatch.height - inset)
    drawPath(squircle(box, minOf(ToolsStyle.swatchCorner.toPx(), box.minDimension / 2)), ToolsStyle.swatchGround)
}

/** The open swatch's ring: a 2 dp superellipse inside the swatch at `at`, `swatch` large, its outer edge at the inset. */
internal fun DrawScope.swatchRing(at: Offset, swatch: Size, alpha: Float) {
    val line = ToolsStyle.swatchRing.toPx()
    val inset = ToolsStyle.swatchInset.toPx() + line / 2
    val box = Rect(at.x + inset, at.y + inset, at.x + swatch.width - inset, at.y + swatch.height - inset)
    val corner = minOf(ToolsStyle.swatchCorner.toPx() - line / 2, box.minDimension / 2)
    drawPath(squircle(box, corner), ToolsStyle.swatchEdge.copy(alpha = alpha), style = Stroke(line))
}

/** The open ring passing from one swatch to the next on CHROME, the list drawing it over its items until it lands. */
@Stable
internal class RingTravel {
    var from by mutableStateOf<Int?>(null)
    var to by mutableStateOf<Int?>(null)
    var id: Any? = null
    val share = motionShare(1f)
    val travelling get() = from != null
}

/** One ring for the list: it travels where both ends are at hand, else the swatches fade theirs as before; the open one's `id` tells a choice from a shift. */
@Composable
internal fun rememberRingTravel(open: Int?, list: LazyListState, id: Any? = open): RingTravel {
    val travel = remember { RingTravel() }
    val reduced = reducedMotion()
    val last = remember { mutableStateOf(open) }
    // Where the open one stands now, for the next choice to leave from.
    SideEffect { if (travel.id == id) last.value = open }
    LaunchedEffect(id) {
        travel.id = id
        val was = last.value
        last.value = open
        val seen = list.layoutInfo.visibleItemsInfo.map { it.index }
        if (reduced || was == null || open == null || was == open || was !in seen) {
            travel.from = null
            return@LaunchedEffect
        }
        travel.to = open
        travel.from = was
        try {
            travel.share.snapTo(0f)
            travel.share.settleOn(1f)
        } finally {
            travel.from = null
        }
    }
    return travel
}

/** The travelling ring at its share between its two swatches, wherever the list has them now, an unseen end reckoned. */
internal fun DrawScope.travellingRing(travel: RingTravel, list: LazyListState, wide: Float, tall: Float, vertical: Boolean) {
    val from = travel.from ?: return
    val to = travel.to ?: return
    val info = list.layoutInfo
    val items = info.visibleItemsInfo
    if (items.isEmpty()) return
    val main = if (vertical) tall else wide
    // A swatch lies at its item's end, after the gap its item leads with; an item off the list counted from the nearest.
    fun start(i: Int): Float {
        items.firstOrNull { it.index == i }?.let { return (it.offset + it.size - info.viewportStartOffset).toFloat() - main }
        val near = items.minBy { kotlin.math.abs(it.index - i) }
        return (near.offset + near.size - info.viewportStartOffset).toFloat() - main + (i - near.index) * near.size
    }
    val at = start(from) + (start(to) - start(from)) * travel.share.value
    swatchRing(if (vertical) Offset(0f, at) else Offset(at, 0f), Size(wide, tall), 1f)
}

/** The list's skeleton: a glyph disc and a label bar at each swatch's place, `wide` by `tall`, from the list's start. */
private fun DrawScope.blanks(ringSide: Dp, compact: Boolean, wide: Dp, tall: Dp, vertical: Boolean) {
    val step = (if (vertical) tall else wide).toPx()
    val ends = ToolsStyle.swatchEnds.toPx()
    val glyph = (if (compact) ToolsStyle.glyphCompact else ToolsStyle.glyph).toPx()
    val bar = DS.Space.s.toPx()
    val r = ringSide.toPx() / 2
    val below = glyph / 2 + ToolsStyle.labelGap.toPx() + DS.Type.caption.lineHeight.toPx() / 2
    val labelWide = wide.toPx() * BLANK_LABEL
    val reach = ((if (vertical) size.height else size.width) / step).toInt() + 1
    for (k in 0..reach) {
        val c = if (vertical) Offset(size.width / 2, ends + k * step + ToolsStyle.ringTop.toPx() + r)
        else Offset(ends + k * step + step / 2, ToolsStyle.ringTop.toPx() + r)
        drawCircle(DS.Colour.surface, glyph / 2, c)
        drawRoundRect(DS.Colour.surface, Offset(c.x - labelWide / 2, c.y + below - bar / 2), Size(labelWide, bar), CornerRadius(bar / 2))
    }
}

/** A blank label's share of a swatch's width. */
private const val BLANK_LABEL = 0.6f

/** How an item is lit: open (ringed), or as every other (r29: one grey for every section). */
private enum class Lit { OPEN, SECTION }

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
private fun said(m: RollModel, e: Effect, name: String, i: Int, n: Int): String {
    val byHand = stringResource(R.string.keys_by_hand)
    val position = stringResource(R.string.effect_position, i + 1, n)
    val section = e.block?.name
    val parts = when (e) {
        is Effect.Live -> listOfNotNull(
            name,
            section,
            valueOf(e.control, byHand),
            if (e.control.why() != null) stringResource(R.string.effect_idle) else null,
            if (!e.control.atRest()) stringResource(R.string.effect_modified) else null,
        )
        is Effect.KeysOf -> listOfNotNull(name, section, e.slider.keys.firstOrNull { it.pressed }?.label ?: byHand)
        is Effect.IdleBlock -> listOf(name, stringResource(R.string.effect_idle), e.idle.said)
        Effect.Kind -> listOf(name, m.photo?.laidFilm?.let { stringResource(kindName(it)) }.orEmpty())
        Effect.Base, Effect.Frame, Effect.Crop, Effect.Dust, Effect.Lab -> listOf(name)
        Effect.Conversion -> listOf(name, m.photo?.whites?.let { stringResource(conversionName(it)) }.orEmpty())
        Effect.Stock -> listOf(name, m.photo?.stockName ?: stringResource(R.string.choose_stock))
        Effect.Mirror -> listOf(name)
    }
    return (parts + position).joinToString(", ")
}

/**
 * One effect's swatch, `wide` by `tall` whatever its name: a glyph over a name of up to two lines on a quiet ground
 * that never changes, a 2 dp ring round the open one. A dot while off its rest, a lock while idle; `ink` while open, `ink2` elsewhere.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EffectItem(
    m: RollModel, e: Effect, name: String, i: Int, n: Int, lit: Lit, size: ToolsSize, wide: Dp, tall: Dp, gap: Dp, standing: Int = 0,
    ringed: () -> Boolean = { true }, at: SwatchHeld? = null, held: (() -> Unit)? = null, parted: (GraphicsLayerScope.() -> Unit)? = null, tapped: () -> Unit,
) {
    // `standing`: 1 in the column on its side, 0 in the upright row.
    val vertical = standing > 0
    val idleSaid = when (e) { is Effect.IdleBlock -> e.idle.said; is Effect.Live -> e.control.why()?.said; else -> null }
    val changed = e is Effect.Live && !e.control.atRest() && idleSaid == null
    val open = fade(lit == Lit.OPEN)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val description = said(m, e, name, i, n)
    val reset = stringResource(R.string.effect_reset)
    Box(
        Modifier
            .then(if (parted != null) Modifier.graphicsLayer(parted) else Modifier)
            .drawBehind {
                if (gap.value <= 0f || i == 0) return@drawBehind
                val tall = ToolsStyle.divider.toPx()
                val hair = DS.Stroke.hairline.toPx()
                if (vertical) {
                    drawRect(ToolsStyle.dividerInk, Offset(this.size.width / 2 - tall / 2, gap.toPx() / 2), Size(tall, hair))
                    return@drawBehind
                }
                // Centred in the tier's height (owner, r31).
                drawRect(ToolsStyle.dividerInk, Offset(gap.toPx() / 2, this.size.height / 2 - tall / 2), Size(hair, tall))
            }
            .then(if (vertical) Modifier.padding(top = gap) else Modifier.padding(start = gap)),
    ) {
        Box(
            Modifier
                .drawBehind {
                    // Every swatch on its quiet ground; the open one ringed all round by a 2 dp superellipse at the inset.
                    swatchGround(this.size)
                    val o = if (ringed()) open.value else 0f
                    if (o > 0f) swatchRing(Offset.Zero, this.size, o)
                }
                .onGloballyPositioned {
                    place[0] = it
                    at?.placed(e, it)
                }
                .combinedClickable(interaction, null, onLongClick = held?.let { ask -> { place[0]?.let { at?.take(e, it.boundsInWindow()) }; ask() } }) { tapped() }
                .clearAndSetSemantics {
                    role = Role.Tab
                    selected = lit == Lit.OPEN
                    contentDescription = description
                    if (idleSaid != null) stateDescription = idleSaid
                    collectionItemInfo = if (vertical) CollectionItemInfo(i, 1, 0, 1) else CollectionItemInfo(0, 1, i, 1)
                    onClick { tapped(); true }
                    if (changed) customActions = listOf(CustomAccessibilityAction(reset) { m.rest(e.key); true })
                },
        ) { EffectFace(m, e, name, size, wide, tall, open, press) }
    }
}

/**
 * What an effect's swatch shows on its ground, `wide` by `tall`: its glyph over its name, the inks lit by `open`; a dot
 * while it is off its rest, a lock while idle. `press` lays the hand's veil.
 */
@Composable
internal fun EffectFace(m: RollModel, e: Effect, name: String, size: ToolsSize, wide: Dp, tall: Dp, open: State<Float>, press: ItemPress, modifier: Modifier = Modifier) {
    val compact = size.compact
    val idle = e is Effect.IdleBlock || (e is Effect.Live && e.control.why() != null)
    val changed = when (e) {
        is Effect.Live -> !e.control.atRest() && !idle
        is Effect.KeysOf -> e.slider.keys.any { it.departed }
        is Effect.IdleBlock -> false
        Effect.Kind, Effect.Base, Effect.Frame, Effect.Crop, Effect.Dust, Effect.Lab, Effect.Conversion, Effect.Stock, Effect.Mirror -> false
    }
    val dot = fade(changed)
    // Inks resolved in the draw phase, so a fade redraws its item without recomposing it.
    // Every section in the same grey (r29): the open swatch alone stands out.
    val labelInk = { if (idle) ToolsStyle.idleLabel else lerp(DS.Colour.ink2, DS.Colour.ink, open.value) }
    val glyphInk = {
        if (idle) DS.Colour.inkOff.let { it.copy(alpha = it.alpha * ToolsStyle.idleGlyph) }
        else lerp(DS.Colour.ink2, DS.Colour.ink, open.value)
    }
    val markInk = { DS.Colour.ink }
    val ringSide = size.ring
    val glyph = if (compact) ToolsStyle.glyphCompact else ToolsStyle.glyph
    Box(
        modifier
            .width(wide)
            .height(tall)
            .drawWithContent {
                val r = ringSide.toPx() / 2
                val c = Offset(this.size.width / 2, ToolsStyle.ringTop.toPx() + r)
                if (press.veil > 0f) {
                    val v = r * press.grown
                    drawRoundRect(BarKeyStyle.pressVeil.copy(alpha = BarKeyStyle.pressVeil.alpha * press.veil), Offset(c.x - v, c.y - v), Size(2 * v, 2 * v), CornerRadius(DS.StripStyle.radius.toPx()))
                }
                // The lock on the ring's circle, up and right, on a disc of the swatch's ground; the dot at the glyph box's top-end corner.
                val a = Math.toRadians(ToolsStyle.markAngle.toDouble())
                val at = Offset(c.x + r * cos(a).toFloat(), c.y - r * sin(a).toFloat())
                val half = glyph.toPx() / 2
                val corner = Offset(c.x + half, c.y - half)
                if (idle) drawCircle(ToolsStyle.swatchGround, ToolsStyle.lockDisc.toPx() / 2, at)
                drawContent()
                val dot = dot.value
                if (!idle && dot > 0f) {
                    val keyline = ToolsStyle.markKeyline.toPx()
                    val inner = ToolsStyle.mark.toPx() / 2
                    drawCircle(ToolsStyle.swatchGround.copy(alpha = dot), inner + keyline, corner)
                    drawCircle(markInk().copy(alpha = dot), inner, corner)
                }
            },
    ) {
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = ToolsStyle.ringTop).size(ringSide).graphicsLayer { scaleX = press.held; scaleY = press.held },
            contentAlignment = Alignment.Center,
        ) {
            val control = when (e) {
                Effect.Kind, Effect.Base, Effect.Frame, Effect.Crop, Effect.Dust, Effect.Lab, Effect.Conversion, Effect.Stock, Effect.Mirror -> null
                is Effect.Live -> e.control
                is Effect.KeysOf -> Control.Keys(e.slider.id, e.slider.label, e.slider.keys, true, false)
                is Effect.IdleBlock -> e.block.controls.first()
            }
            val named = control?.let { m.glyphs[it.id()] }
            val french = LocalConfiguration.current.locales[0].language == "fr"
            val canister = if (compact) ToolsStyle.canisterCompact else ToolsStyle.canister
            when {
                control is Control.Field -> FieldGlyph(control.across.at, control.up.at, glyphInk, Modifier.size(glyph))
                e is Effect.Stock ->
                    CanisterArt(rememberCanister(m.stockLit, m.photo?.laidFilm, canister), !idle, Modifier.size(canister))
                named == CANISTER && control is Control.Choice ->
                    CanisterArt(rememberCanister(control.chosen, null, canister), !idle, Modifier.size(canister))
                else -> {
                    val vector = when {
                        e is Effect.IdleBlock -> categoryIcon(m.blockGlyphs[e.category], glyph)
                        e is Effect.Kind -> kindOfPhotoIcon(glyph)
                        e is Effect.Conversion -> conversionIcon(glyph)
                        e == Effect.Mirror -> mirrorIcon(glyph)
                        else -> named?.let { effectIcon(it, french = french) } ?: kindIcon(kindOf(control), glyph)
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
        // The name centred in its two lines' room under the glyph (r29); never cut short: the square is sized to hold them.
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = ToolsStyle.labelTop(ringSide, glyph), bottom = ToolsStyle.labelFoot(ringSide, glyph), start = ToolsStyle.labelPad, end = ToolsStyle.labelPad),
            contentAlignment = Alignment.Center,
        ) {
            val french = LocalConfiguration.current.locales[0].language == "fr"
            BasicText(
                remember(name, french) { if (french) hyphenated(name) else name },
                Modifier.wrapContentHeight(unbounded = true),
                style = rowLabel(textStyle(TextRole.CAPTION, Tone.INK, centred = true)),
                color = { labelInk() },
                maxLines = size.labelLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A control's kind as the glyph pipeline names it, for a glyph the engine has not named yet. */
private fun kindOf(c: Control?): String = when (c) {
    is Control.Slider, null -> "SLIDER"
    is Control.Choice -> "CHOICE"
    is Control.Keys, is Control.Field -> "KEYS"
}

/** The glyph the engine gives a film stock choice: its item and list rows show the stock's canister. */
internal val CANISTER = EngineGlyph.CANISTER.name
