package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.times
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.key
import fr.courtillon.onimobile.ds.HandoffStyle
import uniffi.oni_mobile_ffi.Bands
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Stage
import kotlin.math.max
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
    held: Float? = null,
) {
    var exporting by remember { mutableStateOf(export) }
    var listing by remember { mutableStateOf(sheet) }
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
        val staged = remember { Staged() }
        // The docked column's share, at rest as the phone turns: only the Settings key moves it.
        val dock = key(wide) { animateSheet(if (listing && wide) 1f else 0f) }
        val docked by remember(dock) { derivedStateOf { dock.value > 0f } }
        // The engine's one surface under the whole editor, the same size through a dock: the bar, the strip and the
        // column lie over it, and a turn's still between them.
        Box(Modifier.fillMaxSize().safeVertical().onGloballyPositioned { staged.box(it) }) {
            if (!m.pictures) Live(m, staged) { dock.value == if (listing && wide) 1f else 0f }
            Handoff(m, staged, held)
        }
        val chrome = turned(wide)
        val faded = Modifier.graphicsLayer { alpha = chrome() }
        // On its side the bar is a rail down the photo's left and the panel lies in the strip's place, the photo
        // between them its whole height, still in the hand.
        if (wide) Column(Modifier.fillMaxSize().safeVertical()) {
            // The strip goes under the column sooner than it comes back.
            val strip by animateFloatAsState(
                if (listing) 0f else 1f,
                if (listing) tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing) else tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing),
                label = "strip",
            )
            Row(Modifier.fillMaxWidth().weight(1f)) {
                Box(faded) { Rail(m, exporting, { listing = !listing }) { exporting = true } }
                Stage(m, hand, Modifier.weight(1f).fillMaxHeight(), staged, 0f, null)
                // Under the column the strip keeps its place, unseen and unread.
                val under = if (listing) Modifier.clearAndSetSemantics { } else Modifier
                Dock({ dock.value }, strip = { Box(under.graphicsLayer { alpha = chrome() * strip }) { Strip(m, hand, vertical = true) } }) {
                    if (listing || docked) Docked(m) { listing = false }
                }
            }
            if (m.photo?.awaitingBase == true) BaseBand(m)
        } else Column(Modifier.fillMaxSize().safeVertical()) {
            Box(faded) { Bar(m, exporting, { listing = true }) { exporting = true } }
            Stage(m, hand, foot.fillMaxWidth().weight(1f), staged, covered, if (listing) ({ listing = false }) else null)
            Box(faded) { Strip(m, hand, vertical = false) }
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
private fun Stage(m: RollModel, hand: Hand, modifier: Modifier, staged: Staged, covered: Float, close: (() -> Unit)?) {
    // The photo rises above the panel's sheet as it opens.
    val inset by animateFloatAsState(covered, tween(DS.Motion.slideMs.toInt()), label = "inset")
    SideEffect {
        staged.covered = inset
        staged.rising = inset != covered
    }
    val model by rememberUpdatedState(m)
    val framing = remember { Framing() }
    val haptics = LocalHaptics.current
    val felt = remember(haptics) { ZoomFelt(haptics) }
    val hands = Modifier.pointerInput(Unit) {
        hands(hand, { zoom, at, pan ->
            if (model.pictures) {
                val was = framing.zoom
                framing.pinch(zoom, pan)
                felt.pinched(was.toDouble(), zoom, framing.zoom.toDouble())
            } else {
                val was = model.zoom?.scale
                // The engine's points are the surface's: the stage's own, moved by its corner.
                val on = at + staged.origin
                model.gesture(zoom, on.x, on.y, pan.x, pan.y)
                val now = model.zoom?.scale
                if (zoom != 1f && was != null && now != null) felt.pinched(was, zoom, now)
            }
        }) { if (!model.pictures) model.settle() }
    }
    // A clear region over the surface: its place there is the bands the engine is told.
    Box(modifier.onGloballyPositioned { staged.stage(it) }.then(hands), contentAlignment = Alignment.Center) {
        Viewer(m, framing, staged, inset, close)
        if (m.comparing) Badge(stringResource(R.string.before), Modifier.align(Alignment.TopStart))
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
 * before any edit; while the base is picked, a tap reads the bare film under the finger. Until its first frame lands,
 * its tile stands in for it.
 */
@Composable
private fun Viewer(m: RollModel, framing: Framing, staged: Staged, inset: Float, close: (() -> Unit)?) {
    val model by rememberUpdatedState(m)
    val closing by rememberUpdatedState(close)
    val above = with(LocalDensity.current) { Modifier.padding(bottom = inset.toDp()) }
    if (m.pictures) return Box(above) { Pictures(m, framing, close) }
    val haptics = LocalHaptics.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val waiting = m.waiting
        val standIn = waiting?.let { m.tiles[it] }
        if (standIn != null) Image(standIn, null, above.fillMaxSize(), contentScale = ContentScale.Fit)
        else if (waiting != null) Progress(null, Modifier.fillMaxWidth(0.4f))
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { at ->
                            // Fitted or at 100 %: either is a detent the view lands in.
                            model.toggleZoom(at.x + staged.origin.x, at.y + staged.origin.y)
                            haptics.tick()
                        },
                        onLongPress = {
                            if (!model.picking) {
                                haptics.hold()
                                model.compare(true)
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (model.comparing) model.compare(false)
                        },
                        onTap = { at ->
                            val sheet = closing
                            if (sheet != null) sheet() else model.tapped(at.x + staged.origin.x, at.y + staged.origin.y)
                        },
                    )
                },
        )
        ZoomReadout(m, Modifier.align(Alignment.TopEnd))
        if (waiting != null || m.busy) Progress(null, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(DS.Space.s))
    }
}

