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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import fr.courtillon.onimobile.ds.Popover
import fr.courtillon.onimobile.ds.PopoverRow
import androidx.compose.ui.layout.findRootCoordinates
import kotlin.math.roundToInt
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.drawnBottom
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.Corners
import fr.courtillon.onimobile.ds.CoverLook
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
import fr.courtillon.onimobile.ds.Mark
import fr.courtillon.onimobile.ds.NoticeCapsule
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.steadyTop
import fr.courtillon.onimobile.ds.PrintLook
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Rise
import fr.courtillon.onimobile.ds.RollStyle
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.animateArrival
import fr.courtillon.onimobile.ds.cutout
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.flightCover
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.flightSource
import fr.courtillon.onimobile.ds.flightUnder
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.noticeFloor
import fr.courtillon.onimobile.ds.placed
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.rememberDockState
import fr.courtillon.onimobile.ds.settleSize
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.sideBySide
import fr.courtillon.onimobile.ds.takeOff
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.Ended
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.Look
import fr.courtillon.onimobile.roll.Meta
import fr.courtillon.onimobile.roll.Opening
import fr.courtillon.onimobile.roll.PICK
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.roll.PileFacts
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.roll.Promise
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Slip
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
 * Home (direction §3.3, home.md): the Mark, every roll as an equal pile of its prints under its film's canister, the
 * last opened first, the open pill at the foot; on its side the same, past the cutout.
 * Access missing rises as a sheet, refused as a card.
 */
@Composable
fun HomeScreen(
    m: RollModel,
    pick: () -> Unit,
    resume: (String, From) -> Unit,
    grid: LazyGridState = rememberLazyGridState(),
    covers: Covers = { path, least -> cover(m, path, least) },
    waits: Waits = remember { Waits() },
    browse: (String) -> Unit = {},
    allow: (String?) -> Unit = {},
    details: () -> Unit = {},
    held: Boolean = false,
    acts: RollActs = RollActs(),
    menu: String? = null,
    gone: String? = null,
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
    // A roll whose folder is gone, moved or its card out, stays in its place as a ghost; looked at each time the app comes back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { m.look() }
    val kept = listed(m)
    // A folder the pill picked that Home does not hold yet opens as the first pile.
    val picked = m.opening?.path?.takeIf { it !in kept }
    val rolls = if (picked != null) listOf(picked) + kept else kept
    val access = m.access
    // Refused, one ask at a time: the sheet while it is up, else the card.
    val carded = access.phase == Phase.REFUSED && access.lost == null
    val scope = rememberCoroutineScope()
    // Without access the key first says why, in the sheet; refused among rolls, it brings the card into view.
    val key: () -> Unit = when {
        carded && rolls.isNotEmpty() -> { { scope.launch { grid.settleTo(0) } } }
        access.phase != Phase.GRANTED -> { { m.access = lost(access, PICK) } }
        else -> pick
    }
    // Single photos come from the gallery or the files, asked in a menu grown from their key.
    var choosing by remember { mutableStateOf(false) }
    val photosAt = remember { KeyAt() }
    val photos: () -> Unit = if (access.phase == Phase.GRANTED && !carded) { { choosing = true } } else key
    // A question, a menu or the access card holds the screen's one blue while it is up.
    val neutral = held || hold.sheet != null || hold.menu != null || access.lost != null || carded
    val told = m.ended?.takeIf { m.roll == null && !m.busy }
    val toldLine = told?.let { t -> @Composable { ToldLine(t, { (t as? Ended.Prepare)?.let { m.prepareAgain(it.path) } }, details) } }
    val first = remember { FocusRequester() }
    Returned(grid, first, rolls.isNotEmpty())
    // One instance while its inputs hold, so no pile recomposes for a Home recomposition alone.
    val parts = remember(m, covers, resume, wait, stop, hold, acts, allow, carded, first) { Parts(m, covers, resume, wait, stop, hold, acts, allow, carded, first) }
    // The status bar's room kept while it comes back from a roll on the phone's side, so nothing jumps under it.
    val top = steadyTop()
    val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val side = gutter()
    val s = DS.HomeStyle
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val across = maxWidth > maxHeight
        // Upright or on its side one start edge: the Mark over the grid at the gutter, the open pill centred at the foot.
        Box(Modifier.fillMaxSize()) {
            val dir = LocalLayoutDirection.current
            val cut = cutout().asPaddingValues()
            val (start, end) = cut.calculateStartPadding(dir) to cut.calculateEndPadding(dir)
            val dock = rememberDockState()
            val pad = PaddingValues(start = side + start, end = side + end, top = top + s.head + DS.Space.s, bottom = dock.reserve)
            // On its side the piles lie in one row across, as tall as the room between the Mark and the key (r33).
            if (rolls.isEmpty()) Empty(parts, PaddingValues(start = side + start, end = side + end, top = top + s.head, bottom = dock.reserve))
            else if (across) RollsAcross(rolls, parts, grid, pad, toldLine) else Rolls(rolls, parts, grid, pad, toldLine)
            HeadBar(top, start, if (rolls.isEmpty() || across) null else grid)
            Dock(dock) { Foot(m, key, neutral, wait, stop, browse, photos, photosAt) }
        }
        val close = { choosing = false }
        Popover(choosing, stringResource(R.string.photos_from), close, anchor = { photosAt.rect }) {
            PopoverRow(stringResource(R.string.photos_gallery)) { close(); gallery() }
            PopoverRow(stringResource(R.string.photos_files), Icons.folder) { close(); files() }
        }
        AccessSheet(access, { allow(access.lost) }) { m.access = dismissed(m.access) }
        RollLayers(m, hold, acts)
    }
}

