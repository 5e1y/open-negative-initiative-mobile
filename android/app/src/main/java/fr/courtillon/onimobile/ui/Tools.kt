package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import fr.courtillon.onimobile.ds.capped
import fr.courtillon.onimobile.ds.windowWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Popover
import fr.courtillon.onimobile.ds.PopoverCaption
import fr.courtillon.onimobile.ds.PopoverRow
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.categoryKey
import fr.courtillon.onimobile.roll.controlOf
import fr.courtillon.onimobile.roll.effects
import fr.courtillon.onimobile.roll.rollWide
import fr.courtillon.onimobile.roll.holds
import fr.courtillon.onimobile.roll.id
import fr.courtillon.onimobile.roll.openOf
import fr.courtillon.onimobile.roll.ordered
import kotlinx.coroutines.flow.drop
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Film

/** The tools' memory for a roll: the row's scroll, the effect last opened in each section. */
@Stable
internal class ToolsState(val carousel: LazyListState, val lastIn: SnapshotStateMap<String, String>) {
    /** The effect a hand just opened: its slider arrives, traced from its rest; none for an effect laid still. */
    var arriving by mutableStateOf<String?>(null)
    /** Where the zone's newcomer comes from, a share of its width, signed by the side its item lay. */
    var toward = 0f
    /** What is open over the effect the model keeps: one of the row's leading items, or a tool, the film base's by itself where it is asked. */
    var onRoll by mutableStateOf<Effect?>(null)
    /** Whether a hand, an undo or a way back chose what is open: until then a digital photo's films are. */
    var handed by mutableStateOf(false)
    /** The photo the hand opened the Conversion on, the accuracy offer standing there alone; none once that photo is left. */
    var convertingOn by mutableStateOf<Int?>(null)
    /** A single photo's base picked since its point was laid: its Film setting opens once the point is put down. */
    var based = false
    /** The photo the tools were last on: another opened, the point laid on that one goes. */
    var photo: Int? = null
    /** Whether the row was brought to its open item once since it was laid. */
    var laid = false
    /** A finger holds the open slider (set by the zone's slider hand). */
    var sliding by mutableStateOf(false)
    /** Whether the accuracy offer stands on `photo`: its Conversion is open, and a hand opened it there. */
    fun offersOn(photo: Int?): Boolean = photo != null && onRoll == Effect.Conversion && convertingOn == photo
    /** The row of a digital photo's films. */
    val films = FilmsState()
    /** The side the row was last laid on; a turn lays it again. */
    var side: Boolean? = null
}

private val lastSaver = listSaver<SnapshotStateMap<String, String>, String>(
    save = { map -> map.flatMap { listOf(it.key, it.value) } },
    restore = { saved -> mutableStateMapOf<String, String>().apply { saved.chunked(2).forEach { put(it[0], it[1]) } } },
)

/** What leads over the effect the model keeps: `onRoll`, else a `digital` photo's films until one is `handed` (its film comes first). */
internal fun leading(onRoll: Effect?, handed: Boolean, digital: Boolean): Effect? = onRoll ?: Effect.Stock.takeIf { digital && !handed }

/** The tools' state of roll `folder`, opened as `roll` (the model's rollKey), kept across a turn of the phone; fresh per roll. */
@Composable
internal fun rememberToolsState(folder: String?, roll: Int = 0): ToolsState {
    val carousel = rememberSaveable(folder, roll, saver = LazyListState.Saver) { LazyListState() }
    val lastIn = rememberSaveable(folder, roll, saver = lastSaver) { mutableStateMapOf() }
    return remember(carousel, lastIn) { ToolsState(carousel, lastIn) }
}

/** Where the editor's bands are laid, told by name to whoever asks (the tests that hold them still); none in the app. */
internal val LocalLaidBands = staticCompositionLocalOf<((String, Rect) -> Unit)?> { null }

/** This band's place in the window told by `name`, while a test listens. */
@Composable
internal fun Modifier.laid(name: String): Modifier {
    val told = LocalLaidBands.current ?: return this
    return onGloballyPositioned { told(name, it.boundsInWindow()) }
}

/** The tools' height, `T`, for `tall` between the insets at `fontScale` (direction §3.1, r23): 160, 136 under 700. */
internal fun toolsHeight(tall: Dp, fontScale: Float): Dp = ToolsStyle.sized(tall < ToolsStyle.compactBelow, fontScale).total

