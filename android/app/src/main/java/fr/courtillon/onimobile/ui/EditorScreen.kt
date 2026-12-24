package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.Popover
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import android.os.SystemClock
import androidx.compose.runtime.SideEffect
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.paced
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.Work
import fr.courtillon.onimobile.roll.signal
import fr.courtillon.onimobile.ds.Overlay
import fr.courtillon.onimobile.ds.SheetKind
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.max
import fr.courtillon.onimobile.ds.sidePaneOf
import fr.courtillon.onimobile.ds.sideBySide
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FieldStyle
import fr.courtillon.onimobile.roll.field
import fr.courtillon.onimobile.ds.HandoffStyle
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.DevelopStyle
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Spinner
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.fitted
import fr.courtillon.onimobile.ds.flightChrome
import fr.courtillon.onimobile.ds.flightHidden
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.flightStage
import fr.courtillon.onimobile.ds.noticeFloor
import fr.courtillon.onimobile.ds.noticeLane
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.still
import fr.courtillon.onimobile.ds.stillness
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import java.lang.ref.WeakReference
import androidx.compose.ui.platform.LocalInspectionMode
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Block
import fr.courtillon.onimobile.ds.LazySheet
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle

/**
 * The editor (direction §3): bar, stage, parameters, strip top to bottom; on its side, the rail, the photo over its open
 * control, the effects standing, the strip. The photo takes no edit; not `shown`, it lies still under Home.
 */
