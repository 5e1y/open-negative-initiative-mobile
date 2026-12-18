package fr.courtillon.onimobile.ui

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.times
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.BlockHead
import fr.courtillon.onimobile.ds.Bound
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.IconButton
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.KeyPlate
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LazySheet
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Rest
import fr.courtillon.onimobile.ds.Resting
import fr.courtillon.onimobile.ds.Section
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetHold
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.Slider
import fr.courtillon.onimobile.ds.SliderFill
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.animateSheet
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.recede
import fr.courtillon.onimobile.ds.rememberResting
import fr.courtillon.onimobile.ds.restingBeside
import fr.courtillon.onimobile.ds.restingIn
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.selectedRound
import fr.courtillon.onimobile.ds.stacked
import fr.courtillon.onimobile.ds.stillness
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.ds.tile
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Edge
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Lit
import uniffi.oni_mobile_ffi.Mat
import uniffi.oni_mobile_ffi.Stage
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** How long the zoom's readout stays after the hand's last change. */
private const val ZOOM_SAID_MS = 1200L

/**
 * The editor: the photo nearly whole, the roll's strip beside it, every parameter on the photo itself. A vertical drag
 * brings the carousel, a sideways one turns what it lit; the bar's Settings key lays the whole panel in a sheet.
 * Upright, the strip lies under the photo and a sheet rests over the photo's foot, the photo fitted whole above it;
 * on its side, the strip stands down the photo's right edge, the panel docked in its place, Export a card beside it.
 */