/**
 * The surface the engine draws the photo on, the editor's whole box. The bands tell the engine what lies over it, each
 * frame they move and sharp once `rest` says they stand, so a sheet or a docking column never makes the surface again.
 */
@Composable
private fun Live(m: RollModel, staged: Staged, rest: () -> Boolean) {
    val model by rememberUpdatedState(m)
    val resting by rememberUpdatedState(rest)
    val shutter = LocalShutter.current
    LaunchedEffect(staged) {
        var told = false
        snapshotFlow { staged.bands to (!staged.rising && resting()) }.collect { (bands, settled) ->
            // A photo with no band over it, and none before, is drawn as it stands: no frame asked again.
            if (bands == null || (!told && bands == Bands(0.0, 0.0, 0.0, 0.0))) return@collect
            told = true
            model.inset(bands, settled)
        }
    }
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
                shutter?.lend(this, model)
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { shutter?.back(it) },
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
}

/** The photo as pictures the engine renders, zoomed and panned by the view, when the surface cannot be drawn on. */
@Composable
private fun Pictures(m: RollModel, framing: Framing, close: (() -> Unit)?) {
    val photo = m.photo?.index
    LaunchedEffect(photo) { framing.reset() }
    val shown = if (m.comparing) m.before ?: m.picture else m.picture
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
        SideEffect {
            framing.fitted = Size(shown.width * fit, shown.height * fit)
            framing.box = Size(bw, bh)
        }
        Image(
            shown,
            null,
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (framing.zoom != 1f) haptics.tick()
                            framing.reset()
                        },
                        onLongPress = {
                            if (!model.picking) {
                                haptics.hold()
                                model.compare(true)
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (model.comparing) model.compare(false)
                        },
                        onTap = { at ->
                            val sheet = closing
                            if (sheet != null) sheet()
                            else if (model.picking) {
                                val (box, fitted) = framing.box to framing.fitted
                                val cx = (at.x - box.width / 2 - framing.pan.x) / framing.zoom + box.width / 2
                                val cy = (at.y - box.height / 2 - framing.pan.y) / framing.zoom + box.height / 2
                                val fx = (cx - (box.width - fitted.width) / 2) / fitted.width
                                val fy = (cy - (box.height - fitted.height) / 2) / fitted.height
                                if (fx in 0f..1f && fy in 0f..1f) model.pickAt(fx.toDouble(), fy.toDouble())
                            }
                        },
                    )
                }
                .graphicsLayer {
                    scaleX = framing.zoom
                    scaleY = framing.zoom
                    translationX = framing.pan.x
                    translationY = framing.pan.y
                },
            contentScale = ContentScale.Fit,
        )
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
    // Laid on the open photo at once, so a strip made again as the phone turns does not run to it.
    val list = rememberLazyListState(max(0, (open ?: 0) - 2))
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
        Modifier.fillMaxHeight().width(DS.StripStyle.tile + 2 * ringRoom + DS.Space.xs + DS.Touch.edge),
        state = list,
        contentPadding = PaddingValues(start = ringRoom + DS.Space.xs, end = ringRoom + DS.Touch.edge, top = DS.Space.l, bottom = DS.Space.l),
        verticalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
    ) { itemsIndexed(roll.photos) { i, _ -> cell(i) } }
    else LazyRow(
        Modifier.fillMaxWidth().height(DS.StripStyle.height + 2 * ringRoom + DS.Space.s),
        state = list,
        contentPadding = PaddingValues(start = DS.Touch.edge, end = DS.Touch.edge, top = ringRoom, bottom = ringRoom + DS.Space.s),
        horizontalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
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

/** The parameters in one list, no tabs: the colour's blocks first, the film's after them, as the engine lays them. */
@Composable
private fun Panel(m: RollModel, modifier: Modifier) {
    val blocks = ordered(m)
    Column(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize()) {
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
                        for (c in block.controls) ControlRow(m, c)
                    }
                }
            }
            // The list runs on under the navigation bar, its last block scrolling clear of it.
            item { Box(Modifier.safeBottom().height(DS.Space.l)) }
        }
    }
}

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
        is Control.Choice -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Label(c.label, tone = Tone.SECONDARY)
            Choices(c.options.map { it.key to it.name }, c.chosen) { m.choose(c.id, it) }
        }
        is Control.Switch -> Switch(c.label, c.on, Modifier.fillMaxWidth(), enabled = !c.idle) { m.switch(c.id, it) }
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
    val written = pluralStringResource(R.plurals.files_written, n, n)
    Label(if (e.stopped) stringResource(R.string.export_stopped, written) else written, role = TextRole.SECTION, wrap = true)
    Label(shown(e.folder), role = TextRole.VALUE, tone = Tone.SECONDARY, wrap = true)
    // Where the time went, summed over the photos: the next speed-up is aimed at the longest.
    val s = e.seconds.map { decimal(it, 1) }
    if (s.size == 4) Note(stringResource(R.string.export_times, duration(e.total), s[0], s[1], s[2], s[3]))
    // What was written goes on at once: to another app, or to the Gallery to be seen whole.
    val context = LocalContext.current
    val files = e.files.map { java.io.File(it) }.filter { it.isFile }
    if (files.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = DS.Space.xs), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        val unlent = stringResource(R.string.cannot_lend)
        Button(stringResource(R.string.view), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { if (!view(context, files.first())) m.tell(unlent) }
        Button(stringResource(R.string.share), Modifier.weight(1f), icon = Icons.share, kind = ButtonKind.KEYCAP) { if (!share(context, files)) m.tell(unlent) }
    }
}