/**
 * Back from the editor (home.md §8.3): as the print flies home the grid jumps to its first roll, so the pile it lands
 * on is laid; once it has landed, or at once with no flight, focus is on that roll.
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

/** The Mark in its row, centred (r29). */
@Composable
private fun Head(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(DS.HomeStyle.head), contentAlignment = Alignment.Center) { Mark() }
}

/** The Mark's row over the grid upright: bare at rest, on the ground with a fade under it once the grid has scrolled. */
@Composable
private fun HeadBar(top: Dp, start: Dp, grid: LazyGridState?) {
    // The ground comes with the thumb, over the first `headFade` of the scroll, never on a clock of its own.
    val reach = with(LocalDensity.current) { DS.HomeStyle.headFade.toPx() }
    val ground by remember(grid, reach) {
        derivedStateOf {
            when {
                grid == null -> 0f
                grid.firstVisibleItemIndex > 0 -> 1f
                else -> (grid.firstVisibleItemScrollOffset / reach.coerceAtLeast(1f)).coerceIn(0f, 1f)
            }
        }
    }
    val s = DS.HomeStyle
    Box(
        Modifier.fillMaxWidth().drawBehind {
            if (ground == 0f) return@drawBehind
            val solid = (top + s.head).toPx()
            drawRect(DS.Colour.ground, size = Size(size.width, solid), alpha = ground)
            val fall = Brush.verticalGradient(listOf(DS.Colour.ground, DS.Colour.ground.copy(alpha = 0f)), startY = solid, endY = solid + s.headFade.toPx())
            drawRect(fall, Offset(0f, solid), Size(size.width, s.headFade.toPx()), alpha = ground)
        }.padding(start = gutter() + start, end = gutter(), top = top),
    ) { Head() }
}

