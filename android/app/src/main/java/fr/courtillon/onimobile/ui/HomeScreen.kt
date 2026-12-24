package fr.courtillon.onimobile.ui

import android.app.Application
import android.content.Context
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.BlankPrints
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dock
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.NoticeCapsule
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.Pocket
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.Rise
import fr.courtillon.onimobile.ds.RollStyle
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.animatePress
import fr.courtillon.onimobile.ds.breathing
import fr.courtillon.onimobile.ds.cutout
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.placed
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.rememberDockState
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.steadyTop
import fr.courtillon.onimobile.ds.takeOff
import fr.courtillon.onimobile.ds.wholeInRoot
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.Ended
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.Look
import fr.courtillon.onimobile.roll.Meta
import fr.courtillon.onimobile.roll.Opening
import fr.courtillon.onimobile.roll.PICK
import fr.courtillon.onimobile.roll.PICK_PHOTOS
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.roll.PileFacts
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.roll.Promise
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Slip
import fr.courtillon.onimobile.roll.Space
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.dismissed
import fr.courtillon.onimobile.roll.lost
import fr.courtillon.onimobile.roll.pileDepth
import fr.courtillon.onimobile.roll.pileFactsOf
import fr.courtillon.onimobile.roll.promise
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Film

/** A roll's cover tiles for a print at most `least` pixels wide. */
typealias Covers = @Composable (path: String, least: Int) -> List<ImageBitmap>

/**
 * Home: one of its two spaces, turned by the tabs at the foot or a swipe. The rolls, each a photo lab's pocket with its
 * prints fanned out of it, the last opened first; the single photos, each a tile that opens in the editor. The key at the foot adds to
 * the space in sight. Access missing rises as a sheet, refused as a card.
 */
@Composable
fun HomeScreen(
    m: RollModel,
    pick: (whole: Boolean) -> Unit,
    resume: (String, From) -> Unit,
    home: HomeState = rememberHomeState(m),
    covers: Covers = { path, least -> cover(m, path, least) },
    waits: Waits = remember { Waits() },
    browse: (String) -> Unit = {},
    allow: (String?) -> Unit = {},
    details: () -> Unit = {},
    held: Boolean = false,
    acts: RollActs = RollActs(),
    menu: String? = null,
    gone: String? = null,
    single: (String) -> Boolean = m::openSingle,
) {
    val wait = waits.of(m.opening)
    val hold = remember { RollHold(menu, gone) }
    val haptics = LocalHaptics.current
    val stop: () -> Unit = {
        waits.kept = null
        m.cancelOpen()
    }
    BackHandler(m.opening != null) {
        haptics.tick()
        stop()
    }
    // A roll or a photo whose file is gone, moved or its card out: looked at each time the app comes back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { m.look() }
    Turning(m, home)
    val kept = listed(m)
    // A folder the key picked that Home does not hold yet opens as the first pocket.
    val picked = m.opening?.path?.takeIf { it !in kept }
    val rolls = if (picked != null) listOf(picked) + kept else kept
    val access = m.access
    // Refused, one ask at a time: the sheet while it is up, else the card.
    val carded = access.phase == Phase.REFUSED && access.lost == null
    val scope = rememberCoroutineScope()
    // Without access a key first says why, in the sheet; refused among rolls or photos, it brings the card into view.
    fun gated(what: String, any: Boolean, grid: LazyGridState, act: () -> Unit): () -> Unit = when {
        carded && any -> { { scope.launch { grid.settleTo(0) } } }
        access.phase != Phase.GRANTED -> { { m.access = lost(access, what) } }
        else -> act
    }
    val key: () -> Unit = gated(PICK, rolls.isNotEmpty(), home.rolls) { pick(true) }
    val photos: () -> Unit = gated(PICK_PHOTOS, m.singles.shown.isNotEmpty(), home.photos) { pick(false) }
    // A question, a menu or the access card holds the screen's one accent while it is up.
    val neutral = held || hold.sheet != null || hold.menu != null || access.lost != null || carded
    val told = m.ended?.takeIf { m.roll == null && !m.busy }
    val toldLine = told?.let { t -> @Composable { ToldLine(t, { (t as? Ended.Prepare)?.let { m.prepareAgain(it.path) } }, details) } }
    val first = remember { FocusRequester() }
    Returned(home.rolls, first, rolls.isNotEmpty() && home.space == Space.ROLLS)
    // One instance while its inputs hold, so no pocket recomposes for a Home recomposition alone.
    val parts = remember(m, covers, resume, wait, stop, hold, acts, allow, carded, first) { Parts(m, covers, resume, wait, stop, hold, acts, allow, carded, first) }
    // The status bar's room kept while it comes back from a roll on the phone's side, so nothing jumps under it.
    val top = steadyTop()
    val side = gutter()
    val s = DS.HomeStyle
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val across = maxWidth > maxHeight
        val dir = LocalLayoutDirection.current
        val cut = cutout().asPaddingValues()
        val (start, end) = cut.calculateStartPadding(dir) to cut.calculateEndPadding(dir)
        val dock = rememberDockState()
        val under = top + s.headAir
        val pad = PaddingValues(start = side + start, end = side + end, top = under, bottom = dock.reserve)
        val still = PaddingValues(start = side + start, end = side + end, top = top, bottom = dock.reserve)
        // On its side the rolls lie in one row the finger slides across, so there the tabs alone turn the page.
        HorizontalPager(home.pager, Modifier.fillMaxSize().then(if (home.space == Space.PHOTOS) Modifier.risenPage() else Modifier), userScrollEnabled = !across && home.picked.isEmpty() && m.opening == null, key = { Space.entries[it] }) { page ->
            when (Space.entries[page]) {
                Space.ROLLS -> when {
                    rolls.isEmpty() -> NoRoll(parts, still)
                    // The pockets lie in one row across, as tall as the room over the key (r33).
                    across -> RollsAcross(rolls, parts, home, pad, toldLine)
                    else -> Rolls(rolls, parts, home, pad, toldLine)
                }
                Space.PHOTOS -> when {
                    m.singles.shown.isNotEmpty() -> SinglesGrid(
                        m, home, PaddingValues(start = start, end = end, top = under, bottom = dock.reserve),
                        lead = if (carded) ({ AccessCard(access, { allow(access.pending) }, had = true) }) else toldLine, single,
                    )
                    // The list still to be read once is waited for in silence, never said to be empty.
                    m.singles.known || access.phase != Phase.GRANTED -> NoPhoto(parts, still)
                }
            }
        }
        OvertureLayer(m)
        HeadVeil(top, home, across, rolls.isNotEmpty())
        val overture = LocalOverture.current
        Dock(dock, come = { overture?.foot() ?: 1f }) {
            Notices(m, browse)
            HomeFoot(m, home, HomeKeys(key, photos, stop, wait?.stoppable == true, neutral))
        }
        AccessSheet(access, { allow(access.lost) }) { m.access = dismissed(m.access) }
        RollLayers(m, hold, acts)
    }
}