@Composable
internal fun EditorScreen(
    m: RollModel,
    menu: Boolean = false,
    export: Boolean = false,
    held: Float? = null,
    shown: Boolean = true,
    blockOf: String? = null,
    sliding: Boolean = false,
    tool: Effect? = null,
    raised: Boolean? = null,
    dosing: Boolean = false,
) {
    // The sheet's place is the model's: the activity opens it for an export's notification and keeps the screen lit by it.
    remember(m) { if (export) m.exportShown = true }
    var exporting by m::exportShown
    var menuing by rememberSaveable { mutableStateOf(menu) }
    val moreAt = remember { KeyAt() }
    // The tools' scrolls are the roll's: they outlive a change of frame and of orientation.
    val tools = rememberToolsState(m.folder, m.rollKey)
    // The film base's why and a category's block menu, each over the tools.
    var baseWhy by rememberSaveable { mutableStateOf(false) }
    val blockAsked = rememberSaveable { mutableStateOf(blockOf) }
    var blockMenu by blockAsked
    val swatch = remember { SwatchHeld(blockAsked) }
    val haptics = LocalHaptics.current
    // Pivoter and Miroir from the row: the print turns or turns over into its new pose; a crossfade with animations off.
    val turning = remember(m, haptics) { Turning(m, haptics) }
    turning.scope = rememberCoroutineScope()
    turning.still = reducedMotion()
    val glass = remember { Glass() }
    Retile(m, glass)
    // The photo paged by a swipe at fit, its neighbour beside it (owner: no strip).
    val pager = remember(m, haptics) { Pager(m, haptics) }
    pager.scope = rememberCoroutineScope()
    pager.glass = glass
    pager.reduced = reducedMotion()
    // Back closes a sheet first (each sheet's own); an export runs on behind its closed sheet. Under Home none is the editor's.
    BackHandler(shown && m.picking) { m.picking = false }
    LaunchedEffect(exporting) { if (exporting) m.export.open(m.photo?.index?.toInt()) }
    val flight = LocalFlight.current
    val key = flightKey(m.folder)
    val gridFlight = LocalGridFlight.current
    // Leaving for the grid, a swipe still settling sets down first: the photo lifted is the one the stage stands on.
    SideEffect { gridFlight?.settle = pager::settleNow }
    LaunchedEffect(m.grid, shown) {
        if (m.grid || !shown) {
            pager.settleNow()
            tools.convertingOn = null
        }
    }
    val others = { menuing = false; exporting = false; baseWhy = false; blockMenu = null }
    val exportTapped = { val was = exporting; others(); exporting = !was }
    val asks = ToolsAsks(
        ZoneAsks { others(); baseWhy = true }, swatch,
    ) { key -> others(); blockMenu = key }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val e = DS.EditorStyle
        val side = sideBySide(maxWidth, maxHeight)
        val staged = remember { Staged() }
        // The engine's one surface under the whole window, bars included: zoomed, the photo runs under the chrome's clear
        // grounds; the bands tell it what the chrome covers, so at fit it stays in the stage.
        Box(Modifier.fillMaxSize().onGloballyPositioned { staged.box(it) }) {
            if (!m.pictures) {
                // The surface itself moves with a swipe's finger: it follows its view's place in step with each frame.
                Box(Modifier.fillMaxSize().paged(pager)) {
                    Live(m, staged, glass, turning)
                    // A dark frame keeps its edge: a line just outside the print, while it holds still.
                    // Read as none past the zoom that hides it, so a zoomed pan neither restarts the fade nor redraws the window.
                    val lined by remember { derivedStateOf { m.displayed?.takeIf { hairlineAlpha(it.scale / it.fit) > 0f } } }
                    val line = stillness { lined?.photo }
                    Box(Modifier.fillMaxSize().drawBehind { lined?.let { hairline(it, line.value) } })
                }
                // Laid on the surface, whose pixels the engine's rects are in; unseen while a cover flies to it. Over the
                // bare ground Handoff lays before a first frame, so a restored photo stands on its own tile.
                DevelopIn(m.develop, m::standIn, m.laid, Modifier.zIndex(1f).flightHidden(flight, key).shifted(pager), staged.stage)
                // The paged photo and its neighbour over the develop-in, till the neighbour's open has laid its own.
                PagerOverlay(m, pager, Modifier.zIndex(1f), staged.stage)
                StagePlace(m, staged, key)
                TurnOverlay(turning)
                RedrawOverlay(turning)
            } else PicturesUnder(m, staged, Modifier.shifted(pager))
            // Its ground and still stand for the photo on the surface: they move with it, under the overlay.
            Box(Modifier.fillMaxSize().shifted(pager)) { Handoff(m, staged, held) }
            // Over all of the photo's layers, its pictures' rects the stage's own, the surface's the window's.
            StageWait(m, staged, Modifier.shifted(pager)) { if (m.pictures) staged.stage.topLeft else Offset.Zero }
        }
        val chrome = turned(side)
        // The chrome comes just after a cover's picture has left for the photo's place, and after a turn; it takes no
        // touch while Before is held or a restored roll waits.
        // Under a sheet, what lies behind it is hidden from TalkBack, so a swipe never leaves the sheet.
        val sheeted = exporting || menuing || baseWhy || blockMenu != null
        val behind = if (sheeted) Modifier.clearAndSetSemantics {} else Modifier
        // Back to the grid each part leaves off its own edge of the screen: the bar up, the tools down, on its side out sideways.
        val up = Modifier.gridChrome(gridFlight, Offset(0f, -1f))
        val down = Modifier.gridChrome(gridFlight, Offset(0f, 1f), 1)
        val start = Modifier.gridChrome(gridFlight, Offset(if (LocalLayoutDirection.current == LayoutDirection.Ltr) -1f else 1f, 0f))
        val end = Modifier.gridChrome(gridFlight, Offset(if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f, 0f), 2)
        val faded = Modifier.flightChrome(flight).graphicsLayer { alpha = chrome() }.still(m.comparing || !m.live).then(behind)
        val menuTapped = { val was = menuing; others(); menuing = !was }
        // Export gives the accent up under a sheet with its own commit.
        val sunk = exporting
        val bar = @Composable { CompositionLocalProvider(LocalTurning provides turning) { Box(up.then(faded)) { EditorBar(m, sunk, menuTapped, exportTapped, moreAt = moreAt) } } }
        // A notice always stands above the tools, never over them.
        val parameters = @Composable { size: ToolsSize, square: Dp ->
            CompositionLocalProvider(LocalTurning provides turning) { Tools(m, tools, size, square, asks, down.then(faded).noticeFloor()) { staged.moving = it } }
        }
        // What lies over the parameters and the strip: the menu or a tool's sheet, a tap above them closing them.
        val sheets = @Composable { top: Dp, pane: Dp?, clear: (() -> Rect?)? ->
            CompositionLocalProvider(LocalTurning provides turning) { Sheets(m, side, shown, menuing, moreAt) { menuing = false } }
            CompositionLocalProvider(LocalTurning provides turning) { BlockMenu(m, blockMenu, shown, side, swatch) { blockMenu = null } }
            BaseWhy(top, shown, baseWhy, pane, clear) { baseWhy = false }
        }
        // A turn lays the effects afresh: the open one under the ring without a glide.
        remember(side) { tools.laid = false }
        remember(tools, sliding) { if (sliding) { tools.sliding = true; tools.raised = true } }
        remember(tools, raised) { if (raised != null) tools.raised = raised }
        remember(tools, tool) {
            if (tool != null) {
                tools.onRoll = tool
                tools.raised = true
            }
            if (dosing) tools.dosing = true
            if (tool == Effect.Conversion) tools.convertingOn = m.photo?.index?.toInt()
        }
        if (side) {
            val tall = maxHeight - verticalInsets()
            val compact = tall < ToolsStyle.sideCompactBelow
            val across = ToolsStyle.sideColumn(fontScale)
            val ends = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
            val direction = LocalLayoutDirection.current
            val left = maxWidth - ends.calculateStartPadding(direction) - ends.calculateEndPadding(direction) - e.rail - across - e.tierAir
            var stageAt by remember { mutableStateOf<Rect?>(null) }
            var rowAt by remember { mutableStateOf<Rect?>(null) }
            val density = LocalDensity.current
            // The photo in the window: the engine's fitted photo, else its picture fitted in the stage as the stage lays it.
            val photoAt by remember(density) {
                derivedStateOf {
                    val picture = m.photo?.index?.toInt()?.let(m::preview) ?: m.picture
                    val inset = with(density) { DS.EditorStyle.stageInset.toPx() }
                    m.displayed?.takeIf { it.fitted }?.photo?.rect()
                        ?: picture?.let { b -> stageAt?.takeUnless { it.isEmpty }?.let { fitted(it.deflate(inset), b.width.toFloat() / b.height) } }
                }
            }
            // The control's band spans the photo, centred under it, so the side sheet beside the photo never covers it.
            val band = photoAt?.let { p -> rowAt?.let { r -> with(density) { max((p.left - r.left).toDp(), DS.Space.none) to max((r.right - p.right).toDp(), DS.Space.none) } } }
            val bandWide = photoAt?.let { with(density) { it.width.toDp() } - ToolsStyle.sideRowGutter * 2 } ?: (left - DS.Rhythm.gutterWide * 2)
            val logic = rememberToolsLogic(m, tools, min(bandWide, ToolsStyle.sideRowMost), side = true)
            // The square stands beside the photo, in the effects' own column grown to it; the line under the photo gives it its height.
            val squared = logic.up && logic.open?.field != null
            BackHandler(shown && squared && !sheeted) { logic.back() }
            val square = FieldStyle.beside(tall)
            val tier = rememberTier(logic.open.takeIf { squared }, false)
            val travels by remember(tier, squared) { derivedStateOf { tier.wide != if (squared) 1f else 0f } }
            LaunchedEffect(travels) { staged.moving = travels }
            // Left to right: the rail, the photo over its open control, the effects standing; TalkBack reads them so.
            Row(Modifier.fillMaxSize().safeVertical().semantics { isTraversalGroup = true }) {
                Box(start.then(faded).laid("rail").semantics { isTraversalGroup = true; traversalIndex = 0f }) { CompositionLocalProvider(LocalTurning provides turning) { EditorRail(m, sunk, menuTapped, exportTapped, moreAt = moreAt) } }
                Column(Modifier.weight(1f).fillMaxHeight().then(if (shown) Modifier.noticeLane() else Modifier).semantics { isTraversalGroup = true; traversalIndex = 1f }) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Stage(m, turning, pager, Modifier.fillMaxSize().zIndex(1f).then(behind).laid("stage").onGloballyPositioned { stageAt = it.boundsInWindow() }, staged, tools)
                    }
                    CompositionLocalProvider(LocalTurning provides turning) { SideRow(m, logic, tools, ToolsStyle.sideRowOf(compact, fontScale), asks, down.then(faded).laid("row").sinks { tier.wide }.then(if (shown) Modifier.noticeFloor() else Modifier)
                        .onGloballyPositioned { rowAt = it.boundsInWindow() }
                        .absolutePadding(left = band?.first ?: DS.Space.none, right = band?.second ?: DS.Space.none)) }
                }
                SideDeck(m, logic, tools, tier, ToolsStyle.sized(false, fontScale), across, square, asks, end.then(faded).padding(start = e.tierAir).fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End)).semantics { isTraversalGroup = true; traversalIndex = 2f })
            }
            // The sheets slide in from the end as one full-height side sheet; their scrim leaves only the photo uncovered.
            // From the fitted photo's end: the pane may cover the stage's black, never the photo but its last edge.
            val stageRoom = ends.calculateEndPadding(direction) + across + e.tierAir
            val pane by remember(maxWidth, maxHeight, stageRoom, density) {
                derivedStateOf {
                    val photo = photoAt
                    with(density) { sidePaneOf(maxWidth, maxHeight, photo?.let { maxWidth - it.right.toDp() } ?: stageRoom, photo?.width?.toDp()) }
                }
            }
            // The whole window: the side sheet's fill runs under the bars, its content kept clear of them and of the photo.
            Box(Modifier.fillMaxSize()) { sheets(DS.Space.none, pane) { photoAt } }
        } else {
            val tall = maxHeight - verticalInsets()
            // Fixed per window and font scale: of all the tools hold, the square alone moves the stage.
            val size = ToolsStyle.sized(tall < ToolsStyle.compactBelow, fontScale)
            // No strip (owner): what it took goes to the photo, its rule held in air on both sides.
            val stage = stageHeight(tall, size)
            val square = FieldStyle.side(min(maxWidth, e.toolsMost), tall)
            BackHandler(shown && tools.raised && !sheeted) { tools.back(m) }
            Column(Modifier.fillMaxSize().safeVertical()) {
                bar()
                // Above the tools, so the base's loupe near the photo's foot is seen whole.
                Stage(m, turning, pager, Modifier.fillMaxWidth().weight(1f).zIndex(1f).then(behind).laid("stage"), staged, tools)
                // One tier at the foot, clear of the gesture bar: the effects, or the one open in their place; notices stand above.
                // Its foot a token off the safe area's (owner: no dead band under the row).
                Column((if (shown) Modifier.noticeFloor() else Modifier).padding(bottom = e.toolsFoot)) { parameters(size, square) }
            }
            // Down to the screen's foot: the sheet's fill runs under the system's bar.
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) { sheets(e.bar + stage, null, null) }
        }
        LookFlight(m) { m.displayed?.takeIf { it.fitted }?.photo?.rect() ?: staged.stage.takeIf { !it.isEmpty } }
        // Over all of it, from where the photo is shown.
        ExportRoom(m, exporting && !m.grid, shown, side, { shownWhole(m, glass)?.asImageBitmap() }, { m.displayed?.takeIf { it.fitted }?.photo?.rect() ?: staged.stage.takeIf { !it.isEmpty } }) { exporting = false }
    }
}

