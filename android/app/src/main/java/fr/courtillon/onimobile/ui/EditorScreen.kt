package fr.courtillon.onimobile.ui

import androidx.compose.foundation.focusable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import fr.courtillon.onimobile.ds.ActionRow
import fr.courtillon.onimobile.ds.between
import fr.courtillon.onimobile.roll.KEYED
import fr.courtillon.onimobile.roll.NoticeKind
import fr.courtillon.onimobile.roll.PanelItem
import fr.courtillon.onimobile.roll.id
import fr.courtillon.onimobile.roll.litOf
import fr.courtillon.onimobile.roll.ordered
import fr.courtillon.onimobile.roll.panelItems
import kotlinx.coroutines.launch
import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import fr.courtillon.onimobile.roll.ExportPhase
import kotlinx.coroutines.flow.filterNotNull
import androidx.compose.ui.unit.times
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.key
import fr.courtillon.onimobile.ds.HandoffStyle
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Dissolve
import fr.courtillon.onimobile.ds.animateSheet
import fr.courtillon.onimobile.ds.band
import fr.courtillon.onimobile.ds.GiveWay
import fr.courtillon.onimobile.ds.cueing
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import kotlinx.coroutines.delay
import fr.courtillon.onimobile.ds.Icon
import androidx.activity.compose.BackHandler
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import uniffi.oni_mobile_ffi.Bands
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import android.view.View
import java.lang.ref.WeakReference
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.flightChrome
import fr.courtillon.onimobile.ds.flightHidden
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.flightStage
import fr.courtillon.onimobile.ds.fitted
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import uniffi.oni_mobile_ffi.Lit
import uniffi.oni_mobile_ffi.Ink
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.SliderFill
import fr.courtillon.onimobile.ds.selectedRound
import fr.courtillon.onimobile.ds.tile
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.BlockHead
import fr.courtillon.onimobile.ds.ChoiceRow
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.Bound
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.IconButton
import fr.courtillon.onimobile.ds.IconStyle
import fr.courtillon.onimobile.ds.LocalCaptionAside
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.KeyPlate
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LazySheet
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Resting
import fr.courtillon.onimobile.ds.Section
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetHold
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.Slider
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.Figure
import kotlin.math.abs
import fr.courtillon.onimobile.ds.ChromeKeys
import fr.courtillon.onimobile.ds.ToggleGlyph
import fr.courtillon.onimobile.ds.ToggleKey
import fr.courtillon.onimobile.ds.WorkEdge
import fr.courtillon.onimobile.ds.workEdge
import fr.courtillon.onimobile.ds.noticeRoom
import fr.courtillon.onimobile.ds.recede
import fr.courtillon.onimobile.ds.rememberResting
import fr.courtillon.onimobile.ds.restingBeside
import fr.courtillon.onimobile.ds.restingIn
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.ds.stacked
import fr.courtillon.onimobile.ds.stillness
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.flow.drop
import fr.courtillon.onimobile.roll.Whisper
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Mat
import uniffi.oni_mobile_ffi.Stage
import kotlin.math.max
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.glideTo
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.LocalMotion
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import fr.courtillon.onimobile.ds.fadeEnds
import uniffi.oni_mobile_ffi.Roll
import androidx.compose.ui.unit.max
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawWithContent
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.plan
import fr.courtillon.onimobile.roll.rollExported
import fr.courtillon.onimobile.roll.scope
import fr.courtillon.onimobile.roll.work
import fr.courtillon.onimobile.roll.Plan
import fr.courtillon.onimobile.ds.Work
import fr.courtillon.onimobile.ds.workMark
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.peekable
import fr.courtillon.onimobile.ds.struck
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.text.BasicText
import uniffi.oni_mobile_ffi.Idle
import kotlin.math.floor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import fr.courtillon.onimobile.ds.veil

/** The longest an export's time is given room for, its widest words: under an hour. */
private const val LONGEST_S = 3599.0
/** The carousel's window stands at the stage's middle, and the band about it. */
private const val CENTRE = 0.5f

/**
 * The editor: the photo, the roll's strip beside it, then the parameters in a tuner always in view. A vertical drag on
 * the photo walks the tuner, a sideways one turns its dial; the bar's Settings key lays the whole panel in a sheet.
 * Upright, the strip and the tuner lie under the photo and a sheet rests over the photo's foot, the photo fitted whole
 * above it; on its side, the strip and the tuner stand down the photo's right, the panel docked over them.
 * Not `shown`, it lies still under Home.
 */