/**
 * Back from the editor (home.md §8.3): as the print flies home the grid jumps to its first roll, so the pocket it
 * lands in is laid; once it has landed, or at once with no flight, focus is on that roll.
 */
@Composable
private fun Returned(grid: LazyGridState, first: FocusRequester, any: Boolean) {
    val flight = LocalFlight.current
    LaunchedEffect(flight, grid) {
        snapshotFlow { flight.phase }.collect { if (it == Flight.Phase.BACK) grid.scrollToItem(0) }
    }
    LaunchedEffect(flight, any) {
        if (!any) return@LaunchedEffect
        snapshotFlow { flight.phase }.first { it == Flight.Phase.IDLE }
        withFrameNanos {}
        runCatching { first.requestFocus() }
    }
}

/** What every roll on Home is drawn with: the model, its covers and taps, the open's wait, its menu and access. */
@Stable
private class Parts(
    val m: RollModel,
    val covers: Covers,
    val resume: (String, From) -> Unit,
    val wait: Wait?,
    val stop: () -> Unit,
    val hold: RollHold,
    val acts: RollActs,
    val allow: (String?) -> Unit,
    val carded: Boolean,
    val first: FocusRequester,
)

/** The status bar over the space in sight: bare at rest, on the ground with a fade under it once that space has scrolled. */
@Composable
private fun HeadVeil(top: Dp, home: HomeState, across: Boolean, piled: Boolean) {
    // The ground comes with the thumb, over the first `headFade` of the scroll, never on a clock of its own; from one
    // space to the other it is the page's own share of each.
    val reach = with(LocalDensity.current) { DS.HomeStyle.headFade.toPx() }
    val ground by remember(home, across, piled, reach) {
        val scrolled = { grid: LazyGridState ->
            if (grid.firstVisibleItemIndex > 0) 1f else (grid.firstVisibleItemScrollOffset / reach.coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
        derivedStateOf {
            val photos = (home.pager.currentPage + home.pager.currentPageOffsetFraction).coerceIn(0f, 1f)
            val rolls = if (across || !piled || photos == 1f) 0f else scrolled(home.rolls)
            lerp(rolls, if (photos == 0f) 0f else scrolled(home.photos), photos)
        }
    }
    val s = DS.HomeStyle
    Box(
        Modifier.fillMaxWidth().height(top + s.headFade).drawBehind {
            if (ground == 0f) return@drawBehind
            val solid = top.toPx()
            drawRect(DS.Colour.ground, size = Size(size.width, solid), alpha = ground)
            val fall = Brush.verticalGradient(listOf(DS.Colour.ground, DS.Colour.ground.copy(alpha = 0f)), startY = solid, endY = solid + s.headFade.toPx())
            drawRect(fall, Offset(0f, solid), Size(size.width, s.headFade.toPx()), alpha = ground)
        },
    )
}

/** What happened at the foot, over the key: a folder that held no roll, or a roll or photos taken off with their undo. */
@Composable
private fun Notices(m: RollModel, browse: (String) -> Unit) {
    val removed = m.removed
    val out = m.singles.leaving.size
    val slip = m.slip
    val gap = Modifier.padding(bottom = DS.Rhythm.float)
    when {
        removed != null -> NoticeCapsule(
            stringResource(R.string.removed_home), Icons.takeOff, stringResource(R.string.undo), { m.undoRemove() }, { m.keepRemoval() }, gap,
        )
        out > 0 -> NoticeCapsule(
            pluralStringResource(R.plurals.photos_removed, out, out), Icons.takeOff, stringResource(R.string.undo), { m.undoRemove() }, { m.keepRemoval() }, gap,
        )
        slip is Slip.Rolls -> NoticeCapsule(
            pluralStringResource(R.plurals.slip_rolls, slip.count, slip.count), Icons.folder, stringResource(R.string.slip_rolls_action),
            { m.slip = null; browse(slip.path) }, { m.slip = null }, gap,
        )
        slip is Slip.Nothing -> {
            val said = listOfNotNull(stringResource(R.string.slip_nothing, File(slip.path).name), found(slip.look)).joinToString(". ")
            NoticeCapsule(
                said, Icons.folder, stringResource(R.string.slip_nothing_action),
                { m.slip = null; browse(File(slip.path).parent ?: slip.path) }, { m.slip = null }, gap,
            )
        }
    }
}

/** What a folder of nothing readable holds, its commonest kinds counted; none when the look could not read it. */
@Composable
private fun found(look: Look): String? {
    if (!look.read) return null
    if (look.found.isEmpty()) return stringResource(R.string.slip_empty)
    val kinds = look.found.entries.mapIndexed { i, (kind, n) ->
        if (i == 0) pluralStringResource(R.plurals.slip_found_first, n, n, kind) else stringResource(R.string.slip_found_more, n, kind)
    }
    return stringResource(R.string.slip_found, kinds.joinToString(", "))
}

/** The opening thing tells a screen reader, politely, which roll opens. */
@Composable
private fun Modifier.told(opening: Opening): Modifier {
    val said = stringResource(R.string.opening_named, File(opening.path).name)
    return semantics {
        liveRegion = LiveRegionMode.Polite
        stateDescription = said
    }
}

/** What an opening roll is doing, in words: counted once the engine gives a count, a plain wait until then. */
@Composable
private fun reading(m: RollModel): String {
    val p = m.progress?.takeIf { it.total > 0u }
    return if (p == null) stringResource(R.string.prep_reading) else stringResource(R.string.reading_count, p.done.toInt(), p.total.toInt())
}

/**
 * The rolls on their shelf, the last opened first (`Shelf`): `told` and the access card lead them. A column as wide as one
 * pocket, whatever the window, for the one at the middle is the only one that stands.
 */
@Composable
private fun Rolls(rolls: List<String>, p: Parts, home: HomeState, padding: PaddingValues, told: (@Composable () -> Unit)?) {
    val state = home.rolls
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dir = LocalLayoutDirection.current
        val pane = maxWidth - padding.calculateStartPadding(dir) - padding.calculateEndPadding(dir)
        val cell = min(pane, PileStyle.mostCell)
        val inset = (pane - cell) / 2
        val density = LocalDensity.current
        val (high, top) = with(density) { constraints.maxHeight.toFloat() to padding.calculateTopPadding().toPx() }
        val leads = (if (told != null) 1 else 0) + (if (p.carded) 1 else 0)
        val shelf = remember(state, leads, rolls.size, high, top, cell, density) { Shelf(state, leads, rolls.size, high, top, with(density) { cell.toPx() }, density) }
        val fans = rememberFans(home, shelf)
        Turned(shelf, state)
        // A folder the key picked opens from the middle, wherever the shelf was.
        val asked = p.m.opening?.path
        LaunchedEffect(asked) { rolls.indexOf(asked).takeIf { it >= 0 && !shelf.stands(it) }?.let { state.scrollToItem(leads + it) } }
        val moves = settledAt(cell)
        PocketsAhead(p.m, rolls, state, cell, shelf)
        // What leads the rolls lies where the first one's prints would, and moves them all down.
        val lead = Modifier.offset { IntOffset(0, -shelf.above.roundToInt()) }
        LazyVerticalGrid(
            GridCells.Fixed(1),
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = with(density) {
                PaddingValues(
                    start = padding.calculateStartPadding(dir) + inset, end = padding.calculateEndPadding(dir) + inset,
                    top = shelf.first.toDp(), bottom = shelf.foot.toDp(),
                )
            },
            flingBehavior = rememberSettling(shelf),
        ) {
            if (told != null) item(key = "told") { Box(placed(moves).then(lead).withFoot()) { told() } }
            if (p.carded) item(key = "access") { Box(placed(moves).then(lead).withFoot()) { AccessCard(p.m.access, { p.allow(p.m.access.pending) }, had = true) } }
            itemsIndexed(rolls, key = { _, path -> path }) { i, path ->
                val near by remember(shelf, i) { derivedStateOf { shelf.near(i) } }
                val tiles = if (near) p.covers(path, printSide(cell, p.m.looks.of(path))) else emptyList()
                PocketCell(path, i, cell, tiles, twin(path, rolls), p, fans, placed(moves), near)
            }
        }
    }
}

/** A tick under the finger as each roll comes to the middle. */
@Composable
private fun Turned(shelf: Shelf, state: LazyGridState) {
    val haptics = LocalHaptics.current
    LaunchedEffect(shelf) {
        snapshotFlow { shelf.at().roundToInt() }.drop(1).collect { if (state.isScrollInProgress) haptics.tick() }
    }
}

/**
 * The pockets on the phone's side: one row scrolled across, each as wide as lets it stand in the room's height, the row
 * centred while it fits; `told` and the access card lead it. The finger slides the row there, never a fan's prints.
 */
@Composable
private fun RollsAcross(rolls: List<String>, p: Parts, home: HomeState, padding: PaddingValues, told: (@Composable () -> Unit)?) {
    val s = DS.HomeStyle
    val state = home.rolls
    val fans = rememberFans(home)
    // The row melts into the ground at an end while more lies past it.
    val back by fade(state.canScrollBackward)
    val ahead by fade(state.canScrollForward)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dir = LocalLayoutDirection.current
        val (start, end) = padding.calculateStartPadding(dir) to padding.calculateEndPadding(dir)
        val (top, bottom) = padding.calculateTopPadding() to padding.calculateBottomPadding()
        val pane = maxWidth - start - end
        val band = maxHeight - top - bottom
        val cell = s.acrossCell(band)
        val leads = (if (told != null) 1 else 0) + (if (p.carded) 1 else 0)
        val whole = cell * rolls.size + s.toldMax * leads + s.columnGap * (rolls.size + leads - 1)
        val inset = ((pane - whole) / 2).coerceAtLeast(DS.Space.none)
        val moves = settledAt(cell)
        PocketsAhead(p.m, rolls, state, cell)
        LazyHorizontalGrid(
            GridCells.Fixed(1),
            Modifier.fillMaxSize().fadeEnds(vertical = false, back, ahead, s.headFade),
            state = state,
            contentPadding = PaddingValues(start = start + inset, end = end + inset, top = top, bottom = bottom),
            horizontalArrangement = Arrangement.spacedBy(s.columnGap),
        ) {
            if (told != null) item(key = "told") { Box(placed(moves).withFoot().width(s.toldMax).fillMaxHeight(), contentAlignment = Alignment.Center) { told() } }
            if (p.carded) item(key = "access") {
                Box(placed(moves).withFoot().width(s.toldMax).fillMaxHeight(), contentAlignment = Alignment.Center) { AccessCard(p.m.access, { p.allow(p.m.access.pending) }, had = true) }
            }
            itemsIndexed(rolls, key = { _, path -> path }) { i, path ->
                Box(placed(moves).covers(p.hold, path).place(p.m, p.hold, path).width(cell).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    PocketCell(path, i, cell, p.covers(path, printSide(cell, p.m.looks.of(path))), twin(path, rolls), p, fans)
                }
            }
        }
    }
}

