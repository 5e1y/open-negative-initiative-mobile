package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import fr.courtillon.onimobile.ds.capped
import fr.courtillon.onimobile.ds.windowWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.fillMaxHeight
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.derivedStateOf
import fr.courtillon.onimobile.ds.still
import fr.courtillon.onimobile.roll.field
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
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.categoryKey
import fr.courtillon.onimobile.roll.controlOf
import fr.courtillon.onimobile.roll.effects
import fr.courtillon.onimobile.roll.rollWide
import fr.courtillon.onimobile.roll.tool
import fr.courtillon.onimobile.roll.holds
import fr.courtillon.onimobile.roll.id
import fr.courtillon.onimobile.roll.openOf
import fr.courtillon.onimobile.roll.pictured
import fr.courtillon.onimobile.roll.ordered
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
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
    /** Whether the open effect stands in the row's place; put away, the row alone is there. Kept from photo to photo. */
    var raised by mutableStateOf(false)
    /** Whether a hand, an undo or a way back chose what is open: until then a digital photo's films are. */
    var handed by mutableStateOf(false)
    /** The photo the hand opened the Conversion on, the accuracy offer standing there alone; none once that photo is left. */
    var convertingOn by mutableStateOf<Int?>(null)
    /** The photo the tools were last on: another opened, the point laid on that one goes. */
    var photo: Int? = null
    /** Whether the row was brought to its open item once since it was laid. */
    var laid = false
    /** Whether the laboratory's row has given its place to the amount of the recipe laid. */
    var dosing by mutableStateOf(false)
    /** A finger holds the open slider (set by the zone's slider hand). */
    var sliding by mutableStateOf(false)
    /** Whether the accuracy offer stands on `photo`: its Conversion is open, and a hand opened it there. */
    fun offersOn(photo: Int?): Boolean = photo != null && onRoll == Effect.Conversion && convertingOn == photo
    /** The open effect put away, the row back in its place: the black's point, the measuring window and the crop go with their tool. */
    fun lower(m: RollModel) {
        if (onRoll == Effect.Base) m.cancelPoint()
        if (onRoll == Effect.Frame) m.windowShown = false
        // Stepped out of, the crop leaves the photo as it was; its check laid it already.
        if (onRoll == Effect.Crop) m.cropping.cancel()
        if (onRoll?.tool == true) onRoll = null
        dosing = false
        raised = false
        handed = true
        convertingOn = null
        arriving = null
        toward = 0f
    }

    /** One step out: a recipe's amount back to the recipes, anything else put away. */
    fun back(m: RollModel) {
        if (dosing) dosing = false else lower(m)
    }

    /** The black laid: its tool goes at once, a photo `alone` led on to its film, the next question (owner). */
    fun based(alone: Boolean) {
        dropped(Effect.Base)
        handed = true
        if (!alone) return
        onRoll = Effect.Stock
        raised = true
    }

    /** Tool `e` off the photo, whatever took it off: the row is back if it was the one open. */
    fun dropped(e: Effect) {
        if (onRoll != e) return
        onRoll = null
        dosing = false
        raised = false
    }

    /** The row of a digital photo's films. */
    val films = FilmsState()
    /** Where the dust's bubble goes from and to. */
    val dust = DustPlaces()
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

/** What stands between the photo and the screen's foot while the row, or a control in its place, is there: the tools on the photo, then the row. */
internal fun toolsHeight(size: ToolsSize): Dp = ToolsStyle.toolbar + ToolsStyle.toolbarFoot + size.carousel