/** The height the system's bars take above and below the window's content. */
@Composable
private fun verticalInsets(): Dp {
    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing
    return with(density) { (insets.getTop(density) + insets.getBottom(density)).toDp() }
}

/** The film base's why, over the tools; a tap above it closes it. */
@Composable
private fun BaseWhy(top: Dp, live: Boolean, shown: Boolean, pane: Dp?, clear: (() -> Rect?)?, closed: () -> Unit) {
    Overlay(shown, stringResource(R.string.flat_why), closed, top = top, back = live, pane = pane, clear = clear) {
        LazySheet(stringResource(R.string.flat_why), Modifier.fillMaxWidth().height(IntrinsicSize.Min), kind = SheetKind.DOCKED, closed = closed) {
            for (paragraph in listOf(R.string.base_why_1, R.string.base_why_2)) item { Note(stringResource(paragraph)) }
        }
    }
}

/** The menu grown from its key, the photo in view; a tap outside or Back closes it while the editor is `live`. */
@Composable
private fun Sheets(
    m: RollModel,
    side: Boolean,
    live: Boolean,
    menuing: Boolean,
    moreAt: KeyAt,
    menued: () -> Unit,
) {
    // The menu grows from ⋯: under it upright, beside the rail on its side (owner, r33).
    Popover(menuing, stringResource(R.string.menu_title), menued, anchor = { moreAt.rect }, beside = side, back = live) { EditorMenu(m, menued) }
    // A single photo's stocks, of the film type it reads, asked as its Film setting's list rises.
    LaunchedEffect(m.stockShown) { if (m.stockShown) m.askLooseStocks() }
    GatherSheet(m)
    StockSheet(
        m.stockShown && m.takesStock, m.photo?.laidFilm ?: Film.COLOUR, m.looseBrands, m.stockLit, { m.stockShown = false }, m::recentStocks,
        films = if (m.loose) listOf(Film.COLOUR, Film.MONOCHROME, Film.DIGITAL) else null, chooseFilm = m::chooseLooseFilm, choose = m::chooseLooseStock,
    )
}