@Composable
internal fun EditorScreen(
    m: RollModel,
    hand: Hand = LocalHaptics.current.let { haptics -> remember(m, haptics) { Hand(m, haptics) } },
    sheet: Boolean = false,
    export: Boolean = false,
    pull: Float? = null,
    held: Float? = null,
    shown: Boolean = true,
) {
    // The sheet's place is the model's: the activity opens it for an export's notification and keeps the screen lit by it.
    remember(m) { if (export) m.exportShown = true }
    var exporting by m::exportShown
    // The panel's sheet is where its lift stands: a key springs it to a rest, the strip pulled draws it by hand.
    // Opened too where the model holds it open: a Prepare an idle control opened comes back on it.
    val lift = rememberLift(if (sheet || pull != null || m.panelOpen) Rest.OPEN else Rest.CLOSED, pull)
    val listing = lift.shown
    SideEffect { m.panelOpen = listing }
    val lifts = rememberCoroutineScope()
    val list = { rest: Rest -> lifts.launch { lift.go(rest) } }
    // The panel's scroll is the roll's: it outlives its sheet, its island and a change of frame.
    val panel = rememberSaveable(m.folder, saver = LazyListState.Saver) { LazyListState() }
    val opening = LocalExportOpening.current
    // The sheet opens on the format last exported, and on the roll once more than one of its photos has a file.
    val choice = remember { ExportChoice().apply { jpeg = !opening.tiff && m.jpeg; roll = rollExported(m.marks, m.flat) } }
    hand.scope = rememberCoroutineScope()
    // Rotate and Mirror move the photo itself, from the bar or the rail.
    val haptics = LocalHaptics.current
    val turning = remember(m, haptics) { Turning(m, haptics) }
    turning.scope = rememberCoroutineScope()
    turning.still = reducedMotion()
    // The photo's surface, which the open photo's tile is copied from as an edit lands.
    val glass = remember { Glass() }
    Retile(m, hand, glass)
    // Back closes a sheet, Export's first as it lies over the panel, or the armed pick, before it leaves the photo;
    // an export runs on behind its closed sheet. Under Home none of them is the editor's.
    BackHandler(shown && listing) { list(Rest.CLOSED) }
    BackHandler(shown && exporting) { exporting = false }
    BackHandler(shown && m.picking) { m.picking = false }
    // Nothing lingers over a photo Home hides: the column and the readout are put away at once.
    LaunchedEffect(shown) { if (!shown) hand.hide() }
    // The export session reopens on the phase that still holds for the photo open.
    LaunchedEffect(exporting) { if (exporting) m.export.open(m.photo?.index?.toInt()) }
    val flight = LocalFlight.current
    val key = flightKey(m.folder)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        // A bar too narrow for a read-only roll's pill leaves it to the stage's head.
        val narrow = !barHoldsPill(maxWidth - 2 * DS.Space.s)
        // The sheet is this tall, its lift's whole way up; on its side no sheet rises and the lift lands at once.
        val span = (constraints.maxHeight * DS.DialStyle.sheetShare).roundToInt().toFloat()
        SideEffect { lift.span(if (wide) null else span) }
        // What lies under the photo's stage, the navigation bar too: the sheet covers the stage past it.
        var under by remember { mutableIntStateOf(0) }
        val bar = WindowInsets.safeDrawing.getBottom(LocalDensity.current)
        val covered = { if (wide) 0f else max(0f, lift.offset - under - bar) }
        val staged = remember { Staged() }
        // The engine's one surface under the whole editor, the same size through a sheet or the island: the bar, the
        // strip and the island lie over it, and a turn's still between them.
        Box(Modifier.fillMaxSize().safeVertical().onGloballyPositioned { staged.box(it) }) {
            if (!m.pictures) {
                Live(m, staged, glass, turning)
                // A dark frame keeps its edge: a line just outside the print, while it holds still.
                val line = stillness { m.displayed?.photo }
                Box(Modifier.fillMaxSize().drawBehind { m.displayed?.let { hairline(it, line.value) } })
                // Laid on the surface, whose pixels the engine's rects are in; unseen while a cover flies to it.
                Sharp(m) { DevelopIn(m.develop, m::standIn, m.laid, Modifier.flightHidden(flight, key)) }
                // Where a cover's picture lands and the photo leaves from: the engine's rect, else the stage clear.
                val aspect = m.waiting?.let(m::standIn)?.let { it.width.toFloat() / it.height }
                val at = m.displayed?.photo?.rect() ?: aspect?.let { a -> staged.free.takeUnless { it.isEmpty }?.let { fitted(it, a) } }
                PhotoPlace(at, aspect, key)
                // Over the photo and what stands in for it, in the surface's own pixels, under the bar and the strip.
                TurnOverlay(turning)
            }
            Handoff(m, staged, held)
        }
        val chrome = turned(wide)
        // The bar and the strip come just after a cover's picture has left for the photo's place, and after a turn.
        val faded = Modifier.flightChrome(flight).graphicsLayer { alpha = chrome() }
            // It steps back while the photo is judged, and takes no touch while Before is held or a restored roll waits.
            .recede(hand.turning || m.comparing || !m.live, m.comparing || !m.live)
        // The parameters stay while a value turns: they show it.
        val tuned = Modifier.flightChrome(flight).graphicsLayer { alpha = chrome() }.recede(m.comparing || !m.live, m.comparing || !m.live)
        // On its side the bar is a rail down the photo's left, the strip down its right; Settings, Export and the film
        // base's request share one island over the stage's end, the row under it never laid again.
        if (wide) Box(Modifier.fillMaxSize().safeVertical()) {
            val mode = dockMode(exporting, listing, m.photo?.awaitingBase == true && m.unmeasured == null)
            // What puts the island's mode away, an export running on behind it; nothing for the base, which its own keys end.
            val close: (() -> Unit)? = when {
                mode == Dock.EXPORT -> ({ exporting = false })
                mode == Dock.SETTINGS -> ({ list(Rest.CLOSED) })
                else -> null
            }
            val place = rememberDockPlace(mode != null, this@BoxWithConstraints.maxWidth) {
                exporting = false
                list(Rest.CLOSED)
            }
            DockIsland(m, hand, place, mode, panel, choice, close)
            Row(Modifier.fillMaxSize()) {
                // Settings asked from Export takes its place, an export running on behind it.
                val settings: () -> Unit = {
                    if (exporting) {
                        exporting = false
                        list(Rest.OPEN)
                    } else list(if (listing) Rest.CLOSED else Rest.OPEN)
                }
                // Down the rail a held key's caption lies beside it, over the photo, where under it the next key is.
                Box(faded) { CompositionLocalProvider(LocalCaptionAside provides true) { Rail(m, turning, exporting, listing, settings) { exporting = !exporting } } }
                // A tap on the photo puts the island away, unless it is the base's pick.
                Stage(m, hand, turning, Modifier.weight(1f).fillMaxHeight(), staged, covered, { true }, close.takeIf { !m.picking }, false, place.aside, shown)
                // The strip, then the parameters at the right thumb, both under the island while it is out.
                Row(Modifier.fillMaxHeight().under(place, mode != null)) {
                    Box(faded) { Strip(m, hand, vertical = true) }
                    val side = DS.TunerStyle.columnSide
                    Tuner(hand, m, vertical = true, tuned.width(DS.TunerStyle.column).fillMaxHeight().padding(top = side, bottom = side, end = side))
                }
            }
        } else Column(Modifier.fillMaxSize().safeVertical()) {
            Box(faded) { Bar(m, turning, exporting, listing, { list(if (listing) Rest.CLOSED else Rest.OPEN) }) { exporting = !exporting } }
            Stage(m, hand, turning, Modifier.fillMaxWidth().weight(1f), staged, covered, { lift.settled }, if (listing) ({ list(Rest.CLOSED) }) else null, false, shown = shown)
            // Measured before the stage, which takes what is left: the photo is fitted above the sheet in one pass.
            Column(Modifier.onSizeChanged { under = it.height }) {
                Box(faded) { Pull(lift, !hand.turning && !exporting, hand.turning || m.comparing, { list(Rest.OPEN) }) { Strip(m, hand, vertical = false) } }
                // The base's request acts on the photo the engine holds: none while an unmeasured one is on show.
                if (m.photo?.awaitingBase == true && m.unmeasured == null) Box(faded) { BaseBand(m) }
                // The parameters under the thumb, in view while a value turns.
                Tuner(hand, m, vertical = false, tuned.padding(top = DS.TunerStyle.lead, bottom = DS.TunerStyle.foot))
            }
        }
        // The sheet stands under the screen's foot by what its lift has yet to rise, read as it is drawn.
        if (listing && !wide) PanelSheet(m, Modifier.graphicsLayer { translationY = size.height - lift.offset }) { list(Rest.CLOSED) }
        // Export's card over the photo's foot, its keys pinned under its body; a tap above it closes it, an export
        // running on behind it.
        if (exporting && !wide) BoxWithConstraints(Modifier.fillMaxSize()) {
            val most = maxHeight * DS.DialStyle.sheetShare
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(1f).pointerInput(Unit) { detectTapGestures { exporting = false } })
                ExportSheet(m, Modifier.fillMaxWidth().heightIn(max = most), null, pinned = false) { exporting = false }
            }
        }
    }
}