@Composable
internal fun EditorScreen(
    m: RollModel,
    hand: Hand = LocalHaptics.current.let { haptics -> remember(m, haptics) { Hand(m, haptics) } },
    sheet: Boolean = false,
    export: Boolean = false,
    rest: Rest = m.sheetRest,
    framing: Framing = remember { Framing() },
) {
    val panel = remember { SheetHold(if (sheet) rest else Rest.CLOSED) }
    val exports = remember { SheetHold(if (export) Rest.OPEN else Rest.CLOSED) }
    hand.scope = rememberCoroutineScope()
    // One sheet at a time; a file being written holds its own open.
    val list = {
        if (panel.open) panel.close()
        else if (!exports.open || !m.exporting) {
            exports.close()
            panel.open(m.sheetRest)
        }
    }
    val exported = {
        if (!exports.open) {
            panel.close()
            exports.open(Rest.OPEN)
        }
    }
    val away = { if (!m.exporting) exports.close() }
    // Back closes a sheet, or the armed pick, before it leaves the photo; it does nothing while an export runs.
    BackHandler(exports.open) { away() }
    BackHandler(panel.open) { panel.close() }
    BackHandler(m.picking) { m.picking = false }
    // A tap on the photo closes whichever sheet is open.
    val close: (() -> Unit)? = when {
        panel.open -> panel::close
        exports.open -> away
        else -> null
    }
    // The chrome steps back while the photo is judged, and takes no touch while Before is held.
    val chrome = Modifier.recede(hand.turning || m.comparing, m.comparing)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) Column(Modifier.fillMaxSize().safeVertical()) {
            Row(Modifier.fillMaxWidth().weight(1f)) {
                Rail(m, exports.open, list, exported, chrome)
                Beside(m, hand, framing, panel, exports, chrome, close)
            }
            if (m.photo?.awaitingBase == true) BaseBand(m, chrome)
        } else Column(Modifier.fillMaxSize().safeVertical()) {
            Bar(m, exports.open, list, exported, chrome)
            Above(m, hand, framing, panel, exports, Modifier.fillMaxWidth().weight(1f), close)
            Strip(m, hand, vertical = false, chrome)
            if (m.photo?.awaitingBase == true) BaseBand(m, chrome)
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
 * The photo's mat on a phone on its side: its gutter to the rail's ink and to the strip's the same, so a photo fitted by
 * its height stands as far from either.
 */
@Composable
private fun wideMat(): Mat = with(LocalDensity.current) {
    val st = DS.PrintStyle
    val left = maxOf(st.least, st.wideSide - railInk()).toPx().toDouble()
    val right = maxOf(st.least, st.wideSide - stripInk()).toPx().toDouble()
    val ends = st.wideEnds.toPx().toDouble()
    Mat(left, ends, right, ends, st.release.toDouble(), st.bias.toDouble(), st.panorama.toDouble())
}

/** A sheet's band over the photo with the canvas the mat on that edge leaves short of `photoAir`, growing in with it. */
private fun aired(band: Float, mat: Double, air: Float): Float =
    band + max(0f, air - mat.toFloat()) * min(1f, band / air)

/**
 * The photo between the bar and the strip, the panel's sheet and the export card resting over its foot, each `float`
 * clear of the sides and the strip; the photo is fitted whole above whichever lies there, on the sheet's own spring.
 */
@Composable
private fun Above(m: RollModel, hand: Hand, framing: Framing, panel: SheetHold, exports: SheetHold, modifier: Modifier, close: (() -> Unit)?) {
    val haptics = LocalHaptics.current
    val settings = rememberResting(panel, Unit) { rest, byHand ->
        // A hand's settling is felt and kept; a key's is neither.
        if (byHand && (rest == Rest.PEEK || rest == Rest.HALF)) {
            haptics.settled()
            m.keepRest(rest)
        }
    }
    val card = rememberResting(exports, Unit, draggable = !m.exporting, confirm = { it != Rest.CLOSED || !m.exporting })
    val mat = uprightMat()
    val air = with(LocalDensity.current) { DS.SheetStyle.photoAir.toPx() }
    BoxWithConstraints(modifier.clipToBounds()) {
        val room = constraints.maxHeight.toFloat()
        val inset = { aired(max(room - settings.edge(room), room - card.edge(room)), mat.bottom, air) }
        Stage(m, hand, framing, Modifier.fillMaxSize(), mat, Edge.BOTTOM, inset, { settings.still && card.still }, close)
        val st = DS.SheetStyle
        if (panel.shown) PanelSheet(m, Modifier.restingIn(settings, false, st.float, st.photoLeast, st.photoAir, st.photoGone), SheetKind.RESTING, settings) { panel.close() }
        if (exports.shown) ExportSheet(m, Modifier.restingIn(card, true, st.float, st.photoLeast, st.photoAir, st.photoGone), card, pinned = false) {
            if (!m.exporting) exports.close()
        }
    }
}

/**
 * The photo between the rail and the screen's edge, the strip standing over its end: the panel docks in the strip's
 * place as the strip slides out, the export card stands beside the strip; the photo is fitted whole left of them.
 */
@Composable
private fun RowScope.Beside(m: RollModel, hand: Hand, framing: Framing, panel: SheetHold, exports: SheetHold, chrome: Modifier, close: (() -> Unit)?) {
    val density = LocalDensity.current
    val card = rememberResting(exports, Unit, vertical = false, draggable = !m.exporting, confirm = { it != Rest.CLOSED || !m.exporting })
    val dock = animateSheet(if (panel.open) 1f else 0f)
    val docked by remember { derivedStateOf { dock.value > 0f } }
    val mat = wideMat()
    val (strip, side, gap, air) = with(density) { listOf(stripWidth().toPx(), DS.DialStyle.sheetSide.toPx(), DS.SheetStyle.sideInset.toPx(), DS.SheetStyle.photoAir.toPx()) }
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
        val slot = constraints.maxWidth.toFloat()
        val inset = {
            val sheet = max(side * dock.value, slot - card.edge(slot))
            max(strip * (1f - dock.value), aired(sheet, if (ltr) mat.right else mat.left, air))
        }
        val settled = { card.still && (dock.value == 0f || dock.value == 1f) }
        Stage(m, hand, framing, Modifier.fillMaxSize(), mat, if (ltr) Edge.RIGHT else Edge.LEFT, inset, settled, close)
        if (exports.shown) ExportSheet(
            m,
            Modifier.restingBeside(card, DS.SheetStyle.side, DS.SheetStyle.sideInset) { strip * (1f - dock.value) + gap },
            card,
            pinned = true,
        ) { if (!m.exporting) exports.close() }
        // The strip on the canvas over the photo's end, so a card coming in passes under it.
        Surface(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().offset { IntOffset((strip * dock.value).roundToInt(), 0) },
            ground = Ground.GROUND,
        ) { Strip(m, hand, vertical = true, chrome) }
        if (docked) PanelSheet(
            m,
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(DS.DialStyle.sheetSide).offset { IntOffset(((1f - dock.value) * side).roundToInt(), 0) },
            SheetKind.SIDE,
            null,
        ) { panel.close() }
    }
}

/**
 * The photo with what lies over it: its hairline, Before's tag, the carousel, the turned dial's readout, the zoom, the
 * hint until it is learnt. The hand takes every finger on it, over the readout too; a tap on it closes the sheet,
 * `close`, when one is open. The photo is fitted in `mat` beside the band `inset` covers along `edge`, sharp once
 * `settled`; both are read as they move, never in composition.
 */
