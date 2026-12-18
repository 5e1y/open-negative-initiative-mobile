package fr.courtillon.onimobile.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.platform.LocalConfiguration
import fr.courtillon.onimobile.ds.capped
import fr.courtillon.onimobile.ds.windowWidth
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
import androidx.compose.animation.core.animate
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.heading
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
    /** The film base's item open by the hand or by itself, over the effect the model keeps open. */
    var onBase by mutableStateOf(false)
    /** Whether the row was brought to its open item once since it was laid. */
    var laid = false
    /** Taps on the row's items, and the last one its glide answered: each tap glides again, from wherever the row is. */
    var taps by mutableIntStateOf(0)
    var tapsSeen = 0
    /** Whether a finger moved the row since the last tap: only then does it tick and open what it centres. */
    var fingered by mutableStateOf(false)
    /** A finger holds the open slider (set by the zone's slider hand). */
    var sliding by mutableStateOf(false)
    /** Uptime ms until which the plate shows the value, after a release or an undo. */
    var heldUntil by mutableLongStateOf(0L)
    /** The side the row was last laid on; a turn lays it again. */
    var side: Boolean? = null
}

private val lastSaver = listSaver<SnapshotStateMap<String, String>, String>(
    save = { map -> map.flatMap { listOf(it.key, it.value) } },
    restore = { saved -> mutableStateMapOf<String, String>().apply { saved.chunked(2).forEach { put(it[0], it[1]) } } },
)

/** The tools' state of roll `folder`, kept across a turn of the phone. */
@Composable
internal fun rememberToolsState(folder: String?): ToolsState {
    val carousel = rememberSaveable(folder, saver = LazyListState.Saver) { LazyListState() }
    val lastIn = rememberSaveable(folder, saver = lastSaver) { mutableStateMapOf() }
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

/** The tools' height, `T`, for `tall` between the insets at `fontScale` (direction §3.1): 224, 184 under 700. */
internal fun toolsHeight(tall: Dp, fontScale: Float): Dp = ToolsStyle.sized(tall < ToolsStyle.compactBelow, fontScale).total

/** The stage upright: what the bar, the strip at `fontScale` and the tools leave of `tall`; never the roll's. */
internal fun stageHeight(tall: Dp, tools: Dp, fontScale: Float = 1f): Dp =
    (tall - DS.EditorStyle.bar - DS.StripStyle.bandOf(fontScale) - tools).coerceAtLeast(DS.EditorStyle.flush)

/** Whether a slider's keys leave its line for a tile of their own: past the line's room with its name kept whole. */
@Composable
private fun keysLeave(zone: Dp, side: Boolean): (Control.Slider) -> Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val key = textStyle(TextRole.CAPTION, emphasis = true)
    val value = textStyle(TextRole.BODY, figures = true)
    return { c ->
        with(density) {
            val keys = c.keys.sumOf { measurer.measure(it.label, key, maxLines = 1).size.width + (DS.ButtonStyle.smallPadding * 2).roundToPx() } +
                (ToolsStyle.lineGap * c.keys.size).roundToPx()
            val shown = measurer.measure(listOfNotNull(c.readout.lean, c.readout.widest + c.readout.unit).joinToString(" "), value, maxLines = 1).size.width
            // On its side the keys share the band's line: they leave a track under sideTrackLeast.
            val room = if (side) (zone - DS.Touch.target - ToolsStyle.sideTrackLeast - ToolsStyle.plateGap - ToolsStyle.lineGap * (c.keys.size + 1)).roundToPx() - shown
            else (zone - DS.Touch.target - ToolsStyle.nameLeast - ToolsStyle.lineGap * 2).roundToPx() - shown
            keys > room
        }
    }
}

