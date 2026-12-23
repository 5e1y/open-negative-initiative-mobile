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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import fr.courtillon.onimobile.ds.Popover
import fr.courtillon.onimobile.ds.PopoverRow
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.ds.wholeInRoot
import fr.courtillon.onimobile.ds.breathing
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.Step
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.animatePress
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.Dock
import fr.courtillon.onimobile.ds.Flight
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
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.steadyTop
import fr.courtillon.onimobile.ds.Rise
import fr.courtillon.onimobile.ds.RollStyle
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.cutout
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.placed
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.rememberDockState
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.takeOff
import fr.courtillon.onimobile.ds.gallery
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
import fr.courtillon.onimobile.roll.dismissed
import fr.courtillon.onimobile.roll.lost
import fr.courtillon.onimobile.roll.pileDepth
import fr.courtillon.onimobile.roll.pileFactsOf
import fr.courtillon.onimobile.roll.promise
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay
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
    pick: () -> Unit,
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
    gallery: () -> Unit = {},
    files: () -> Unit = {},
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
    // Either key asks what to open in a menu grown from it: the system's pickers each take a photo or a folder, never both.
    val (rollAt, photosAt) = remember { KeyAt() to KeyAt() }
    val key: () -> Unit = gated(PICK, rolls.isNotEmpty(), home.rolls) { home.choosing = true }
    val photos: () -> Unit = gated(PICK_PHOTOS, m.singles.shown.isNotEmpty(), home.photos) { home.choosing = true }
    // A question, a menu or the access card holds the screen's one blue while it is up.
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
            HomeFoot(m, home, HomeKeys(key, photos, stop, wait?.stoppable == true, neutral), rollAt, photosAt)
        }
        val close = { home.choosing = false }
        val whole = home.space == Space.ROLLS
        Popover(home.choosing, stringResource(if (whole) R.string.key_open else R.string.add_photos), close, anchor = { (if (whole) rollAt else photosAt).rect }) {
            PopoverRow(stringResource(R.string.photos_gallery), Icons.gallery) { close(); gallery() }
            PopoverRow(stringResource(R.string.photos_files), Icons.folder) { close(); files() }
            if (whole) PopoverRow(stringResource(R.string.roll_folder), Icons.roll) { close(); pick() }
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
 * The grid: `told` and the access card first, then every roll as one equal pocket in its order, the last opened first;
 * as many columns as cells of `PileStyle.mostCell` fit, one at least.
 */
@Composable
private fun Rolls(rolls: List<String>, p: Parts, home: HomeState, padding: PaddingValues, told: (@Composable () -> Unit)?) {
    val s = DS.HomeStyle
    val state = home.rolls
    val fans = rememberFans(home, across = false)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dir = LocalLayoutDirection.current
        val pane = maxWidth - padding.calculateStartPadding(dir) - padding.calculateEndPadding(dir)
        val columns = s.columns(pane)
        val cell = min((pane - s.columnGap * (columns - 1)) / columns, PileStyle.mostCell)
        // The pockets sit centred across at their cell's width; a told line or card keeps the full width.
        val used = if (told != null || p.carded) columns else rolls.size.coerceIn(1, columns)
        val inset = ((pane - cell * used - s.columnGap * (used - 1)) / 2).coerceAtLeast(DS.Space.none)
        val laid = PaddingValues(
            start = padding.calculateStartPadding(dir) + inset, end = padding.calculateEndPadding(dir) + inset,
            top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding(),
        )
        val moves = settledAt(cell)
        PocketsAhead(p.m, rolls, state, cell)
        LazyVerticalGrid(
            GridCells.Fixed(used),
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = laid,
            horizontalArrangement = Arrangement.spacedBy(s.columnGap),
            // The rolls start at the top, however few (r29).
            verticalArrangement = Arrangement.spacedBy(s.rowGap),
        ) {
            if (told != null) item(key = "told", span = { GridItemSpan(maxLineSpan) }) { Box(placed(moves).withFoot()) { told() } }
            if (p.carded) item(key = "access", span = { GridItemSpan(maxLineSpan) }) {
                Box(placed(moves).withFoot()) { AccessCard(p.m.access, { p.allow(p.m.access.pending) }, had = true) }
            }
            itemsIndexed(rolls, key = { _, path -> path }) { i, path ->
                Box(placed(moves).place(p.m, p.hold, path)) { PocketCell(path, i, cell, p.covers(path, printSide(cell, p.m.looks.of(path))), twin(path, rolls), p, fans, leafs = true) }
            }
        }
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
    val fans = rememberFans(home, across = true)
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
                Box(placed(moves).place(p.m, p.hold, path).width(cell).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    PocketCell(path, i, cell, p.covers(path, printSide(cell, p.m.looks.of(path))), twin(path, rolls), p, fans, leafs = false)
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
 * count on its front beside its canister, its fan breathing while it waits to open. A finger `leafs` through
 * its prints. One node to a screen reader, its menu's rows its actions; where it lies is said when another has its name.
 */
@Composable
private fun PocketCell(path: String, i: Int, wide: Dp, tiles: List<ImageBitmap>, twin: String?, p: Parts, fans: Fans, leafs: Boolean) {
    val m = p.m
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
    val come by fade(graced || (film == null || sticker != null) && (tiles.isNotEmpty() || facts == null))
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
            PocketFace(pocket.recipe(it.size.width, density.fontScale), shown.prints, sticker, fans.open(path), fans.tilt(path)) to it.wholeInRoot()
        }
    }
    StandsOnHome(path, face)
    Column(
        Modifier.fillMaxWidth()
            .then(if (i == 0) Modifier.focusRequester(p.first) else Modifier)
            .arrivalParts(path)
            .pressable(m, p, path, gone, opens) { if (opensGrid) face() else null }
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
        Box(Modifier.onGloballyPositioned { at[0] = it; if (!opensGrid) perches.at[path] = it.wholeInRoot() }.graphicsLayer { alpha = if (lent) 0f else 1f }) {
            Box(Modifier.risen(path)) {
                Pocket(
                    shown.prints, name, count, sticker,
                    Modifier.leafed(leafing, shown.prints.size, look.shape, leafs && gone == null && tiles.isNotEmpty() && m.opening == null)
                        .graphicsLayer { alpha = dim * come },
                    look = look,
                    film = film,
                    // Its colours come with its canister: none is made in plain ones while that is on its way.
                    waits = if (film != null && sticker == null) DS.Motion.waitMs.toInt() else 0,
                    key = if (gone == null && shown.positive) flightKey(path) else null,
                    open = { fans.open(path) * seen.value * breath.value * (overture?.fan(path) ?: 1f) },
                    tilt = { fans.tilt(path).let { overture?.tilt(path, it) ?: it } },
                    sway = { fans.sway },
                    lift = { lifts[it].value },
                    seat = { if (overture?.stuck(path) == false) 0f else seen.value },
                    away = { overture?.away(path, look.shape) ?: 0f },
                )
                // Its reason lies in the pocket's own corner, over its name.
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().aspectRatio(PocketStyle.wide / look.shape.front)) { GhostDisc(gone) }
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
 * moment, it is lifted with its menu, whose rows a screen reader also finds. A ghost asks where it went instead.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.pressable(m: RollModel, p: Parts, path: String, gone: Presence?, opens: String, face: () -> Pair<PocketFace, Rect>?): Modifier {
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

/** No single photo yet: the grid's own tiles, blank. */
@Composable
private fun NoPhoto(p: Parts, padding: PaddingValues) = Empty(
    p, padding, stringResource(R.string.photos_empty_title), stringResource(R.string.photos_empty_line), picture = { short -> BlankTiles(short) },
)

/** A space that holds nothing: its `picture`, one Headline, one grey line and what `more` adds; centred in what is left. */
@Composable
private fun Empty(p: Parts, padding: PaddingValues, title: String, line: String, picture: @Composable (short: Boolean) -> Unit, more: @Composable () -> Unit = {}) {
    val s = DS.HomeStyle
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = room).padding(padding).padding(horizontal = DS.Space.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Refused, the card says why in the words' place and holds the screen's blue.
            if (p.carded) AccessCard(p.m.access, { p.allow(p.m.access.pending) }, Modifier.withFoot().widthIn(max = s.emptyWords))
            else {
                Box(Modifier.clearAndSetSemantics {}) { picture(room < s.shortBelow) }
                Spacer(Modifier.height(s.stillGap))
                Column(Modifier.withFoot().widthIn(max = s.emptyWords), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(DS.Rhythm.label)) {
                    Label(title, role = TextRole.HEADLINE, centred = true, wrap = true)
                    Label(line, tone = Tone.INK2, centred = true, wrap = true)
                    more()
                }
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
 * Access said when it is needed (direction §3.3): a sheet over a scrim, its title, one grey line, the system's switch
 * drawn, and "Ouvrir les réglages" pinned at its foot; Back, the close disc or a tap beside it set it aside.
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
                AccessPicture(state.listed, allow)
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