/**
 * The foot upright: the last open's slip or a roll taken off, said over the key; the key, and the Cancel of an open
 * beside it on one row, the pair as wide as its parts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.Foot(m: RollModel, key: () -> Unit, neutral: Boolean, wait: Wait?, stop: () -> Unit, browse: (String) -> Unit, photos: () -> Unit, photosAt: KeyAt) {
    Notices(m, browse)
    // The two ways in side by side, a roll or photos one by one, stacked centred where they do not fit (owner, 2026-12-20).
    FlowRow(
        Modifier.settleSize(),
        horizontalArrangement = Arrangement.spacedBy(DS.HomeStyle.stopGap, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(DS.HomeStyle.stopGap),
    ) {
        OpenKey(m, key, neutral)
        PhotosKey(m, photos, Modifier.onGloballyPositioned { photosAt.rect = it.boundsInWindow() })
        StopKey(wait?.stoppable == true, stop)
    }
}

/**
 * The one key that opens a roll: the screen's one blue, a plain keycap while a question holds it or a roll opens; the
 * opening pile carries the open's words and bar.
 */
@Composable
private fun OpenKey(m: RollModel, pick: () -> Unit, neutral: Boolean) {
    Button(
        stringResource(R.string.open_roll),
        Modifier.noticeFloor(DS.NoticeStyle.aboveKey),
        icon = Icons.plusBold,
        // While a roll opens the key steps back to a plain keycap: the Cancel beside it is the act on offer.
        kind = if (neutral || m.opening != null) ButtonKind.NEUTRAL else ButtonKind.ACCENT,
        size = ButtonSize.DOCK,
    ) { if (m.opening == null) pick() }
}

/** Photos opened one by one, from the gallery or the files: a plain keycap beside the roll's blue key. */
@Composable
private fun PhotosKey(m: RollModel, pick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        stringResource(R.string.open_photos),
        modifier,
        kind = ButtonKind.NEUTRAL,
        size = ButtonSize.DOCK,
    ) { if (m.opening == null) pick() }
}

/** The Stop of an open under way: a neutral keycap, never the accent, fading in once the wait has lasted a second. */
@Composable
private fun StopKey(shown: Boolean, stop: () -> Unit, modifier: Modifier = Modifier) {
    if (!shown) return
    Appear(true, modifier) { Button(stringResource(R.string.stop_reading), kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL) { stop() } }
}

