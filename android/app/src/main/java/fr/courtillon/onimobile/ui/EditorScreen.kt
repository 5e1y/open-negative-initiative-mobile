package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.times
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.rotate
import kotlinx.coroutines.delay
import fr.courtillon.onimobile.ds.Icon
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.viewinterop.AndroidView
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import kotlin.math.min
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import uniffi.oni_mobile_ffi.Lit
import uniffi.oni_mobile_ffi.Ink
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.SliderFill
import fr.courtillon.onimobile.ds.textStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import fr.courtillon.onimobile.ds.selectedRound
import fr.courtillon.onimobile.ds.tile
import fr.courtillon.onimobile.ds.Divider
import fr.courtillon.onimobile.ds.BlockHead
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Bound
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.LocalHaptics
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshotFlow
import kotlin.math.abs
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.IconButton
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Section
import fr.courtillon.onimobile.ds.Slider
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.roll.RollModel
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.BasicText
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Idle
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Stage
import kotlin.math.max
import kotlin.math.floor
import kotlin.math.roundToInt

/** How long the zoom's readout stays after the hand's last change. */
private const val ZOOM_SAID_MS = 1200L

/**
 * The editor: the photo nearly whole, the roll's strip beside it, every parameter on the photo itself. A vertical drag
 * brings the carousel, a sideways one turns what it lit; the bar's Settings key lays the whole panel in a sheet.
 * Upright, the strip lies under the photo; on its side, down the photo's right edge.
 */
@Composable
internal fun EditorScreen(
    m: RollModel,
    hand: Hand = LocalHaptics.current.let { haptics -> remember(m, haptics) { Hand(m, haptics) } },
    sheet: Boolean = false,
    export: Boolean = false,
) {
    var exporting by remember { mutableStateOf(export) }
    // The panel's state is the model's, so a Prepare opened from an idle control comes back on it.
    remember(m) { if (sheet) m.panelOpen = true }
    var listing by m::panelOpen
    hand.scope = rememberCoroutineScope()
    // Back closes a sheet, or the armed pick, before it leaves the photo; it does nothing while an export runs.
    BackHandler(exporting) { if (!m.exporting) exporting = false }
    BackHandler(listing) { listing = false }
    BackHandler(m.picking) { m.picking = false }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        // Where the photo's stage ends and the sheet begins, in the screen's pixels: what of the stage the sheet covers.
        var stageFoot by remember { mutableFloatStateOf(0f) }
        var sheetTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
        val covered = if (listing && !wide) max(0f, stageFoot - sheetTop) else 0f
        val foot = Modifier.onGloballyPositioned { stageFoot = it.boundsInRoot().bottom }
        // On its side the bar is a rail down the photo's left and the panel lies in the strip's place, the photo
        // between them its whole height, still in the hand.
        if (wide) Column(Modifier.fillMaxSize().safeVertical()) {
            Row(Modifier.fillMaxWidth().weight(1f)) {
                Rail(m, exporting, { listing = !listing }) { exporting = true }
                Stage(m, hand, Modifier.weight(1f).fillMaxHeight(), 0f, null)
                if (listing) Docked(m) { listing = false } else Strip(m, hand, vertical = true)
            }
            if (m.photo?.awaitingBase == true) BaseBand(m)
        } else Column(Modifier.fillMaxSize().safeVertical()) {
            Bar(m, exporting, { listing = true }) { exporting = true }
            Stage(m, hand, foot.fillMaxWidth().weight(1f), covered, if (listing) ({ listing = false }) else null)
            Strip(m, hand, vertical = false)
            if (m.photo?.awaitingBase == true) BaseBand(m)
        }
        if (listing && !wide) PanelSheet(m, Modifier.onGloballyPositioned { sheetTop = it.boundsInRoot().top }) { listing = false }
        if (exporting) ExportSheet(m) { exporting = false }
    }
}

/**
 * The photo with what lies over it: the carousel, the turned dial's readout, the zoom, the hint until it is learnt.
 * The hand takes every finger on it, over the readout too; a tap on it closes the sheet, `close`, when one is open.
 */