/** How many pixels wide a print of a pocket `cell` wide is drawn at its largest, lifted or behind its window: its picture is read no larger. */
@Composable
private fun printSide(cell: Dp, look: PocketLook): Int = LocalDensity.current.printSide(cell, look)

internal fun Density.printSide(cell: Dp, look: PocketLook): Int {
    val units = if (look.shape == PocketShape.WINDOW) PocketStyle.window.width else PocketStyle.printWide * (1f + PocketStyle.liftGrow)
    return (cell * (units / PocketStyle.wide)).roundToPx()
}

/** Roll `path`'s pile facts as its last visit kept them, read again each time a cover is written. */
@Composable
internal fun pileFacts(m: RollModel, path: String?): PileFacts? {
    return remember(m, path, m.covered) { path?.let { factsOf(m, it) } }
}

/** `pileFacts`, read once. */
internal fun factsOf(m: RollModel, path: String): PileFacts? = pileFactsOf(m.getApplication<Application>().getSharedPreferences("roll", Context.MODE_PRIVATE), path)

/** What a roll's pocket shows: its prints, the first on top, and its film. */
@Immutable
internal class PileShown(val prints: List<PilePrint>, val stock: String?, val film: Film?, val stockName: String?) {
    /** Whether the top print is a positive, what a tap flies from. */
    val positive get() = (prints.firstOrNull() as? PilePrint.Photo)?.negative == false
}