/**
 * The photo's stage, the photo fitted 8 inside: a pinch frames it, a double tap goes to 100 %, a hold shows it before
 * its edits, a press picks the film base while asked. Nothing lies over it but its tags.
 */
@Composable
private fun Stage(m: RollModel, turning: Turning, pager: Pager, modifier: Modifier, staged: Staged, tools: ToolsState) {
    val model by rememberUpdatedState(m)
    val loupe = rememberLoupe(m)
    // The engine's points are the surface's: the stage's own, moved by its corner; the pictures' box is the stage's.
    val surfaced = { at: Offset -> if (model.pictures) at else at + staged.origin }
    val haptics = LocalHaptics.current
    val compare = remember(m, haptics) { Compare(m, haptics) { model.displayed?.span() } }
    compare.scope = rememberCoroutineScope()
    val origin = { if (model.pictures) Offset.Zero else staged.origin }
    // One recogniser owns the stage (pinch and pan, double tap, hold, swipe), so none steals another's events.
    // Read as the gesture runs, never a key: an open landing mid-swipe must not restart the recogniser under the finger.
    val framable = { model.unmeasured == null && model.live }
    val gf = LocalGridFlight.current
    val flight = LocalFlight.current
    // A swipe down at fit is Back to the grid, the photo following the finger into its tile.
    val drop = remember(gf, flight) {
        gf?.let { g ->
            object : Drop {
                override fun begin(): Boolean {
                    if (!model.live || g.arriving()) return false
                    return g.lifting(model, flight)
                }
                override fun drag(progress: Float, moved: Offset) = g.follow(progress, moved)
                override fun end(toGrid: Boolean) {
                    if (toGrid) model.leaveEditor()
                    g.release(toGrid)
                }
            }
        }
    }
    val hand = Modifier.pointerInput(pager, compare, loupe, drop) {
        val fitted = { atFit(model.zoom?.fitted, model.magnified()) }
        stageHand(
            pager,
            compare,
            zoomed = { framable() && !fitted() },
            pageable = { fitted() && !model.picking && !model.comparing && !model.veiled && model.roll != null },
            holdable = { !model.picking && !model.veiled },
            // Under a turn's snapshot the photo is not framed: it cannot be seen.
            pinch = { zoom, at, pan -> if (framable() && !model.veiled) loupe.pinch(zoom, surfaced(at), pan) },
            released = { if (framable()) loupe.release(it) },
            doubleTap = { at -> if (!model.picking && !model.veiled) { loupe.toggle(surfaced(at)); haptics.tick() } },
            tapped = { if (!model.picking && !model.veiled) model.nears() },
            shift = { if (model.pictures) Offset.Zero else staged.origin },
            drop = drop,
            owned = { model.placing(pager) },
            lost = { model.windowHeld },
            slack = { if (framable() && !model.picking && !model.comparing && !model.veiled && model.roll != null) (model.laid() ?: model.displayed)?.slack() else null },
        )
    }
    Box(modifier) {
        Box(
            Modifier.fillMaxSize().padding(DS.EditorStyle.stageInset).onGloballyPositioned { staged.stage(it); gf?.laidStage(it) }.then(hand),
            contentAlignment = Alignment.Center,
        ) {
            Viewer(m, turning, compare, loupe, staged, pager)
            Guides(m.straightening) { m.displayed?.photo?.rect()?.translate(-origin()) }
            if (m.pictures) PagerOverlay(m, pager, Modifier.zIndex(1f))
            Tags(m, origin = origin)
            // A split's tags take the Before tag's place.
            if (m.comparing && m.splitAt != null) SplitTags(m, compare, origin)
            Unmeasured(m, null)
            Accuracy(m, tools.offersOn(m.photo?.index?.toInt()))
            AsideSaid(m, Modifier.align(Alignment.TopCenter).zIndex(1f))
        }
    }
}