/** What happened at the foot, over the key: a folder that held no roll, or a roll taken off with its undo. */
@Composable
private fun Notices(m: RollModel, browse: (String) -> Unit) {
    val removed = m.removed
    val slip = m.slip
    val gap = Modifier.padding(bottom = DS.Rhythm.float)
    when {
        removed != null -> NoticeCapsule(
            stringResource(R.string.removed_home), Icons.takeOff, stringResource(R.string.undo), { m.undoRemove() }, { m.keepRemoval() }, gap,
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
 * The grid: `told` and the access card first, then every roll as one equal pile in its order, the last opened first;
 * as many columns as cells of `PileStyle.minCell` fit, never under two.
 */
@Composable
private fun Rolls(rolls: List<String>, p: Parts, state: LazyGridState, padding: PaddingValues, told: (@Composable () -> Unit)?, faded: Boolean = false) {
    val s = DS.HomeStyle
    // A pane with no dock over its foot melts its ends into the ground while more lies past them.
    val back by fade(faded && state.canScrollBackward)
    val ahead by fade(faded && state.canScrollForward)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dir = LocalLayoutDirection.current
        val pane = maxWidth - padding.calculateStartPadding(dir) - padding.calculateEndPadding(dir)
        val columns = s.columns(pane)
        val cell = min((pane - s.columnGap * (columns - 1)) / columns, PileStyle.mostCell)
        // The piles sit centred across at their cell's width; a told line or card keeps the full width.
        val used = if (told != null || p.carded) columns else rolls.size.coerceIn(1, columns)
        val inset = ((pane - cell * used - s.columnGap * (used - 1)) / 2).coerceAtLeast(DS.Space.none)
        val laid = PaddingValues(
            start = padding.calculateStartPadding(dir) + inset, end = padding.calculateEndPadding(dir) + inset,
            top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding(),
        )
        // A pile is a column wide, in pixels: its prints are read no larger.
        val least = with(LocalDensity.current) { cell.roundToPx() }
        LazyVerticalGrid(
            GridCells.Fixed(used),
            Modifier.fillMaxSize().then(if (faded) Modifier.fadeEnds(vertical = true, back, ahead, s.headFade) else Modifier),
            state = state,
            contentPadding = laid,
            horizontalArrangement = Arrangement.spacedBy(s.columnGap),
            // The rolls start under the Mark, however few (r29).
            verticalArrangement = Arrangement.spacedBy(s.rowGap),
        ) {
            if (told != null) item(key = "told", span = { GridItemSpan(maxLineSpan) }) { Box(placed()) { told() } }
            if (p.carded) item(key = "access", span = { GridItemSpan(maxLineSpan) }) {
                Box(placed()) { AccessCard(p.m.access, { p.allow(p.m.access.pending) }, had = true) }
            }
            itemsIndexed(rolls, key = { _, path -> path }) { i, path ->
                Box(placed().place(p.m, p.hold, path)) { PileCell(path, p.covers(path, least), twin(path, rolls), p, i == 0) }
            }
        }
    }
}

/**
 * The piles on the phone's side: one row scrolled across, each pile as wide as lets it and its name's lines stand in
 * the room's height, the row centred while it fits; `told` and the access card lead it.
 */
@Composable
private fun RollsAcross(rolls: List<String>, p: Parts, state: LazyGridState, padding: PaddingValues, told: (@Composable () -> Unit)?) {
    val s = DS.HomeStyle
    // The row melts into the ground at an end while more lies past it.
    val back by fade(state.canScrollBackward)
    val ahead by fade(state.canScrollForward)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dir = LocalLayoutDirection.current
        val (start, end) = padding.calculateStartPadding(dir) to padding.calculateEndPadding(dir)
        val (top, bottom) = padding.calculateTopPadding() to padding.calculateBottomPadding()
        val pane = maxWidth - start - end
        val band = maxHeight - top - bottom
        val name = with(LocalDensity.current) { DS.Type.body.lineHeight.toDp() } * PileStyle.nameLines + s.acrossName
        val cell = s.acrossCell(band, name)
        val leads = (if (told != null) 1 else 0) + (if (p.carded) 1 else 0)
        // A pile's box keeps air about its prints: across, the boxes overlap by it, the piles a gap apart.
        val slot = cell * s.acrossSlot
        val whole = slot * rolls.size + s.toldMax * leads + s.columnGap * (rolls.size + leads - 1)
        val inset = ((pane - whole) / 2).coerceAtLeast(DS.Space.none)
        val least = with(LocalDensity.current) { cell.roundToPx() }
        LazyHorizontalGrid(
            GridCells.Fixed(1),
            Modifier.fillMaxSize().fadeEnds(vertical = false, back, ahead, s.headFade),
            state = state,
            contentPadding = PaddingValues(start = start + inset, end = end + inset, top = top, bottom = bottom),
            horizontalArrangement = Arrangement.spacedBy(s.columnGap),
        ) {
            if (told != null) item(key = "told") { Box(placed().width(s.toldMax).fillMaxHeight(), contentAlignment = Alignment.Center) { told() } }
            if (p.carded) item(key = "access") {
                Box(placed().width(s.toldMax).fillMaxHeight(), contentAlignment = Alignment.Center) { AccessCard(p.m.access, { p.allow(p.m.access.pending) }, had = true) }
            }
            itemsIndexed(rolls, key = { _, path -> path }) { i, path ->
                Box(placed().place(p.m, p.hold, path).width(slot).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.requiredWidth(cell)) { PileCell(path, p.covers(path, least), twin(path, rolls), p, i == 0) }
                }
            }
        }
    }
}

/** Roll `path`'s pile facts as its last visit kept them, read again each time a cover is written. */
@Composable
internal fun pileFacts(m: RollModel, path: String?): PileFacts? {
    val prefs = remember(m) { m.getApplication<Application>().getSharedPreferences("roll", Context.MODE_PRIVATE) }
    return remember(path, m.covered) { path?.let { pileFactsOf(prefs, it) } }
}