/**
 * Roll `path`'s prints: its kept tiles, each a negative where its frame is not prepared; with none, as many blank
 * prints as its depth, or dashed outlines for a ghost never seen.
 */
@Composable
internal fun pileShown(m: RollModel, path: String, tiles: List<ImageBitmap>, facts: PileFacts?): PileShown {
    val meta = m.meta(path)
    val gone = m.gone(path) != null
    val unprepared = promise(meta) == Promise.PREPARE
    val depth = meta?.count?.takeIf { it > 0 }?.let { pileDepth(it) } ?: PileStyle.unread
    val prints = when {
        tiles.isNotEmpty() -> tiles.take(PocketStyle.prints).mapIndexed { k, t -> PilePrint.Photo(t, facts?.negatives?.getOrNull(k) ?: unprepared) }
        gone -> List(depth) { PilePrint.Outline }
        else -> List(depth) { PilePrint.Blank }
    }
    val named = remember(facts?.stock) { facts?.stock?.let { m.getApplication<Application>().getSharedPreferences("roll", Context.MODE_PRIVATE).getString("stockName:$it", null) } }
    return PileShown(prints, facts?.stock, facts?.film, facts?.stockName ?: named)
}

/** The day of a roll's last visit: today, yesterday, else its date, with its year when not this one; none if unknown. */
@Composable
private fun visit(at: Long?): String? {
    at ?: return null
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val now = Instant.ofEpochMilli(LocalWall.current()).atZone(zone).toLocalDate()
    val then = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    return when (then) {
        now -> stringResource(R.string.roll_day_today)
        now.minusDays(1) -> stringResource(R.string.roll_day_yesterday)
        else -> day(at, remember(locale, then.year == now.year) { DateFormat.getBestDateTimePattern(locale, if (then.year == now.year) "dMMM" else "dMMMy") }, locale)
    }
}

