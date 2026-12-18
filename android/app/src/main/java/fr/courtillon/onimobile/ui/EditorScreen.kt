package fr.courtillon.onimobile.ui

import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import android.os.SystemClock
import androidx.compose.runtime.SideEffect
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.paced
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.roll.Work
import fr.courtillon.onimobile.roll.signal
import fr.courtillon.onimobile.ds.Overlay
import fr.courtillon.onimobile.ds.SheetKind
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.max
import fr.courtillon.onimobile.ds.sidePaneOf
import fr.courtillon.onimobile.ds.sideBySide
import fr.courtillon.onimobile.ds.capped
import fr.courtillon.onimobile.ds.windowWidth
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.HandoffStyle
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.DevelopStyle
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Progress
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
import fr.courtillon.onimobile.roll.id
import java.lang.ref.WeakReference
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Block
import fr.courtillon.onimobile.ds.ChoiceList
import fr.courtillon.onimobile.ds.LazySheet
import fr.courtillon.onimobile.ds.Listed
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.roll.categoryKey
import fr.courtillon.onimobile.roll.controlOf
import uniffi.oni_mobile_ffi.Control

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
    listing: String? = null,
    blockOf: String? = null,
    sliding: Boolean = false,
) {
    // The sheet's place is the model's: the activity opens it for an export's notification and keeps the screen lit by it.
    remember(m) { if (export) m.exportShown = true }
    var exporting by m::exportShown
    var menuing by rememberSaveable { mutableStateOf(menu) }
    // The tools' scrolls are the roll's: they outlive a change of frame and of orientation.
    val tools = rememberToolsState(m.folder, m.rollKey)
    // A choice's list, the film base's why and a category's block menu, each over the tools.
    var choosing by rememberSaveable { mutableStateOf(listing) }
    var baseWhy by rememberSaveable { mutableStateOf(false) }
    var blockMenu by rememberSaveable { mutableStateOf(blockOf) }
    val haptics = LocalHaptics.current
    // Pivoter and Miroir from the row: the photo crossfades into its new pose, no print flies.
    val turning = remember(m, haptics) { Turning(m, haptics) }
    turning.scope = rememberCoroutineScope()
    turning.still = true
    val glass = remember { Glass() }
    Retile(m, glass)
    // The photo paged by a swipe at fit, its neighbour beside it (owner, 2026-12-18: no strip).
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
    val others = { menuing = false; exporting = false; choosing = null; baseWhy = false; blockMenu = null }
    val exportTapped = { val was = exporting; others(); exporting = !was }
    val asks = ToolsAsks(
        ZoneAsks({ id -> others(); choosing = id }, { others(); baseWhy = true }),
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
                Live(m, staged, glass, turning)
                // A dark frame keeps its edge: a line just outside the print, while it holds still.
                val line = stillness { m.displayed?.photo }
                Box(Modifier.fillMaxSize().drawBehind { m.displayed?.let { hairline(it, line.value) } })
                // Laid on the surface, whose pixels the engine's rects are in; unseen while a cover flies to it. Over the
                // bare ground Handoff lays before a first frame, so a restored photo stands on its own tile.
                DevelopIn(m.develop, m::standIn, m.laid, Modifier.zIndex(1f).flightHidden(flight, key), staged.stage)
                // The paged photo and its neighbour over the develop-in, till the neighbour's open has laid its own.
                PagerOverlay(m, pager, Modifier.zIndex(1f), staged.stage)
                // Where a cover's picture lands and the photo leaves from: where the engine lays it, else the stage.
                val aspect = m.waiting?.let(m::standIn)?.let { it.width.toFloat() / it.height }
                val placed = m.laid?.takeIf { it.photo == m.waiting }?.at?.takeIf { it.stage.rect().width > 0f }?.photo?.rect()
                val at = m.displayed?.photo?.rect() ?: placed ?: aspect?.let { a -> staged.stage.takeUnless { it.isEmpty }?.let { fitted(it, a) } }
                if (!m.grid) PhotoPlace(at, aspect, key)
                TurnOverlay(turning)
            }
            Handoff(m, staged, held)
        }
        val chrome = turned(side)
        // The chrome comes just after a cover's picture has left for the photo's place, and after a turn; it takes no
        // touch while Before is held or a restored roll waits.
        // Under a sheet, what lies behind it is hidden from TalkBack, so a swipe never leaves the sheet.
        val sheeted = exporting || menuing || choosing != null || baseWhy || blockMenu != null
        val behind = if (sheeted) Modifier.clearAndSetSemantics {} else Modifier
        val faded = Modifier.flightChrome(flight).gridChrome(gridFlight).graphicsLayer { alpha = chrome() }.still(m.comparing || !m.live).then(behind)
        val menuTapped = { val was = menuing; others(); menuing = !was }
        // Export gives the blue up under a sheet with its own commit.
        val sunk = exporting || choosing != null
        val bar = @Composable { Box(faded) { EditorBar(m, sunk, menuTapped, exportTapped) } }
        // A notice always stands above the tools, never over them.
        val parameters = @Composable { size: ToolsSize ->
            CompositionLocalProvider(LocalTurning provides turning) { Tools(m, tools, size, asks, faded.noticeFloor()) }
        }
        // What lies over the parameters and the strip: Export's sheet or the menu, a tap above them closing them.
        val sheets = @Composable { top: Dp, rise: Dp, pane: Dp?, clear: (() -> Rect?)? ->
            Sheets(m, top, rise, side, shown, exporting, menuing, pane, clear, { exporting = false }, { menuing = false })
            ToolSheets(m, top, shown, choosing, baseWhy, blockMenu, pane, clear, { choosing = null }, { baseWhy = false }, { blockMenu = null })
        }
        // A turn lays the effects afresh: the open one under the ring without a glide.
        remember(side) { tools.laid = false }
        remember(tools, sliding) { if (sliding) tools.sliding = true }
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
            // Left to right: the rail, the photo over its open control, the effects standing; TalkBack reads them so.
            Row(Modifier.fillMaxSize().safeVertical().semantics { isTraversalGroup = true }) {
                Box(faded.laid("rail").semantics { isTraversalGroup = true; traversalIndex = 0f }) { EditorRail(m, sunk, menuTapped, exportTapped) }
                Column(Modifier.weight(1f).fillMaxHeight().tierRule(side = true).then(if (shown) Modifier.noticeLane() else Modifier).semantics { isTraversalGroup = true; traversalIndex = 1f }) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Stage(m, turning, pager, Modifier.fillMaxSize().zIndex(1f).then(behind).laid("stage").onGloballyPositioned { stageAt = it.boundsInWindow() }, staged)
                    }
                    CompositionLocalProvider(LocalTurning provides turning) { SideRow(m, logic, tools, ToolsStyle.sideRowOf(compact, fontScale), asks, faded.laid("row").then(if (shown) Modifier.noticeFloor() else Modifier)
                        .onGloballyPositioned { rowAt = it.boundsInWindow() }
                        .absolutePadding(left = band?.first ?: DS.Space.none, right = band?.second ?: DS.Space.none)) }
                }
                SideColumn(m, logic, tools, ToolsStyle.sized(compact, fontScale), across, asks, faded.padding(start = e.tierAir).width(across).fillMaxHeight().tierRule(side = true)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End)).laid("carousel").semantics { isTraversalGroup = true; traversalIndex = 2f })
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
            // The whole window: the side sheet's fill runs under the bars, its content kept clear of them.
            Box(Modifier.fillMaxSize()) { sheets(DS.Space.none, DS.Space.none, pane) { photoAt } }
        } else {
            val tall = maxHeight - verticalInsets()
            // Fixed per window and font scale: nothing the tools hold moves the stage or the strip.
            val size = ToolsStyle.sized(tall < ToolsStyle.compactBelow, fontScale)
            // No strip (owner, 2026-12-18): what it took goes to the photo, its rule held in air on both sides.
            val stage = stageHeight(tall, size.total - size.foot, fontScale)
            Column(Modifier.fillMaxSize().safeVertical()) {
                bar()
                // Above the tools, so the base's loupe near the photo's foot is seen whole.
                Stage(m, turning, pager, Modifier.fillMaxWidth().weight(1f).zIndex(1f).then(behind).laid("stage"), staged)
                // The open control, then the effects at the foot, clear of the gesture bar; notices stand above them.
                // Each tier ruled off from the one above, edge to edge, in air (owner, 2026-12-18).
                // Its foot a token off the safe area's (owner, 2026-12-18: no dead band under the row).
                Column((if (shown) Modifier.noticeFloor() else Modifier).padding(bottom = e.toolsFoot)) {
                    Box(Modifier.fillMaxWidth().height(e.tierAir * 2).gridChrome(gridFlight).tierRule(side = false, middle = true))
                    parameters(size)
                }
            }
            // Down to the screen's foot: the sheet's fill runs under the system's bar.
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) { sheets(e.bar + stage, e.bar, null, null) }
        }
    }
}

