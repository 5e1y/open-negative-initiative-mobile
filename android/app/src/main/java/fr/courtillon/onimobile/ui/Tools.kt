package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalConfiguration
import fr.courtillon.onimobile.ds.capped
import fr.courtillon.onimobile.ds.windowWidth
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import fr.courtillon.onimobile.ds.Icon
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.MutatePriority
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.glideBy
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.MenuCard
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.textStyle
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control


/** The tools' memory for a roll: the row's scroll, the effect last opened in each section. */
@Stable
internal class ToolsState(val carousel: LazyListState, val lastIn: SnapshotStateMap<String, String>) {
    /** The effect a hand just opened: its slider arrives, traced from its rest; none for an effect laid still. */
    var arriving by mutableStateOf<String?>(null)
    /** Where the zone's newcomer comes from, a share of its width, signed by the side its item lay. */
    var toward = 0f
    /** What is open over the effect the model keeps: one of the row's leading items, or a tool, the film base's by itself where it is asked. */
    var onRoll by mutableStateOf<Effect?>(null)
    /** Whether the roll's base was still asked when last seen: its answer gives the row back to the open effect. */
    var awaited = false
    /** The photo the tools were last on: another opened, the point laid on that one goes. */
    var photo: Int? = null
    /** Whether the row was brought to its open item once since it was laid. */
    var laid = false
    /** A finger holds the open slider (set by the zone's slider hand). */
    var sliding by mutableStateOf(false)
    /** The side the row was last laid on; a turn lays it again. */
    var side: Boolean? = null
}

