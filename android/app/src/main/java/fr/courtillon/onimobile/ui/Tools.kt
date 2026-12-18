package fr.courtillon.onimobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.settleBy
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.roll.categoryKey
import fr.courtillon.onimobile.roll.controlOf
import fr.courtillon.onimobile.roll.effects
import fr.courtillon.onimobile.roll.holds
import fr.courtillon.onimobile.roll.openOf
import fr.courtillon.onimobile.roll.ordered
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.gestures.scrollBy
import uniffi.oni_mobile_ffi.Control
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/** The tools' memory for a roll: the carousel's and the rail's scrolls, the effect last opened in each category. */
@Stable
internal class ToolsState(val carousel: LazyListState, val rail: LazyListState, val lastIn: SnapshotStateMap<String, String>) {
    /** The effect a hand just opened: its slider arrives, traced from its rest; none for an effect laid still. */
    var arriving by mutableStateOf<String?>(null)
    /** Where the zone's newcomer comes from, a share of its width, signed by the side its tile lay. */
    var toward = 0f
    /** The film base's tile open by the hand or by itself, over the effect the model keeps open. */
    var onBase by mutableStateOf(false)
    /** Whether the carousel was brought to its open tile once since it was laid. */
    var laid = false
}

private val lastSaver = listSaver<SnapshotStateMap<String, String>, String>(
    save = { map -> map.flatMap { listOf(it.key, it.value) } },
    restore = { saved -> mutableStateMapOf<String, String>().apply { saved.chunked(2).forEach { put(it[0], it[1]) } } },
)

/** The tools' state of roll `folder`, kept across a turn of the phone. */
@Composable
internal fun rememberToolsState(folder: String?): ToolsState {
    val carousel = rememberSaveable(folder, saver = LazyListState.Saver) { LazyListState() }
    val rail = rememberSaveable(folder, saver = LazyListState.Saver) { LazyListState() }
    val lastIn = rememberSaveable(folder, saver = lastSaver) { mutableStateMapOf() }
    return remember(carousel, rail, lastIn) { ToolsState(carousel, rail, lastIn) }
}

/** Where the editor's bands are laid, told by name to whoever asks (the tests that hold them still); none in the app. */
internal val LocalLaidBands = staticCompositionLocalOf<((String, Rect) -> Unit)?> { null }

/** This band's place in the window told by `name`, while a test listens. */
@Composable
internal fun Modifier.laid(name: String): Modifier {
    val told = LocalLaidBands.current ?: return this
    return onGloballyPositioned { told(name, it.boundsInWindow()) }
}

/** The tools' height, `T`, for `tall` between the insets at `fontScale` (direction §3.1): 240, 208 under 700. */
internal fun toolsHeight(tall: Dp, fontScale: Float): Dp = ToolsStyle.sized(tall < ToolsStyle.compactBelow, fontScale).total

/** The stage upright: what the bar, the strip and the tools leave of `tall`; the window's alone, never the roll's. */
internal fun stageHeight(tall: Dp, tools: Dp): Dp =
    (tall - DS.EditorStyle.bar - DS.EditorStyle.strip - tools).coerceAtLeast(DS.EditorStyle.flush)

/** Whether a slider's keys leave its line for a tile of their own: past the line's room with its name kept whole. */
@Composable
private fun keysLeave(zone: Dp): (Control.Slider) -> Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val key = textStyle(TextRole.CAPTION, emphasis = true)
    val value = textStyle(TextRole.BODY, figures = true)
    return { c ->
        with(density) {
            val keys = c.keys.sumOf { measurer.measure(it.label, key, maxLines = 1).size.width + (DS.ButtonStyle.smallPadding * 2).roundToPx() } +
                (ToolsStyle.lineGap * c.keys.size).roundToPx()
            val shown = measurer.measure(listOfNotNull(c.readout.lean, c.readout.widest + c.readout.unit).joinToString(" "), value, maxLines = 1).size.width
            val room = (zone - DS.Touch.target - ToolsStyle.nameLeast - ToolsStyle.lineGap * 2).roundToPx() - shown
            keys > room
        }
    }
}

/** Tile `key` (at `index`) brought to the carousel's centre, gliding on CHROME or at once; a far one first jumps near. */
private suspend fun LazyListState.bringToCentre(key: String, index: Int, gap: (Int) -> Float, glide: Boolean) {
    if (index < 0) return
    if (toCentre(key, gap) == null) scrollToItem(index)
    val by = snapshotFlow { toCentre(key, gap) }.filterNotNull().first()
    if (glide) settleBy(by) else scrollBy(by)
}

/** What the tools ask of the editor's sheets: a figure, a choice's list, the base's why, a category's menu. */
internal class ToolsAsks(val zone: ZoneAsks, val menu: (String) -> Unit)

/**
 * The editor's tools (direction §4.9): the open effect's zone, the carousel of effect tiles and the category rail,
 * three fixed bands `size` tall whatever is open. One effect is open at a time; any is two taps away.
 */