/** The height the system's bars take above and below the window's content. */
@Composable
private fun verticalInsets(): Dp {
    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing
    return with(density) { (insets.getTop(density) + insets.getBottom(density)).toDp() }
}

/** The tools' sheets over the tools, a tap above them closing them: a choice's list, the film base's why, a block menu. */
@Composable
private fun ToolSheets(
    m: RollModel,
    top: Dp,
    live: Boolean,
    choosing: String?,
    baseWhy: Boolean,
    blockMenu: String?,
    pane: Dp?,
    clear: (() -> Rect?)?,
    chose: () -> Unit,
    whyClosed: () -> Unit,
    menued: () -> Unit,
) {
    val controls = m.blocks.flatMap(Block::controls)
    val control = choosing?.let { id -> controls.firstOrNull { it.id() == controlOf(id) } }
    // A slider's keys listed as its own effect, or a choice's options, or a keys control's keys.
    val listed: Triple<String, List<Listed>, Int>? = when (control) {
        is Control.Choice -> Triple(control.label, control.options.map { Listed(it.group, it.name) }, control.options.indexOfFirst { it.key == control.chosen })
        is Control.Keys -> Triple(control.label, control.keys.map { Listed("", it.label) }, control.keys.indexOfFirst { it.pressed })
        is Control.Slider -> Triple(control.label, control.keys.map { Listed("", it.label) }, control.keys.indexOfFirst { it.pressed })
        else -> null
    }
    val shownList = remember { mutableStateOf<Triple<String, List<Listed>, Int>?>(null) }
    if (listed != null) shownList.value = listed
    Overlay(listed != null, shownList.value?.first.orEmpty(), chose, top = top, back = live, pane = pane, clear = clear) {
        shownList.value?.let { (title, options, current) ->
            ChoiceList(title, options, current, { i ->
                when (control) {
                    is Control.Choice -> m.choose(control.id, control.options[i].key)
                    is Control.Keys -> m.press(control.keys[i].id)
                    is Control.Slider -> m.press(control.keys[i].id)
                    else -> Unit
                }
                chose()
            }, chose, Modifier.fillMaxWidth(), lead = (control as? Control.Choice)?.takeIf { m.glyphs[it.id] == CANISTER }?.let { c ->
                { i -> CanisterArt(rememberCanister(c.options.getOrNull(i)?.key, null, ToolsStyle.canisterRow), true, Modifier.size(ToolsStyle.canisterRow)) }
            })
        }
    }
    Overlay(baseWhy, stringResource(R.string.flat_why), whyClosed, top = top, back = live, pane = pane, clear = clear) {
        LazySheet(stringResource(R.string.flat_why), Modifier.fillMaxWidth().height(IntrinsicSize.Min), kind = SheetKind.DOCKED, closed = whyClosed) {
            for (paragraph in listOf(R.string.base_why_1, R.string.base_why_2)) item { Note(stringResource(paragraph)) }
        }
    }
    val block = blockMenu?.let { key -> m.blocks.firstOrNull { categoryKey(it) == key } }
    val menuBlock = remember { mutableStateOf<Block?>(null) }
    if (block != null) menuBlock.value = block
    Overlay(block != null, menuBlock.value?.name.orEmpty(), menued, top = top, back = live, pane = pane, clear = clear) {
        menuBlock.value?.let { BlockMenu(m, it, menued) }
    }
}