@Composable
private fun Stage(m: RollModel, hand: Hand, modifier: Modifier, covered: Float, close: (() -> Unit)?) {
    // The photo rises above the panel's sheet as it opens.
    val inset by animateFloatAsState(covered, tween(DS.Motion.slideMs.toInt()), label = "inset")
    val model by rememberUpdatedState(m)
    val framing = remember { Framing() }
    val haptics = LocalHaptics.current
    val felt = remember(haptics) { ZoomFelt(haptics) }
    val compare = remember(m, haptics) { Compare(m, haptics) { if (model.pictures) framing.span() else model.displayed?.span() } }
    compare.scope = rememberCoroutineScope()
    // A split's tags take the Before badge's place; read so only its start and end lay the stage again.
    val split by remember { derivedStateOf { model.splitAt != null } }
    val hands = Modifier.pointerInput(Unit) {
        hands(hand, { zoom, at, pan ->
            if (model.pictures) {
                val was = framing.zoom
                framing.pinch(zoom, pan)
                felt.pinched(was.toDouble(), zoom, framing.zoom.toDouble())
            } else {
                val was = model.zoom?.scale
                model.gesture(zoom, at.x, at.y, pan.x, pan.y)
                val now = model.zoom?.scale
                if (zoom != 1f && was != null && now != null) felt.pinched(was, zoom, now)
            }
        }) { if (!model.pictures) model.settle() }
    }
    Surface(modifier.then(hands), ground = Ground.GROUND) {
        Viewer(m, hand, compare, framing, inset, inset == covered, close)
        if (m.comparing && split) SplitTags(m, compare)
        else if (m.comparing) Badge(stringResource(R.string.before), Modifier.align(Alignment.TopStart))
        if (!m.taught && !hand.listing && !hand.shown && m.waiting == null) Hint(Modifier.align(Alignment.Center))
        // The column comes at once under the finger and fades once it has lingered.
        AnimatedVisibility(hand.listing, enter = EnterTransition.None, exit = fadeOut(tween(DS.DialStyle.fadeMs))) { Carousel(hand, m) }
        Readout(hand, m, Modifier.align(Alignment.BottomCenter))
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
private fun Bar(m: RollModel, exporting: Boolean, list: () -> Unit, export: () -> Unit) {
    val p = m.photo
    val word = stringResource(R.string.export)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = DS.Space.s, vertical = DS.Space.xs)) {
        val legend = with(density) { measurer.measure(word, textStyle(TextRole.BUTTON).copy(fontWeight = FontWeight.SemiBold)).size.width.toDp() }
        val export = 2 * DS.ButtonStyle.smallPadding + DS.ButtonStyle.icon + DS.Space.xs + legend
        // The pairs keep their gap while the word fits beside it, then give it up before the word goes.
        val spaced = 6 * DS.Touch.target + 3 * DS.Space.m + export <= maxWidth
        val worded = spaced || 6 * DS.Touch.target + export <= maxWidth
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(Icons.arrowLeft, stringResource(R.string.back), size = ButtonSize.SMALL) { m.home() }
            Box(Modifier.weight(1f))
            IconButton(Icons.undo, stringResource(R.string.undo), size = ButtonSize.SMALL, enabled = p?.canUndo == true) { m.undo() }
            IconButton(Icons.redo, stringResource(R.string.redo), size = ButtonSize.SMALL, enabled = p?.canRedo == true) { m.redo() }
            if (spaced) Box(Modifier.width(DS.Space.m))
            IconButton(Icons.rotate, stringResource(R.string.rotate), size = ButtonSize.SMALL) { m.rotate(1) }
            IconButton(Icons.mirror, stringResource(R.string.mirror), size = ButtonSize.SMALL) { m.mirror() }
            if (spaced) Box(Modifier.width(DS.Space.m))
            IconButton(Icons.sliders, stringResource(R.string.settings), size = ButtonSize.SMALL) { list() }
            if (spaced) Box(Modifier.width(DS.Space.m))
            // Sunk while its sheet is open: the sheet's own Export is the one blue.
            Button(if (worded) word else "", help = word, icon = Icons.share, size = ButtonSize.SMALL, kind = ButtonKind.ACCENT, sunk = exporting) { export() }
        }
    }
}