/** The photo's mat upright: its sides on the bar's and the strip's line, its top and foot a breath of canvas. */
@Composable
private fun uprightMat(): Mat = with(LocalDensity.current) {
    val st = DS.PrintStyle
    Mat(st.side.toPx().toDouble(), st.top.toPx().toDouble(), st.side.toPx().toDouble(), st.foot.toPx().toDouble(), st.release.toDouble(), st.bias.toDouble(), st.panorama.toDouble())
}

/**
 * The photo with all over it, every finger the hand's: a tap closes the sheet (`close`), the island's `aside` is kept
 * clear, `pill` lays a read-only roll's lock where the bar has no room.
 */
@Composable
private fun Stage(
    m: RollModel,
    hand: Hand,
    turning: Turning,
    modifier: Modifier,
    staged: Staged,
    covered: () -> Float,
    settled: () -> Boolean,
    close: (() -> Unit)?,
    pill: Boolean,
    aside: Aside? = null,
    shown: Boolean = true,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // The photo rises above the panel's sheet as it moves, on the sheet's own spring.
    SideEffect {
        staged.covered = covered
        staged.resting = settled
        staged.aside = aside
        staged.rtl = rtl
    }
    val model by rememberUpdatedState(m)
    val loupe = rememberLoupe(m)
    // The engine's points are the surface's: the stage's own, moved by its corner; the pictures' box is the stage's.
    val surfaced = { at: Offset -> if (model.pictures) at else at + staged.origin }
    val haptics = LocalHaptics.current
    // Before held, split by a slide: the photo's place is the engine's on either path.
    val compare = remember(m, haptics) { Compare(m, haptics) { model.displayed?.span() } }
    compare.scope = rememberCoroutineScope()
    // An undo or a redo landed: the hand says what it took back and takes that dial.
    LaunchedEffect(m.toldSerial) {
        if (m.toldSerial == hand.heard) return@LaunchedEffect
        hand.heard = m.toldSerial
        m.told?.let { hand.told(it) }
    }
    // An unmeasured photo on show takes no gesture of the hand: `Unmeasured` refuses a drag itself; nor does a
    // restored photo, a picture of the last visit, before the engine holds it.
    val hands = if (m.unmeasured != null || !m.live) Modifier else Modifier.pointerInput(loupe) {
        hands(hand, { zoom, at, pan ->
            // Under a turn's snapshot the photo is not framed: it cannot be seen.
            if (!model.veiled) loupe.pinch(zoom, surfaced(at), pan)
        }) { loupe.release(it) }
    }
    // A clear region over the surface: its place there is the bands the engine is told.
    Box(modifier.onGloballyPositioned { staged.stage(it) }.then(hands), contentAlignment = Alignment.Center) {
        Viewer(m, hand, turning, compare, loupe, staged, close, aside)
        Box(Modifier.fillMaxSize().clear(aside)) {
            Tags(m) { if (model.pictures) Offset.Zero else staged.origin }
            // A split's tags take the Before tag's place.
            if (m.comparing && m.splitAt != null) SplitTags(m, compare) { if (model.pictures) Offset.Zero else staged.origin }
            if (pill) ReadOnlyPill(m, Modifier.align(Alignment.TopStart).padding(start = DS.Space.s), bare = true)
            // One notice at a time at the stage's head, clear of the bar: the roll's orientation, else a passing fact.
            val notice = Modifier.align(Alignment.TopCenter).padding(top = DS.NoticeStyle.below, start = DS.Touch.edge, end = DS.Touch.edge)
            OrientNotice(m, notice)

            Lessons(hand, m, close != null || !shown || m.waiting != null)
            Unmeasured(m, close)
        }
    }
}