/** Export's sheet and the menu under a scrim from `top`, the photo in view; a tap outside or Back
 *  closes each while the editor is `live`. Export's may `rise` to the bar, as tall as what it says. */
@Composable
private fun Sheets(
    m: RollModel,
    top: Dp,
    rise: Dp,
    side: Boolean,
    live: Boolean,
    exporting: Boolean,
    menuing: Boolean,
    pane: Dp?,
    clear: (() -> Rect?)?,
    exported: () -> Unit,
    menued: () -> Unit,
) {
    Overlay(exporting, stringResource(R.string.export_title), exported, top = rise, back = live, pane = pane, clear = clear) {
        ExportSheet(m, Modifier.fillMaxWidth().then(if (side) Modifier else Modifier.capped(windowWidth(), DS.EditorStyle.sheetMost)).noticeFloor(), null, pinned = false, side = side, kind = SheetKind.DOCKED, closed = exported)
    }
    // In the side pane the menu is the pane's one surface, never a card inside it.
    Overlay(menuing, stringResource(R.string.menu_title), menued, top = top, back = live, pane = pane, clear = clear) { EditorMenu(m, menued) }
}

/**
 * The photo's stage, the photo fitted 8 inside: a pinch frames it, a double tap goes to 100 %, a hold shows it before
 * its edits, a press picks the film base while asked. Nothing lies over it but its tags.
 */