/** What a roll's pile shows: its prints top first, its can's stock and film, in colour once any photo is prepared. */
@Immutable
internal class PileShown(val prints: List<PilePrint>, val stock: String?, val film: Film?, val stockName: String?, val developed: Boolean) {
    /** Whether the top print is a positive, what a tap flies from. */
    val positive get() = (prints.firstOrNull() as? PilePrint.Photo)?.negative == false
}

/**
 * Roll `path`'s pile: its kept tiles, each a negative where its frame is not prepared; with none, as many drawn
 * negatives as its depth, or dashed outlines for a ghost never seen.
 */
@Composable
internal fun pileShown(m: RollModel, path: String, tiles: List<ImageBitmap>, facts: PileFacts?): PileShown {
    val meta = m.meta(path)
    val gone = m.gone(path) != null
    val unprepared = promise(meta) == Promise.PREPARE
    val depth = meta?.count?.takeIf { it > 0 }?.let { pileDepth(it) } ?: PileStyle.unread
    val prints = when {
        tiles.isNotEmpty() -> tiles.take(4).mapIndexed { k, t -> PilePrint.Photo(t, facts?.negatives?.getOrNull(k) ?: unprepared) }
        gone -> List(depth) { PilePrint.Outline }
        else -> List(depth) { PilePrint.Drawn }
    }
    val named = remember(facts?.stock) { facts?.stock?.let { m.getApplication<Application>().getSharedPreferences("roll", Context.MODE_PRIVATE).getString("stockName:$it", null) } }
    return PileShown(prints, facts?.stock, facts?.film, facts?.stockName ?: named, (meta?.ready ?: 0) > 0)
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
    // Only the roll preparing reads the progress, so its ticks recompose no other pile.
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
 * One roll (home.md §3.1): its pile, its name, its grey line, where it lies when another has its name, and while it
 * opens a bar drawn into the gap under it. One node to a screen reader, its menu's rows its actions.
 */
@Composable
private fun PileCell(path: String, tiles: List<ImageBitmap>, twin: String?, p: Parts, first: Boolean) {
    val m = p.m
    val gone = m.gone(path)
    val meta = m.meta(path)
    val facts = pileFacts(m, path)
    val shown = pileShown(m, path, tiles, facts)
    // A visited roll's prints are read off the main thread: its pile fades in on them, never on drawn negatives first,
    // unless they are not there within a wait's grace.
    var graced by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) { delay(DS.Motion.waitMs); graced = true }
    val come by fade(tiles.isNotEmpty() || graced || facts == null)
    val wait = p.wait?.takeIf { it.opening.path == path }
    val name = File(path).name
    val line = greyLine(m, path, meta, facts, gone)
    val opening = if (wait != null && wait.phase >= WaitPhase.WORDS) reading(m) else null
    val dim = ghostDim(gone)
    val dimName = ghostDim(gone, RollStyle.ghostName)
    val said = opening ?: line
    val described = buildList {
        add(if (shown.stockName != null) stringResource(R.string.a11y_pile, name, shown.stockName, said) else stringResource(R.string.a11y_pile_no_stock, name, said))
        if (twin != null) add(stringResource(R.string.roll_twin, twin))
        if (gone != null) add(stringResource(R.string.roll_ghost_hint))
    }.joinToString(", ")
    val last = if (first) stringResource(R.string.a11y_opened_last) else null
    val opens = stringResource(
        when {
            gone != null -> R.string.find_it
            promise(meta) == Promise.PREPARE -> R.string.roll_prepare_action
            else -> R.string.roll_open
        },
    )
    val progress = if (wait?.shown == true) m.progress?.takeIf { it.total > 0u } else null
    val pileBox = remember { mutableStateOf(Rect.Zero) }
    val foot = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val face = PileFace(shown.prints, path.hashCode(), shown.stock, shown.film, shown.developed, name)
    Column(
        Modifier.fillMaxWidth()
            .then(if (first) Modifier.focusRequester(p.first) else Modifier)
            .pressable(m, p, path, gone, shown.positive && promise(meta) != Promise.PREPARE, opens) { pileBox.value to face }
            .clearAndSetSemantics {
                contentDescription = described
                role = Role.Button
                if (last != null) stateDescription = last
                if (wait?.shown == true && progress != null) progressBarRangeInfo = ProgressBarRangeInfo(progress.done.toFloat(), 0f..progress.total.toFloat())
            }
            .then(if (wait?.shown == true) Modifier.told(wait.opening) else Modifier),
    ) {
        val arrival = LocalArrival.current
        // The box ends where the pile is drawn, so its name sits close under it, nearer its own pile than the next (r31).
        Box(Modifier.fillMaxWidth().trimmed { foot.floatValue }.onGloballyPositioned { pileBox.value = it.findRootCoordinates().localBoundingBoxOf(it, clipBounds = false) }) {
            val flight = LocalFlight.current
            val key = flightKey(path)
            val hooked = gone == null && shown.positive
            RollPile(
                shown.prints, path.hashCode(), shown.stock, shown.film, shown.developed,
                // The arrival lays the pile again over the screens as it leaves: this one stays unseen meanwhile.
                Modifier.graphicsLayer { alpha = if (arrival?.holds(path) == true) 0f else dim * come },
                top = if (hooked) Modifier.flightSource(key, topPrint) else Modifier,
                over = { can -> if (hooked) Modifier.flightCover(key, CoverLook(can.image, can.shadow, can.shadowOffset, PileStyle.canisterLean)) else Modifier },
                under = { k, lean -> if (hooked) Modifier.flightUnder(flight, key, k, lean) else Modifier },
                after = { laid -> foot.floatValue = laid.box.height - laid.drawnBottom() },
            )
            GhostDisc(gone, Modifier.align(Alignment.TopStart))
        }
        Spacer(Modifier.height(DS.Space.s))
        // Its name alone, centred under the pile (r29): its state and its place are said to a screen reader only.
        Label(name, Modifier.fillMaxWidth().graphicsLayer { alpha = dimName }, emphasis = true, centred = true, wrap = true, lines = PileStyle.nameLines)
        if (wait?.shown == true) {
            val fraction = progress?.let { it.done.toFloat() / it.total.toFloat() }
            Progress(fraction, Modifier.fillMaxWidth().under(PileStyle.barGap))
        }
    }
}