/**
 * A roll's state, said to a screen reader alone (r29): why a ghost is out of reach, else its state and its last visit's
 * day, an export in place of both; read-only appended.
 */
@Composable
private fun greyLine(m: RollModel, path: String, meta: Meta?, facts: PileFacts?, gone: Presence?): String {
    if (gone != null) return goneWords(gone)
    val words = LocalContext.current.resources
    val day = visit(facts?.seenAt)
    val export = exported(m, path)
    val joined = { first: String -> if (day == null) first else words.getString(R.string.roll_said, first, day) }
    // The roll preparing behind Home says how far it is, live, in place of its state.
    val running = m.prepRunning && path == m.folder
    // Only the roll preparing reads the progress, so its ticks recompose no other pocket.
    val p = if (running) m.progress else null
    val total = p?.total?.toInt()?.takeIf { it > 0 } ?: meta?.count ?: 0
    val line = if (running) words.getString(R.string.roll_preparing, maxOf(m.measured.size, p?.done?.toInt() ?: 0).coerceAtMost(total), total) else when (promise(meta)) {
        Promise.PREPARE -> joined(words.getQuantityString(R.plurals.roll_prepare_count, meta!!.count, meta.count))
        Promise.PARTIAL -> joined(words.getString(R.string.roll_ready, meta!!.ready, meta.count))
        Promise.AT -> export ?: joined(words.getString(R.string.roll_at, meta!!.pos ?: 0, meta.count))
        Promise.COUNT -> export ?: joined(words.getQuantityString(R.plurals.roll_ready_all, meta!!.count, meta.count))
        Promise.OPEN -> day.orEmpty()
    }
    return if (line.isNotEmpty() && m.locked(path)) words.getString(R.string.roll_meta_readonly, line) else line
}

/**
 * One roll, the `i`th (owner, 2026-12-22): its lab's pocket `wide` across, its prints fanned out of it, its name and its
 * count on its front beside its canister, its fan breathing while it waits to open. On
 * the shelf it is its spine alone until it is `near` enough to stand, and a finger leafs through its prints. One node to a screen reader, its menu's rows its actions; where it lies is said when another has its name.
 */