/**
 * Back on the left, a read-only roll's chip beside it; history, then the photo's turns, then the panel and Export on the right, laid by `chrome`: Back's
 * arrow and Export's face as far from either side, the groups' air given up first, Export's word next, never a key.
 */
@Composable
private fun Bar(m: RollModel, turning: Turning, exporting: Boolean, listing: Boolean, list: () -> Unit, export: () -> Unit) {
    // The work signal runs along the bar's foot, never over the photo.
    Box(Modifier.fillMaxWidth().workEdge(m.signalling, WorkEdge.BOTTOM).padding(vertical = DS.BarStyle.lift)) {
        ChromeKeys(
            Orientation.Horizontal, barKeys(m, turning, listing, list), exportKey(m, exporting, export), stringResource(R.string.export),
            DS.Touch.edge, DS.Touch.edge, Modifier.fillMaxWidth(),
        )
    }
}

/** Back's words: where it leads, and the roll and the photo the hand is on, so a screen reader never loses its place. */
@Composable
private fun backSaid(m: RollModel): String {
    val name = m.folder?.takeIf { m.roll != null }?.let { java.io.File(it).name } ?: return stringResource(R.string.back)
    val where = m.where ?: return stringResource(R.string.back_roll, name)
    return stringResource(R.string.back_where, name, where.first, where.second)
}

/** The bar down the photo's left on a phone on its side, in the bar's order: Back at its top, Export at its foot. */
@Composable
private fun Rail(m: RollModel, turning: Turning, exporting: Boolean, listing: Boolean, list: () -> Unit, export: () -> Unit) {
    // Its foot clear of the system's gestures; the work signal runs down its inner edge.
    val gestures = with(LocalDensity.current) { WindowInsets.mandatorySystemGestures.getBottom(this).toDp() }
    Box(Modifier.width(DS.BarStyle.rail).fillMaxHeight().workEdge(m.signalling, WorkEdge.END)) {
        ChromeKeys(
            Orientation.Vertical, barKeys(m, turning, listing, list), exportKey(m, exporting, export), stringResource(R.string.export),
            DS.BarStyle.railTop, max(DS.BarStyle.railFoot, gestures), Modifier.fillMaxSize(),
        )
    }
}

/**
 * The bar's keys by group: Back, a read-only roll's lock beside it; Undo and Redo; Rotate and Mirror, which turn the
 * photo itself; Settings. Nothing acts on an unmeasured photo on show: its band's key is then the one blue.
 */
private fun barKeys(m: RollModel, turning: Turning, listing: Boolean, list: () -> Unit): List<List<@Composable () -> Unit>> = listOf(
    listOfNotNull<@Composable () -> Unit>(
        {
            val flight = LocalFlight.current
            IconButton(Icons.arrowLeft, backSaid(m), felt = null) { flight.back(m) }
        },
        m.readOnly?.let { { ReadOnlyPill(m, bare = true) } },
    ),
    listOf(
        { IconButton(Icons.undo, stringResource(R.string.undo), enabled = m.unmeasured == null && m.photo?.canUndo == true, state = nothing(m.photo?.canUndo, R.string.nothing_to_undo)) { m.undo() } },
        { IconButton(Icons.redo, stringResource(R.string.redo), enabled = m.unmeasured == null && m.photo?.canRedo == true, state = nothing(m.photo?.canRedo, R.string.nothing_to_redo)) { m.redo() } },
    ),
    listOf(
        { RotateKey(m, m.unmeasured == null) { turning.rotate() } },
        { MirrorKey(m, m.unmeasured == null) { turning.mirror() } },
    ),
    listOf({ Settings(listing) { list() } }),
)

/** Export, sunk while its sheet is open, which it toggles, its ring the run's: the sheet's own Export is then the one blue. */
private fun exportKey(m: RollModel, exporting: Boolean, export: () -> Unit): @Composable (Boolean) -> Unit = { worded ->
    ExportKey(m, if (worded) stringResource(R.string.export) else "", exporting, enabled = m.unmeasured == null) { export() }
}

/** The panel's key, lit while the panel is open; it opens and closes it alike. */
@Composable
private fun Settings(listing: Boolean, listed: (Boolean) -> Unit) {
    ToggleKey(
        listing, stringResource(R.string.settings), stringResource(R.string.panel_open), stringResource(R.string.panel_closed), ToggleGlyph.Sliders,
    ) { listed(it) }
}

/** What Export's key says of its sheet while it is open. */
@Composable
private fun opened(exporting: Boolean): String? = if (exporting) stringResource(R.string.sheet_open) else null

