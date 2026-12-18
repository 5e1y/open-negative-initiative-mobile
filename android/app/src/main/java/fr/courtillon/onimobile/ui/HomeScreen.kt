package fr.courtillon.onimobile.ui

import android.text.format.DateFormat
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.Corners
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.rotate
import fr.courtillon.onimobile.ds.Icon
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Dock
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Mark
import fr.courtillon.onimobile.ds.NoticeCapsule
import fr.courtillon.onimobile.ds.Rise
import fr.courtillon.onimobile.ds.RollObject
import fr.courtillon.onimobile.ds.RollStyle
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.animateArrival
import fr.courtillon.onimobile.ds.cardOut
import fr.courtillon.onimobile.ds.folderLost
import fr.courtillon.onimobile.ds.takeOff
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.flightSource
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.sideBySide
import fr.courtillon.onimobile.ds.noticeFloor
import fr.courtillon.onimobile.ds.placed
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.rememberDockState
import fr.courtillon.onimobile.ds.settleSize
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.Ended
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.Look
import fr.courtillon.onimobile.roll.Meta
import fr.courtillon.onimobile.roll.Opening
import fr.courtillon.onimobile.roll.PICK
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.roll.Promise
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Slip
import fr.courtillon.onimobile.roll.dismissed
import fr.courtillon.onimobile.roll.lost
import fr.courtillon.onimobile.roll.promise
import java.io.File
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.style.TextOverflow

/** A roll's cover tiles for a print at most `least` pixels wide. */
typealias Covers = @Composable (path: String, least: Int) -> List<ImageBitmap>

/**
 * Home (direction §3.3): the Mark, the last roll as a tile lit by its cover, the others as objects in a grid, the open
 * key at the foot; on its side the Mark and the key hold the left. Access missing rises as a sheet, refused as a card.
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
    val rolls = listed(m)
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
    // A question, a menu or the access card holds the screen's one blue while it is up.
    val neutral = held || hold.sheet != null || hold.menu != null || access.lost != null || carded
    val told = m.ended?.takeIf { m.roll == null && !m.busy }
    val parts = Parts(m, covers, resume, wait, stop, hold, acts, allow, carded)
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val side = gutter()
    val s = DS.HomeStyle
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = sideBySide(maxWidth, maxHeight)
        val dock = rememberDockState()
        if (wide) Row(Modifier.fillMaxSize()) {
            // On its side the column holds the Mark, the roll left last and the key; the pane, every other roll.
            val split = rolls.size > 1
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val room = this@BoxWithConstraints.maxWidth
            Box(Modifier.width(((room * s.sideShare).coerceIn(s.sideLeast, s.sideMost) * scale).coerceAtMost(room * s.sideWidest)).fillMaxHeight()) {
                Column(Modifier.fillMaxHeight().padding(start = side, end = side, top = top, bottom = dock.reserve)) {
                    Head()
                    if (told != null) ToldLine(told, { (told as? Ended.Prepare)?.let { m.prepareAgain(it.path) } }, details)
                    if (split) {
                        val first = rolls.first()
                        Current(first, covers(first, Int.MAX_VALUE), twin(first, rolls), parts, Modifier.place(m, hold, first).padding(top = DS.Space.s).weight(1f, fill = false))
                    }
                }
                Dock(dock) { Foot(m, key, neutral, wait, stop, browse, wide = true) }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                val pad = PaddingValues(start = side, end = side, top = top + s.head, bottom = max(bottom, DS.Rhythm.keyFoot) + DS.Rhythm.keyFoot)
                if (rolls.isEmpty()) Empty(parts, pad) else Rolls(if (split) rolls.drop(1) else rolls, parts, grid, pad, null, current = !split, faded = true)
                // On its side what happened is said over the rolls, where its words have room.
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = max(bottom, DS.Rhythm.keyFoot))) { Notices(m, browse) }
            }
        } else Box(Modifier.fillMaxSize()) {
            val pad = PaddingValues(start = side, end = side, top = top + s.head, bottom = dock.reserve)
            if (rolls.isEmpty()) Empty(parts, pad) else Rolls(rolls, parts, grid, pad, told?.let { t -> { ToldLine(t, { (t as? Ended.Prepare)?.let { m.prepareAgain(it.path) } }, details) } })
            HeadBar(top, if (rolls.isEmpty()) null else grid)
            Dock(dock) { Foot(m, key, neutral, wait, stop, browse, wide = false) }
        }
        AccessSheet(access, { allow(access.lost) }) { m.access = dismissed(m.access) }
        RollLayers(m, hold, acts)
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
)

/** The Mark in its row, at the gutter. */
@Composable
private fun Head(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(DS.HomeStyle.head), contentAlignment = Alignment.CenterStart) { Mark() }
}