@Composable
private fun PocketCell(path: String, i: Int, wide: Dp, tiles: List<ImageBitmap>, twin: String?, p: Parts, fans: Fans, modifier: Modifier = Modifier, near: Boolean = true) {
    val m = p.m
    val shelf = fans.shelf
    // On the shelf the one standing alone opens, and gives its prints to the finger.
    val stands by remember(shelf, i) { derivedStateOf { shelf?.stands(i) ?: true } }
    val gone = m.gone(path)
    val meta = m.meta(path)
    val facts = pileFacts(m, path)
    val shown = pileShown(m, path, tiles, facts)
    val pocket = rollPocket(m, path, wide)
    val (look, name, count, film, sticker) = pocket
    // A visited roll's prints and its canister come off the main thread: its pocket fades in on them, never on blanks
    // first, unless they are not there within a wait's grace.
    var graced by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) { delay(DS.Motion.waitMs); graced = true }
    // Once come it stays, whatever it is asked for as it nears the middle.
    val kept = remember(path) { booleanArrayOf(false) }
    if (graced || (film == null || sticker != null) && (!near || tiles.isNotEmpty() || facts == null)) kept[0] = true
    val come by fade(kept[0])
    val wait = p.wait?.takeIf { it.opening.path == path }
    val line = greyLine(m, path, meta, facts, gone)
    val opening = if (wait != null && wait.phase >= WaitPhase.WORDS) reading(m) else null
    val dim = ghostDim(gone)
    val said = opening ?: line
    val described = buildList {
        add(if (shown.stockName != null) stringResource(R.string.a11y_pile, name, shown.stockName, said) else stringResource(R.string.a11y_pile_no_stock, name, said))
        if (twin != null) add(stringResource(R.string.roll_twin, twin))
        if (gone != null) add(stringResource(R.string.roll_ghost_hint))
    }.joinToString(", ")
    val last = if (i == 0) stringResource(R.string.a11y_opened_last) else null
    val opens = stringResource(
        when {
            !stands -> R.string.roll_stand
            gone != null -> R.string.find_it
            promise(meta) == Promise.PREPARE -> R.string.roll_prepare_action
            else -> R.string.roll_open
        },
    )
    val progress = if (wait?.shown == true) m.progress?.takeIf { it.total > 0u } else null
    val density = LocalDensity.current
    val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // A roll that opens on its grid leaves with its pocket; one still to prepare waits where it lies.
    val opensGrid = gone == null && promise(meta) != Promise.PREPARE
    val face: () -> Pair<PocketFace, Rect>? = {
        at[0]?.takeIf { it.isAttached }?.let {
            PocketFace(pocket.recipe(it.size.width, density.fontScale), shown.prints, sticker, fans.open(path, i), fans.tilt(i)) to it.wholeInRoot()
        }
    }
    StandsOnHome(path, face)
    val scope = rememberCoroutineScope()
    val reduced = reducedMotion()
    val rises = if (stands || shelf == null) null else ({ scope.launch { shelf.bring(i, reduced) }; Unit })
    // Its place on the shelf, then what of it a finger touches there.
    val room = if (shelf == null) Modifier.arrivalParts(path) else with(shelf) { Modifier.stood(i).place(m, p.hold, path).arrivalParts(path).touched(i).covers(p.hold, path) }
    Box(
        modifier.fillMaxWidth()
            .then(room)
            .then(if (i == 0) Modifier.focusRequester(p.first) else Modifier)
            .pressable(m, p, path, gone, opens, rises) { if (opensGrid) face() else null }
            .clearAndSetSemantics {
                contentDescription = described
                role = Role.Button
                if (last != null) stateDescription = last
                if (wait?.shown == true && progress != null) progressBarRangeInfo = ProgressBarRangeInfo(progress.done.toFloat(), 0f..progress.total.toFloat())
            }
            .then(if (wait?.shown == true) Modifier.told(wait.opening) else Modifier),
    ) {
        val leafing = remember { Leafing() }
        val lifts = lifts(leafing, shown.prints.size)
        val seen = entrance(fans, path, i)
        val breath = breathing(wait?.shown == true)
        val overture = LocalOverture.current
        val perches = LocalPerches.current
        // Prepare takes the pocket from here: this one is out of sight while it does.
        val lent = m.step == Step.FILM && m.folder == path && m.filmFrom != null && perches.taken == path && !reducedMotion()
        Box((if (shelf == null) Modifier else with(shelf) { Modifier.footed(i) }).onGloballyPositioned { at[0] = it; if (!opensGrid) perches.at[path] = Perch(it.wholeInRoot(), fans.tilt(i)) }.graphicsLayer { alpha = if (lent) 0f else 1f }) {
            Box(Modifier.risen(path)) {
                Pocket(
                    shown.prints, name, count, sticker,
                    Modifier.leafed(leafing, shown.prints.size, look.shape, shelf != null && stands && gone == null && tiles.isNotEmpty() && m.opening == null),
                    look = look,
                    film = film,
                    // Its colours come with its canister: none is made in plain ones while that is on its way.
                    waits = if (film != null && sticker == null) DS.Motion.waitMs.toInt() else 0,
                    key = if (gone == null && shown.positive) flightKey(path) else null,
                    open = { fans.open(path, i) * seen.value * breath.value * (overture?.fan(path) ?: 1f) },
                    tilt = { fans.tilt(i).let { overture?.tilt(path, it) ?: it } },
                    sway = { fans.sway },
                    lift = { lifts[it].value },
                    seat = { if (overture?.stuck(path) == false) 0f else seen.value },
                    away = { overture?.away(path, look.shape) ?: 0f },
                    shelved = shelf != null,
                    near = near,
                    seen = { dim * come },
                )
                // Its reason lies in the pocket's own corner, over its name.
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().aspectRatio(PocketStyle.wide / look.shape.front).graphicsLayer { alpha = if (shelf == null) 1f else fans.open(path, i) }) { GhostDisc(gone) }
            }
        }
    }
}