/** The canvas between the rail's keys and the photo's side: what the rail leaves round its key's box. */
private fun railInk(): Dp = (DS.BarStyle.rail - DS.BarStyle.key) / 2

/** The canvas between the strip's tiles and its side facing the photo: the ring's room and the strip's margin. */
private fun stripInk(): Dp = DS.StripStyle.ringRoom + DS.StripStyle.margin

/** The strip's width standing down the photo's side, the cutout's inset on its end included. */
@Composable
private fun stripWidth(): Dp {
    val end = WindowInsets.safeDrawing.only(WindowInsetsSides.End).asPaddingValues().calculateEndPadding(LocalLayoutDirection.current)
    return DS.StripStyle.tile + 2 * DS.StripStyle.ringRoom + 2 * DS.StripStyle.margin + end
}

/** A child laid at `bounds`, in its parent's pixels, measured to them; nothing while they are unknown. */
private fun Modifier.laidAt(bounds: () -> Bounds?): Modifier = layout { measurable, c ->
    val b = bounds()
    if (b == null) return@layout layout(c.maxWidth, c.maxHeight) {}
    val (w, h) = (b.right - b.left).roundToInt().coerceAtLeast(0) to (b.bottom - b.top).roundToInt().coerceAtLeast(0)
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout(c.maxWidth, c.maxHeight) { placeable.place(b.left.roundToInt(), b.top.roundToInt()) }
}

/**
 * The photo, drawn by the engine straight on a texture: one finger edits it (see `hands`), two pinch and pan it, the
 * region shown rendered at the screen's own definition; a double tap goes to 100 % and back; held, it shows the photo
 * before any edit, and split as the finger slides; while the base is picked, a press shows it through the loupe and a
 * lift reads the bare film there. Until its first frame lands, what the phone already held of it stands in for it, and
 * no wait is drawn on the photo.
 */
@Composable
private fun Viewer(m: RollModel, hand: Hand, turning: Turning, compare: Compare, loupe: Loupe, staged: Staged, close: (() -> Unit)?, aside: Aside?) {
    val model by rememberUpdatedState(m)
    val closing by rememberUpdatedState(close)
    // The photo rises above the sheet as the sheet moves, kept clear of the island.
    val above = remember(staged, aside) { Modifier.above { staged.covered() }.clear(aside) }
    if (m.pictures) return Box(above) { Pictures(m, hand, turning, compare, loupe, close) }
    val haptics = LocalHaptics.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                    else detectTapGestures(
                        onDoubleTap = zoom,
                        // A hold is Compare's (`held`), never a tap as well.
                        onLongPress = {},
                        onTap = { closing?.invoke() },
                    )
                }
                .pointerInput(compare) { held(compare, { staged.origin }) { !model.picking && !hand.listing && !hand.shown && !model.veiled } },
        )
        BaseLoupe(m)
    }
}

/**
 * The surface the engine draws the photo on, the editor's whole box. The bands tell the engine what lies over it, each
 * frame they move and sharp once they stand, so a sheet or the island never makes the surface again.
 */
@Composable
private fun Live(m: RollModel, staged: Staged, glass: Glass, turning: Turning) {
    val model by rememberUpdatedState(m)
    val flight = LocalFlight.current
    val shutter = LocalShutter.current
    LaunchedEffect(staged) {
        var told = false
        snapshotFlow { staged.bands to staged.settled }.collect { (bands, settled) ->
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
 * The bar's and the strip's opacity as the phone turns: laid in their new places unseen, then in on FADE_IN once the
 * photo's still has set off. No key flies.
 */
@Composable
private fun turned(wide: Boolean): () -> Float {
    val shown = remember { Animatable(1f) }
    var faced by remember { mutableStateOf(wide) }
    LaunchedEffect(wide) {
        if (faced == wide) return@LaunchedEffect
        shown.snapTo(0f)
        faced = wide
        delay(HandoffStyle.chromeDelayMs)
        shown.animateTo(1f, tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing))
    }
    return { if (faced == wide) shown.value else 0f }
}

/** What stands in for the photo kept sharp where it is the cover just flown in, so it does not blur as it lands. */
@Composable
private fun Sharp(m: RollModel, content: @Composable () -> Unit) {
    val flown = m.coverStandIn?.first.let { it != null && it == m.waiting }
    CompositionLocalProvider(LocalSoftFocus provides (LocalSoftFocus.current && !flown), content = content)
}

/** A picture of `w` by `h` whole in `box`, centred: where it stands until the engine tells where the photo lies. */
private fun wholeIn(box: Size, w: Int, h: Int): Rect {
    val fit = min(box.width / w, box.height / h)
    return Rect(Offset((box.width - w * fit) / 2, (box.height - h * fit) / 2), Size(w * fit, h * fit))
}

/**
 * The photo as pictures the engine renders, when the surface cannot be drawn on: laid where the engine's view says the
 * photo lies on this box, so a pinch, a pan and a pick are the surface's own. Before, held or for one control, lies over
 * it in the same place, left of a split's seam once it opens.
 */
@Composable
private fun Pictures(m: RollModel, hand: Hand, turning: Turning, compare: Compare, loupe: Loupe, close: (() -> Unit)?) {
    val shown = m.picture
    val model by rememberUpdatedState(m)
    val closing by rememberUpdatedState(close)
    val haptics = LocalHaptics.current
    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { model.stage(it.width, it.height) }, contentAlignment = Alignment.Center) {
        val flight = LocalFlight.current
        val key = flightKey(m.folder)
        // Laid here, above the picture, so the one overlay runs on as the awaited picture takes the last one's place.
        Sharp(m) { DevelopIn(m.develop, m::standIn, m.laid, Modifier.zIndex(1f).flightHidden(flight, key)) }
        val awaited = m.waiting?.let(m::standIn)
        if (shown == null) {
            // The cover the roll was opened from stands for its picture until the engine has rendered it.
            if (awaited != null) PhotoPlace(m.displayed?.photo?.rect(), awaited.width.toFloat() / awaited.height, key)
            return@Box
        }
        // Only a picture shown whole has a place a flight can leave from.
        if (m.zoom?.fitted != false) PhotoPlace(m.displayed?.photo?.rect(), shown.width.toFloat() / shown.height, key)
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
                    else detectTapGestures(onDoubleTap = zoom, onLongPress = {}, onTap = { closing?.invoke() })
                }
                .pointerInput(compare) { held(compare) { !model.picking && !hand.listing && !hand.shown && !model.veiled } }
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
        BaseLoupe(m)
        TurnOverlay(turning)
        if (m.busy) Progress(null, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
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
 * A split's two tags, Before left of the seam and After right of it, at the photo's foot: moved by their layers alone
 * as the seam follows the finger, each fading out as its side runs short of room, and with Before as it is let go. The
 * seam is in the photo's own pixels, `origin` where this box lies among them.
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

/** The film base asked: what it is for, PICK FILM BASE and Skip. */
@Composable
private fun BaseBand(m: RollModel) {
    Column(Modifier.fillMaxWidth().padding(start = DS.SectionStyle.inset, top = DS.SectionStyle.inset, end = DS.SectionStyle.inset).footKeys(), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Note(stringResource(if (m.picking) R.string.picking_base else R.string.base_note))
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.pick_base), Modifier.weight(1f), kind = ButtonKind.AWAITED, on = m.picking) { m.picking = !m.picking }
            Button(stringResource(R.string.skip), kind = ButtonKind.KEYCAP) { m.skipBase() }
        }
    }
}