/** The bar down the photo's left on a phone on its side: Back at its top, the photo's keys, Export at its foot. */
@Composable
private fun Rail(m: RollModel, exporting: Boolean, list: () -> Unit, export: () -> Unit) {
    val p = m.photo
    Column(
        Modifier.fillMaxHeight().padding(horizontal = DS.Space.s, vertical = DS.Space.l),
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

/**
 * The photo, drawn by the engine straight on a texture: one finger edits it (see `hands`), two pinch and pan it, the
 * region shown rendered at the screen's own definition; a double tap goes to 100 % and back; held, it shows the photo
 * before any edit; while the base is picked, a press shows it through the loupe and a lift reads the bare film there.
 * Until its first frame lands, its tile stands in for it.
 */
@Composable
private fun Viewer(m: RollModel, hand: Hand, compare: Compare, framing: Framing, inset: Float, settled: Boolean, close: (() -> Unit)?) {
    val model by rememberUpdatedState(m)
    val closing by rememberUpdatedState(close)
    val above = with(LocalDensity.current) { Modifier.padding(bottom = inset.toDp()) }
    if (m.pictures) return Box(above) { Pictures(m, hand, compare, framing, close) }
    // A photo with nothing over its foot, and none before, is drawn as it stands: no frame asked again.
    var told by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(inset, settled) {
        if (inset == 0f && told == 0f) return@LaunchedEffect
        told = inset
        model.inset(inset, settled)
    }
    val haptics = LocalHaptics.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
        if (standIn != null) Image(standIn, null, above.fillMaxSize(), contentScale = ContentScale.Fit)
        else if (waiting != null) Progress(null, Modifier.fillMaxWidth(0.4f))
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(m.picking) {
                    // Fitted or at 100 %: either is a detent the view lands in.
                    val zoom: (Offset) -> Unit = { at ->
                        model.toggleZoom(at.x, at.y)
                        haptics.tick()
                    }
                    if (model.picking) pressToPick(haptics, { model.loupeAt(it.x, it.y) }, model::loupeLift, zoom)
                    else detectTapGestures(
                        onDoubleTap = zoom,
                        // A hold is Compare's (`held`), never a tap as well.
                        onLongPress = {},
                        onTap = { closing?.invoke() },
                    )
                }
                .pointerInput(compare) { held(compare) { !model.picking && !hand.listing && !hand.shown } },
        )
        BaseLoupe(m)
        ZoomReadout(m, Modifier.align(Alignment.TopEnd))
        if (waiting != null || m.busy) Progress(null, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(DS.Space.s))
    }
}

/** A word laid over the photo's corner as the desktop tags it, so it reads over any picture. */
@Composable
private fun Badge(text: String, modifier: Modifier = Modifier) {
    Tag(text, modifier.padding(DS.Space.s))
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
 * The pictures' own zoom and pan, when the engine cannot draw on the surface, and the picture as fitted in its box:
 * read when the hand moves, so the pan and a pick follow the picture's shape as it stands now.
 */
@Stable
private class Framing {
    var zoom by mutableFloatStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
    var fitted = Size.Zero
    var box = Size.Zero

    fun pinch(scale: Float, by: Offset) {
        zoom = (zoom * scale).coerceIn(1f, 8f)
        val limitX = max(0f, (fitted.width * zoom - box.width) / 2)
        val limitY = max(0f, (fitted.height * zoom - box.height) / 2)
        pan = Offset((pan.x + by.x).coerceIn(-limitX, limitX), (pan.y + by.y).coerceIn(-limitY, limitY))
    }

    fun reset() {
        zoom = 1f
        pan = Offset.Zero
    }

    /** The picture as zoomed and panned, met with its box; none before it is laid. */
    fun span(): Span? {
        if (fitted == Size.Zero) return null
        val (cx, cy) = box.width / 2 + pan.x to box.height / 2 + pan.y
        val (hw, hh) = fitted.width * zoom / 2 to fitted.height * zoom / 2
        return Span(max(0f, cx - hw), max(0f, cy - hh), min(box.width, cx + hw), min(box.height, cy + hh))
    }

    /** Where `at` on the box lies on the picture, in fractions from its top left; none off it. */
    fun onPhoto(at: Offset): Offset? {
        if (fitted == Size.Zero) return null
        val (cx, cy) = unframed(at.x) to (at.y - box.height / 2 - pan.y) / zoom + box.height / 2
        val on = Offset((cx - (box.width - fitted.width) / 2) / fitted.width, (cy - (box.height - fitted.height) / 2) / fitted.height)
        return on.takeIf { it.x in 0f..1f && it.y in 0f..1f }
    }

    /** `x` on the box as the framed picture's own, before its zoom and pan. */
    fun unframed(x: Float): Float = (x - box.width / 2 - pan.x) / zoom + box.width / 2
}

/** Before as the held split lays it: `blend` of it left of the seam, `blend` less what came back right of it. */
private fun ContentDrawScope.before(m: RollModel, framing: Framing) {
    val seam = m.splitAt
    if (seam == null) return faded(m.blend) { drawContent() }
    val x = framing.unframed(seam)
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
private fun DrawScope.seam(m: RollModel, framing: Framing) {
    val s = framing.span() ?: return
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
 * as the seam follows the finger, each fading out as its side runs short of room, and with Before as it is let go.
 */
@Composable
private fun SplitTags(m: RollModel, compare: Compare) {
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
                translationX = if (left) seam - gap - size.width else seam + gap
                translationY = s.foot - inset - size.height
                val side = if (left) seam - s.left else s.right - seam
                alpha = m.blend * ((side - room) / fade).coerceIn(0f, 1f)
            },
        )
    }
}