@Composable
private fun Stage(
    m: RollModel,
    hand: Hand,
    framing: Framing,
    modifier: Modifier,
    mat: Mat,
    edge: Edge,
    inset: () -> Float,
    settled: () -> Boolean,
    close: (() -> Unit)?,
) {
    val model by rememberUpdatedState(m)
    val band by rememberUpdatedState(inset)
    val still by rememberUpdatedState(settled)
    val haptics = LocalHaptics.current
    val felt = remember(haptics) { ZoomFelt(haptics) }
    val glide = remember { Glide() }
    glide.scope = rememberCoroutineScope()
    SideEffect {
        framing.mat = mat
        framing.edge = edge
        framing.covered = { band() }
    }
    // Where the photo lies now: the engine's word, or the pictures' own by the same law.
    val where = { if (model.pictures) framing.displayed() else model.displayed }
    LaunchedEffect(mat) { model.mat(mat) }
    LaunchedEffect(edge) {
        // A photo with nothing over its edge, and none before, is drawn as it stands: no frame asked again.
        var told = false
        snapshotFlow { band() to still() }.collect { (px, rests) ->
            if (px == 0f && !told) return@collect
            told = true
            model.inset(edge, px, rests)
        }
    }
    LaunchedEffect(framing) { snapshotFlow { if (model.pictures) framing.displayed() else null }.collect { if (it != null) model.displayed = it } }
    // A double tap's flight ends as another photo opens, or as the stage under it changes.
    LaunchedEffect(glide) {
        snapshotFlow { model.photo?.index }.drop(1).collect {
            glide.cancel()
            framing.reset()
        }
    }
    LaunchedEffect(glide) { snapshotFlow { where()?.stage }.drop(1).collect { glide.cancel() } }
    val hands = Modifier.pointerInput(Unit) {
        hands(hand, { zoom, at, pan ->
            glide.cancel()
            if (model.pictures) {
                val was = framing.displayed()?.let { it.scale / it.fit } ?: 1.0
                framing.pinch(zoom, pan)
                felt.pinched(was, zoom, framing.displayed()?.let { it.scale / it.fit } ?: 1.0)
            } else {
                val was = model.zoom?.scale
                model.gesture(zoom, at.x, at.y, pan.x, pan.y)
                val now = model.zoom?.scale
                if (zoom != 1f && was != null && now != null) felt.pinched(was, zoom, now)
            }
        }) { if (!model.pictures) model.settle() }
    }
    val compare = stringResource(R.string.compare_original)
    val spoken = Modifier.semantics { customActions = listOf(CustomAccessibilityAction(compare) { hand.spoken(); true }) }
    val line = stillness { where()?.photo }
    Surface(modifier.then(hands).then(spoken), ground = Ground.GROUND) {
        Viewer(m, framing, glide, close)
        // A dark frame keeps its edge: a line just outside the print, while it holds still.
        Box(Modifier.fillMaxSize().drawBehind { where()?.let { hairline(it, line.value) } })
        BeforeTag(hand, where, Modifier.align(Alignment.TopStart))
        if (!m.taught && !hand.listing && !hand.shown && m.waiting == null) Hint(Modifier.align(Alignment.Center))
        // The column comes at once under the finger and fades once it has lingered.
        AnimatedVisibility(hand.listing, enter = EnterTransition.None, exit = fadeOut(tween(DS.DialStyle.fadeMs))) { Carousel(hand, m) }
        Readout(hand, m, Modifier.align(Alignment.BottomCenter))
    }
}