/**
 * The framing guides over the photo at `at` (the stage's pixels) while its angle turns: its thirds over a finer grid,
 * faded in, kept a moment once the finger lifts to check the line, then faded out.
 */
@Composable
private fun Guides(turning: Boolean, at: () -> Rect?) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(turning) {
        if (!turning) delay(DS.EditorStyle.guideLingerMs)
        shown = turning
    }
    val alpha = fade(shown)
    if (!shown && alpha.value <= 0f) return
    Box(
        Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }.drawBehind {
            val r = at() ?: return@drawBehind
            val e = DS.EditorStyle
            val line = DS.Stroke.hairline.toPx()
            fun grid(count: Int, ink: Color) {
                for (k in 1 until count) {
                    val x = r.left + r.width * k / count
                    val y = r.top + r.height * k / count
                    drawLine(ink, Offset(x, r.top), Offset(x, r.bottom), line)
                    drawLine(ink, Offset(r.left, y), Offset(r.right, y), line)
                }
            }
            grid(e.guideFineCount, e.guideFine)
            grid(3, e.guide)
        },
    )
}

/** Whether the stage holds a picture of the photo: the engine's picture, or a frame on its surface. */
internal fun RollModel.pictured(): Boolean = if (pictures) picture != null else presented != null || handoff != null

/**
 * The photo, drawn by the engine straight on a texture, the region shown rendered at the screen's own definition.
 * Until its first frame lands, what the phone already held of it stands in for it, and no wait is drawn on the photo.
 */