/** The panel's cue held whole, as a shot takes it: on the phone it comes, stays a moment and goes. */
internal val LocalCueHeld = staticCompositionLocalOf { false }

/**
 * Every parameter at once, as the desktop's panel lays them, in a sheet under its title, the photo's place in the roll
 * and its close key: resting over the photo's foot upright, docked down its side on a phone on its side. It opens on the
 * row the hand left lit, cued a moment; the ways to begin again rest in a card at its end.
 */
@Composable
private fun PanelSheet(m: RollModel, modifier: Modifier, kind: SheetKind, resting: Resting?, closed: () -> Unit) {
    val items = panelItems(ordered(m), m.folded)
    // The lit row is laid at the body's top from the first frame: no scroll is seen.
    val lit = remember { litOf(items, m.dial, m.dialBlock) }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = lit?.index ?: 0)
    val cued = remember { lit?.takeIf { it.cued }?.let { panelKey(items[it.index]) } }
    val cue by cueing(cued != null, LocalCueHeld.current)
    // A reset's offer to take it back goes with the panel.
    DisposableEffect(m) { onDispose { m.forget(NoticeKind.RESET) } }
    LazySheet(
        stringResource(R.string.settings),
        modifier,
        kind = kind,
        closed = closed,
        state = state,
        resting = resting,
        handle = resting != null,
        subtitle = whereIn(m),
    ) {
        stacked(items, key = ::panelKey, first = { if (it is PanelItem.Head) Part.HEAD else Part.TITLE }, last = ::lastPart) { item ->
            when (item) {
                is PanelItem.Head -> {
                    val open = item.block.name !in m.folded
                    // Folded, the head says what the block holds; open, a block idle whole for one reason says it once.
                    val told = teased(item.block)
                    Column {
                        BlockHead(item.block.name, open, Modifier, told.line, told.faint, told.said) { m.fold(item.block.name) }
                        val notes = idleNotes(item.block.controls)
                        if (open) notes.block?.let { IdleNote(m, it, item.block.controls.first().id()) }
                    }
                }
                is PanelItem.Row -> {
                    val here = panelKey(item) == cued
                    val notes = idleNotes(item.block.controls)
                    val why = item.control.takeIf { item.block.controls.indexOf(it) in notes.rows }?.why()
                    Box(if (here) Modifier.cue { cue }.focused() else Modifier) { ControlRow(m, item.control, why) }
                }
            }
        }
        item(key = FOOTER) {
            val above = items.lastOrNull()?.let { between(lastPart(it), Part.GROUP) }
            Stack(Modifier.fillMaxWidth().then(if (above != null) Modifier.padding(top = above) else Modifier)) { Footer(m) }
        }
        // Every gesture of the photo, said for good at the panel's foot.
        item(key = "gestures") {
            Label(
                stringResource(R.string.gestures_all),
                Modifier.fillMaxWidth().padding(top = between(Part.GROUP, Part.FOOT)),
                role = TextRole.CAPTION,
                tone = Tone.SECONDARY,
                centred = true,
                wrap = true,
            )
        }
    }
}

private const val FOOTER = "footer"

private fun panelKey(item: PanelItem): String = when (item) {
    is PanelItem.Head -> "head:" + item.block.tab + item.block.name
    is PanelItem.Row -> "row:" + item.control.id()
}

private fun lastPart(item: PanelItem): Part = if (item is PanelItem.Head) Part.HEAD else Part.CONTROL