/**
 * Export as the desktop's column lays it, a sheet under the photo, which stays in view: its head, the format and what
 * is written, then Close and EXPORT at its foot, Stop in their place while it runs.
 */
@Composable
internal fun ExportSheet(m: RollModel, closed: () -> Unit) {
    var jpeg by remember { mutableStateOf(true) }
    var roll by remember { mutableStateOf(false) }
    // The open photo's whole decode starts as the sheet opens, while the format is chosen.
    LaunchedEffect(Unit) { m.readyExport() }
    val sheet = @Composable {
        Column(Modifier.fillMaxWidth().safeBottom()) {
            Divider()
            Column(Modifier.padding(DS.SectionStyle.inset), verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
                Label(stringResource(R.string.export), role = TextRole.HEADING)
                Note(stringResource(R.string.export_note))
            }
            Section(stringResource(R.string.export_as)) {
                // While a file is written the choice stays legible and holds: a press then changes nothing.
                Tabs(listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll)), if (roll) 1 else 0) { if (!m.exporting) roll = it == 1 }
            }
            Section(stringResource(R.string.format)) {
                Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), if (jpeg) 0 else 1) { if (!m.exporting) jpeg = it == 0 }
            }
            if (m.exporting) Section("") {
                val p = m.progress?.takeIf { it.running && it.total > 0u }
                val total = m.exportNames.size
                val at = (p?.done?.toInt() ?: 0).coerceAtMost(max(total - 1, 0))
                Label(stringResource(R.string.exporting_photo, at + 1, total), wrap = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(stageText(p?.stage)), Modifier.weight(1f), tone = Tone.SECONDARY)
                    Label(duration(m.elapsed.toDouble()), role = TextRole.VALUE, tone = Tone.SECONDARY)
                }
                Progress(p?.let { (it.done.toFloat() + share(it.stage)) / it.total.toFloat() }, Modifier.fillMaxWidth())
            } else m.exported?.let { e -> Section("") { Written(m, e) } }
            Divider()
            Row(Modifier.fillMaxWidth().padding(DS.SectionStyle.inset), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                if (m.exporting) {
                    Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.KEYCAP) { m.stop() }
                } else {
                    Button(stringResource(R.string.close), kind = ButtonKind.KEYCAP) { closed() }
                    Button(stringResource(R.string.export), Modifier.weight(1f), icon = Icons.share, kind = ButtonKind.ACCENT) { m.export(roll, jpeg) }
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
            Box(Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide).sheetVeil(DS.Radius.none), contentAlignment = Alignment.TopStart) {
                Box(Modifier.verticalScroll(rememberScrollState())) { sheet() }
            }
        } else Column(Modifier.fillMaxSize()) {
            Box(away.fillMaxWidth().weight(1f))
            Box(Modifier.fillMaxWidth().sheetVeil(DS.SheetStyle.radius), contentAlignment = Alignment.TopStart) { sheet() }
        }
    }
}