/** Where a roll lies, by its last folders, when another roll has its name; none when its name is its own. */
private fun twin(path: String, rolls: List<String>): String? {
    val name = File(path).name
    if (rolls.count { File(it).name == name } < 2) return null
    return generateSequence(File(path).parentFile) { it.parentFile }.take(DS.HomeStyle.twinDepth).map { it.name }.filter { it.isNotEmpty() }
        .toList().reversed().joinToString(File.separator)
}

/** Why a ghost is out of reach, in its own words. */
@Composable
private fun goneWords(gone: Presence): String = stringResource(if (gone == Presence.CARD_OUT) R.string.roll_card_out else R.string.roll_moved)

/**
 * A pocket as a key: it gives a hair under the finger on the press spring and stays so while its roll opens; held a
 * moment, it is lifted with its menu, whose rows a screen reader also finds. A ghost asks where it went instead; one
 * lying on the shelf `rises` first.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.pressable(m: RollModel, p: Parts, path: String, gone: Presence?, opens: String, rises: (() -> Unit)?, face: () -> Pair<PocketFace, Rect>?): Modifier {
    val arrival = LocalArrival.current
    val shop = LocalWorkshop.current
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val mine = p.wait?.opening?.path == path
    val lifted = p.hold.menu == path
    val depth by pressDepth((down || mine) && !lifted)
    val lift by animatePress(lifted)
    val rows = rollRows(m, path, gone != null, p.acts)
    val haptics = LocalHaptics.current
    val options = stringResource(R.string.roll_options)
    return graphicsLayer {
        val scale = 1f + (DS.HomeStyle.pressed - 1f) * depth + lift * (RollStyle.lift - 1f)
        scaleX = scale
        scaleY = scale
        translationY = lift * RollStyle.liftY.toPx()
    }
        .semantics { customActions = rows.map { row -> CustomAccessibilityAction(row.label) { row.act(); true } } }
        .combinedClickable(
            touch, null, enabled = m.opening == null && arrival?.active != true, onClickLabel = opens, onLongClickLabel = options,
            onLongClick = {
                haptics.tick()
                p.hold.lift(path)
            },
        ) {
            if (rises != null) return@combinedClickable rises()
            shop?.drop()
            if (m.access.phase == Phase.GRANTED) face()?.let { (face, box) -> arrival?.begin(path, face, box) }
            p.hold.tap(m, path) { p.resume(it, From.CARD) }
        }
}

/** No roll yet: a pocket of the colour negative with two blank prints and no name, and the question of a phone without scans. */
@Composable
private fun NoRoll(p: Parts, padding: PaddingValues) = Empty(
    p, padding, stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_line),
    picture = { short ->
        val wide = if (short) DS.HomeStyle.emptyPocketShort else DS.HomeStyle.emptyPocket
        val pocket = noRollPocket(wide)
        val prints = List(2) { PilePrint.Blank }
        val overture = LocalOverture.current
        val density = LocalDensity.current
        val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
        StandsOnHome(NO_ROLL) {
            at[0]?.takeIf { it.isAttached }?.let { PocketFace(pocket.recipe(it.size.width, density.fontScale), prints, pocket.sticker, 1f, Tilt()) to it.wholeInRoot() }
        }
        Box(Modifier.width(wide).onGloballyPositioned { at[0] = it }) {
            Pocket(
                prints, pocket.name, pocket.count, pocket.sticker, Modifier.risen(NO_ROLL),
                look = pocket.look,
                open = { overture?.fan(NO_ROLL) ?: 1f },
                tilt = { Tilt().let { overture?.tilt(NO_ROLL, it) ?: it } },
                seat = { if (overture?.stuck(NO_ROLL) == false) 0f else 1f },
                away = { overture?.away(NO_ROLL, pocket.look.shape) ?: 0f },
            )
        }
    },
) { NoScans(p.m.slip != null) }

/** What the pocket of a Home with no roll goes by among those that stand there. */
private const val NO_ROLL = ""