@Composable
private fun Stage(m: RollModel, turning: Turning, pager: Pager, modifier: Modifier, staged: Staged) {
    val model by rememberUpdatedState(m)
    val loupe = rememberLoupe(m)
    // The engine's points are the surface's: the stage's own, moved by its corner; the pictures' box is the stage's.
    val surfaced = { at: Offset -> if (model.pictures) at else at + staged.origin }
    val haptics = LocalHaptics.current
    val compare = remember(m, haptics) { Compare(m, haptics) { model.displayed?.span() } }
    compare.scope = rememberCoroutineScope()
    // An unmeasured photo on show takes no frame; nor does a restored photo before the engine holds it.
    val framing = if (m.unmeasured != null || !m.live) Modifier else Modifier.pointerInput(loupe) {
        framing({ model.zoom?.fitted == false }, { zoom, at, pan ->
            // Under a turn's snapshot the photo is not framed: it cannot be seen.
            if (!model.veiled) loupe.pinch(zoom, surfaced(at), pan)
        }) { loupe.release(it) }
    }
    val origin = { if (model.pictures) Offset.Zero else staged.origin }
    // At fit one finger across pages the roll; zoomed it pans, as `framing` has it.
    val paging = Modifier.pointerInput(pager) {
        paging(pager) { model.zoom?.fitted != false && !model.picking && !model.comparing && !model.veiled && model.roll != null }
    }
    Box(modifier) {
        Box(
            Modifier.fillMaxSize().padding(DS.EditorStyle.stageInset).onGloballyPositioned { staged.stage(it) }.then(paging).then(framing),
            contentAlignment = Alignment.Center,
        ) {
            Viewer(m, turning, compare, loupe, staged)
            if (m.pictures) PagerOverlay(m, pager, Modifier.zIndex(1f))
            Opening(m)
            Tags(m, origin = origin)
            // A split's tags take the Before tag's place.
            if (m.comparing && m.splitAt != null) SplitTags(m, compare, origin)
            Unmeasured(m, null)
        }
    }
}

/** Whether the stage holds a picture of the photo: the engine's picture, or a frame on its surface. */
internal fun RollModel.pictured(): Boolean = if (pictures) picture != null else presented != null || handoff != null

/** While no picture and no preview of the photo is in, a quiet line centred on the stage and the wait under it. */
@Composable
private fun Opening(m: RollModel) {
    val at = m.waiting ?: m.photo?.index?.toInt()
    val waits = at != null && !m.pictured() && m.standIn(at) == null && (!m.pictures || m.tiles[at] == null) && m.unmeasured == null
    // Said as Opening's wait is: only past `waitMs`, held `waitHeldMs` once shown, faded in and out.
    val asked by rememberUpdatedState(if (waits) Work.UNDER_WAY else Work.NONE)
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { signal(snapshotFlow { asked }, SystemClock::uptimeMillis) { on = it } }
    val shown = fade(on)
    if (!on && shown.value == 0f) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(stringResource(R.string.photo_opening), tone = Tone.INK2, centred = true)
            Spacer(Modifier.height(DS.ProgressStyle.lineGap))
            Progress(null)
        }
    }
}