private val lastSaver = listSaver<SnapshotStateMap<String, String>, String>(
    save = { map -> map.flatMap { listOf(it.key, it.value) } },
    restore = { saved -> mutableStateMapOf<String, String>().apply { saved.chunked(2).forEach { put(it[0], it[1]) } } },
)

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
internal class ToolsAsks(val zone: ZoneAsks, val menu: (String) -> Unit)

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
    // The tools on the photo (owner, 2026-12-22): the black's point where its film has a base, the measuring window where
    // it is measured in one.
    val base = m.photo?.hasBase == true && m.unmeasured == null
    val awaiting = base && m.photo?.awaitingBase == true
    val framed = m.photo?.window != null && m.unmeasured == null
    val offered = listOfNotNull(Effect.Base.takeIf { base }, Effect.Frame.takeIf { framed })
    // A negative's conversion, a roll's photos sharing it as they do the base.
    val conversion = m.photo?.whites != null && m.unmeasured == null
    // The camera's matrix beside the conversion, on a RAW alone.
    val matrix = m.photo?.matrix != null && m.unmeasured == null
    // A single photo's film, its own as no roll holds it, after the base (owner, 2026-12-20).
    val stock = m.loose && m.photo?.laidFilm != null
    // A slider's keys stand on its line, right of it (owner, r29): never a tile of their own.
    // A single photo's type leads, the one question its picture may have answered wrong (owner, 2026-12-20).
    val list = effects(blocks, geometry = m.photo != null, conversion = conversion, matrix = matrix, stock = stock, kind = stock)
    // Asked for the first time on this roll, the black's point is laid from the first frame.
    val asked = awaiting && m.folder?.let { it !in m.baseShown } == true
    val lead = list.count { it.rollWide }
    val onRoll = if (asked) Effect.Base else state.onRoll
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
        state.onRoll = e.takeIf { it.rollWide }
        e.category?.let { state.lastIn[it] = e.key }
        if (!e.rollWide) m.pick(e.key)
    }
    // A tap opens its swatch at once; scrolling the list never opens anything.
    val tapped = { e: Effect ->
        if (e.key != open?.key) {
            opening(e, true)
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
        state.onRoll = if (up) e else state.onRoll.takeIf { it != e }
        haptics.tick()
        Unit
    }
    val stepped = { by: Int ->
        list.getOrNull((at.coerceAtLeast(0) + by).coerceIn(0, (list.size - 1).coerceAtLeast(0)))?.let(tapped)
        Unit
    }
    // The film base asked opens by itself the first time for a roll; once picked or skipped, the open effect is back.
    LaunchedEffect(base, awaiting, m.folder) {
        val folder = m.folder ?: return@LaunchedEffect
        if (!base && state.onRoll == Effect.Base) state.onRoll = null
        else if (awaiting && folder !in m.baseShown) {
            m.baseShown(folder)
            state.onRoll = Effect.Base
        } else if (!awaiting && state.awaited && state.onRoll == Effect.Base) state.onRoll = null
        state.awaited = awaiting
    }
    // A point is laid on one photo: another one open, its tool is put down unless the base is asked there too.
    LaunchedEffect(m.photo?.index) {
        val here = m.photo?.index?.toInt() ?: return@LaunchedEffect
        if (state.photo.let { it != null && it != here } && !awaiting && state.onRoll == Effect.Base) state.onRoll = null
        state.photo = here
    }
    // The window's row stands only where the photo has one.
    LaunchedEffect(framed) { if (!framed && state.onRoll == Effect.Frame) state.onRoll = null }
    // The matrix turned to a side whose base was never picked: its pick opens.
    LaunchedEffect(m, state) {
        snapshotFlow { m.matrixTurned }.drop(1).collect { state.onRoll = Effect.Base }
    }
    // A single photo's base picked, its Film setting opens next, the stock being the next question (owner, 2026-12-20).
    LaunchedEffect(m, state) {
        snapshotFlow { m.basePicked }.drop(1).collect { if (m.loose) state.onRoll = Effect.Stock else if (state.onRoll == Effect.Base) state.onRoll = null }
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
    // No ground (owner, 2026-12-18): a zoomed photo shows under the tools; no foot under the row either.
    BoxWithConstraints(modifier.fillMaxWidth().height(ToolsStyle.toolbar + ToolsStyle.toolbarFoot + size.total - size.foot + DS.EditorStyle.tierAir * 2).capped(windowWidth(), DS.EditorStyle.toolsMost)) {
        val logic = rememberToolsLogic(m, state, maxWidth - gutter() * 2, side = false)
        Column(Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
            Toolbar(m, logic, Modifier.laid("toolbar"))
            Spacer(Modifier.height(ToolsStyle.toolbarFoot))
            Zone(m, logic.tools + logic.list, logic.open, state, size, asks.zone, Modifier.laid("zone"))
            // The open control set off from the effects by air alone (r29: no rule).
            Spacer(Modifier.height(size.rise + DS.EditorStyle.tierAir * 2))
            Carousel(m, logic.list, logic.at, state.carousel, size, logic.tapped, logic.stepped, Modifier.laid("carousel"), held = held(asks))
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
    }
}

/** The effects standing on its side, `across` wide: the same swatches in a column, the tools on the photo at its head. */
@Composable
internal fun SideColumn(m: RollModel, logic: ToolsLogic, state: ToolsState, size: ToolsSize, across: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    Column(modifier) {
        SideToolbar(m, logic, Modifier.width(size.carousel))
        Carousel(m, logic.list, logic.at, state.carousel, size, logic.tapped, logic.stepped, Modifier.weight(1f), vertical = true, across = across, held = held(asks))
    }
}

/** How many of a block's controls stand off their rest. */
internal fun moved(block: Block): Int = block.controls.count { !it.atRest() }

/** A block's menu, from its item held: a row putting every value of `block` back where Prepare laid it, one undo step. */
@Composable
internal fun BlockMenu(m: RollModel, block: Block, closed: () -> Unit) {
    val n = moved(block)
    MenuCard(docked = true) {
        MenuRow(
            stringResource(R.string.block_reset),
            Icons.restore,
            trailing = if (n > 0) pluralStringResource(R.plurals.block_moved, n, n) else block.name,
            enabled = n > 0,
            why = if (n > 0) null else stringResource(R.string.block_at_rest),
        ) {
            closed()
            m.restBlock(block)
        }
    }
}