/** The stage upright: what the bar and the tools leave of `tall`; the square alone takes more of it, while it is open. */
internal fun stageHeight(tall: Dp, size: ToolsSize): Dp = (tall - DS.EditorStyle.bar - toolsHeight(size) - DS.EditorStyle.toolsFoot).coerceAtLeast(DS.EditorStyle.flush)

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
 * row (none for a tool or a recipe's amount, `dose`; upright none open while the row stands alone), whether it is `up`, the hand's ways.
 */
@Stable
internal class ToolsLogic(
    val list: List<Effect>, val tools: List<Effect>, val open: Effect?, val at: Int?, val up: Boolean, val back: () -> Unit,
    val tapped: (Effect) -> Unit, val tooled: (Effect) -> Unit, val stepped: (Int) -> Unit, val gap: (Int) -> Float, val dose: Effect? = null,
) {
    /** All that may stand open: the tools, the row's, and the amount of a recipe, which is no tile of either. */
    val all: List<Effect> get() = tools + list + listOfNotNull(dose)
}

/**
 * The tools' shared logic: the list, the open effect (a tap opens one), the base, undo and redo,
 * the way back from Prepare; the open swatch kept in view.
 */
@Composable
internal fun rememberToolsLogic(m: RollModel, state: ToolsState, side: Boolean): ToolsLogic =
    // Keyed on the roll's state: nothing remembered or launched for the last roll's row reads or drives this one.
    key(state, state.carousel) { toolsLogic(m, state, side) }

@Composable
private fun toolsLogic(m: RollModel, state: ToolsState, side: Boolean): ToolsLogic {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val reduced = reducedMotion()
    // A turn lays the row again in its new place without gliding.
    if (state.side != side) {
        state.side = side
        state.laid = false
    }
    // A photo never measured has no setting yet: the engine still holds the last one's, which no control may turn under it.
    val measured = m.unmeasured == null
    val blocks = if (measured) ordered(m.blocks) else emptyList()
    // The tools on the photo (owner): the black's point where its film has a base, the measuring window where
    // it is measured in one, a scan's dust; every photo's crop.
    val base = m.photo?.hasBase == true && m.unmeasured == null
    val awaiting = base && m.photo?.awaitingBase == true
    val framed = m.photo?.window != null && m.unmeasured == null
    val dusty = m.photo != null && !m.digital && m.unmeasured == null
    // The laboratory, where the engine lays it: a negative standing on its bare film.
    val lab = m.laboratory?.takeIf { m.unmeasured == null }
    val offered = listOfNotNull(Effect.Base.takeIf { base }, Effect.Frame.takeIf { framed }, Effect.Crop.takeIf { m.photo != null && measured }, Effect.Dust.takeIf { dusty }, Effect.Lab.takeIf { lab != null })
    // A negative's conversion, a roll's photos sharing it as they do the base.
    val conversion = m.photo?.whites != null && m.unmeasured == null
    // A photo's film where no roll holds it, after the base (owner).
    val stock = m.takesStock && measured
    // A slider's keys stand on its line, right of it (owner, r29): never a tile of their own.
    // A single photo's type leads, the one question its picture may have answered wrong (owner).
    val list = effects(blocks, mirror = m.photo != null && measured, conversion = conversion, stock = stock, kind = m.loose && stock)
    // Asked for the first time on this roll, the black's point is laid from the first frame.
    val asked = awaiting && m.folder?.let { it !in m.baseShown } == true
    val lead = list.count { it.rollWide }
    val onRoll = if (asked) Effect.Base else leading(state.onRoll, state.handed, m.digital)
    val tool = onRoll?.takeIf { it in offered }
    val at = if (tool != null) -1 else list.indexOf(onRoll).takeIf { onRoll != null && it >= 0 } ?: openOf(list.drop(lead), m.dial, m.dialBlock, state.lastIn).let { i ->
        if (i < 0) -1 else i + lead
    }
    // The effect last open, and the one open now: on its side a control has a place of its own, always filled.
    val dose = lab?.amount?.takeIf { tool == Effect.Lab && state.dosing }?.let { Effect.Live(lab.block, it) }
    val last = dose ?: tool ?: list.getOrNull(at)
    val up = state.raised || asked || (onRoll == Effect.Stock && state.onRoll == null)
    val open = last.takeIf { up || side }
    val gaps = list.indices.map { with(density) { gapBefore(list, it).roundToPx().toFloat() } }
    val gap = { i: Int -> gaps.getOrElse(i) { 0f } }
    val row = state.carousel
    // An effect opened: the row or the last one passes to it in place, the model keeps it.
    val opening = { e: Effect, arriving: Boolean, raise: Boolean ->
        state.raised = raise
        state.toward = 0f
        state.arriving = if (arriving) e.key else null
        state.handed = true
        state.dosing = false
        state.onRoll = e.takeIf { it.rollWide }
        e.category?.let { state.lastIn[it] = e.key }
        if (!e.rollWide) m.pick(e.key)
    }
    // A tap opens its swatch at once; scrolling the list never opens anything.
    val tapped = { e: Effect ->
        if (e.key != open?.key || !up) {
            opening(e, true, true)
            state.convertingOn = m.photo?.index?.toInt()?.takeIf { e == Effect.Conversion }
            haptics.tick()
        }
        Unit
    }
    val back = {
        state.back(m)
        haptics.tick()
        Unit
    }
    // A tool's key takes it up, its line in the row's place; again, it is put down.
    val tooled = { e: Effect ->
        val taken = if (e == Effect.Frame) !m.windowShown else open != e
        when {
            // The laboratory's key steps out as Back does.
            e == Effect.Lab && dose != null -> state.dosing = false
            taken -> {
                if (e == Effect.Frame) m.windowShown = true
                state.toward = 0f
                state.arriving = null
                state.dosing = false
                state.onRoll = e
                state.raised = true
            }
            state.onRoll == e -> state.lower(m)
            // The window shown under another effect goes alone.
            else -> m.windowShown = false
        }
        haptics.tick()
        Unit
    }
    val stepped = { by: Int ->
        list.getOrNull((at.coerceAtLeast(0) + by).coerceIn(0, (list.size - 1).coerceAtLeast(0)))?.let(tapped)
        Unit
    }
    // The film base asked opens by itself the first time for a roll; picked, its tool goes.
    LaunchedEffect(base, awaiting, m.folder) {
        val folder = m.folder ?: return@LaunchedEffect
        if (!base) state.dropped(Effect.Base)
        else if (awaiting && folder !in m.baseShown) {
            m.baseShown(folder)
            state.onRoll = Effect.Base
            state.raised = true
        }
    }
    // A point is laid on one photo: another one open, its tool is put down unless the base is asked there too.
    LaunchedEffect(m.photo?.index) {
        val here = m.photo?.index?.toInt() ?: return@LaunchedEffect
        val another = state.photo.let { it != null && it != here }
        if (another && !awaiting) state.dropped(Effect.Base)
        if (another) state.convertingOn = null
        if (another && state.onRoll == Effect.Crop) state.lower(m)
        // The laboratory stays up from photo to photo, on its recipes.
        if (another) state.dosing = false
        state.photo = here
    }
    // The window's row stands only where the photo has one.
    LaunchedEffect(framed) { if (!framed) state.dropped(Effect.Frame) }
    LaunchedEffect(dusty) { if (!dusty) state.dropped(Effect.Dust) }
    LaunchedEffect(lab == null) { if (lab == null) state.dropped(Effect.Lab) }
    // A recipe taken off has the recipes back.
    LaunchedEffect(lab?.amount == null) { if (lab?.amount == null) state.dosing = false }
    // The crop is of one photo: up while its tool is open, laid where another setting is opened over it.
    val cropping = open == Effect.Crop
    LaunchedEffect(m, cropping) {
        val c = m.cropping
        if (!cropping) return@LaunchedEffect c.done()
        c.start()
        snapshotFlow { c.up }.first { !it }
        state.dropped(Effect.Crop)
    }
    // The dust's tool stays up from photo to photo, each one searched as it opens.
    val dusting = open == Effect.Dust
    DisposableEffect(m, dusting, m.photo?.index) {
        if (dusting) m.dusting.start()
        onDispose { if (dusting) m.dusting.stop() }
    }
    // Put down, its key still says whether the photo is corrected.
    LaunchedEffect(m, dusty, dusting, m.photo?.index, m.repictured, m.toldSerial) { if (dusty && !dusting) m.dusting.mark() }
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
    // The last open swatch kept in view, the list moved just enough: laid still on entering, else glided on CHROME.
    LaunchedEffect(row, last?.key, side) {
        val key = last?.key ?: return@LaunchedEffect
        val glide = state.laid && !reduced
        state.laid = true
        row.reveal(list.indexOfFirst { it.key == key }, glide)
    }
    // An undo or a redo passes the open effect to the one it moved; while the row stands alone it brings its swatch in view.
    LaunchedEffect(m.toldSerial) {
        val moved = m.told as? Told.Moved ?: return@LaunchedEffect
        // The laboratory's own step is seen on the photo and on its key, which stands over whatever is open.
        if (m.laboratory?.block?.controls.orEmpty().any { it.id() == controlOf(moved.dial) }) return@LaunchedEffect
        val e = list.firstOrNull { it.key == moved.dial } ?: list.firstOrNull { it.holds(controlOf(moved.dial)) } ?: return@LaunchedEffect
        if (e.key != last?.key) opening(e, false, state.raised || up)
    }
    // Back from a Prepare an idle effect opened, that effect opens (the model already holds it).
    LaunchedEffect(m.returnTo) {
        val id = m.returnTo ?: return@LaunchedEffect
        val e = list.firstOrNull { it.holds(controlOf(id)) } ?: list.firstOrNull { it.key == id }
        if (e != null) {
            state.handed = true
            state.raised = true
            state.toward = 0f
            state.arriving = e.key
            row.reveal(list.indexOfFirst { it.key == e.key }, !reduced)
        }
        m.returnTo = null
    }
    return ToolsLogic(list, offered, open, at.takeIf { it >= 0 && open != null }, up && open != null, back, tapped, tooled, stepped, gap, dose)
}

/**
 * The editor's tools upright: the ones laid on the photo, then one tier alone (owner's call): the list of every effect's
 * swatch, a tap opening one in the row's place, Back bringing the row again; a swatch held offers its block's menu. The
 * square, `square` a side, alone makes the tier taller and takes the room of the tools on the photo. `moving` says it does.
 */
@Composable
internal fun Tools(m: RollModel, state: ToolsState, size: ToolsSize, square: Dp, asks: ToolsAsks, modifier: Modifier = Modifier, moving: (Boolean) -> Unit = {}) {
    // From a medium width the row and its zone keep a phone's measure under the photo, the ground still full.
    // No ground (owner): a zoomed photo shows under the tools; no foot under the row either.
    val most = maxOf(toolsHeight(size), DS.EditorStyle.tierAir + deckHeight(size, square))
    BoxWithConstraints(modifier.fillMaxWidth().capped(windowWidth(), DS.EditorStyle.toolsMost), propagateMinConstraints = true) {
        val wide = maxWidth
        val logic = rememberToolsLogic(m, state, side = false)
        val films = triesFilms(m, logic.open)
        val conversions = picturesConversions(logic.open)
        val tier = rememberTier(logic.open, films || conversions || logic.open?.pictured == true || logic.open == Effect.Dust)
        val squared = logic.open?.field != null
        val travels by remember(tier, squared) { derivedStateOf { tier.wide != if (squared) 1f else 0f } }
        LaunchedEffect(travels) { moving(travels) }
        val kept = Modifier.graphicsLayer { alpha = (1f - tier.wide * ToolsStyle.toolsFade).coerceIn(0f, 1f) }.still(squared).then(if (squared) Modifier.clearAndSetSemantics {} else Modifier)
        // Laid at its highest and hung from the foot: the photo's edge alone follows the square.
        Box(
            Modifier.fillMaxWidth().semantics { isTraversalGroup = true }.layout { measurable, c ->
                val p = measurable.measure(c.copy(minHeight = most.roundToPx(), maxHeight = most.roundToPx()))
                val tall = lerp(toolsHeight(size), most, tier.wide).roundToPx()
                layout(p.width, tall) { p.place(0, tall - p.height) }
            },
            contentAlignment = Alignment.BottomStart,
        ) {
            Box(Modifier.padding(bottom = ToolsStyle.toolbarFoot + size.carousel).then(kept)) { Toolbar(m, logic, state.films, Modifier.laid("toolbar")) }
            val up = logic.open != null
            val parted = remember(tier) { Parted({ if (tier.raise > 0f) tier.square ?: tier.control else null }, tier.still) { tier.away } }
            // Under what is open the row stays laid where it stood; coming back, it lies over what leaves, at the finger's reach.
            Box(Modifier.zIndex(if (up) 0f else 1f).then(if (up) Modifier.clearAndSetSemantics {} else Modifier.underFace(tier))) {
                Carousel(m, logic.list, null, state.carousel, size, logic.tapped, logic.stepped, Modifier.gridFollows(3).laid("carousel"), at = asks.swatch, held = held(asks), parted = parted)
            }
            Deck(m, logic, state, tier, size, wide, square, asks, Modifier.gridFollows(3).laid("deck"))
            FilmRow(m, state.films, films, size.carousel, Modifier.gridFollows(3).padding(end = ToolsStyle.deckEnd))
            ConversionRow(m, conversions, size.carousel, Modifier.gridFollows(3).padding(end = ToolsStyle.deckEnd))
            VariantRows(m, logic, size.carousel, Modifier.gridFollows(3).padding(end = ToolsStyle.deckEnd)) { state.dosing = true }
            DustRow(m, state.dust, logic.open == Effect.Dust, size.carousel, Modifier.gridFollows(3).padding(end = ToolsStyle.deckEnd + dustRoom(m, logic)))
        }
    }
}

/** An item held: its block's menu (its reset), when it has a block. */
private fun held(asks: ToolsAsks): (Effect) -> Unit = { e -> e.block?.let { asks.menu(categoryKey(it)) } }

/**
 * On its side, under the photo, `height` tall whatever is open: the open effect's control, the tools on the photo right of
 * it. The room between the rail and the effects sizes it, never the photo, so nothing moves from one photo to the next.
 */
@Composable
internal fun SideRow(m: RollModel, logic: ToolsLogic, state: ToolsState, height: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    val size = ToolsStyle.sized(false, LocalDensity.current.fontScale)
    // The square has the room of the whole line, the tools' too.
    val squared = logic.up && logic.open?.field != null
    BoxWithConstraints(modifier.fillMaxWidth().height(height)) {
        // On a short line the control keeps its least and the tools scroll in what is left.
        val left = (maxWidth - ToolsStyle.sideControlLeast).coerceAtLeast(DS.Touch.target)
        Row(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterVertically) {
            SideControl(m, logic, state, size, height, asks, Modifier.weight(1f, fill = false).widthIn(max = ToolsStyle.sideRowMost + ToolsStyle.sideRowGutter * 2))
            DustSideKey(m, logic, min(size.carousel, height))
            SideToolbar(m, logic, Modifier.widthIn(max = left).laid("toolbar").still(squared).then(if (squared) Modifier.clearAndSetSemantics {} else Modifier))
        }
    }
}

/** The open effect's control on that line, or the row of looks standing in its place. */
@Composable
private fun SideControl(m: RollModel, logic: ToolsLogic, state: ToolsState, size: ToolsSize, height: Dp, asks: ToolsAsks, modifier: Modifier) {
    // A row of looks scrolls under no tool: it stops short of them by the control's own gutter.
    val clear = Modifier.padding(end = if (logic.tools.isEmpty()) DS.Space.none else ToolsStyle.sideRowGutter)
    Box(modifier.fillMaxSize().semantics { isTraversalGroup = true }) {
        Zone(m, logic.all, logic.open, state, size, asks.zone, Modifier.fillMaxSize(), row = true)
        // Its makers have no room on this side: the list's key alone leads the films.
        val tries = triesFilms(m, logic.open)
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Handover(tries) { if (it) FilmSearch(m) }
            FilmRow(m, state.films, tries, min(size.carousel, height), Modifier.weight(1f))
        }
        // Nor has its chain: it leads the conversions here.
        val conversions = picturesConversions(logic.open)
        Row(clear.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            TieKey(m, conversions)
            ConversionRow(m, conversions, min(size.carousel, height), Modifier.weight(1f))
        }
        VariantRows(m, logic, min(size.carousel, height), Modifier.align(Alignment.Center).then(clear)) { state.dosing = true }
        DustRow(m, state.dust, logic.open == Effect.Dust, min(size.carousel, height), Modifier.align(Alignment.Center).then(clear))
    }
}