/** Item `key` (at `index`) brought to the row's centre, gliding on CHROME or at once; a far one first jumps near. */
private suspend fun LazyListState.bringToCentre(key: String, index: Int, gap: (Int) -> Float, glide: Boolean, anchor: ((Int, Int) -> Int)? = null) {
    if (index < 0) return
    if (toCentre(key, gap, anchor) == null) scrollToItem(index)
    val by = snapshotFlow { toCentre(key, gap, anchor) }.filterNotNull().first()
    // Over a hand's own scroll: a tap's glide takes the row from the fling its touch began.
    scroll(MutatePriority.UserInput) {
        if (!glide) { scrollBy(by); return@scroll }
        var was = 0f
        animate(0f, by, animationSpec = DS.Spring.chrome) { v, _ -> scrollBy(v - was); was = v }
    }
}

/** What the tools ask of the editor's sheets: a figure, a choice's list, the base's why, a category's menu. */
internal class ToolsAsks(val zone: ZoneAsks, val menu: (String) -> Unit)

/** What the tools share upright and on their side: the effects, the open one, the centred one and the hand's ways. */
@Stable
internal class ToolsLogic(
    val list: List<Effect>, val open: Effect?, val centred: Int?, val over: Effect?,
    val tapped: (Effect) -> Unit, val stepped: (Int) -> Unit, val gap: (Int) -> Float,
)

/**
 * The tools' shared logic for a zone `zone` wide: the list, the open and centred effects, the settled opening, the base,
 * undo and redo, the way back from Prepare. On its `side` the column centres each item's ring (`ringAnchor`).
 */