@Composable
internal fun Tools(m: RollModel, state: ToolsState, size: ToolsSize, asks: ToolsAsks, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val blocks = ordered(m.blocks)
    val base = m.photo?.awaitingBase == true && m.unmeasured == null
    BoxWithConstraints(modifier.fillMaxWidth().height(size.total).background(DS.Colour.ground)) {
        val zone = maxWidth - gutter() * 2
        val leave = keysLeave(zone)
        val list = effects(blocks, base, leave)
        val categories = list.mapNotNull { it.block }.distinctBy(::categoryKey)
        // Asked for the first time on this roll, the base's tile is open from the first frame.
        val asked = base && m.folder?.let { it !in m.baseShown } == true
        val at = if (base && (state.onBase || asked)) 0 else openOf(list.filter { it !is Effect.Base }, m.dial, m.dialBlock, state.lastIn).let { i ->
            if (i < 0) -1 else i + (if (base) 1 else 0)
        }
        val open = list.getOrNull(at)
        val gaps = list.indices.map { with(density) { gapBefore(list, it).toPx() } }
        val gap = { i: Int -> gaps.getOrElse(i) { 0f } }
        val zonePx = with(density) { zone.toPx() }
        val most = with(density) { ToolsStyle.passMost.toPx() }
        // An effect opened by the hand: the zone passes from its tile's side, the carousel brings it to the centre.
        val opening = { e: Effect, travel: Float ->
            state.toward = if (zonePx > 0f) sign(travel) * min(ToolsStyle.passShare * abs(travel), most) / zonePx else 0f
            state.arriving = e.key
            state.onBase = e is Effect.Base
            e.category?.let { state.lastIn[it] = e.key }
            if (e !is Effect.Base) m.pick(e.key)
            haptics.tick()
        }
        val tapped = { e: Effect ->
            val travel = state.carousel.toCentre(e.key, gap) ?: 0f
            opening(e, travel)
            scope.launch { state.carousel.settleBy(travel) }
            Unit
        }
        val centre: suspend (String) -> Unit = { key -> state.carousel.bringToCentre(key, list.indexOfFirst { it.key == key }, gap, glide = true) }
        // The film base asked opens by itself the first time for a roll; once picked or skipped, the open effect is back.
        LaunchedEffect(base, m.folder) {
            val folder = m.folder ?: return@LaunchedEffect
            if (!base) state.onBase = false
            else if (folder !in m.baseShown) {
                m.baseShown(folder)
                state.onBase = true
            }
        }
        // On entering, the open tile is brought to the centre with no motion.
        LaunchedEffect(open?.key != null) {
            val key = open?.key ?: return@LaunchedEffect
            if (state.laid) return@LaunchedEffect
            state.laid = true
            state.carousel.bringToCentre(key, list.indexOfFirst { it.key == key }, gap, glide = false)
        }
        // An undo or a redo opens the effect it moved, as a tap would.
        LaunchedEffect(m.toldSerial) {
            val moved = m.told as? Told.Moved ?: return@LaunchedEffect
            val e = list.firstOrNull { it.key == moved.dial } ?: list.firstOrNull { it.holds(controlOf(moved.dial)) } ?: return@LaunchedEffect
            if (e.key != open?.key) opening(e, state.carousel.toCentre(e.key, gap) ?: 0f)
            centre(e.key)
        }
        // Back from a Prepare an idle effect opened, that effect opens (the model already holds it).
        LaunchedEffect(m.returnTo) {
            val id = m.returnTo ?: return@LaunchedEffect
            val e = list.firstOrNull { it.holds(controlOf(id)) } ?: list.firstOrNull { it.key == id }
            if (e != null) {
                state.toward = 0f
                state.arriving = e.key
                centre(e.key)
            }
            m.returnTo = null
        }
        // The current category: the group under the carousel's centre, the first or last at its ends.
        val current by remember(list) {
            derivedStateOf {
                val c = state.carousel
                val info = c.layoutInfo
                val seen = info.visibleItemsInfo
                when {
                    seen.isEmpty() -> null
                    !c.canScrollBackward -> list.getOrNull(seen.first().index)?.category ?: list.firstNotNullOfOrNull { it.category }
                    !c.canScrollForward -> list.getOrNull(seen.last().index)?.category
                    else -> {
                        val middle = info.viewportStartOffset + info.viewportSize.width / 2
                        val item = seen.minByOrNull { abs(it.offset + it.size / 2 - middle) }
                        item?.let { list.getOrNull(it.index)?.category }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.semantics { isTraversalGroup = true }) {
                Zone(m, list, open, state, size, asks.zone, Modifier.laid("zone"))
                Carousel(m, list, at, state.carousel, size, tapped, Modifier.laid("carousel"))
            }
            Categories(
                m,
                categories,
                current,
                state.rail,
                size,
                tapped = { b ->
                    val key = categoryKey(b)
                    val e = state.lastIn[key]?.let { k -> list.firstOrNull { it.key == k } } ?: list.firstOrNull { it.category == key }
                    if (e != null) {
                        if (e.key != open?.key) opening(e, 0f) else haptics.tick()
                        scope.launch { centre(e.key) }
                    }
                },
                held = { b -> asks.menu(categoryKey(b)) },
                Modifier.laid("rail"),
            )
        }
    }
}