/**
 * The photo's view framed by the hand: two fingers pinch and pan it, one pans it once zoomed; fitted, one finger leaves
 * the photo be. `released` takes the pan's speed as the last finger lifts.
 */
private suspend fun PointerInputScope.framing(zoomed: () -> Boolean, pinch: (Float, Offset, Offset) -> Unit, released: (Offset) -> Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var framed = false
        var travel = Offset.Zero
        var panned = Offset.Zero
        val speed = VelocityTracker()
        try {
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.none { it.pressed }) break
                val pan = event.calculatePan()
                if (!framed) {
                    travel += pan
                    val two = event.changes.count { it.pressed } > 1
                    if (!two && !(zoomed() && travel.getDistance() > viewConfiguration.touchSlop)) continue
                    framed = true
                }
                val zoom = event.calculateZoom()
                if (zoom != 1f || pan != Offset.Zero) pinch(zoom, event.calculateCentroid(), pan)
                panned += pan
                event.changes.firstOrNull()?.let { speed.addPosition(it.uptimeMillis, panned) }
                // Taken, so a hold under a framing hand never shows Before.
                event.changes.forEach { it.consume() }
            }
            if (framed) released(speed.calculateVelocity().let { Offset(it.x, it.y) })
            framed = false
        } finally {
            // A gesture cut off (the phone turned, the editor left) still lets the view come to rest.
            if (framed) released(Offset.Zero)
        }
    }
}

/**
 * The photo, drawn by the engine straight on a texture, the region shown rendered at the screen's own definition.
 * Until its first frame lands, what the phone already held of it stands in for it, and no wait is drawn on the photo.
 */