@Composable
internal fun rememberToolsLogic(m: RollModel, state: ToolsState, zone: Dp, side: Boolean): ToolsLogic {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val reduced = reducedMotion()
    // A turn lays the row again in its new place without gliding.
    if (state.side != side) {
        state.side = side
        state.laid = false
    }
    val anchor = if (side) {
        val tall = LocalConfiguration.current.screenHeightDp.toFloat()
        ringAnchor(ToolsStyle.sized(tall < ToolsStyle.sideCompactBelow.value, density.fontScale), density)
    } else null
    val blocks = ordered(m.blocks)
    val base = m.photo?.awaitingBase == true && m.unmeasured == null
    val leave = keysLeave(zone, side)
    val list = effects(blocks, base, leave)
    // Asked for the first time on this roll, the base's item is open from the first frame.
    val asked = base && m.folder?.let { it !in m.baseShown } == true
    val at = if (base && (state.onBase || asked)) 0 else openOf(list.filter { it !is Effect.Base }, m.dial, m.dialBlock, state.lastIn).let { i ->
        if (i < 0) -1 else i + (if (base) 1 else 0)
    }
    val open = list.getOrNull(at)
    val gaps = list.indices.map { with(density) { gapBefore(list, it).roundToPx().toFloat() } }
    val gap = { i: Int -> gaps.getOrElse(i) { 0f } }
    val row = state.carousel
    // Keyed on the row itself: a roll opened anew brings a new row, never read through the last one's.
    val gapNow by rememberUpdatedState(gap)
    val anchorNow by rememberUpdatedState(anchor)
    val centred by remember(row) { derivedStateOf { row.centred(gapNow, anchorNow) } }
    val dragged by row.interactionSource.collectIsDraggedAsState()
    // An effect opened: the zone passes to it in place, the model keeps it.
    val opening = { e: Effect, arriving: Boolean ->
        state.toward = 0f
        state.arriving = if (arriving) e.key else null
        state.onBase = e is Effect.Base
        e.category?.let { state.lastIn[it] = e.key }
        if (e !is Effect.Base) m.pick(e.key)
    }
    // The newest tap wins at once, mid-glide or mid-fling: it opens its item and glides the row there from where it is.
    val tapped = { e: Effect ->
        state.fingered = false
        if (e.key != open?.key) {
            opening(e, true)
            haptics.tick()
        }
        state.taps++
        Unit
    }
    val stepped = { by: Int ->
        list.getOrNull(((centred ?: at) + by).coerceIn(0, (list.size - 1).coerceAtLeast(0)))?.let(tapped)
        Unit
    }
    val now by rememberUpdatedState(list)
    val shown by rememberUpdatedState(open?.key)
    // The finger moving the row: a tick per effect crossed, the effect it centres opened at once while it drags,
    // after a fling only once the row rests (the label follows meanwhile).
    LaunchedEffect(row) {
        row.interactionSource.interactions.collect { if (it is DragInteraction.Start) state.fingered = true }
    }
    LaunchedEffect(row, haptics) {
        snapshotFlow { centred }.drop(1).collect { if (state.fingered && it != null) haptics.tick() }
    }
    // The control opens on the settled item (rememberSettled); the overline follows the centred one live.
    val settled by rememberSettled(row) { centred }
    LaunchedEffect(row) {
        snapshotFlow { settled }.collect { c ->
            if (!state.fingered || c == null) return@collect
            val e = now.getOrNull(c) ?: return@collect
            if (e.key != shown) opening(e, !row.isScrollInProgress)
        }
    }
    // The film base asked opens by itself the first time for a roll; once picked or skipped, the open effect is back.
    LaunchedEffect(base, m.folder) {
        val folder = m.folder ?: return@LaunchedEffect
        if (!base) state.onBase = false
        else if (folder !in m.baseShown) {
            m.baseShown(folder)
            state.onBase = true
        }
    }
    // The open effect brought under the ring: laid there with no motion on entering, else glided on CHROME; a
    // finger on the row leads it.
    LaunchedEffect(open?.key, side, state.taps) {
        val key = open?.key ?: return@LaunchedEffect
        val tap = state.taps != state.tapsSeen
        state.tapsSeen = state.taps
        if (!tap && (dragged || (state.fingered && row.isScrollInProgress))) return@LaunchedEffect
        val glide = state.laid && !reduced
        state.laid = true
        row.bringToCentre(key, list.indexOfFirst { it.key == key }, gap, glide, anchor)
    }
    // An undo or a redo opens the effect it moved; a slider moved keeps its value on the plate a while.
    LaunchedEffect(m.toldSerial) {
        val moved = m.told as? Told.Moved ?: return@LaunchedEffect
        val e = list.firstOrNull { it.key == moved.dial } ?: list.firstOrNull { it.holds(controlOf(moved.dial)) } ?: return@LaunchedEffect
        state.fingered = false
        if ((e as? Effect.Live)?.control is Control.Slider) state.heldUntil = SystemClock.uptimeMillis() + ToolsStyle.plateHoldMs
        if (e.key != open?.key) opening(e, false)
    }
    // Back from a Prepare an idle effect opened, that effect opens (the model already holds it).
    LaunchedEffect(m.returnTo) {
        val id = m.returnTo ?: return@LaunchedEffect
        val e = list.firstOrNull { it.holds(controlOf(id)) } ?: list.firstOrNull { it.key == id }
        if (e != null) {
            state.fingered = false
            state.toward = 0f
            state.arriving = e.key
            row.bringToCentre(e.key, list.indexOfFirst { it.key == e.key }, gap, !reduced, anchor)
        }
        m.returnTo = null
    }
    // While a fling passes, the overline follows the centred item; the zone keeps the open one until it rests.
    val over = centred?.let { list.getOrNull(it) } ?: open
    return ToolsLogic(list, open, centred ?: at, over, tapped, stepped, gap)
}

/**
 * The editor's tools (owner's one row): the open effect's section over its zone, the row of every effect under it, the
 * centred item open. Fixed bands `size` tall whatever is open; scrolling the row is choosing.
 */
@Composable
internal fun Tools(m: RollModel, state: ToolsState, size: ToolsSize, asks: ToolsAsks, modifier: Modifier = Modifier) {
    // From a medium width the row and its zone keep a phone's measure under the photo, the ground still full.
    BoxWithConstraints(modifier.fillMaxWidth().height(size.total).background(DS.Colour.ground).capped(windowWidth(), DS.EditorStyle.toolsMost)) {
        val logic = rememberToolsLogic(m, state, maxWidth - gutter() * 2, side = false)
        val room = maxWidth - gutter() * 2 - DS.Touch.target - ToolsStyle.lineGap
        Column(Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
            val title = logic.over?.let { nameOf(it) }
            // The section over the effect's name, one head and one target over both: a tap lists the sections.
            Box {
                Column {
                    Overline(logic.over?.block, size, Modifier.laid("overline"), blank = logic.list.isEmpty(), title = title, room = room)
                    Zone(m, logic.list, logic.open, state, size, asks.zone, Modifier.laid("zone"))
                }
                Head(logic.over?.block, title, size, room) { b -> asks.menu(categoryKey(b)) }
            }
            Spacer(Modifier.height(size.rise))
            Carousel(m, logic.list, logic.centred, state.carousel, size, logic.tapped, logic.stepped, Modifier.laid("carousel"))
        }
    }
}