/** Laid `cut()` pixels shorter than it measures, its foot left to draw over what follows. */
private fun Modifier.trimmed(cut: () -> Float): Modifier = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    layout(placed.width, (placed.height - cut().roundToInt()).coerceAtLeast(0)) { placed.place(0, 0) }
}

/** Laid `gap` under what precedes it with no height of its own: it draws into the row's gap, so nothing moves. */
private fun Modifier.under(gap: Dp): Modifier = layout { measurable, constraints ->
    val bar = measurable.measure(constraints.copy(minHeight = 0))
    layout(bar.width, 0) { bar.place(IntOffset(0, gap.roundToPx())) }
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
 * A pile as a key: taken up a hair under the finger on the press spring and held so while its roll opens; held a moment,
 * lifted with its menu, whose rows a screen reader also finds. A ghost asks where it went instead of opening; a
 * positive top print flies to the photo it was left on.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.pressable(m: RollModel, p: Parts, path: String, gone: Presence?, dealt: Boolean, opens: String, pile: () -> Pair<Rect, PileFace>): Modifier {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val mine = p.wait?.opening?.path == path
    val lifted = p.hold.menu == path
    val depth by pressDepth((down || mine) && !lifted)
    val lift by animatePress(lifted)
    val arrival = LocalArrival.current
    val rows = rollRows(m, path, gone != null, p.acts)
    val haptics = LocalHaptics.current
    val reducedMotion = reducedMotion()
    val options = stringResource(R.string.roll_options)
    return graphicsLayer {
        val scale = 1f + (DS.HomeStyle.pressed - 1f) * depth + lift * (RollStyle.lift - 1f)
        scaleX = scale
        scaleY = scale
        translationY = (lift + depth * DS.HomeStyle.pressRise) * RollStyle.liftY.toPx()
    }
        .semantics { customActions = rows.map { row -> CustomAccessibilityAction(row.label) { row.act(); true } } }
        .combinedClickable(
            touch, null, enabled = m.opening == null, onClickLabel = opens, onLongClickLabel = options,
            onLongClick = {
                haptics.tick()
                p.hold.lift(path)
            },
        ) {
            // A roll that opens on its grid is gathered to the middle, then dealt onto it (owner, r31).
            if (gone == null && dealt && !reducedMotion) pile().let { (box, face) -> arrival?.begin(path, face, box) }
            p.hold.tap(m, path) { p.resume(it, From.CARD) }
        }
}


/** How a pile's top print lies, for the flight that leaves it and lands on it. */
private val topPrint = PrintLook(Corners(PileStyle.printRadius), PileStyle.topLean, PileStyle.printBorder, PileStyle.printEdge)

/**
 * No roll yet (home.md §5.10): the empty table, two blank prints under the colour negative's can, one Headline, one
 * grey line, and the question of a phone without scans, its answer unfolding under it; centred in what is left.
 */
@Composable
private fun Empty(p: Parts, padding: PaddingValues) {
    val s = DS.HomeStyle
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = room).padding(padding).padding(horizontal = DS.Space.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Refused, the card says why in the words' place and holds the screen's blue.
            if (p.carded) AccessCard(p.m.access, { p.allow(p.m.access.pending) }, Modifier.widthIn(max = s.emptyWords))
            else {
                Box(Modifier.width(if (room < s.shortBelow) s.emptyObjectShort else s.emptyObject).clearAndSetSemantics {}) {
                    RollPile(List(2) { PilePrint.Blank }, 0, null, null, developed = true)
                }
                Spacer(Modifier.height(s.stillGap))
                Column(Modifier.widthIn(max = s.emptyWords), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(DS.Rhythm.label)) {
                    Label(stringResource(R.string.home_empty_title), role = TextRole.HEADLINE, centred = true, wrap = true)
                    Label(stringResource(R.string.home_empty_line), tone = Tone.INK2, centred = true, wrap = true)
                    NoScans(p.m.slip != null)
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
    // A roll tapped means access was had and taken back; the folder picker, that it was never given. Kept as it sinks.
    var roll by remember { mutableStateOf(false) }
    if (shown) roll = state.lost != PICK
    BackHandler(shown) { later() }
    Appear(shown, Modifier.matchParentSize()) {
        Box(Modifier.fillMaxSize().background(DS.Colour.scrim).clickable(remember { MutableInteractionSource() }, null) { later() })
    }
    val foot = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val lift = with(LocalDensity.current) { DS.Space.xxl.roundToPx() }
    Rise(shown, Modifier.align(Alignment.BottomCenter).fillMaxWidth(), from = lift) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { Sheet(
            stringResource(if (roll) R.string.access_lost_title else R.string.step_allow),
            Modifier.widthIn(max = DS.DialogStyle.width).padding(start = DS.Rhythm.float, end = DS.Rhythm.float, bottom = foot + DS.Rhythm.float)
                .clickable(remember { MutableInteractionSource() }, null) {},
            kind = SheetKind.FLOATING,
            closed = later,
            foot = { Button(stringResource(R.string.open_settings), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { allow() } },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(DS.Rhythm.content)) {
                Label(stringResource(if (roll) R.string.access_refused else R.string.step_allow_note), tone = Tone.INK2, wrap = true)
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