/** Before's word on the print, `tagInset` inside the corner of the print the stage shows, as long as Before is. */
@Composable
private fun BeforeTag(hand: Hand, where: () -> Displayed?, modifier: Modifier) {
    val inset = with(LocalDensity.current) { DS.CompareStyle.tagInset.roundToPx() }
    val corner = Modifier.offset {
        val seen = where()?.let { meet(it.photo, it.stage) } ?: return@offset IntOffset(inset, inset)
        IntOffset(seen.left.roundToInt() + inset, seen.top.roundToInt() + inset)
    }
    Appear(hand.before, modifier.then(corner)) {
        Tag(stringResource(R.string.before), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/**
 * A pinch as the hand feels it: the edge where the engine holds the scale short of what was asked, at either end, and
 * a tick as the scale passes 100 %.
 */
private class ZoomFelt(private val haptics: Grammar) {
    private val bound = Bound(haptics)
    private var limit = 0.0

    fun pinched(was: Double, by: Float, now: Double) {
        if (by == 1f || now <= 0.0) return
        if (abs(now - was * by) > now * DS.HapticStyle.held) limit = now
        if ((was - 1.0) * (now - 1.0) < 0.0) haptics.tick()
        if (limit > 0.0) bound.at((now / limit).toFloat(), 1f)
    }
}

/**
 * Back on the left; history, then the photo's turns, then the panel and Export on the right, each pair apart. Export
 * keeps its word while the bar's width holds it, and is its glyph alone on a phone too narrow, so no key ever leaves.
 */
@Composable
private fun Bar(m: RollModel, exporting: Boolean, list: () -> Unit, export: () -> Unit, modifier: Modifier) {
    val p = m.photo
    val word = stringResource(R.string.export)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = DS.BarStyle.inset, vertical = DS.BarStyle.lift)) {
        val legend = with(density) { measurer.measure(word, textStyle(TextRole.BUTTON).copy(fontWeight = FontWeight.SemiBold)).size.width.toDp() }
        val export = 2 * DS.ButtonStyle.smallPadding + DS.ButtonStyle.icon + DS.ButtonStyle.iconGap + legend
        // The pairs keep their gap while the word fits beside it, then give it up before the word goes.
        val spaced = 6 * DS.Touch.target + 3 * DS.BarStyle.pairs + export <= maxWidth
        val worded = spaced || 6 * DS.Touch.target + export <= maxWidth
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(Icons.arrowLeft, stringResource(R.string.back), size = ButtonSize.SMALL) { m.home() }
            Box(Modifier.weight(1f))
            IconButton(Icons.undo, stringResource(R.string.undo), size = ButtonSize.SMALL, enabled = p?.canUndo == true) { m.undo() }
            IconButton(Icons.redo, stringResource(R.string.redo), size = ButtonSize.SMALL, enabled = p?.canRedo == true) { m.redo() }
            if (spaced) Box(Modifier.width(DS.BarStyle.pairs))
            IconButton(Icons.rotate, stringResource(R.string.rotate), size = ButtonSize.SMALL) { m.rotate(1) }
            IconButton(Icons.mirror, stringResource(R.string.mirror), size = ButtonSize.SMALL) { m.mirror() }
            if (spaced) Box(Modifier.width(DS.BarStyle.pairs))
            IconButton(Icons.sliders, stringResource(R.string.settings), size = ButtonSize.SMALL) { list() }
            if (spaced) Box(Modifier.width(DS.BarStyle.pairs))
            // Sunk while its sheet is open: the sheet's own Export is the one blue.
            Button(if (worded) word else "", help = word, icon = Icons.share, size = ButtonSize.SMALL, kind = ButtonKind.ACCENT, sunk = exporting) { export() }
        }
    }
}

/** The bar down the photo's left on a phone on its side: Back at its top, the photo's keys, Export at its foot. */
@Composable
private fun Rail(m: RollModel, exporting: Boolean, list: () -> Unit, export: () -> Unit, modifier: Modifier) {
    val p = m.photo
    Column(
        modifier.fillMaxHeight().padding(horizontal = railInk(), vertical = DS.BarStyle.ends),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(Icons.arrowLeft, stringResource(R.string.back), size = ButtonSize.SMALL) { m.home() }
        Box(Modifier.weight(1f))
        IconButton(Icons.undo, stringResource(R.string.undo), size = ButtonSize.SMALL, enabled = p?.canUndo == true) { m.undo() }
        IconButton(Icons.redo, stringResource(R.string.redo), size = ButtonSize.SMALL, enabled = p?.canRedo == true) { m.redo() }
        Box(Modifier.height(DS.DialStyle.railGap))
        IconButton(Icons.rotate, stringResource(R.string.rotate), size = ButtonSize.SMALL) { m.rotate(1) }
        IconButton(Icons.mirror, stringResource(R.string.mirror), size = ButtonSize.SMALL) { m.mirror() }
        Box(Modifier.height(DS.DialStyle.railGap))
        IconButton(Icons.sliders, stringResource(R.string.settings), size = ButtonSize.SMALL) { list() }
        Box(Modifier.weight(1f))
        val word = stringResource(R.string.export)
        Button("", help = word, icon = Icons.share, size = ButtonSize.SMALL, kind = ButtonKind.ACCENT, sunk = exporting) { export() }
    }
}

/** The canvas between the rail's keys and the photo's side: the rail's own inset. */
private fun railInk(): Dp = DS.BarStyle.inset

/** The canvas between the strip's tiles and its side facing the photo: the ring's room and its gap. */
private fun stripInk(): Dp = DS.StripStyle.ringGap + DS.StripStyle.ring + DS.StripStyle.ringGap

/** The strip's width standing down the photo's side. */
@Composable
private fun stripWidth(): Dp = DS.StripStyle.tile + 2 * (DS.StripStyle.ringGap + DS.StripStyle.ring) + DS.StripStyle.ringGap + gutter()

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
 * region shown rendered at the screen's own definition; a double tap glides to 100 % and back; while the base is picked,
 * a tap reads the bare film under the finger. Until its first frame lands, its tile stands in where the photo will lie.
 */