/** No single photo yet: a few prints, blank. */
@Composable
private fun NoPhoto(p: Parts, padding: PaddingValues) = Empty(
    p, padding, stringResource(R.string.photos_empty_title), stringResource(R.string.photos_empty_line), picture = { short -> BlankPrints(if (short) DS.HomeStyle.emptyPocketShort else DS.HomeStyle.emptyPocket) },
)

/** A space that holds nothing: its `picture`, one Headline, one grey line and what `more` adds; centred in what is left. */
@Composable
private fun Empty(p: Parts, padding: PaddingValues, title: String, line: String, picture: @Composable (short: Boolean) -> Unit, more: @Composable () -> Unit = {}) {
    val s = DS.HomeStyle
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        val short = room < s.shortBelow
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = room).padding(padding).padding(horizontal = DS.Space.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Refused, the same screen says why and holds the one key on: its picture stays.
            Box(Modifier.clearAndSetSemantics {}) { picture(short) }
            Spacer(Modifier.height(s.stillGap))
            // On the phone's side the words run wide, so the key stays in sight.
            Column(Modifier.withFoot().widthIn(max = if (short) s.toldMax else s.emptyWords), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(DS.Rhythm.label)) {
                Label(if (p.carded) stringResource(R.string.access_refused_title) else title, role = TextRole.HEADLINE, centred = true, wrap = true)
                Label(if (p.carded) stringResource(R.string.step_allow_note) else line, tone = Tone.INK2, centred = true, wrap = true)
                if (p.carded) {
                    Button(stringResource(R.string.open_settings), Modifier.padding(top = DS.Space.s), kind = ButtonKind.ACCENT) { p.allow(p.m.access.pending) }
                    AccessHint(p.m.access.listed, centred = true)
                } else more()
            }
        }
    }
}

/** "No scans on this phone?" as a quiet key, its answer unfolding in place under it and folding again. */
@Composable
private fun NoScans(told: Boolean) {
    var open by rememberSaveable { mutableStateOf(told) }
    val state = stringResource(if (open) R.string.fold_shown else R.string.fold_hidden)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val turn by animateChrome(if (open) 90f else 0f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextKey(stringResource(R.string.empty_no_scans), Modifier.semantics { stateDescription = state }) { open = !open }
            Icon(Icons.chevronRight, Modifier.size(DS.Touch.chevron).rotate(turn).clearAndSetSemantics {})
        }
        Fold(open) {
            Label(stringResource(R.string.empty_no_scans_how), tone = Tone.INK2, centred = true, wrap = true)
        }
    }
}

/**
 * Access said when it is needed (direction §3.3): a sheet over a scrim, its title, one grey line, the name of the
 * system's switch, and "Ouvrir les réglages" pinned at its foot; Back, the close disc or a tap beside it set it aside.
 */
@Composable
private fun BoxScope.AccessSheet(state: AccessState, allow: () -> Unit, later: () -> Unit) {
    val shown = state.lost != null
    // A roll or photo tapped means access was had and taken back; a pick, that it was never given. Kept as it sinks.
    var had by remember { mutableStateOf(false) }
    if (shown) had = state.lost != PICK && state.lost != PICK_PHOTOS
    BackHandler(shown) { later() }
    Appear(shown, Modifier.matchParentSize()) {
        Box(Modifier.fillMaxSize().background(DS.Colour.scrim).clickable(remember { MutableInteractionSource() }, null) { later() })
    }
    val foot = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val lift = with(LocalDensity.current) { DS.Space.xxl.roundToPx() }
    Rise(shown, Modifier.align(Alignment.BottomCenter).fillMaxWidth(), from = lift) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { Sheet(
            stringResource(if (had) R.string.access_lost_title else R.string.step_allow),
            Modifier.widthIn(max = DS.DialogStyle.width).padding(start = DS.Rhythm.float, end = DS.Rhythm.float, bottom = foot + DS.Rhythm.float)
                .clickable(remember { MutableInteractionSource() }, null) {},
            kind = SheetKind.FLOATING,
            closed = later,
            foot = { Button(stringResource(R.string.open_settings), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { allow() } },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(DS.Rhythm.content)) {
                Label(stringResource(if (had) R.string.access_refused else R.string.step_allow_note), tone = Tone.INK2, wrap = true)
                AccessHint(state.listed)
            }
        } }
    }
}

/** Roll `path`'s last export, as its last visit left it: the day, or the photos changed since; none if never exported. */
@Composable
private fun exported(m: RollModel, path: String): String? {
    val record = remember(path, m.covered) { m.exportedRecord(path) } ?: return null
    val locale = LocalConfiguration.current.locales[0]
    val words = LocalContext.current.resources
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "dMMM") }
    val day = { at: Long -> day(at, pattern, locale) }
    val on = { d: String -> words.getString(R.string.exported_on, d) }
    return exportedSaid(record.first, record.second, day, on) { words.getQuantityString(R.plurals.exported_changed_since, it, it) }
}