/** The stage upright: what the bar, the strip at `fontScale` and the tools leave of `tall`; never the roll's. */
internal fun stageHeight(tall: Dp, tools: Dp, fontScale: Float = 1f): Dp =
    (tall - DS.EditorStyle.bar - ToolsStyle.toolbar - ToolsStyle.toolbarFoot - tools - DS.EditorStyle.tierAir * 2 - DS.EditorStyle.toolsFoot).coerceAtLeast(DS.EditorStyle.flush)

/** What the tools ask of the editor's sheets: a choice's list, the base's why, a block's menu (an item held). */
internal class ToolsAsks(val zone: ZoneAsks, val swatch: SwatchHeld, val menu: (String) -> Unit)

/** Where the swatch held for its `block`'s menu lies, followed through a turn; restored, the block's first one stands for it. */
@Stable
internal class SwatchHeld(private val block: State<String?>) {
    private var key: String? = null
    var rect by mutableStateOf<Rect?>(null)
        private set

    fun take(e: Effect, at: Rect) {
        key = e.key
        rect = at
    }

    fun placed(e: Effect, at: LayoutCoordinates) {
        if (block.value == null || e.category != block.value || (key ?: e.key) != e.key) return
        take(e, at.boundsInWindow())
    }
}

/**
 * What the tools share upright and on their side: the effects, the tools on the photo, the open one and its place in the
 * row (none for a tool), the hand's ways.
 */
@Stable
internal class ToolsLogic(
    val list: List<Effect>, val tools: List<Effect>, val open: Effect?, val at: Int?,
    val tapped: (Effect) -> Unit, val tooled: (Effect) -> Unit, val stepped: (Int) -> Unit, val gap: (Int) -> Float,
)

/**
 * The tools' shared logic for a zone `zone` wide: the list, the open effect (a tap opens one), the base, undo and redo,
 * the way back from Prepare; the open swatch kept in view.
 */
@Composable
internal fun rememberToolsLogic(m: RollModel, state: ToolsState, zone: Dp, side: Boolean): ToolsLogic =
    // Keyed on the roll's state: nothing remembered or launched for the last roll's row reads or drives this one.
    key(state, state.carousel) { toolsLogic(m, state, zone, side) }