/** The open photo's place in the roll, its flat-field aside, and the stock it was prepared on; none before a photo. */
@Composable
private fun whereIn(m: RollModel): String? {
    val r = m.roll ?: return null
    val p = m.photo ?: return null
    val shown = r.photos.indices.filter { it != m.flat }
    val at = shown.indexOf(p.index.toInt()) + 1
    val stock = r.stockName
    return if (stock != null) stringResource(R.string.settings_meta, at, shown.size, stock)
    else stringResource(R.string.settings_meta_bare, at, shown.size)
}

/** The panel's sheet over the photo's foot, placed by its lift. */
@Composable
private fun PanelSheet(m: RollModel, placed: Modifier, closed: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        PanelSheet(m, placed.fillMaxWidth().fillMaxHeight(DS.DialStyle.sheetShare), SheetKind.RESTING, null, closed)
    }
}

/** A sheet's veil docked to the screen's edge, its top corners `radius` as it rises over the canvas; what it holds inside. */
private fun Modifier.sheetVeil(radius: Dp) = this
    .veil(radius, docked = true)
    .clip(RoundedCornerShape(topStart = radius, topEnd = radius))
    .pointerInput(Unit) { detectTapGestures { } }

/** A bar the row's height a step inside the sheet's edge, at the opacity `shown` reads: the row the hand left lit. */
@Composable
private fun Modifier.cue(shown: () -> Float): Modifier {
    val edge = gutter()
    return drawBehind {
        val a = shown()
        if (a <= 0f) return@drawBehind
        val width = DS.PanelStyle.cueWidth.toPx()
        drawRoundRect(
            DS.PanelStyle.cueInk.copy(alpha = DS.PanelStyle.cueInk.alpha * a),
            topLeft = Offset((DS.PanelStyle.cueInset - edge).toPx(), 0f),
            size = Size(width, size.height),
            cornerRadius = CornerRadius(width / 2),
        )
    }
}

/** The lit row takes the focus as the panel opens, so a screen reader starts there. */
@Composable
private fun Modifier.focused(): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { runCatching { focus.requestFocus() } }
    return focusRequester(focus).focusable()
}

/**
 * The card at the panel's end: Prepare again, and Reset all, which lays every parameter on its rest at once and offers
 * to take it back; told when there is nothing to reset.
 */
@Composable
private fun Footer(m: RollModel) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    Group {
        ActionRow(
            stringResource(R.string.prepare_again),
            stringResource(R.string.prepare_again_note),
            Icons.chevronRight,
            enabled = !m.busy && !m.exporting,
        ) { m.startPrepare() }
        ActionRow(
            stringResource(R.string.reset_all),
            stringResource(if (m.rested) R.string.reset_none else R.string.reset_note),
            Icons.restore,
            enabled = !m.busy && !m.rested,
        ) {
            scope.launch {
                m.reset().join()
                haptics.rest()
            }
        }
    }
}

/** The open photo's panel in the order the phone lists it (see `ordered`). */
internal fun ordered(m: RollModel): List<Block> = ordered(m.blocks)

/**
 * One control of the panel, and under it `why` it stands idle when that is said here, its row and its reason read as
 * one by TalkBack.
 */
@Composable
private fun ControlRow(m: RollModel, c: Control, why: Idle? = null) {
    if (why == null) return ControlLine(m, c)
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(DS.PanelStyle.reasonGap)) {
        ControlLine(m, c)
        IdleNote(m, why, c.id())
    }
}

/**
 * One control of the panel, its name in the body's ink and only its value or state quieter; whatever the hand does
 * on it makes it the lit row, which the carousel and the next sideways drag then take.
 */
@Composable
private fun ControlLine(m: RollModel, c: Control) {
    // Held still on its first line, the photo above the sheet shows without this control until the finger lifts.
    val peek = { on: Boolean -> m.peek(if (on) c.id() else null) }
    val peeked = m.peeking == c.id()
    when (c) {
        is Control.Slider -> {
            Slider(
                c.label,
                c.readout,
                c.readout.text(),
                // The photo this panel was laid for: its change of frame glides the knob to the next one's value.
                glided(c.position, remember(m.blocks) { m.photo?.index?.toInt() }),
                object : SliderHand {
                    override fun grab() {
                        m.pick(c.id)
                        m.grab()
                    }
                    override fun slide(position: Float) = m.slide(c.id, position)
                    override fun release() {
                        m.release()
                    }
                    override fun reset() {
                        m.pick(c.id)
                        m.rest(c.id)
                    }
                },
                fill = painted(c.lit),
                knob = when (c.knob) { Ink.WHITE -> Knob.WHITE; Ink.BLACK -> Knob.BLACK; else -> Knob.GREY },
                enabled = !c.idle,
                rest = c.rest,
                notches = c.notches,
                peek = peek,
                peeked = peeked,
            )
            if (c.keys.isNotEmpty()) Keys(m, c.keys) { m.pick(c.id + KEYED) }
        }
        is Control.Choice -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            val without by animateFloatAsState(if (peeked) 1f else 0f, tween(if (peeked) DS.Motion.strikeMs else DS.Motion.peekOutMs), label = "without")
            Box(Modifier.fillMaxWidth().peekable(peek = peek)) {
                Label(c.label, Modifier.struck { without }, tone = if (peeked) Tone.TERTIARY else Tone.SECONDARY)
            }
            // The option chosen dimmed while the photo shows without it.
            Box(Modifier.alpha(1f - (1f - DS.State.disabled) * without)) {
                ChoiceRow(c.options.map { it.name }, c.options.indexOfFirst { it.key == c.chosen }, departed = c.retouched, enabled = !c.idle && !m.busy) {
                    m.choose(c.id, c.options[it].key)
                }
            }
        }
        // Its reason is said under it by the panel (`IdleNote`), not by the switch itself.
        is Control.Switch -> Switch(c.label, c.on, Modifier.fillMaxWidth(), enabled = !c.idle, peek = peek, peeked = peeked) { m.switch(c.id, it) }
        is Control.Keys -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Label(c.label, tone = Tone.SECONDARY)
            Keys(m, c.keys)
        }
    }
}