@Composable
private fun Viewer(m: RollModel, turning: Turning, compare: Compare, loupe: Loupe, staged: Staged, pager: Pager) {
    val model by rememberUpdatedState(m)
    if (m.pictures) return Pictures(m, turning, compare, loupe, pager)
    val haptics = LocalHaptics.current
    // TalkBack's way round the gestures: the photo named, 100 % or fitted, Before, and the base taken at the centre.
    val named = stringResource(R.string.stage_photo, (m.photo?.index?.toInt() ?: 0) + 1, m.roll?.photos?.size ?: 0)
    val zoomed by remember(m) { derivedStateOf { m.zoom?.fitted == false } }
    val zoomWord = stringResource(if (zoomed) R.string.stage_fit else R.string.stage_zoom)
    val compareWord = stringResource(R.string.stage_compare)
    val pickWord = stringResource(R.string.stage_pick)
    val centre = { staged.stage.center }
    val spoken = Modifier.semantics {
        contentDescription = named
        customActions = listOfNotNull(
            CustomAccessibilityAction(zoomWord) { if (!model.veiled) loupe.toggle(centre()); true },
            CustomAccessibilityAction(compareWord) { model.compare(!model.comparing); true },
            if (m.picking) CustomAccessibilityAction(pickWord) {
                val c = centre()
                model.loupeAt(c.x, c.y, c - staged.origin).also { if (it) model.loupeLift(true) }
            } else null,
            // The point stands at the photo's centre until dragged: a screen reader picks there with no drag.
            if (m.basePoint != null) CustomAccessibilityAction(pickWord) { model.dropPoint(); true } else null,
        )
    }
    Box(Modifier.fillMaxSize().then(spoken), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(loupe, m.picking) {
                    // Fitted or at 100 %: either is a detent the view lands in.
                    val zoom: (Offset) -> Unit = { at ->
                        if (!model.veiled) {
                            loupe.toggle(at + staged.origin)
                            haptics.tick()
                        }
                    }
                    // Taps, holds and swipes are the stage's one recogniser's (`stageHand`).
                    if (model.picking) pressToPick(haptics, { model.loupeAt(it.x + staged.origin.x, it.y + staged.origin.y, it) }, model::loupeLift, zoom)
                },
        )
        WindowOver(m, Modifier.shifted(pager)) { model.photoRect()?.translate(-staged.origin) }
        DustOver(m, pager) { model.photoRect()?.translate(-staged.origin) }
        BaseLoupe(m, pager) { model.photoRect()?.translate(-staged.origin) }
    }
}

/**
 * The surface the engine draws the photo on, the editor's whole box. The bands tell the engine what lies over it, so a
 * change of layout never makes the surface again.
 */
@Composable
private fun Live(m: RollModel, staged: Staged, glass: Glass, turning: Turning) {
    val model by rememberUpdatedState(m)
    val flight = LocalFlight.current
    val shutter = LocalShutter.current
    LaunchedEffect(staged) {
        var told = false
        snapshotFlow { staged.bands to !staged.moving }.collect { (bands, settled) ->
            // A photo with no band over it, and none before, is drawn as it stands: no frame asked again.
            if (bands == null || (!told && bands == Bands(0.0, 0.0, 0.0, 0.0))) return@collect
            told = true
            model.inset(bands, settled)
        }
    }
    AndroidView(
        factory = { context ->
            SurfaceView(context).apply {
                glass.view = this
                turning.surface = this
                flight.surface = WeakReference(this)
                // The compositor takes every frame the engine presents, whether or not the interface draws.
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {}
                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                        model.attach(holder.surface, width, height)
                    }
                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        turning.drop()
                        model.detach()
                    }
                })
                shutter?.lend(this, model)
            }
        },
        modifier = Modifier.fillMaxSize().flightStage(flight),
        // A surface is a hole no fade reaches: it goes with the step, never seen through the editor as it leaves.
        update = { it.visibility = if (model.step == Step.EDITOR) View.VISIBLE else View.INVISIBLE },
        onRelease = {
            glass.view = null
            turning.surface = null
            shutter?.back(it)
        },
    )
}

/**
 * The chrome's opacity as the phone turns: laid in their new places unseen, then in on FADE_IN once the
 * photo's still has set off. No key flies.
 */
@Composable
private fun turned(wide: Boolean): () -> Float {
    val shown = remember { Animatable(1f) }
    var faced by remember { mutableStateOf(wide) }
    val reduced = reducedMotion()
    LaunchedEffect(wide) {
        if (faced == wide) return@LaunchedEffect
        shown.snapTo(0f)
        faced = wide
        delay(HandoffStyle.chromeDelayMs)
        shown.easeTo(1f, DS.Motion.fadeInMs, reduced, Curve.DECELERATE)
    }
    return { if (faced == wide) shown.value else 0f }
}

/** A picture of `w` by `h` whole in `box`, centred: where it stands until the engine tells where the photo lies. */
internal fun wholeIn(box: Size, w: Int, h: Int): Rect {
    val fit = min(box.width / w, box.height / h)
    return Rect(Offset((box.width - w * fit) / 2, (box.height - h * fit) / 2), Size(w * fit, h * fit))
}

/**
 * The photo as pictures the engine renders, when the surface cannot be drawn on, laid where the engine says the photo
 * lies; Before over it in the same place, left of a split's seam once it opens.
 */