@Composable
private fun toolsLogic(m: RollModel, state: ToolsState, zone: Dp, side: Boolean): ToolsLogic {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val reduced = reducedMotion()
    // A turn lays the row again in its new place without gliding.
    if (state.side != side) {
        state.side = side
        state.laid = false
    }
    val blocks = ordered(m.blocks)
    // The tools on the photo (owner): the black's point where its film has a base, the measuring window where
    // it is measured in one.
    val base = m.photo?.hasBase == true && m.unmeasured == null
    val awaiting = base && m.photo?.awaitingBase == true
    val framed = m.photo?.window != null && m.unmeasured == null
    val offered = listOfNotNull(Effect.Base.takeIf { base }, Effect.Frame.takeIf { framed })
    // A negative's conversion, a roll's photos sharing it as they do the base.
    val conversion = m.photo?.whites != null && m.unmeasured == null
    // A photo's film where no roll holds it, after the base (owner).
    val stock = m.takesStock
    // A slider's keys stand on its line, right of it (owner, r29): never a tile of their own.
    // A single photo's type leads, the one question its picture may have answered wrong (owner).
    val list = effects(blocks, geometry = m.photo != null, conversion = conversion, stock = stock, kind = m.loose && stock)
    // Asked for the first time on this roll, the black's point is laid from the first frame.
    val asked = awaiting && m.folder?.let { it !in m.baseShown } == true
    val lead = list.count { it.rollWide }
    val onRoll = if (asked) Effect.Base else leading(state.onRoll, state.handed, m.digital)
    val tool = onRoll?.takeIf { it in offered }
    val at = if (tool != null) -1 else list.indexOf(onRoll).takeIf { onRoll != null && it >= 0 } ?: openOf(list.drop(lead), m.dial, m.dialBlock, state.lastIn).let { i ->
        if (i < 0) -1 else i + lead
    }
    val open = tool ?: list.getOrNull(at)
    val gaps = list.indices.map { with(density) { gapBefore(list, it).roundToPx().toFloat() } }
    val gap = { i: Int -> gaps.getOrElse(i) { 0f } }
    val row = state.carousel
    // An effect opened: the zone passes to it in place, the model keeps it.
    val opening = { e: Effect, arriving: Boolean ->
        state.toward = 0f
        state.arriving = if (arriving) e.key else null
        state.handed = true
        state.onRoll = e.takeIf { it.rollWide }
        e.category?.let { state.lastIn[it] = e.key }
        if (!e.rollWide) m.pick(e.key)
    }
    // A tap opens its swatch at once; scrolling the list never opens anything.
    val tapped = { e: Effect ->
        if (e.key != open?.key) {
            opening(e, true)
            state.convertingOn = m.photo?.index?.toInt()?.takeIf { e == Effect.Conversion }
            haptics.tick()
        }
        Unit
    }
    // A tool's key takes it up, its row in the zone; again, it is put down and the open effect is back.
    val tooled = { e: Effect ->
        val up = if (e == Effect.Frame) !m.windowShown else open != e
        if (e == Effect.Frame) m.windowShown = up
        state.toward = 0f
        state.arriving = null
        state.onRoll = if (up) e else if (e == Effect.Base && state.based) Effect.Stock else state.onRoll.takeIf { it != e }
        if (e == Effect.Base) state.based = false
        haptics.tick()
        Unit
    }
    val stepped = { by: Int ->
        list.getOrNull((at.coerceAtLeast(0) + by).coerceIn(0, (list.size - 1).coerceAtLeast(0)))?.let(tapped)
        Unit
    }
    // The film base asked opens by itself the first time for a roll; picked, its point stays until it is put down.
    LaunchedEffect(base, awaiting, m.folder) {
        val folder = m.folder ?: return@LaunchedEffect
        if (!base && state.onRoll == Effect.Base) state.onRoll = null
        else if (awaiting && folder !in m.baseShown) {
            m.baseShown(folder)
            state.onRoll = Effect.Base
        }
    }
    // A point is laid on one photo: another one open, its tool is put down unless the base is asked there too.
    LaunchedEffect(m.photo?.index) {
        val here = m.photo?.index?.toInt() ?: return@LaunchedEffect
        val another = state.photo.let { it != null && it != here }
        if (another && !awaiting && state.onRoll == Effect.Base) state.onRoll = null
        if (another) state.convertingOn = null
        if (state.photo != here) state.based = false
        state.photo = here
    }
    // The window's row stands only where the photo has one.
    LaunchedEffect(framed) { if (!framed && state.onRoll == Effect.Frame) state.onRoll = null }
    // A digital photo's films read ahead, so their row comes whole.
    LaunchedEffect(m.folder, m.digital) { if (m.digital) m.askLooseStocks() }
    // A photo misread, turned digital by its Type: its films open, the next question as they are on one read so.
    LaunchedEffect(m, state) {
        var was = m.photo
        snapshotFlow { m.photo }.collect { now ->
            val turned = was?.index == now?.index && was?.laidFilm != Film.DIGITAL && now?.laidFilm == Film.DIGITAL
            if (turned && state.onRoll == Effect.Kind) state.onRoll = Effect.Stock
            was = now
        }
    }
    // A single photo's base picked, its Film setting opens as the point is put down, the stock being the next question (owner).
    LaunchedEffect(m, state) {
        snapshotFlow { m.basePicked }.drop(1).collect { state.based = m.loose && state.onRoll == Effect.Base }
    }
    // The open swatch kept in view, the list moved just enough: laid still on entering, else glided on CHROME.
    LaunchedEffect(row, open?.key, side) {
        val key = open?.key ?: return@LaunchedEffect
        val glide = state.laid && !reduced
        state.laid = true
        row.reveal(list.indexOfFirst { it.key == key }, glide)
    }
    // An undo or a redo opens the effect it moved.
    LaunchedEffect(m.toldSerial) {
        val moved = m.told as? Told.Moved ?: return@LaunchedEffect
        val e = list.firstOrNull { it.key == moved.dial } ?: list.firstOrNull { it.holds(controlOf(moved.dial)) } ?: return@LaunchedEffect
        if (e.key != open?.key) opening(e, false)
    }
    // Back from a Prepare an idle effect opened, that effect opens (the model already holds it).
    LaunchedEffect(m.returnTo) {
        val id = m.returnTo ?: return@LaunchedEffect
        val e = list.firstOrNull { it.holds(controlOf(id)) } ?: list.firstOrNull { it.key == id }
        if (e != null) {
            state.handed = true
            state.toward = 0f
            state.arriving = e.key
            row.reveal(list.indexOfFirst { it.key == e.key }, !reduced)
        }
        m.returnTo = null
    }
    return ToolsLogic(list, offered, open, at.takeIf { it >= 0 }, tapped, tooled, stepped, gap)
}

/**
 * The editor's tools: the ones laid on the photo, the open effect's control, the list of every effect's swatch under it, a
 * tap opening one; a swatch held offers its block's menu. Fixed bands `size` tall whatever is open; scrolling the list never opens anything.
 */