/** The open effect's control on its side, under the photo: `height` tall whatever is open. */
@Composable
internal fun SideRow(m: RollModel, logic: ToolsLogic, state: ToolsState, height: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    val size = ToolsStyle.sized(false, LocalDensity.current.fontScale)
    Box(modifier.fillMaxWidth().height(height).background(DS.Colour.ground).semantics { isTraversalGroup = true }) {
        Zone(m, logic.list, logic.open, state, size, asks.zone, Modifier.fillMaxSize(), row = true)
    }
}

/** The effects standing on its side, `across` wide: the column under its ring, the open section named at its top. */
@Composable
internal fun SideColumn(m: RollModel, logic: ToolsLogic, state: ToolsState, size: ToolsSize, across: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    Carousel(
        m, logic.list, logic.centred, state.carousel, size, logic.tapped, logic.stepped, modifier,
        vertical = true,
        across = across,
        head = { SideHead(logic.over?.block, { b -> asks.menu(categoryKey(b)) }, blank = logic.list.isEmpty()) },
    )
}

/** The overline's side form (G1): the section's name centred at the column's top, a key listing the sections. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SideHead(block: Block?, asked: (Block) -> Unit, blank: Boolean) {
    val haptics = LocalHaptics.current
    val sections = stringResource(R.string.sections)
    val name = block?.name.orEmpty()
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ToolsStyle.headTall)
            .then(
                if (block == null) Modifier else Modifier
                    .combinedClickable(remember { MutableInteractionSource() }, null, onLongClick = { haptics.tick(); asked(block) }) { haptics.tick(); asked(block) }
                    .clearAndSetSemantics {
                        role = Role.Button
                        contentDescription = listOf(name, sections).joinToString(", ")
                        heading()
                        // Drawn over the items, it is heard before them.
                        traversalIndex = -1f
                        onClick(sections) { asked(block); true }
                    },
            )
            .padding(top = ToolsStyle.headTop, start = ToolsStyle.headSide, end = ToolsStyle.headSide),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (blank) Box(Modifier.width(DS.Space.xl + DS.Space.s).height(DS.Space.s).background(DS.Colour.surface, CircleShape))
        // The section and its chevron, as upright: the head lists the sections.
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Label(name, Modifier.weight(1f, fill = false), role = TextRole.CAPTION, tone = Tone.INK2, centred = true, emphasis = true, lines = 2)
            if (block != null) Icon(Icons.chevronRight, Modifier.padding(start = ToolsStyle.sectionChevronGap).size(ToolsStyle.sectionChevron).graphicsLayer { rotationZ = 90f }, DS.Colour.ink2)
        }
    }
}

/** The open effect's section over the zone, Caption Medium, a chevron after it: the head over it lists the sections. */
@Composable
private fun Overline(block: Block?, size: ToolsSize, modifier: Modifier = Modifier, blank: Boolean = false, title: String? = null, room: Dp = Dp.Unspecified) {
    // Lowered to stand a hair over the name centred in the line under it: section and parameter read as one group.
    val measurer = rememberTextMeasurer()
    val nameStyle = textStyle(TextRole.LABEL)
    // The name's laid height: a name on two lines fills the line, and the overline stands right over it.
    val density = LocalDensity.current
    val nameTall = remember(nameStyle, title, room, density) {
        val wide = if (room == Dp.Unspecified) Int.MAX_VALUE else with(density) { room.roundToPx().coerceAtLeast(1) }
        measurer.measure(title?.takeIf { it.isNotEmpty() } ?: "Ag", nameStyle, maxLines = 2, constraints = Constraints(maxWidth = wide)).size.height
    }
    val lowered = with(density) { ((size.line - nameTall.toDp()) / 2 - DS.Space.xs).coerceAtLeast(DS.Space.none) }
    val name = block?.name.orEmpty()
    Box(modifier.fillMaxWidth().height(size.overline).gutters().clearAndSetSemantics {}, contentAlignment = Alignment.BottomStart) {
        if (blank) Box(Modifier.offset(y = lowered).fillMaxWidth(BLANK_NAME / 2).height(DS.Space.s).background(DS.Colour.surface, CircleShape))
        // A section named as its open effect would say it twice: the word goes, its room stays so nothing moves.
        else if (name.isNotEmpty() && name != title) Row(Modifier.offset(y = lowered), verticalAlignment = Alignment.CenterVertically) {
            Label(name, role = TextRole.CAPTION, tone = Tone.INK2, emphasis = true)
            Icon(Icons.chevronRight, Modifier.padding(start = ToolsStyle.sectionChevronGap).size(ToolsStyle.sectionChevron).graphicsLayer { rotationZ = 90f }, DS.Colour.ink2)
        }
    }
}