@Composable
private fun Pictures(m: RollModel, turning: Turning, compare: Compare, loupe: Loupe, pager: Pager) {
    val shown = m.picture
    val model by rememberUpdatedState(m)
    val haptics = LocalHaptics.current
    Box(Modifier.fillMaxSize().paged(pager).onSizeChanged { model.stage(it.width, it.height) }, contentAlignment = Alignment.Center) {
        val flight = LocalFlight.current
        val key = flightKey(m.folder)
        // Laid here, above the picture, so the one overlay runs on as the awaited picture takes the last one's place.
        DevelopIn(m.develop, m::standIn, m.laid, Modifier.zIndex(1f).flightHidden(flight, key))
        // The photo's tile, converted (r29), drawn until its picture comes, then faded under.
        val awaited = m.waiting?.let { m.tiles[it] }
        // Read as fitted or not alone, so a pinch's every step recomposes nothing here.
        val whole by remember(m) { derivedStateOf { m.zoom?.fitted != false } }
        var stand by remember { mutableStateOf<ImageBitmap?>(null) }
        if (awaited != null && shown == null) stand = awaited
        val standing by paced(if (shown == null) 1f else 0f, DevelopStyle.surfaceMs)
        SideEffect { if (standing == 0f) stand = null }
        if (shown == null) {
            // The photo's tile stands for its picture until the engine has rendered it, where it will lie.
            if (awaited != null && !m.grid) PhotoPlace(m.displayed?.photo?.rect() ?: m.laid?.takeIf { it.photo == m.waiting }?.at?.photo?.rect(), awaited.width.toFloat() / awaited.height, key)
            stand?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            return@Box
        }
        // Only a picture shown whole has a place a flight can leave from.
        if (whole && !m.grid) PhotoPlace(m.displayed?.photo?.rect(), shown.width.toFloat() / shown.height, key)
        // The picture and Before lie under the chrome (`PicturesUnder`); taps, holds and swipes are `stageHand`'s.
        Box(
            Modifier.fillMaxSize().pointerInput(loupe, m.picking) {
                val zoom: (Offset) -> Unit = { at ->
                    if (!model.veiled) {
                        loupe.toggle(at)
                        haptics.tick()
                    }
                }
                if (model.picking) pressToPick(haptics, { model.loupeAt(it.x, it.y) }, model::loupeLift, zoom)
            },
        )
        if (m.comparing) Box(Modifier.fillMaxSize().drawBehind { seam(model) })
        stand?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = standing }, contentScale = ContentScale.Fit) }
        WindowOver(m) { model.photoRect() }
        DustOver(m, pager) { model.photoRect() }
        BaseLoupe(m, pager) { model.photoRect() }
        TurnOverlay(turning)
    }
}

/**
 * The engine's picture and Before over it in the editor's whole box, under the chrome as the surface lies: zoomed, the
 * photo runs under the bar and the tools; its rects are the stage's, laid where the stage lies in the box.
 */
@Composable
private fun PicturesUnder(m: RollModel, staged: Staged, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxSize().drawBehind {
            val shown = m.picture ?: return@drawBehind
            val stage = staged.stage.takeUnless { it.isEmpty } ?: return@drawBehind
            val at = (m.displayed?.photo?.rect() ?: wholeIn(stage.size, shown.width, shown.height)).translate(stage.topLeft)
            stretched(shown, at)
            val over = m.before
            if ((m.comparing || m.peeking != null) && over != null) before(m, over, at, stage.left)
        },
    )
}

/** `picture` stretched over `at`. */
private fun DrawScope.stretched(picture: ImageBitmap, at: Rect) {
    val (l, t) = at.left.roundToInt() to at.top.roundToInt()
    drawImage(picture, dstOffset = IntOffset(l, t), dstSize = IntSize(at.right.roundToInt() - l, at.bottom.roundToInt() - t))
}

/** Before as the held split lays it on the photo at `at`: `blend` of it left of the seam (the stage's, `left` in), less right. */
private fun DrawScope.before(m: RollModel, over: ImageBitmap, at: Rect, left: Float) {
    val seam = m.splitAt ?: return faded(m.blend) { stretched(over, at) }
    val x = seam + left
    clipRect(right = x) { faded(m.blend) { stretched(over, at) } }
    val right = m.blend * (1f - m.splitAfter)
    if (right > 0f) clipRect(left = x) { faded(right) { stretched(over, at) } }
}

/** `draw` at `alpha`, through a layer only when it is short of whole. */
private fun DrawScope.faded(alpha: Float, draw: () -> Unit) {
    if (alpha >= 1f) return draw()
    if (alpha <= 0f) return
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { this.alpha = alpha })
    draw()
    drawContext.canvas.restore()
}