/** The Mark's row over the grid upright: bare at rest, on the ground with a fade under it once the grid has scrolled. */
@Composable
private fun HeadBar(top: Dp, grid: LazyGridState?) {
    val scrolled by remember(grid) { derivedStateOf { grid != null && (grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > 0) } }
    val ground by fade(scrolled)
    val s = DS.HomeStyle
    Box(
        Modifier.fillMaxWidth().drawBehind {
            if (ground == 0f) return@drawBehind
            val solid = (top + s.head).toPx()
            drawRect(DS.Colour.ground, size = Size(size.width, solid), alpha = ground)
            val fall = Brush.verticalGradient(listOf(DS.Colour.ground, DS.Colour.ground.copy(alpha = 0f)), startY = solid, endY = solid + s.headFade.toPx())
            drawRect(fall, Offset(0f, solid), Size(size.width, s.headFade.toPx()), alpha = ground)
        }.padding(start = gutter(), top = top),
    ) { Head() }
}

/**
 * The foot: upright, the last open's slip or a roll taken off, said over the key; the key, and the Cancel of an open it
 * began beside it on one row, the pair as wide as its parts.
 */
@Composable
private fun ColumnScope.Foot(m: RollModel, key: () -> Unit, neutral: Boolean, wait: Wait?, stop: () -> Unit, browse: (String) -> Unit, wide: Boolean) {
    if (!wide) Notices(m, browse)
    // Whatever began it, an open shows its bar on the key and its Stop beside it: one place, one bar.
    val stopping = wait?.stoppable == true
    // On its side the pair may run past the column's edge rather than cut the Cancel's words.
    Row((if (wide) Modifier.wrapContentWidth(Alignment.Start, unbounded = true) else Modifier).settleSize(), horizontalArrangement = Arrangement.spacedBy(DS.HomeStyle.stopGap), verticalAlignment = Alignment.CenterVertically) {
        OpenKey(m, key, neutral, wait)
        StopKey(stopping, stop)
    }
}

/**
 * The one key that opens a roll: the screen's one blue, a plain keycap while a question holds it. While a roll it
 * opened opens, it keeps its words and runs the open's bar along its foot; a cover opening runs it on the cover.
 */