/** The photo as pictures the engine renders, zoomed and panned by the view, when the surface cannot be drawn on. */
@Composable
private fun Pictures(m: RollModel, hand: Hand, compare: Compare, framing: Framing, close: (() -> Unit)?) {
    val photo = m.photo?.index
    LaunchedEffect(photo) { framing.reset() }
    val shown = m.picture
    val model by rememberUpdatedState(m)
    val closing by rememberUpdatedState(close)
    val haptics = LocalHaptics.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val (bw, bh) = with(LocalDensity.current) { maxWidth.toPx() to maxHeight.toPx() }
        if (shown == null) {
            Progress(null, Modifier.fillMaxWidth(0.4f))
            return@BoxWithConstraints
        }
        val fit = min(bw / shown.width, bh / shown.height)
        val framed = Modifier.graphicsLayer {
            scaleX = framing.zoom
            scaleY = framing.zoom
            translationX = framing.pan.x
            translationY = framing.pan.y
        }
        SideEffect {
            framing.fitted = Size(shown.width * fit, shown.height * fit)
            framing.box = Size(bw, bh)
        }
        Image(
            shown,
            null,
            Modifier
                .fillMaxSize()
                .pointerInput(m.picking) {
                    val zoom: (Offset) -> Unit = {
                        if (framing.zoom != 1f) haptics.tick()
                        framing.reset()
                    }
                    if (model.picking) pressToPick(haptics, { at ->
                        val on = framing.onPhoto(at)
                        if (on != null) model.loupeAt(at, on.x.toDouble(), on.y.toDouble(), framing.fitted * framing.zoom)
                        on != null
                    }, model::loupeLift, zoom)
                    else detectTapGestures(onDoubleTap = zoom, onLongPress = {}, onTap = { closing?.invoke() })
                }
                .pointerInput(compare) { held(compare) { !model.picking && !hand.listing && !hand.shown } }
                .then(framed),
            contentScale = ContentScale.Fit,
        )
        // Before over the photo in the same framing: whole while held, left of a split's seam once it opens; one
        // control's Before as a hold on it lays it.
        val over = m.before
        if ((m.comparing || m.peeking != null) && over != null) {
            Image(over, null, Modifier.fillMaxSize().then(framed).drawWithContent { before(model, framing) }, contentScale = ContentScale.Fit)
        }
        if (m.comparing) Box(Modifier.fillMaxSize().drawBehind { seam(model, framing) })
        BaseLoupe(m)
        if (m.busy) Progress(null, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
    }
}

/**
 * The roll's photos in a row, or a column beside a photo on its side, the open one ringed; a tap opens one, not while
 * the hand turns a dial, which would go on writing the last photo's value onto the next.
 */