/** A hue as the phone's ramps paint it: physical and muted, never the accent. */
private fun ink(i: Ink): Color = when (i) {
    Ink.RED -> DS.Ramp.red
    Ink.GREEN -> DS.Ramp.green
    Ink.BLUE -> DS.Ramp.blue
    Ink.CYAN -> DS.Ramp.cyan
    Ink.MAGENTA -> DS.Ramp.magenta
    Ink.YELLOW -> DS.Ramp.yellow
    Ink.WHITE -> DS.Colour.white
    Ink.BLACK -> DS.Colour.black
}

/** A track lit as the engine names it: Temperature blue to yellow, Tint green to magenta, a filter in its own hue. */
internal fun painted(lit: Lit): SliderFill = when (lit) {
    is Lit.Level -> SliderFill.Level
    is Lit.Ramp -> SliderFill.Ramp(ink(lit.hue))
    is Lit.Bipolar -> SliderFill.Bipolar(ink(lit.low), ink(lit.high))
    is Lit.Metal -> SliderFill.Metal
}

/** A block's keys as the desktop segments them, the one pressed lit; a lone key stays a key. `touched` before a press. */
@Composable
private fun Keys(m: RollModel, keys: List<Key>, modifier: Modifier = Modifier, touched: () -> Unit = {}) {
    if (keys.size == 1) {
        val k = keys[0]
        return Button(k.label, modifier, size = ButtonSize.SMALL, on = k.pressed, enabled = !m.busy) {
            touched()
            m.press(k.id)
        }
    }
    Tabs(keys.map { it.label }, keys.indexOfFirst { it.pressed }, modifier, enabled = !m.busy) {
        touched()
        m.press(keys[it].id)
    }
}

/** The panel under the island's title on a phone on its side: the two ways back, then every block, `lead` before them. */
@Composable
internal fun PanelBody(m: RollModel, list: LazyListState, modifier: Modifier, lead: (@Composable () -> Unit)? = null) {
    Column(modifier) {
        // The two ways back under the title, apart from it so it is never cut short.
        Row(Modifier.padding(start = DS.SectionStyle.inset, end = DS.SectionStyle.inset, bottom = DS.Space.s), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            // The photo back on its imported state, in one step the bar's Undo takes back.
            Button(stringResource(R.string.reset), size = ButtonSize.SMALL, enabled = !m.busy) { m.reset() }
            Button(stringResource(R.string.prepare_again), size = ButtonSize.SMALL, enabled = !m.busy && !Exports.running) { m.startPrepare() }
        }
        Panel(m, list, Modifier.weight(1f), lead)
    }
}

/**
 * The parameters in one list, no tabs: the colour's blocks first, the film's after them, as the engine lays them; back
 * from a Prepare an idle control opened, scrolled to that control's block.
 */
@Composable
private fun Panel(m: RollModel, list: LazyListState, modifier: Modifier, lead: (@Composable () -> Unit)?) {
    val blocks = ordered(m)
    LaunchedEffect(m.returnTo, blocks) {
        val id = m.returnTo ?: return@LaunchedEffect
        val at = blocks.indexOfFirst { b -> b.controls.any { it.id() == id } }
        if (at >= 0) list.animateScrollToItem(at + if (lead != null) 1 else 0)
        m.returnTo = null
    }
    Column(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            if (lead != null) item(key = 0) {
                Box(Modifier.padding(start = DS.SectionStyle.inset, end = DS.SectionStyle.inset, bottom = DS.SectionStyle.after)) { lead() }
            }
            items(blocks, key = { it.tab + it.name }) { block ->
                val open = block.name !in m.folded
                // The block's title folds it, as on the desktop: a long list keeps to the blocks a hand uses.
                Column(gliding().fillMaxWidth()) {
                    // Folded, the head says what the block holds, so a hand need not open it to know.
                    val told = teased(block)
                    BlockHead(block.name, open, Modifier.padding(horizontal = DS.SectionStyle.inset), told.line, told.faint, told.said) { m.fold(block.name) }
                    Fold(open) {
                        Column(
                            Modifier.padding(start = DS.SectionStyle.inset, end = DS.SectionStyle.inset, bottom = DS.SectionStyle.after),
                            verticalArrangement = Arrangement.spacedBy(DS.SectionStyle.gap),
                        ) {
                            // A block idle whole for one reason says it once, under its title.
                            val notes = idleNotes(block.controls)
                            notes.block?.let { IdleNote(m, it, block.controls.first().id()) }
                            block.controls.forEachIndexed { i, c -> ControlRow(m, c, if (i in notes.rows) c.why() else null) }
                        }
                    }
                }
            }
            // The list runs on under the navigation bar, its last block scrolling clear of it.
            item(key = PANEL_FOOT) { Box(gliding().safeBottom().height(DS.Space.l)) }
        }
    }
}