@Composable
private fun Viewer(m: RollModel, framing: Framing, glide: Glide, close: (() -> Unit)?) {
    if (m.pictures) return Pictures(m, framing, glide, close)
    val model by rememberUpdatedState(m)
    val closing by rememberUpdatedState(close)
    val haptics = LocalHaptics.current
    Box(Modifier.fillMaxSize().onSizeChanged { framing.box = it.toSize() }, contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { context ->
                SurfaceView(context).apply {
                    // The compositor takes every frame the engine presents, whether or not the interface draws.
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {}
                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            model.attach(holder.surface, width, height)
                        }
                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            model.detach()
                        }
                    })
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        val waiting = m.waiting
        val standIn = waiting?.let { m.tiles[it] }
        if (standIn != null) Image(
            standIn,
            null,
            Modifier.laidAt { Lay(standIn.width.toDouble(), standIn.height.toDouble(), framing.stage(), framing.mat).image(null) },
            contentScale = ContentScale.FillBounds,
        )
        else if (waiting != null) Progress(null, Modifier.fillMaxWidth(0.4f))
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { at ->
                            // Fitted or at 100 %: either is a detent the view lands in, felt only as it lands zoomed.
                            model.displayed?.let { d ->
                                glide.toggle(d, at, model::view) { zoomed ->
                                    model.settle()
                                    if (zoomed) haptics.tick()
                                }
                            }
                        },
                        onTap = { at ->
                            val sheet = closing
                            if (sheet != null) sheet() else model.tapped(at.x, at.y)
                        },
                    )
                },
        )
        ZoomReadout(m, Modifier.align(Alignment.TopEnd))
        if (waiting != null || m.busy) Progress(null, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(DS.TagStyle.margin))
    }
}

/** A word laid over the photo's corner as the desktop tags it, so it reads over any picture. */
@Composable
private fun Badge(text: String, modifier: Modifier = Modifier) {
    Tag(text, modifier.padding(DS.TagStyle.margin))
}

/** The view's zoom said awhile after the hand changes it: fitted, else its scale against the full resolution. */
@Composable
private fun ZoomReadout(m: RollModel, modifier: Modifier) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(m.zoomTold) {
        if (m.zoomTold == 0) return@LaunchedEffect
        shown = true
        delay(ZOOM_SAID_MS)
        shown = false
    }
    val z = m.zoom ?: return
    AnimatedVisibility(shown, modifier, enter = fadeIn(), exit = fadeOut()) {
        Badge(if (z.fitted) stringResource(R.string.fitted) else stringResource(R.string.percent, (z.scale * 100).roundToInt()))
    }
}

/**
 * The photo as pictures the engine renders when the surface cannot be drawn on, laid by the engine's own law: zoomed
 * and panned by the hand, Before drawn over it at the share the hand holds.
 */
@Composable
private fun Pictures(m: RollModel, framing: Framing, glide: Glide, close: (() -> Unit)?) {
    val after = m.picture
    val model by rememberUpdatedState(m)
    val closing by rememberUpdatedState(close)
    val haptics = LocalHaptics.current
    Box(Modifier.fillMaxSize().onSizeChanged { framing.box = it.toSize() }, contentAlignment = Alignment.Center) {
        if (after == null) {
            Progress(null, Modifier.fillMaxWidth(0.4f))
            return@Box
        }
        val full = m.fullSize
        SideEffect {
            framing.picture = Size(after.width.toFloat(), after.height.toFloat())
            framing.fullLong = full?.let { max(it.width, it.height) }
        }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { at ->
                            framing.displayed()?.let { d ->
                                glide.toggle(d, at, framing::view) { zoomed ->
                                    framing.displayed()?.let { model.framed(it.fitted, it.scale) }
                                    if (zoomed) haptics.tick()
                                }
                            }
                        },
                        onTap = { at ->
                            val sheet = closing
                            val p = framing.displayed()?.photo
                            if (sheet != null) sheet()
                            else if (model.picking && p != null) {
                                val fx = (at.x - p.left) / (p.right - p.left)
                                val fy = (at.y - p.top) / (p.bottom - p.top)
                                if (fx in 0.0..1.0 && fy in 0.0..1.0) model.pickAt(fx, fy)
                            }
                        },
                    )
                }
                .drawBehind {
                    val d = framing.displayed() ?: return@drawBehind
                    val p = d.photo
                    val at = IntOffset(p.left.roundToInt(), p.top.roundToInt())
                    val size = IntSize((p.right - p.left).roundToInt(), (p.bottom - p.top).roundToInt())
                    val s = d.stage
                    clipRect(s.left.toFloat(), s.top.toFloat(), s.right.toFloat(), s.bottom.toFloat()) {
                        drawImage(after, dstOffset = at, dstSize = size)
                        val before = model.before
                        val share = model.share
                        if (before != null && share > 0f) drawImage(before, dstOffset = at, dstSize = size, alpha = share)
                    }
                },
        )
        if (m.busy) Progress(null, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
    }
}