@Composable
private fun Strip(m: RollModel, hand: Hand, vertical: Boolean) {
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
    val pops = rewarded(m, list, open)
    val cell: @Composable (Int) -> Unit = { i ->
        LaunchedEffect(i) { m.load(i) }
        val tile = m.tiles[i]
        // A photo its roll has not measured opens nothing, and says so by its dimmed tile and, tapped, in words.
        val ready = roll.prepared[i] && i != m.flat
        val work = m.marks.getOrNull(i)?.work() ?: Work.NONE
        val said = described(roll.photos[i].substringAfterLast('/'), work)
        Column(Modifier.width(DS.StripStyle.tile)) {
            Box(
                Modifier.fillMaxWidth().height(DS.StripStyle.height).selectedRound(i == open).tile()
                    .alpha(if (ready) 1f else DS.State.disabled)
                    .clickable(enabled = i != open && i != m.flat && !hand.turning) { if (ready) m.open(i) else unmeasured = true }
                    .semantics { contentDescription = said },
            ) {
                if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON)
            }
            // Under the tile, clear of the open one's ring: the photo itself is never marked over.
            Box(Modifier.padding(top = ringRoom).fillMaxWidth().height(DS.StripStyle.markBand).workMark(work) { pops[i]?.value ?: 1f })
        }
    }
    // Its tiles keep the screen's margin from the glass's edge and rounded corners, the ring's room inside it.
    if (vertical) LazyColumn(
        Modifier.fillMaxHeight().width(DS.StripStyle.tile + 2 * ringRoom + DS.Space.xs + DS.Touch.edge),
        state = list,
        contentPadding = PaddingValues(start = ringRoom + DS.Space.xs, end = ringRoom + DS.Touch.edge, top = DS.Space.l, bottom = DS.Space.l),
        verticalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
    ) { itemsIndexed(roll.photos) { i, _ -> cell(i) } }
    else LazyRow(
        Modifier.fillMaxWidth().height(DS.StripStyle.height + 2 * ringRoom + DS.StripStyle.markBand + DS.Space.s),
        state = list,
        contentPadding = PaddingValues(start = DS.Touch.edge, end = DS.Touch.edge, top = ringRoom, bottom = DS.Space.s),
        horizontalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
    ) { itemsIndexed(roll.photos) { i, _ -> cell(i) } }
}

/** A tile's words: its photo's name, then whether it was retouched, exported, or changed since its export. */
@Composable
private fun described(name: String, work: Work): String = when (work) {
    Work.NONE -> name
    Work.EDITED -> stringResource(R.string.tile_edited, name)
    Work.CURRENT -> stringResource(R.string.tile_exported, name)
    Work.STALE -> stringResource(R.string.tile_stale, name)
}

/**
 * The marks an export just wrote, popping in from the open tile outwards, one after another; a tile out of view
 * just shows its new mark. The reward is taken once, so a strip laid again never plays it twice.
 */
@Composable
private fun rewarded(m: RollModel, list: LazyListState, open: Int?): Map<Int, Animatable<Float, AnimationVector1D>> {
    val pops = remember { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val scope = rememberCoroutineScope()
    val s = DS.StripStyle
    LaunchedEffect(m.reward) {
        val r = m.reward ?: return@LaunchedEffect
        m.reward = null
        val seen = list.layoutInfo.visibleItemsInfo.map { it.index }.toSet()
        val order = r.photos.filter { it in seen }.sortedBy { abs(it - (open ?: it)) }
        val springs = order.associateWith { Animatable(s.markFrom) }
        pops.putAll(springs)
        order.forEachIndexed { k, i ->
            scope.launch {
                delay(k * s.markStaggerMs)
                springs.getValue(i).animateTo(1f, spring(s.markDamping, s.markStiffness))
                pops.remove(i)
            }
        }
    }
    return pops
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
private fun BaseBand(m: RollModel) {
    Column(Modifier.fillMaxWidth().padding(DS.SectionStyle.inset), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Note(stringResource(if (m.picking) R.string.picking_base else R.string.base_note))
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.pick_base), Modifier.weight(1f), kind = ButtonKind.AWAITED, on = m.picking) { m.picking = !m.picking }
            Button(stringResource(R.string.skip), kind = ButtonKind.KEYCAP) { m.skipBase() }
        }
    }
}

/** Every parameter at once, as the desktop's panel lays them, under its title and its close key. */
@Composable
private fun PanelColumn(m: RollModel, modifier: Modifier, closed: () -> Unit) {
    Column(modifier) {
        Divider()
        Row(Modifier.fillMaxWidth().padding(start = DS.SectionStyle.inset, end = DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(R.string.settings), Modifier.weight(1f), role = TextRole.HEADING)
            IconButton(Icons.cross, stringResource(R.string.close), size = ButtonSize.SMALL) { closed() }
        }
        // The two ways back under the title, apart from it so it is never cut short.
        Row(Modifier.padding(start = DS.SectionStyle.inset, end = DS.SectionStyle.inset, bottom = DS.Space.s), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            // The photo back on its imported state, in one step the bar's Undo takes back.
            Button(stringResource(R.string.reset), size = ButtonSize.SMALL, enabled = !m.busy) { m.reset() }
            Button(stringResource(R.string.prepare_again), size = ButtonSize.SMALL, enabled = !m.busy && !m.exporting) { m.startPrepare() }
        }
        Panel(m, Modifier.weight(1f))
    }
}