/**
 * The head's one target over the section and the effect's name, as wide as the wider of them: a tap or a hold lists
 * the sections; TalkBack hears the section, the name and what it opens as one button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Head(block: Block?, title: String?, size: ToolsSize, room: Dp, asked: (Block) -> Unit) {
    block ?: return
    val haptics = LocalHaptics.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val nameStyle = textStyle(TextRole.LABEL)
    val sectionStyle = textStyle(TextRole.CAPTION, emphasis = true)
    val sections = stringResource(R.string.sections)
    val wide = remember(block.name, title, room, nameStyle, sectionStyle, density) {
        with(density) {
            val most = if (room == Dp.Unspecified) Int.MAX_VALUE else room.roundToPx().coerceAtLeast(1)
            val named = measurer.measure(title.orEmpty(), nameStyle, maxLines = 2, constraints = Constraints(maxWidth = most)).size.width
            val section = measurer.measure(block.name, sectionStyle, maxLines = 1).size.width + (DS.Space.xs + ToolsStyle.sectionChevron).roundToPx()
            // Never past the room: a long section would lay the head's target over the reset key.
            val cap = if (room == Dp.Unspecified) Int.MAX_VALUE else room.roundToPx().coerceAtLeast(DS.Touch.target.roundToPx())
            maxOf(named, section, DS.Touch.target.roundToPx()).coerceAtMost(cap).toDp()
        }
    }
    val said = listOf(block.name, title.orEmpty(), sections).filter { it.isNotEmpty() }.distinct().joinToString(", ")
    Box(
        Modifier
            .padding(start = gutter())
            .width(wide)
            .height(size.overline + size.line)
            .combinedClickable(remember { MutableInteractionSource() }, null, onLongClick = { haptics.tick(); asked(block) }) { haptics.tick(); asked(block) }
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = said
                onClick(sections) { asked(block); true }
            },
    )
}

/** How many of a block's controls stand off their rest. */
internal fun moved(block: Block): Int = block.controls.count { !it.atRest() }

/**
 * The sections' list (G1), from the overline: a row per section jumping to it, the open one current, then a row putting
 * every value of `block` back where Prepare laid it, one undo step.
 */
@Composable
internal fun BlockMenu(m: RollModel, block: Block, closed: () -> Unit) {
    val n = moved(block)
    val sections = ordered(m.blocks).distinctBy(::categoryKey)
    MenuCard(docked = true) {
        for (b in sections) {
            val k = moved(b)
            MenuRow(b.name, trailing = if (k > 0) pluralStringResource(R.plurals.block_moved, k, k) else null, current = categoryKey(b) == categoryKey(block)) {
                closed()
                val first = b.controls.firstOrNull { it.why() == null } ?: b.controls.firstOrNull()
                if (first != null) m.pick(first.id())
            }
        }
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