/**
 * The roll's photos in a row, or a column beside a photo on its side, the open one ringed; a tap opens one, not while
 * the hand turns a dial, which would go on writing the last photo's value onto the next.
 */
@Composable
private fun Strip(m: RollModel, hand: Hand, vertical: Boolean, modifier: Modifier) {
    val roll = m.roll ?: return
    val open = m.photo?.index?.toInt()
    val list = rememberLazyListState()
    LaunchedEffect(open) { if (open != null) list.animateScrollToItem(max(0, open - 2)) }
    StripEnds(list)
    // The open photo's ring lies a step out from its tile: the strip keeps that room free round every tile.
    val ringRoom = DS.StripStyle.ringGap + DS.StripStyle.ring
    // A frame the roll has not measured, tapped: what it lacks and the way to it.
    var unmeasured by remember { mutableStateOf(false) }
    if (unmeasured) Dialog(stringResource(R.string.not_measured), stringResource(R.string.not_measured_note), { unmeasured = false }) {
        Button(stringResource(R.string.close), kind = ButtonKind.KEYCAP) { unmeasured = false }
        Button(stringResource(R.string.prepare_again), kind = ButtonKind.KEYCAP) {
            unmeasured = false
            m.startPrepare()
        }
    }
    val cell: @Composable (Int) -> Unit = { i ->
        LaunchedEffect(i) { m.load(i) }
        val tile = m.tiles[i]
        // A photo its roll has not measured opens nothing, and says so by its dimmed tile and, tapped, in words.
        val ready = roll.prepared[i] && i != m.flat
        Box(
            Modifier.width(DS.StripStyle.tile).height(DS.StripStyle.height).selectedRound(i == open).tile()
                .alpha(if (ready) 1f else DS.State.disabled)
                .clickable(enabled = i != open && i != m.flat && !hand.turning) { if (ready) m.open(i) else unmeasured = true },
        ) {
            if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON)
        }
    }
    // Its tiles keep the screen's margin from the glass's edge and rounded corners, the ring's room inside it.
    if (vertical) LazyColumn(
        modifier.fillMaxHeight().width(stripWidth()),
        state = list,
        contentPadding = PaddingValues(start = ringRoom + DS.StripStyle.ringGap, end = ringRoom + gutter(), top = DS.StripStyle.ends, bottom = DS.StripStyle.ends),
        verticalArrangement = Arranged.tiles,
    ) { itemsIndexed(roll.photos) { i, _ -> cell(i) } }
    else LazyRow(
        modifier.fillMaxWidth().height(DS.StripStyle.height + 2 * ringRoom + DS.StripStyle.foot),
        state = list,
        contentPadding = PaddingValues(start = gutter(), end = gutter(), top = ringRoom, bottom = ringRoom + DS.StripStyle.foot),
        horizontalArrangement = Arranged.tiles,
    ) { itemsIndexed(roll.photos) { i, _ -> cell(i) } }
}

/** The strip's ends, felt as a drag or its fling runs into the roll's first or last photo, not as it follows a pick. */
@Composable
private fun StripEnds(list: LazyListState) {
    val haptics = LocalHaptics.current
    val end = remember(haptics) { Bound(haptics) }
    var handled by remember { mutableStateOf(false) }
    LaunchedEffect(list) { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) handled = true } }
    LaunchedEffect(list) {
        snapshotFlow { if (list.isScrollInProgress) along(list) else null }.collect { at ->
            if (at == null) handled = false else if (handled) end.within(at, 0f, 1f)
        }
    }
}

/** How far along the roll the strip stands, 0 at its first photo, 1 at its last. */
private fun along(list: LazyListState): Float {
    if (!list.canScrollBackward) return 0f
    if (!list.canScrollForward) return 1f
    val info = list.layoutInfo
    val first = info.visibleItemsInfo.firstOrNull() ?: return 0f
    val room = max(1, info.totalItemsCount - info.visibleItemsInfo.size)
    val inside = -first.offset.toFloat() / max(1, first.size)
    // Short of an end it never reads as on it: only the list's own ends are.
    return ((first.index + inside) / room).coerceIn(DS.HapticStyle.rearm, 1f - DS.HapticStyle.rearm)
}