/**
 * The panel as a sheet over the photo's foot, the photo risen above it; a tap on the photo closes it (see `Stage`),
 * the bar and the photo's gestures still in reach above it.
 */
@Composable
private fun PanelSheet(m: RollModel, placed: Modifier, closed: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(placed.fillMaxWidth().fillMaxHeight(DS.DialStyle.sheetShare).sheetVeil(DS.SheetStyle.radius), contentAlignment = Alignment.TopStart) {
            PanelColumn(m, Modifier.fillMaxSize(), closed)
        }
    }
}

/** The panel down the photo's edge on a phone on its side. */
@Composable
private fun Docked(m: RollModel, closed: () -> Unit) {
    Box(Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide).sheetVeil(DS.Radius.none), contentAlignment = Alignment.TopStart) {
        PanelColumn(m, Modifier.fillMaxSize(), closed)
    }
}

/** A sheet's veil docked to the screen's edge, its top corners `radius` as it rises over the canvas; what it holds inside. */
private fun Modifier.sheetVeil(radius: Dp) = this
    .veil(radius, docked = true)
    .clip(RoundedCornerShape(topStart = radius, topEnd = radius))
    .pointerInput(Unit) { detectTapGestures { } }

/** The panel's blocks as the phone lists them: the engine lists the film's tab first, the colour's, a photo's own, leads. */
internal fun ordered(m: RollModel): List<Block> {
    val tabs = m.blocks.map { it.tab }.distinct()
    return m.blocks.sortedBy { -tabs.indexOf(it.tab) }
}

/**
 * The parameters in one list, no tabs: the colour's blocks first, the film's after them, as the engine lays them; back
 * from a Prepare an idle control opened, scrolled to that control's block.
 */
@Composable
private fun Panel(m: RollModel, modifier: Modifier) {
    val blocks = ordered(m)
    val list = rememberLazyListState()
    LaunchedEffect(m.returnTo, blocks) {
        val id = m.returnTo ?: return@LaunchedEffect
        val at = blocks.indexOfFirst { b -> b.controls.any { it.id() == id } }
        if (at >= 0) list.animateScrollToItem(at)
        m.returnTo = null
    }
    Column(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            items(blocks, key = { it.tab + it.name }) { block ->
                val open = block.name !in m.folded
                // The block's title folds it, as on the desktop: a long list keeps to the blocks a hand uses.
                Column(Modifier.fillMaxWidth()) {
                    Divider()
                    BlockHead(block.name, open, Modifier.padding(horizontal = DS.SectionStyle.inset)) { m.fold(block.name) }
                    if (open) Column(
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
            // The list runs on under the navigation bar, its last block scrolling clear of it.
            item { Box(Modifier.safeBottom().height(DS.Space.l)) }
        }
    }
}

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

@Composable
private fun ControlLine(m: RollModel, c: Control) {
    // Held still on its first line, the photo above the sheet shows without this control until the finger lifts.
    val peek = { on: Boolean -> m.peek(if (on) c.id() else null) }
    val peeked = m.peeking == c.id()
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
                peek = peek,
                peeked = peeked,
            )
            if (c.keys.isNotEmpty()) Keys(m, c.keys)
        }
        is Control.Choice -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            val without by animateFloatAsState(if (peeked) 1f else 0f, tween(if (peeked) DS.Motion.strikeMs else DS.Motion.peekOutMs), label = "without")
            Box(Modifier.fillMaxWidth().peekable(peek = peek)) {
                Label(c.label, Modifier.struck { without }, tone = if (peeked) Tone.TERTIARY else Tone.SECONDARY)
            }
            // The option chosen dimmed while the photo shows without it.
            Box(Modifier.alpha(1f - (1f - DS.State.disabled) * without)) {
                Choices(c.options.map { it.key to it.name }, c.chosen) { m.choose(c.id, it) }
            }
        }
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