@Composable
private fun OpenKey(m: RollModel, pick: () -> Unit, neutral: Boolean, wait: Wait?) {
    val words = stringResource(R.string.open_roll)
    val working = wait?.keyed == true
    Button(
        words,
        (if (working) Modifier.told(wait!!.opening) else Modifier).noticeFloor(),
        icon = Icons.plusBold,
        // While a roll opens the key steps back to a plain keycap: the Cancel beside it is the act on offer.
        kind = if (neutral || m.opening != null) ButtonKind.NEUTRAL else ButtonKind.ACCENT,
        size = ButtonSize.DOCK,
        working = if (working) words else null,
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
 * The grid: `told` and the access card first, then the current roll's tile over two columns (every column upright),
 * then the others, 2 columns, 3 or 4 on a wider pane.
 */
@Composable
private fun Rolls(
    rolls: List<String>,
    p: Parts,
    state: LazyGridState,
    padding: PaddingValues,
    told: (@Composable () -> Unit)?,
    current: Boolean = true,
    faded: Boolean = false,
) {
    val s = DS.HomeStyle
    // A pane with no dock over its foot melts its ends into the ground while more lies past them.
    val back by fade(faded && state.canScrollBackward)
    val ahead by fade(faded && state.canScrollForward)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pane = maxWidth
        // Upright with up to three rolls (one row under the tile), the current tile grows toward the key so the screen is composed, not half empty.
        val share = if (faded || !current) 0f else when (rolls.size) { 1 -> s.oneShare; 2, 3 -> s.twoShare; else -> 0f }
        val tall = max(s.current, (maxHeight - padding.calculateTopPadding() - padding.calculateBottomPadding()) * share)
        val columns = when {
            pane >= s.fourFrom -> 4
            pane >= s.threeFrom -> 3
            else -> s.columns
        }
        // A roll object is a column wide, in pixels: its cover is read no larger.
        val least = with(LocalDensity.current) { (pane / columns).roundToPx() }
        LazyVerticalGrid(
            GridCells.Fixed(columns),
            Modifier.fillMaxSize().then(if (faded) Modifier.fadeEnds(vertical = true, back, ahead, s.headFade) else Modifier),
            state = state,
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(s.columnGap),
            verticalArrangement = Arrangement.spacedBy(s.rowGap),
        ) {
            if (told != null) item(key = "told", span = { GridItemSpan(maxLineSpan) }) { Box(placed()) { told() } }
            if (p.carded) item(key = "access", span = { GridItemSpan(maxLineSpan) }) {
                Box(placed()) { AccessCard(p.m.access, { p.allow(p.m.access.pending) }, had = true) }
            }
            val first = rolls.first()
            if (current) item(key = "current:$first", span = { GridItemSpan(minOf(2, maxLineSpan)) }) {
                Current(first, p.covers(first, Int.MAX_VALUE), twin(first, rolls), p, placed().place(p.m, p.hold, first), tall)
            }
            items(if (current) rolls.drop(1) else rolls, key = { it }) { path ->
                Box(placed().place(p.m, p.hold, path)) { Cell(path, p.covers(path, least), twin(path, rolls), p) }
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

/**
 * A roll's one status line, on tile and cover alike: to prepare, what is ready, its export, where it opens, or ready.
 */
@Composable
private fun status(m: RollModel, path: String, meta: Meta?): String {
    meta ?: return ""
    val export = exported(m, path)
    val line = when (promise(meta)) {
        Promise.PREPARE -> stringResource(R.string.roll_prepare)
        Promise.PARTIAL -> stringResource(R.string.roll_ready, meta.ready, meta.count)
        Promise.AT -> export ?: stringResource(R.string.roll_at, meta.pos ?: 0, meta.count)
        Promise.COUNT -> export ?: pluralStringResource(R.plurals.roll_ready_all, meta.count, meta.count)
        Promise.OPEN -> return ""
    }
    return if (m.locked(path)) stringResource(R.string.roll_meta_readonly, line) else line
}

/** Why a ghost is out of reach, in its own words. */
@Composable
private fun goneWords(gone: Presence): String = stringResource(if (gone == Presence.CARD_OUT) R.string.roll_card_out else R.string.roll_moved)

/** A roll's prints as its object shows them: its cover's tiles, or none for a roll never prepared. */
private fun printsOf(meta: Meta?, tiles: List<ImageBitmap>): List<ImageBitmap>? =
    if (tiles.isEmpty() && (meta == null || promise(meta) == Promise.PREPARE)) null else tiles

/** A roll's lead print, where its photo flies from and back; plain for a ghost. */
@Composable
private fun Modifier.lead(path: String, gone: Presence?): Modifier =
    if (gone != null) this else flightSource(flightKey(path), coverCorners(1))

/**
 * The roll left last: a tile that is its cover, read sharp and cut to the tile, darkened at its foot under its name and
 * one grey line; a roll with no cover yet, a plain card with its object beside its words. The whole tile opens it.
 */
@Composable
private fun Current(path: String, tiles: List<ImageBitmap>, twin: String?, p: Parts, modifier: Modifier = Modifier, tall: Dp = DS.HomeStyle.current) {
    val m = p.m
    val s = DS.HomeStyle
    val gone = m.gone(path)
    val meta = m.meta(path)
    val mine = p.wait?.holds(path) == true
    val name = File(path).name
    val line = if (gone != null) stringResource(R.string.roll_said, goneWords(gone), stringResource(R.string.roll_ghost_hint)) else status(m, path, meta)
    val opening = if (mine && p.wait!!.phase >= WaitPhase.WORDS) reading(m) else null
    val cover = tiles.firstOrNull()
    val shape = RoundedCornerShape(s.currentRadius)
    val words = @Composable { mod: Modifier ->
        Column(mod, verticalArrangement = Arrangement.spacedBy(DS.Rhythm.under)) {
            BasicText(name, style = textStyle(TextRole.TITLE), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Said(line, opening)
            if (twin != null) BasicText(stringResource(R.string.roll_twin, twin), style = onCover())
        }
    }
    Box(
        modifier.fillMaxWidth().then(if (cover != null) Modifier.height(tall) else Modifier)
            .pressable(m, p, path, gone, tiles, true)
            .clearAndSetSemantics {
                contentDescription = listOf(name, opening ?: line).filter { it.isNotEmpty() }.joinToString(", ")
                role = Role.Button
            }
            .then(if (mine && p.wait!!.shown) Modifier.told(p.wait.opening) else Modifier),
    ) {
        if (cover != null) {
            // The picture, its scrim and its edge are one layer: the flight lifts them together.
            Image(
                cover, null,
                Modifier.matchParentSize().then(if (gone != null) Modifier else Modifier.flightSource(flightKey(path), Corners(s.currentRadius), s.coverScrim))
                    .alpha(if (gone != null) RollStyle.missing else 1f).clip(shape).drawWithContent {
                        drawContent()
                        drawRect(s.coverScrim)
                        drawRoundRect(s.coverEdge, cornerRadius = CornerRadius(s.currentRadius.toPx()), style = Stroke(DS.Stroke.hairline.toPx()))
                    },
                contentScale = ContentScale.Crop,
            )
            words(Modifier.align(Alignment.BottomStart).padding(s.currentPad))
            if (mine && p.wait!!.shown) OpenBar()
        } else Row(
            Modifier.fillMaxWidth().background(DS.Colour.surface, shape).drawBehind {
                drawLine(DS.Colour.lit, Offset(s.currentRadius.toPx(), 0f), Offset(size.width - s.currentRadius.toPx(), 0f), DS.Stroke.hairline.toPx())
            }.padding(s.currentPad),
            horizontalArrangement = Arrangement.spacedBy(s.currentGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RollObject(name, meta?.count ?: 0, printsOf(meta, tiles), Modifier.width(s.currentObject), missing = gone != null, labelled = false) {
                if (mine && p.wait!!.shown) OpenBar()
            }
            words(Modifier.weight(1f))
        }
    }
}

/** The open's one bar along the foot of the cover or sleeve tapped, as a working key runs it. */
@Composable
private fun BoxScope.OpenBar() =
    Progress(null, Modifier.align(Alignment.BottomCenter).padding(horizontal = DS.ButtonStyle.workingInset).padding(bottom = DS.ButtonStyle.workingFoot))

/** The grey line on a cover. */
@Composable
private fun onCover() = textStyle(TextRole.CAPTION).copy(color = DS.HomeStyle.onCover)

/** `said`, handing over to `words` while an open gives them. */
@Composable
private fun Said(said: String, words: String?) {
    // The share is read in draw only; composition sees just which lines are laid.
    val t = animateArrival(if (words != null) 1f else 0f)
    val leaving by remember(t) { derivedStateOf { t.value < 1f } }
    val coming by remember(t) { derivedStateOf { t.value > 0f } }
    val last = remember { arrayOfNulls<String>(1) }
    if (words != null) last[0] = words
    Box {
        if (leaving && said.isNotEmpty()) BasicText(said, Modifier.graphicsLayer { alpha = 1f - t.value }, style = onCover(), maxLines = 2, overflow = TextOverflow.Ellipsis)
        last[0]?.takeIf { coming }?.let { BasicText(it, Modifier.graphicsLayer { alpha = t.value }, style = onCover(), maxLines = 2) }
    }
}

/** Another roll: its object, with what a tap promises in its pill, and where it lies when another has its name. */
@Composable
private fun Cell(path: String, tiles: List<ImageBitmap>, twin: String?, p: Parts) {
    val m = p.m
    val gone = m.gone(path)
    val meta = m.meta(path)
    val mine = p.wait?.holds(path) == true
    val name = File(path).name
    val pill = if (mine && p.wait!!.phase >= WaitPhase.WORDS) reading(m) else status(m, path, meta).takeIf { it.isNotEmpty() }
    val frost = frostOf(tiles.firstOrNull(), DS.HomeStyle.objectMost)
    Column(
        Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = DS.HomeStyle.objectMost).pressable(m, p, path, gone, tiles, false).then(if (mine && p.wait!!.shown) Modifier.told(p.wait.opening) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DS.Space.xs),
    ) {
        RollObject(
            name, meta?.count ?: 0, printsOf(meta, tiles), missing = gone != null, why = gone?.let { goneWords(it) }, glyph = gone?.let { if (it == Presence.CARD_OUT) Icons.cardOut else Icons.folderLost },
            pill = pill, frost = frost, lead = Modifier.lead(path, gone),
        ) { if (mine && p.wait!!.shown) OpenBar() }
        if (twin != null) Label(stringResource(R.string.roll_twin, twin), role = TextRole.CAPTION, tone = Tone.INK2, centred = true, wrap = true)
    }
}

/**
 * A roll's object as a key: sunk a hair under the finger on the press spring and held so while its roll opens; held a
 * moment, lifted with its menu, whose rows a screen reader also finds. A ghost asks where it went instead of opening.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.pressable(m: RollModel, p: Parts, path: String, gone: Presence?, tiles: List<ImageBitmap>, whole: Boolean): Modifier {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val mine = p.wait?.holds(path) == true
    val lifted = p.hold.menu == path
    val depth by pressDepth((down || mine) && !lifted)
    val lift by animateFloatAsState(if (lifted) 1f else 0f, RollStyle.grab, label = "lift")
    val flight = LocalFlight.current
    val context = LocalContext.current
    val rows = rollRows(m, path, gone != null, p.acts)
    val haptics = LocalHaptics.current
    val opens = stringResource(if (gone != null) R.string.find_it else R.string.roll_open)
    val options = stringResource(R.string.roll_options)
    return graphicsLayer {
        val scale = 1f + (DS.HomeStyle.pressed - 1f) * depth + lift * (RollStyle.lift - 1f)
        scaleX = scale
        scaleY = scale
        translationY = lift * RollStyle.liftY.toPx()
    }
        .semantics { customActions = rows.map { row -> CustomAccessibilityAction(row.label) { row.act(); true } } }
        .combinedClickable(
            touch, null, enabled = m.opening == null, onClickLabel = opens, onLongClickLabel = options,
            onLongClick = {
                haptics.tick()
                p.hold.lift(path)
            },
        ) {
            if (gone == null) flight.arm(m, context, path, tiles, whole, if (whole) DS.HomeStyle.coverScrim else null)
            p.hold.tap(m, path) { p.resume(it, if (whole) From.HERO else From.CARD) }
        }
}

/**
 * No roll yet (direction §3.3): an empty sleeve, one Headline, one grey line, and the question of a phone without
 * scans, its answer unfolding under it; centred in what the Mark and the key leave.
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
                    RollObject("", 0, null, labelled = false, blank = true)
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
        val turn by animateFloatAsState(if (open) 90f else 0f, spring(DS.Motion.chromeDamping, DS.Motion.chromeStiffness), label = "fold")
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextKey(stringResource(R.string.empty_no_scans), Modifier.semantics { stateDescription = state }) { open = !open }
            Icon(Icons.chevronRight, Modifier.size(DS.Touch.chevron).rotate(turn).clearAndSetSemantics {})
        }
        AnimatedVisibility(
            open,
            enter = expandVertically(spring(DS.Motion.chromeDamping, DS.Motion.chromeStiffness)) + fadeIn(tween(DS.Motion.fadeInMs)),
            exit = shrinkVertically(spring(DS.Motion.chromeDamping, DS.Motion.chromeStiffness)) + fadeOut(tween(DS.Motion.fadeOutMs)),
        ) {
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