/** The film base asked: what it is for, PICK FILM BASE and Skip. */
@Composable
private fun BaseBand(m: RollModel, modifier: Modifier) {
    Stack(modifier.fillMaxWidth().gutters().footKeys()) {
        Note(stringResource(if (m.picking) R.string.picking_base else R.string.base_note), Modifier.part(Part.TITLE))
        KeyPlate(Modifier.part(Part.CONTROL)) {
            Button(stringResource(R.string.pick_base), Modifier.weight(1f), kind = ButtonKind.AWAITED, on = m.picking) { m.picking = !m.picking }
            Button(stringResource(R.string.skip), kind = ButtonKind.KEYCAP) { m.skipBase() }
        }
    }
}

/**
 * Every parameter at once, as the desktop's panel lays them, in a sheet under its title and its close key, the two
 * ways back under the title: resting over the photo's foot upright, docked down its side on a phone on its side.
 */
@Composable
private fun PanelSheet(m: RollModel, modifier: Modifier, kind: SheetKind, resting: Resting?, closed: () -> Unit) {
    val blocks = ordered(m)
    LazySheet(
        stringResource(R.string.settings),
        modifier,
        kind = kind,
        closed = closed,
        resting = resting,
        handle = resting != null,
        actions = {
            // The photo back on its imported state, in one step the bar's Undo takes back.
            Button(stringResource(R.string.reset), size = ButtonSize.COMPACT, kind = ButtonKind.KEYCAP, enabled = !m.busy) { m.reset() }
            Button(stringResource(R.string.prepare_again), size = ButtonSize.COMPACT, kind = ButtonKind.KEYCAP, enabled = !m.busy && !m.exporting) { m.startPrepare() }
        },
    ) {
        // Blocks lie on air, no rule between them: a block's title folds it, as on the desktop, its controls a group.
        stacked(blocks, key = { it.tab + it.name }, first = { Part.SECTION }, last = { if (it.name in m.folded) Part.SECTION else Part.GROUP }) { block ->
            val open = block.name !in m.folded
            BlockHead(block.name, open, Modifier.part(Part.SECTION)) { m.fold(block.name) }
            if (open) Group(modifier = Modifier.part(Part.GROUP)) { for (c in block.controls) ControlRow(m, c) }
        }
    }
}

/** The panel's blocks as the phone lists them: the engine lists the film's tab first, the colour's, a photo's own, leads. */
internal fun ordered(m: RollModel): List<Block> {
    val tabs = m.blocks.map { it.tab }.distinct()
    return m.blocks.sortedBy { -tabs.indexOf(it.tab) }
}