/** A block's keys as the desktop segments them, the one pressed lit; a lone key stays a key. */
@Composable
private fun Keys(m: RollModel, keys: List<Key>) {
    if (keys.size == 1) {
        val k = keys[0]
        return Button(k.label, size = ButtonSize.SMALL, on = k.pressed, enabled = !m.busy) { m.press(k.id) }
    }
    Tabs(keys.map { it.label }, keys.indexOfFirst { it.pressed }, enabled = !m.busy) { m.press(keys[it].id) }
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
    Label(pluralStringResource(R.plurals.files_written, n, n), role = TextRole.SECTION, wrap = true)
    Label(shown(e.folder), role = TextRole.VALUE, tone = Tone.SECONDARY, wrap = true)
    // Where the time went, summed over the photos: the next speed-up is aimed at the longest.
    val s = e.seconds.map { decimal(it, 1) }
    if (s.size == 4) Note(stringResource(R.string.export_times, duration(e.total), s[0], s[1], s[2], s[3]))
    Lent(m, e)
}

/** View and Share over the files `e` wrote, neutral keys: what was written goes on at once, to an app or the Gallery. */
@Composable
private fun Lent(m: RollModel, e: Exported) {
    val context = LocalContext.current
    val files = e.files.map { java.io.File(it) }.filter { it.isFile }
    if (files.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = DS.Space.xs), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        val unlent = stringResource(R.string.cannot_lend)
        Button(stringResource(R.string.view), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { if (!view(context, files.first())) m.tell(unlent) }
        Button(stringResource(R.string.share), Modifier.weight(1f), icon = Icons.share, kind = ButtonKind.KEYCAP) { if (!share(context, files)) m.tell(unlent) }
    }
}

/**
 * An export the hand stopped, no fault: the photos developed of the scope in the count's face, its files kept and
 * lent, and the rest resumed in the same format, the sheet's one blue.
 */
@Composable
private fun Stopped(m: RollModel, e: Exported, p: Plan, jpeg: Boolean) {
    val done = p.all - p.changed
    val face = textStyle(TextRole.HEADING).copy(fontSize = DS.ExportStyle.count, lineHeight = DS.ExportStyle.countLine)
    Row {
        BasicText("$done", Modifier.alignByBaseline(), style = face)
        BasicText(" / ${p.all}", Modifier.alignByBaseline(), style = face.copy(color = DS.Ink.tertiary))
    }
    Label(pluralStringResource(R.plurals.export_developed_stopped, done), role = TextRole.VALUE, tone = Tone.SECONDARY)
    Label(shown(e.folder), role = TextRole.VALUE, tone = Tone.SECONDARY, wrap = true)
    if (p.changed > 0) Button(
        pluralStringResource(R.plurals.export_resume, p.changed, p.changed),
        Modifier.fillMaxWidth().padding(top = DS.Space.s),
        icon = Icons.share,
        kind = ButtonKind.ACCENT,
    ) { m.export(p.which, jpeg) }
    Lent(m, e)
}

/** Every photo of the scope exported as it stands: how many, and where. */
@Composable
private fun Current(m: RollModel, p: Plan) {
    Label(pluralStringResource(R.plurals.files_written, p.all, p.all), role = TextRole.SECTION, wrap = true)
    m.folder?.let { Label(shown("$it/exports"), role = TextRole.VALUE, tone = Tone.SECONDARY, wrap = true) }
}

/**
 * Export as the desktop's column lays it, a sheet under the photo: its head, the scope, the format and what is written,
 * Close and EXPORT at its foot; once the roll holds its files, only the photos changed are offered, a stop the rest.
 */