/** Its height given up by `share`, its content staying at its head: the line under the photo while the square is open. */
internal fun Modifier.sinks(share: () -> Float): Modifier = layout { measurable, c ->
    val p = measurable.measure(c)
    layout(p.width, (p.height * (1f - share())).roundToInt()) { p.placeWithLayer(0, 0) { alpha = (1f - share() * ToolsStyle.toolsFade).coerceIn(0f, 1f) } }
}

/**
 * The effects' column on its side, `across` wide, or the open square `square` a side over its keys in its place, the
 * column growing to it.
 */
@Composable
internal fun SideDeck(m: RollModel, logic: ToolsLogic, state: ToolsState, tier: Tier, size: ToolsSize, across: Dp, square: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    val panel = square + ToolsStyle.swatchEnds
    val squared = logic.up && logic.open?.field != null
    Box(modifier.layout { measurable, c ->
        val p = measurable.measure(c.copy(minWidth = panel.roundToPx(), maxWidth = panel.roundToPx()))
        val wide = lerp(across, panel, tier.wide).roundToPx()
        layout(wide, p.height) { p.place(0, 0) }
    }) {
        Box(Modifier.zIndex(if (squared) 0f else 1f).then(if (squared) Modifier.clearAndSetSemantics {} else Modifier).graphicsLayer { alpha = (1f - tier.away * ToolsStyle.partFade).coerceIn(0f, 1f) }) {
            Carousel(m, logic.list, logic.at, state.carousel, size, logic.tapped, logic.stepped, Modifier.width(across).fillMaxHeight().laid("carousel"), vertical = true, across = across, at = asks.swatch, held = held(asks))
        }
        val held = logic.list.firstOrNull { it.key == tier.square }?.field
        if (held != null) SideField(m, logic, held, state, tier, square, Modifier.fillMaxHeight())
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