/** The parameters in one list, no tabs: the colour's blocks first, the film's after them, as the engine lays them. */
@Composable
private fun ControlRow(m: RollModel, c: Control) {
    when (c) {
        is Control.Slider -> {
            Slider(
                c.label,
                c.readout.text(),
                c.position,
                object : SliderHand {
                    override fun grab() {
                        m.grab()
                    }
                    override fun slide(position: Float) = m.slide(c.id, position)
                    override fun release() {
                        m.release()
                    }
                    override fun reset() {
                        m.rest(c.id)
                    }
                },
                fill = painted(c.lit),
                knob = when (c.knob) { Ink.WHITE -> Knob.WHITE; Ink.BLACK -> Knob.BLACK; else -> Knob.GREY },
                enabled = !c.idle,
                rest = c.rest,
                notches = c.notches,
            )
            if (c.keys.isNotEmpty()) Keys(m, c.keys)
        }
        is Control.Choice -> Stack {
            Label(c.label, Modifier.part(Part.TITLE), tone = Tone.SECONDARY)
            Choices(c.options.map { it.key to it.name }, c.chosen, Modifier.part(Part.CONTROL)) { m.choose(c.id, it) }
        }
        is Control.Switch -> Switch(c.label, c.on, Modifier.fillMaxWidth(), enabled = !c.idle) { m.switch(c.id, it) }
        is Control.Keys -> Stack {
            Label(c.label, Modifier.part(Part.TITLE), tone = Tone.SECONDARY)
            Keys(m, c.keys, Modifier.part(Part.CONTROL))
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

/** A block's keys as the desktop segments them, the one pressed lit; a lone key stays a key. */
@Composable
private fun Keys(m: RollModel, keys: List<Key>, modifier: Modifier = Modifier) {
    if (keys.size == 1) {
        val k = keys[0]
        return Button(k.label, modifier, size = ButtonSize.SMALL, on = k.pressed, enabled = !m.busy) { m.press(k.id) }
    }
    Tabs(keys.map { it.label }, keys.indexOfFirst { it.pressed }, modifier, enabled = !m.busy) { m.press(keys[it].id) }
}

/** Where in its frame's file the bar stands once the frame has reached `stage`: a rough share of the time each takes. */
private fun share(stage: Stage?): Float = when (stage) {
    Stage.DECODING -> 0.1f
    Stage.RENDERING -> 0.4f
    Stage.ENCODING -> 0.8f
    Stage.WRITING -> 0.95f
    else -> 0f
}

private fun stageText(stage: Stage?): Int = when (stage) {
    Stage.DECODING -> R.string.stage_decoding
    Stage.RENDERING -> R.string.stage_rendering
    Stage.ENCODING -> R.string.stage_encoding
    Stage.WRITING -> R.string.stage_writing
    else -> R.string.stage_waiting
}

/** A folder as the person finds it in their files: from the phone's shared storage, not the system's mount. */
private fun shown(folder: String): String = folder.removePrefix("/storage/emulated/0/")

/** What the last export wrote and where, so the person finds the files. */
@Composable
private fun Written(m: RollModel, e: Exported) {
    val n = e.files.size
    val written = pluralStringResource(R.plurals.files_written, n, n)
    Label(if (e.stopped) stringResource(R.string.export_stopped, written) else written, role = TextRole.SECTION, wrap = true)
    Label(shown(e.folder), role = TextRole.VALUE, tone = Tone.SECONDARY, wrap = true)
    // Where the time went, summed over the photos: the next speed-up is aimed at the longest.
    val s = e.seconds.map { decimal(it, 1) }
    if (s.size == 4) Note(stringResource(R.string.export_times, duration(e.total), s[0], s[1], s[2], s[3]))
    // What was written goes on at once: to another app, or to the Gallery to be seen whole.
    val context = LocalContext.current
    val files = e.files.map { java.io.File(it) }.filter { it.isFile }
    if (files.isNotEmpty()) KeyPlate(Modifier.fillMaxWidth()) {
        val unlent = stringResource(R.string.cannot_lend)
        Button(stringResource(R.string.view), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { if (!view(context, files.first())) m.tell(unlent) }
        Button(stringResource(R.string.share), Modifier.weight(1f), icon = Icons.share, kind = ButtonKind.KEYCAP) { if (!share(context, files)) m.tell(unlent) }
    }
}

/**
 * Export as the desktop's column lays it, a card resting over the photo, which stays in view: what it writes, the
 * format and what was written, then EXPORT alone at its foot, Stop in its place while it runs; its close key, a drag
 * down or a tap on the photo closes it, none while a file is written.
 */
@Composable
internal fun ExportSheet(m: RollModel, modifier: Modifier, resting: Resting?, pinned: Boolean, closed: () -> Unit) {
    var jpeg by remember { mutableStateOf(true) }
    var roll by remember { mutableStateOf(false) }
    // The open photo's whole decode starts as the sheet opens, while the format is chosen.
    LaunchedEffect(Unit) { m.readyExport() }
    Sheet(
        stringResource(R.string.export),
        modifier,
        kind = SheetKind.RESTING,
        // A file being written is not left: the close key holds until it is done or stopped.
        closed = closed,
        closable = !m.exporting,
        resting = resting,
        handle = resting?.vertical == true,
        pinned = pinned,
        foot = {
            if (m.exporting) Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.KEYCAP) { m.stop() }
            else Button(stringResource(R.string.export), Modifier.fillMaxWidth(), icon = Icons.share, kind = ButtonKind.ACCENT) { m.export(roll, jpeg) }
        },
    ) {
        Note(stringResource(R.string.export_note), Modifier.part(Part.CONTROL))
        Section(stringResource(R.string.export_as)) {
            // While a file is written the choice stays legible and holds: a press then changes nothing.
            Tabs(listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll)), if (roll) 1 else 0) { if (!m.exporting) roll = it == 1 }
        }
        Section(stringResource(R.string.format)) {
            Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), if (jpeg) 0 else 1) { if (!m.exporting) jpeg = it == 0 }
        }
        // What runs and what was written, a card a group's air under the format.
        if (m.exporting) Group(modifier = Modifier.part(Part.GROUP)) {
            val p = m.progress?.takeIf { it.running && it.total > 0u }
            val total = m.exportNames.size
            val at = (p?.done?.toInt() ?: 0).coerceAtMost(max(total - 1, 0))
            Label(stringResource(R.string.exporting_photo, at + 1, total), wrap = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(stringResource(stageText(p?.stage)), Modifier.weight(1f), tone = Tone.SECONDARY)
                Label(duration(m.elapsed.toDouble()), role = TextRole.VALUE, tone = Tone.SECONDARY)
            }
            Progress(p?.let { (it.done.toFloat() + share(it.stage)) / it.total.toFloat() }, Modifier.fillMaxWidth())
        } else m.exported?.let { e -> Group(modifier = Modifier.part(Part.GROUP)) { Written(m, e) } }
    }
}