/** The seam the engine draws on its surface, drawn here over the pictures: upright and a pixel wide at any zoom. */
private fun DrawScope.seam(m: RollModel) {
    val s = m.displayed?.span() ?: return
    val st = DS.CompareStyle
    // On the pixel under the finger, so its white is one pixel whole and not two halves.
    val x = (m.splitAt ?: return).let { floor(it / st.seamPx) * st.seamPx + st.seamPx / 2 }
    val line = Size(st.seamPx, s.foot - s.top)
    drawRect(st.seamShade, Offset(x - 1.5f * st.seamPx, s.top), line)
    drawRect(st.seamShade, Offset(x + 0.5f * st.seamPx, s.top), line)
    drawRect(st.seamInk, Offset(x - 0.5f * st.seamPx, s.top), line)
}

/**
 * A split's two tags either side of the seam at the photo's foot, each fading as its side runs short of room; the seam
 * is in the photo's pixels, `origin` where this box lies among them.
 */
@Composable
private fun SplitTags(m: RollModel, compare: Compare, origin: () -> Offset) {
    val st = DS.CompareStyle
    val (inset, gap) = with(LocalDensity.current) { st.labelInset.toPx() to st.labelGap.toPx() }
    val (room, fade) = with(LocalDensity.current) { st.labelRoom.toPx() to st.labelFade.toPx() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
        for (left in listOf(true, false)) Tag(
            stringResource(if (left) R.string.before else R.string.after),
            Modifier.graphicsLayer {
                val s = compare.span()
                val seam = m.splitAt
                if (s == null || seam == null) {
                    alpha = 0f
                    return@graphicsLayer
                }
                val o = origin()
                translationX = (if (left) seam - gap - size.width else seam + gap) - o.x
                translationY = s.foot - inset - size.height - o.y
                val side = if (left) seam - s.left else s.right - seam
                alpha = m.blend * ((side - room) / fade).coerceIn(0f, 1f)
            },
        )
    }
}

/**
 * Where a cover's picture lands and the photo leaves from: where the engine lays it, else the stage. Its own scope: the
 * engine's place changes every frame of a pinch, and only this follows it.
 */
@Composable
private fun StagePlace(m: RollModel, staged: Staged, key: String) {
    val aspect = m.waiting?.let(m::standIn)?.let { it.width.toFloat() / it.height }
    val placed = m.laid?.takeIf { it.photo == m.waiting }?.at?.photo?.rect()
    // Zoomed, the place a flight lands on is where the print lies at fit: a pan moves no target and recomposes nothing.
    val lastFit = remember { arrayOfNulls<Rect>(1) }
    val shown by remember {
        derivedStateOf {
            m.displayed?.let { d ->
                val r = d.photo.rect()
                if (d.scale <= d.fit * (1 + DS.EditorStyle.pageFitSlack) || r.height <= 0f) r.also { lastFit[0] = it } else lastFit[0] ?: fitted(d.stage.rect(), r.width / r.height)
            }
        }
    }
    val at = shown ?: placed ?: aspect?.let { a -> staged.stage.takeUnless { it.isEmpty }?.let { fitted(it, a) } }
    if (!m.grid) PhotoPlace(at, aspect, key)
}

/**
 * The stage's one wait, past the time a wait takes to show: the small mark on its plate, at the middle of a photo still
 * being read, at the foot of one shown while its edit, a paste or the roll's open runs on; `by` shifts the engine's rects.
 */
@Composable
private fun StageWait(m: RollModel, staged: Staged, modifier: Modifier = Modifier, by: () -> Offset) {
    val faded by fade(m.signalling)
    // A shot draws one frame: the signal there at once.
    val shown = if (LocalInspectionMode.current) (if (m.signalling) 1f else 0f) else faded
    if (shown <= 0f) return
    val reading = m.waiting != null || !m.live
    val said = stringResource(R.string.photo_opening)
    val s = DS.SpinnerStyle
    Box(
        modifier.fillMaxSize().then(if (reading) Modifier.semantics { contentDescription = said; liveRegion = LiveRegionMode.Polite } else Modifier),
    ) {
        Box(
            Modifier.offset {
                val d = m.displayed.takeIf { !reading }
                val stage = d?.stage?.rect()?.translate(by()) ?: staged.stage
                val print = d?.photo?.rect()?.translate(by())?.intersect(stage)?.takeUnless { it.isEmpty } ?: stage
                val half = s.plate.toPx() / 2
                val y = if (reading) print.center.y else print.bottom - half - DS.Space.m.toPx()
                IntOffset((print.center.x - half).roundToInt(), (y - half).roundToInt())
            }.size(s.plate).graphicsLayer { alpha = shown }.drawBehind { drawCircle(DS.Colour.ground, alpha = s.plateInk) },
            contentAlignment = Alignment.Center,
        ) { Spinner() }
    }
}