@Composable
internal fun ExportSheet(m: RollModel, closed: () -> Unit) {
    var jpeg by remember { mutableStateOf(m.jpeg) }
    var roll by remember { mutableStateOf(rollExported(m.marks, m.flat)) }
    // The open photo's whole decode starts as the sheet opens, while the format is chosen.
    LaunchedEffect(Unit) { m.readyExport() }
    val open = m.photo?.index?.toInt()
    val p = plan(m.marks, m.flat, open, roll, jpeg)
    val e = m.exported
    // A stopped export resumes in its own format, over the scope it was asked.
    val resume = e?.takeIf { it.stopped && !m.exporting }?.let { plan(m.marks, m.flat, open, m.exportNames.size > 1, m.jpeg) }
    val everything = scope(m.marks, m.flat, open, roll)
    val note = when {
        roll && p.partial && p.replaces -> R.string.export_replaces
        roll && p.current -> R.string.export_current
        else -> R.string.export_note
    }
    val sheet = @Composable {
        Column(Modifier.fillMaxWidth().safeBottom()) {
            Divider()
            Column(Modifier.padding(DS.SectionStyle.inset), verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
                Label(stringResource(R.string.export), role = TextRole.HEADING)
                Note(stringResource(note))
            }
            Section(stringResource(R.string.export_as)) {
                // While a file is written the choice stays legible and holds: a press then changes nothing.
                Tabs(listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll)), if (roll) 1 else 0) { if (!m.exporting) roll = it == 1 }
            }
            Section(stringResource(R.string.format)) {
                Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), if (jpeg) 0 else 1) { if (!m.exporting) jpeg = it == 0 }
            }
            if (m.exporting) Section("") {
                val progress = m.progress?.takeIf { it.running && it.total > 0u }
                val total = m.exportNames.size
                val at = (progress?.done?.toInt() ?: 0).coerceAtMost(max(total - 1, 0))
                Label(stringResource(R.string.exporting_photo, at + 1, total), wrap = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(stageText(progress?.stage)), Modifier.weight(1f), tone = Tone.SECONDARY)
                    Label(duration(m.elapsed.toDouble()), role = TextRole.VALUE, tone = Tone.SECONDARY)
                }
                Progress(progress?.let { (it.done.toFloat() + share(it.stage)) / it.total.toFloat() }, Modifier.fillMaxWidth())
            } else if (e != null && resume != null) Section("") { Stopped(m, e, resume, m.jpeg) }
            else if (e != null) Section("") { Written(m, e) }
            else if (roll && p.current) Section("") { Current(m, p) }
            Divider()
            Column(Modifier.fillMaxWidth().padding(DS.SectionStyle.inset), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                val close = @Composable { Button(stringResource(R.string.close), kind = ButtonKind.KEYCAP) { closed() } }
                // The whole roll again, the quiet choice beside Close, its words on the keys' right edge.
                val again = @Composable {
                    TextKey(stringResource(R.string.export_all_again, p.all), Modifier.offset(x = DS.Space.s)) { m.export(everything, jpeg) }
                }
                when {
                    m.exporting -> Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.KEYCAP) { m.stop() }
                    // Stopped, the rest is resumed above: the foot only closes.
                    resume != null -> close()
                    roll && p.current -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        close()
                        Box(Modifier.weight(1f))
                        again()
                    }
                    // Only the photos changed, the key whole on its own line, Close and the whole roll under it.
                    roll && p.partial -> {
                        Button(pluralStringResource(R.plurals.export_changed, p.changed, p.changed), Modifier.fillMaxWidth(), icon = Icons.share, kind = ButtonKind.ACCENT) {
                            m.export(p.which, jpeg)
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            close()
                            Box(Modifier.weight(1f))
                            again()
                        }
                    }
                    else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                        close()
                        Button(stringResource(R.string.export), Modifier.weight(1f), icon = Icons.share, kind = ButtonKind.ACCENT) { m.export(p.which, jpeg) }
                    }
                }
            }
        }
    }
    // Over the photo, a tap closes the sheet unless a file is being written; nothing under it takes the touch.
    val away = Modifier.pointerInput(Unit) { detectTapGestures { if (!m.exporting) closed() } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On its side the sheet stands down the right edge, the photo in view beside it.
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            Box(away.weight(1f).fillMaxHeight())
            // An export's end is told at the column's foot, scrolled into view as it comes, the choices above it.
            val told = !m.exporting && e != null
            val scroll = remember(told) { ScrollState(if (told) Int.MAX_VALUE else 0) }
            Box(Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide).sheetVeil(DS.Radius.none), contentAlignment = Alignment.TopStart) {
                Box(Modifier.verticalScroll(scroll)) { sheet() }
            }
        } else Column(Modifier.fillMaxSize()) {
            Box(away.fillMaxWidth().weight(1f))
            Box(Modifier.fillMaxWidth().sheetVeil(DS.SheetStyle.radius), contentAlignment = Alignment.TopStart) { sheet() }
        }
    }
}