@Composable
internal fun Tools(m: RollModel, state: ToolsState, size: ToolsSize, asks: ToolsAsks, modifier: Modifier = Modifier) {
    // From a medium width the row and its zone keep a phone's measure under the photo, the ground still full.
    // No ground (owner): a zoomed photo shows under the tools; no foot under the row either.
    BoxWithConstraints(modifier.fillMaxWidth().height(ToolsStyle.toolbar + ToolsStyle.toolbarFoot + size.total - size.foot + DS.EditorStyle.tierAir * 2).capped(windowWidth(), DS.EditorStyle.toolsMost)) {
        val logic = rememberToolsLogic(m, state, maxWidth - gutter() * 2, side = false)
        Column(Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
            Toolbar(m, logic, state.films, Modifier.laid("toolbar"))
            Spacer(Modifier.height(ToolsStyle.toolbarFoot))
            // The open control set off from the effects by air alone (r29: no rule); a digital photo's films take that air too.
            val band = size.zone + size.rise + DS.EditorStyle.tierAir * 2
            Box(Modifier.fillMaxWidth().height(band)) {
                Zone(m, logic.tools + logic.list, logic.open, state, size, asks.zone, Modifier.gridFollows(2).laid("zone"))
                FilmRow(m, state.films, triesFilms(m, logic.open), min(size.carousel, band - ToolsStyle.filmAir), Modifier.gridFollows(2))
            }
            Carousel(m, logic.list, logic.at, state.carousel, size, logic.tapped, logic.stepped, Modifier.gridFollows(3).laid("carousel"), at = asks.swatch, held = held(asks))
        }
    }
}

/** An item held: its block's menu (its reset), when it has a block. */
private fun held(asks: ToolsAsks): (Effect) -> Unit = { e -> e.block?.let { asks.menu(categoryKey(it)) } }

/** The open effect's control on its side, under the photo: `height` tall whatever is open. */
@Composable
internal fun SideRow(m: RollModel, logic: ToolsLogic, state: ToolsState, height: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    val size = ToolsStyle.sized(false, LocalDensity.current.fontScale)
    Box(modifier.fillMaxWidth().height(height).semantics { isTraversalGroup = true }) {
        Zone(m, logic.tools + logic.list, logic.open, state, size, asks.zone, Modifier.fillMaxSize(), row = true)
        // Its makers have no room on this side: the list's key alone leads the films.
        val tries = triesFilms(m, logic.open)
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Handover(tries) { if (it) FilmSearch(m) }
            FilmRow(m, state.films, tries, min(size.carousel, height), Modifier.weight(1f))
        }
    }
}

/** The effects standing on its side, `across` wide: the same swatches in a column, the tools on the photo at its head. */
@Composable
internal fun SideColumn(m: RollModel, logic: ToolsLogic, state: ToolsState, size: ToolsSize, across: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    Column(modifier) {
        SideToolbar(m, logic, Modifier.width(size.carousel))
        Carousel(m, logic.list, logic.at, state.carousel, size, logic.tapped, logic.stepped, Modifier.weight(1f), vertical = true, across = across, at = asks.swatch, held = held(asks))
    }
}

/** The row putting every value of `block` back where Prepare laid it, one undo step: the same in ⋯ and in its swatch's menu. */
@Composable
internal fun BlockReset(m: RollModel, block: Block, closed: () -> Unit) {
    val turning = LocalTurning.current
    val moved = block.controls.any { !it.atRest() }
    PopoverRow(stringResource(R.string.block_reset), Icons.restore, enabled = m.unmeasured == null && m.live && moved, why = stringResource(R.string.block_at_rest).takeIf { !moved }) {
        closed()
        if (turning != null) turning.redraw { m.restBlock(block) } else m.restBlock(block)
    }
}

/** A block's menu, grown from its swatch held: the block named, as the swatch is only one of its settings, then its reset. */
@Composable
internal fun BlockMenu(m: RollModel, key: String?, live: Boolean, side: Boolean, at: SwatchHeld, closed: () -> Unit) {
    val asked = key?.let { k -> m.blocks.firstOrNull { categoryKey(it) == k } }
    // Drawn while it leaves.
    val last = remember { mutableStateOf<Block?>(null) }
    if (asked != null) last.value = asked
    Popover(asked != null, last.value?.name.orEmpty(), closed, anchor = { at.rect }, beside = side, back = live) {
        val block = last.value ?: return@Popover
        PopoverCaption(block.name, first = true)
        BlockReset(m, block, closed)
    }
}