@Composable
private fun Viewer(m: RollModel, turning: Turning, compare: Compare, loupe: Loupe, staged: Staged) {
    val model by rememberUpdatedState(m)
    if (m.pictures) return Pictures(m, turning, compare, loupe)
    val haptics = LocalHaptics.current
    // TalkBack's way round the gestures: the photo named, 100 % or fitted, Before, and the base taken at the centre.
    val named = stringResource(R.string.stage_photo, (m.photo?.index?.toInt() ?: 0) + 1, m.roll?.photos?.size ?: 0)
    val zoomWord = stringResource(if (m.zoom?.fitted == false) R.string.stage_fit else R.string.stage_zoom)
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
                    if (model.picking) pressToPick(haptics, { model.loupeAt(it.x + staged.origin.x, it.y + staged.origin.y, it) }, model::loupeLift, zoom)
                    // A hold is Compare's (`held`), never a tap as well.
                    // No long press here: it would take the held finger's jitter and starve Compare's hold on a phone.
                    else detectTapGestures(onDoubleTap = { if (!compare.lately(viewConfiguration.doubleTapTimeoutMillis)) zoom(it) })
                }
                .pointerInput(compare) { held(compare, { staged.origin }) { !model.picking && !model.veiled } },
        )
        BaseLoupe(m) { model.displayed?.photo?.rect()?.translate(-staged.origin) }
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
        snapshotFlow { staged.bands }.collect { bands ->
            // A photo with no band over it, and none before, is drawn as it stands: no frame asked again.
            if (bands == null || (!told && bands == Bands(0.0, 0.0, 0.0, 0.0))) return@collect
            told = true
            model.inset(bands, true)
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
private fun Pictures(m: RollModel, turning: Turning, compare: Compare, loupe: Loupe) {
    val shown = m.picture
    val model by rememberUpdatedState(m)
    val haptics = LocalHaptics.current
    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { model.stage(it.width, it.height) }, contentAlignment = Alignment.Center) {
        val flight = LocalFlight.current
        val key = flightKey(m.folder)
        // Laid here, above the picture, so the one overlay runs on as the awaited picture takes the last one's place.
        DevelopIn(m.develop, m::standIn, m.laid, Modifier.zIndex(1f).flightHidden(flight, key))
        // The photo's own preview (a RAW's embedded JPEG), else its tile, drawn until its picture comes, then faded under.
        val awaited = m.waiting?.let { m.preview(it) ?: m.tiles[it] }
        var stand by remember { mutableStateOf<ImageBitmap?>(null) }
        if (awaited != null && shown == null) stand = awaited
        val standing by paced(if (shown == null) 1f else 0f, DevelopStyle.surfaceMs)
        SideEffect { if (standing == 0f) stand = null }
        if (shown == null) {
            // The photo's own preview stands for its picture until the engine has rendered it, where it will lie.
            if (awaited != null && !m.grid) PhotoPlace(m.displayed?.photo?.rect() ?: m.laid?.takeIf { it.photo == m.waiting }?.at?.photo?.rect(), awaited.width.toFloat() / awaited.height, key)
            stand?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            return@Box
        }
        // Only a picture shown whole has a place a flight can leave from.
        if (m.zoom?.fitted != false && !m.grid) PhotoPlace(m.displayed?.photo?.rect(), shown.width.toFloat() / shown.height, key)
        Image(
            shown,
            null,
            Modifier
                .fillMaxSize()
                .pointerInput(loupe, m.picking) {
                    val zoom: (Offset) -> Unit = { at ->
                        if (!model.veiled) {
                            loupe.toggle(at)
                            haptics.tick()
                        }
                    }
                    if (model.picking) pressToPick(haptics, { model.loupeAt(it.x, it.y) }, model::loupeLift, zoom)
                    // No long press here: it would take the held finger's jitter and starve Compare's hold on a phone.
                    else detectTapGestures(onDoubleTap = { if (!compare.lately(viewConfiguration.doubleTapTimeoutMillis)) zoom(it) })
                }
                .pointerInput(compare) { held(compare) { !model.picking && !model.veiled } }
                .graphicsLayer { laid(model, shown) },
            contentScale = ContentScale.FillBounds,
        )
        // Before over the photo in the same place: whole while held, left of a split's seam once it opens; one
        // control's Before as a hold on it lays it.
        val over = m.before
        if ((m.comparing || m.peeking != null) && over != null) {
            Image(over, null, Modifier.fillMaxSize().graphicsLayer { laid(model, shown) }.drawWithContent { before(model) }, contentScale = ContentScale.FillBounds)
        }
        if (m.comparing) Box(Modifier.fillMaxSize().drawBehind { seam(model) })
        stand?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = standing }, contentScale = ContentScale.Fit) }
        BaseLoupe(m)
        TurnOverlay(turning)
    }
}

/** A picture stretched over the box brought to the photo's rect; whole in the box until one is told. */
private fun GraphicsLayerScope.laid(m: RollModel, shown: ImageBitmap) {
    val at = m.displayed?.photo?.rect() ?: wholeIn(size, shown.width, shown.height)
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = at.width / size.width
    scaleY = at.height / size.height
    translationX = at.left
    translationY = at.top
}

/** Before as the held split lays it on a picture stretched to the photo: `blend` of it left of the seam, less right of it. */
private fun ContentDrawScope.before(m: RollModel) {
    val seam = m.splitAt
    if (seam == null) return faded(m.blend) { drawContent() }
    // The seam in the box, brought into the picture's own width before its stretch.
    val at = m.displayed?.photo?.rect() ?: return faded(m.blend) { drawContent() }
    val x = (seam - at.left) / at.width * size.width
    clipRect(right = x) { faded(m.blend) { this@before.drawContent() } }
    val right = m.blend * (1f - m.splitAfter)
    if (right > 0f) clipRect(left = x) { faded(right) { this@before.drawContent() } }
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

/** The tier's rule along its start edge, on its `side`, else along its top, or across its `middle`: one physical pixel. */
internal fun Modifier.tierRule(side: Boolean, middle: Boolean = false): Modifier = drawWithContent {
    drawContent()
    if (side) drawRect(DS.EditorStyle.tierRule, Offset.Zero, Size(1f, size.height))
    else drawRect(DS.EditorStyle.tierRule, Offset(0f, if (middle) (size.height / 2).let { floor(it) } else 0f), Size(size.width, 1f))
}
