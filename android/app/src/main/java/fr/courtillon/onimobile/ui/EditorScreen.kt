package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.unit.times
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.alpha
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.KeyPlate
import fr.courtillon.onimobile.ds.LazySheet
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.stacked
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.part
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
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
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
 * Upright, the strip lies under the photo; on its side, down its right edge. Not `shown`, it lies still under Home.
 */
@Composable
internal fun EditorScreen(
    m: RollModel,
    hand: Hand = LocalHaptics.current.let { haptics -> remember(m, haptics) { Hand(m, haptics) } },
    sheet: Boolean = false,
    export: Boolean = false,
    shown: Boolean = true,
) {
    var exporting by remember { mutableStateOf(export) }
    var listing by remember { mutableStateOf(sheet) }
    hand.scope = rememberCoroutineScope()
    // Back closes a sheet, or the armed pick, before it leaves the photo; it does nothing while an export runs.
    BackHandler(shown && exporting) { if (!m.exporting) exporting = false }
    BackHandler(shown && listing) { listing = false }
    BackHandler(shown && m.picking) { m.picking = false }
    // Nothing lingers over a photo Home hides: the column and the readout are put away at once.
    LaunchedEffect(shown) { if (!shown) hand.hide() }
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
                Box {
                    Ghosted(m.live) {
                        Rail(m, exporting, {
                            if (!listing) m.unfoldLit()
                            listing = !listing
                        }) { exporting = true }
                    }
                    Waiting(m.waiting != null || m.busy, Modifier.align(Alignment.CenterEnd).padding(vertical = DS.BarStyle.ends), vertical = true)
                }
                Stage(m, hand, Modifier.weight(1f).fillMaxHeight(), 0f, null, shown)
                if (listing) PanelSheet(m, Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide), SheetKind.SIDE) { listing = false }
                else Strip(m, hand, vertical = true, shown)
            }
            if (m.photo?.awaitingBase == true) BaseBand(m)
        } else Column(Modifier.fillMaxSize().safeVertical()) {
            Box {
                Ghosted(m.live) {
                    Bar(m, exporting, {
                        m.unfoldLit()
                        listing = true
                    }) { exporting = true }
                }
                Waiting(m.waiting != null || m.busy, Modifier.align(Alignment.BottomCenter).padding(horizontal = DS.BarStyle.inset))
            }
            Stage(m, hand, foot.fillMaxWidth().weight(1f), covered, if (listing) ({ listing = false }) else null, shown)
            Strip(m, hand, vertical = false, shown)
            if (m.photo?.awaitingBase == true) BaseBand(m)
        }
        if (listing && !wide) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val placed = Modifier.onGloballyPositioned { sheetTop = it.boundsInRoot().top }
            PanelSheet(m, placed.fillMaxWidth().fillMaxHeight(DS.DialStyle.sheetShare), SheetKind.RISEN) { listing = false }
        }
        if (exporting) ExportSheet(m) { exporting = false }
    }
}

/** The bar or the rail, dimmed and out of the hand's reach while a restored roll waits for the engine behind it. */
@Composable
private fun Ghosted(live: Boolean, content: @Composable () -> Unit) {
    val shown by animateFloatAsState(if (live) 1f else DS.State.ghost, tween(DS.Motion.slideMs.toInt(), easing = FastOutSlowInEasing), label = "ghost")
    Box(Modifier.alpha(shown)) {
        content()
        // Laid over the keys, it takes every touch before them.
        if (!live) Box(Modifier.matchParentSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } })
    }
}

/**
 * The photo with what lies over it: the carousel, the turned dial's readout, the zoom, the hint until it is learnt.
 * The hand takes every finger on it, over the readout too; a tap on it closes the sheet, `close`, when one is open.
 */
@Composable
private fun Stage(m: RollModel, hand: Hand, modifier: Modifier, covered: Float, close: (() -> Unit)?, shown: Boolean) {
    // The photo rises above the panel's sheet as it opens.
    val inset by animateFloatAsState(covered, tween(DS.Motion.slideMs.toInt()), label = "inset")
    val model by rememberUpdatedState(m)
    val framing = remember { Framing() }
    val haptics = LocalHaptics.current
    val felt = remember(haptics) { ZoomFelt(haptics) }
    // An undo or a redo landed: the hand says what it took back and takes that dial.
    LaunchedEffect(m.toldSerial) {
        if (m.toldSerial == hand.heard) return@LaunchedEffect
        hand.heard = m.toldSerial
        m.told?.let { hand.told(it) }
    }
    // A restored photo is a picture of the last visit: no hand reaches it before the engine holds it.
    val hands = if (!m.live) Modifier else Modifier.pointerInput(Unit) {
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
        Viewer(m, framing, inset, inset == covered, close, shown)
        if (m.comparing) Badge(stringResource(R.string.before), Modifier.align(Alignment.TopStart))
        if (shown && !m.taught && !hand.listing && !hand.shown && m.waiting == null) Hint(Modifier.align(Alignment.Center))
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
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = DS.BarStyle.inset, vertical = DS.BarStyle.lift)) {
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
private fun Rail(m: RollModel, exporting: Boolean, list: () -> Unit, export: () -> Unit) {
    val p = m.photo
    Column(
        Modifier.fillMaxHeight().padding(horizontal = DS.BarStyle.inset, vertical = DS.BarStyle.ends),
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
private fun Viewer(m: RollModel, framing: Framing, inset: Float, settled: Boolean, close: (() -> Unit)?, shown: Boolean) {
    val model by rememberUpdatedState(m)
    val closing by rememberUpdatedState(close)
    val above = with(LocalDensity.current) { Modifier.padding(bottom = inset.toDp()) }
    if (m.pictures) return Box(above) { Pictures(m, framing, close) }
    // A photo with nothing over its foot is drawn as it stands; under Home it is laid again only once back in view.
    val told = remember { floatArrayOf(0f, 1f) }
    LaunchedEffect(inset, settled, shown) {
        val now = if (settled) 1f else 0f
        if (!shown || (inset == told[0] && now == told[1])) return@LaunchedEffect
        told[0] = inset
        told[1] = now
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
        PhotoStandIn(m, above)
        if (m.live) Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { at ->
                            // Fitted or at 100 %: either is a detent the view lands in.
                            model.toggleZoom(at.x, at.y)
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
                            if (sheet != null) sheet() else model.tapped(at.x, at.y)
                        },
                    )
                },
        )
        ZoomReadout(m, shown, Modifier.align(Alignment.TopEnd))
    }
}

/**
 * Until the engine's first frame lands, the ground covers the fresh surface's black and the photo's tile stands in at
 * the photo's own fitted place, then both fade off the frame under them. The cold launch and a return share it.
 */
@Composable
private fun PhotoStandIn(m: RollModel, above: Modifier) {
    val waiting = m.waiting
    val tile = waiting?.let { m.tiles[it] }
    // The last tile shown, held through its fade once the frame has landed.
    val held = remember { arrayOfNulls<ImageBitmap>(1) }
    if (waiting != null) held[0] = tile
    val fade by animateFloatAsState(
        if (waiting != null) 1f else 0f,
        if (waiting != null) snap() else tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing),
        label = "handover",
    ) { if (it == 0f) held[0] = null }
    if (fade == 0f) return
    Surface(above.fillMaxSize().alpha(fade), ground = Ground.GROUND) {
        val image = held[0] ?: return@Surface
        Image(image, null, Modifier.align(Alignment.Center).aspectRatio(image.width.toFloat() / image.height), contentScale = ContentScale.Crop)
    }
}

/**
 * A wait said on the chrome's edge, never over the photo, once it outlasts its grace: a neutral sweep, since the
 * export key holds the screen's one blue. Along the bar's foot upright, down the rail's inner edge on its side.
 */
@Composable
private fun Waiting(on: Boolean, modifier: Modifier, vertical: Boolean = false) {
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(on) {
        late = false
        if (!on) return@LaunchedEffect
        delay(DS.Motion.graceMs)
        late = true
    }
    val shown by animateFloatAsState(if (late) 1f else 0f, tween(DS.Motion.slideMs.toInt()), label = "waiting")
    if (shown > 0f) Progress(null, modifier.alpha(shown), ink = DS.ProgressStyle.working, track = Color.Transparent, vertical = vertical)
}

/** A word laid over the photo's corner as the desktop tags it, so it reads over any picture. */
@Composable
private fun Badge(text: String, modifier: Modifier = Modifier) {
    Tag(text, modifier.padding(DS.TagStyle.margin))
}

/** The view's zoom said awhile after the hand changes it: fitted, else its scale against the full resolution. */
@Composable
private fun ZoomReadout(m: RollModel, visible: Boolean, modifier: Modifier) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(m.zoomTold) {
        if (m.zoomTold == 0) return@LaunchedEffect
        shown = true
        delay(ZOOM_SAID_MS)
        shown = false
    }
    val z = m.zoom ?: return
    AnimatedVisibility(visible && shown, modifier, enter = fadeIn(), exit = fadeOut()) {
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
private fun Strip(m: RollModel, hand: Hand, vertical: Boolean, shown: Boolean) {
    val roll = m.roll ?: return
    // A restored roll rings the photo it waits for, so the strip stands as it will once the photo opens.
    val open = m.photo?.index?.toInt() ?: m.waiting
    // Laid on the open photo from its first frame; it glides to the next one opened in view, and jumps while hidden.
    val lead = { at: Int -> max(0, min(at, roll.photos.lastIndex) - 2) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = open?.let(lead) ?: 0)
    val seen by rememberUpdatedState(shown)
    val laid = remember { booleanArrayOf(false) }
    LaunchedEffect(roll, open) {
        val to = open?.let(lead) ?: return@LaunchedEffect
        if (laid[0] && seen) list.animateScrollToItem(to) else list.scrollToItem(to)
        laid[0] = true
    }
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
                .clickable(enabled = m.live && i != open && i != m.flat && !hand.turning) { if (ready) m.open(i) else unmeasured = true },
        ) {
            if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON)
        }
    }
    // Its tiles keep the screen's margin from the glass's edge and rounded corners, the ring's room inside it.
    if (vertical) LazyColumn(
        Modifier.fillMaxHeight().width(DS.StripStyle.tile + 2 * ringRoom + DS.StripStyle.ringGap + gutter()),
        state = list,
        contentPadding = PaddingValues(start = ringRoom + DS.StripStyle.ringGap, end = ringRoom + gutter(), top = DS.StripStyle.ends, bottom = DS.StripStyle.ends),
        verticalArrangement = Arranged.tiles,
    ) { itemsIndexed(roll.photos) { i, _ -> cell(i) } }
    else LazyRow(
        Modifier.fillMaxWidth().height(DS.StripStyle.height + 2 * ringRoom + DS.StripStyle.foot),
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
private fun BaseBand(m: RollModel) {
    Stack(Modifier.fillMaxWidth().gutters().footKeys()) {
        Note(stringResource(if (m.picking) R.string.picking_base else R.string.base_note), Modifier.part(Part.TITLE))
        KeyPlate(Modifier.part(Part.CONTROL)) {
            Button(stringResource(R.string.pick_base), Modifier.weight(1f), kind = ButtonKind.AWAITED, on = m.picking) { m.picking = !m.picking }
            Button(stringResource(R.string.skip), kind = ButtonKind.KEYCAP) { m.skipBase() }
        }
    }
}

/** The panel's cue held whole, as a shot takes it: on the phone it comes, stays a moment and goes. */
internal val LocalCueHeld = staticCompositionLocalOf { false }

/**
 * Every parameter at once, as the desktop's panel lays them, in a sheet under its title, the photo's place in the roll
 * and its close key: risen over the photo's foot upright, docked down its side on a phone on its side. It opens on the
 * row the hand left lit, cued a moment; the ways to begin again rest in a card at its end.
 */
@Composable
private fun PanelSheet(m: RollModel, modifier: Modifier, kind: SheetKind, closed: () -> Unit) {
    val items = panelItems(ordered(m), m.folded)
    // The lit row is laid at the body's top from the first frame: no scroll is seen.
    val lit = remember { litOf(items, m.dial, m.dialBlock) }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = lit?.index ?: 0)
    val cued = remember { lit?.takeIf { it.cued }?.let { panelKey(items[it.index]) } }
    val held = LocalCueHeld.current
    val cue = remember { Animatable(if (held) 1f else 0f) }
    LaunchedEffect(cued) {
        if (cued == null || held) return@LaunchedEffect
        cue.animateTo(1f, tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing))
        delay(DS.PanelStyle.cueHoldMs)
        cue.animateTo(0f, tween(DS.DialStyle.fadeMs, easing = FastOutSlowInEasing))
    }
    // A reset's offer to take it back goes with the panel.
    DisposableEffect(m) { onDispose { m.forget(NoticeKind.RESET) } }
    LazySheet(stringResource(R.string.settings), modifier, kind = kind, closed = closed, state = state, subtitle = whereIn(m)) {
        stacked(items, key = ::panelKey, first = { if (it is PanelItem.Head) Part.HEAD else Part.TITLE }, last = ::lastPart) { item ->
            when (item) {
                is PanelItem.Head -> BlockHead(item.block.name, item.block.name !in m.folded) { m.fold(item.block.name) }
                is PanelItem.Row -> {
                    val here = panelKey(item) == cued
                    Box(if (here) Modifier.cue { cue.value }.focused() else Modifier) { ControlRow(m, item.control) }
                }
            }
        }
        item(key = FOOTER) {
            val above = items.lastOrNull()?.let { between(lastPart(it), Part.GROUP) }
            Stack(Modifier.fillMaxWidth().then(if (above != null) Modifier.padding(top = above) else Modifier)) { Footer(m) }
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
 * One control of the panel, its name in the body's ink and only its value or state quieter; whatever the hand does
 * on it makes it the lit row, which the carousel and the next sideways drag then take.
 */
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
                rested = c.readout.atRest,
            )
            if (c.keys.isNotEmpty()) Keys(m, c.keys) { m.pick(c.id + KEYED) }
        }
        is Control.Choice -> Stack {
            Label(c.label, Modifier.part(Part.TITLE))
            Choices(c.options.map { it.key to it.name }, c.chosen, Modifier.part(Part.CONTROL)) {
                m.pick(c.id)
                m.choose(c.id, it)
            }
        }
        is Control.Switch -> Switch(c.label, c.on, Modifier.fillMaxWidth(), enabled = !c.idle) {
            m.pick(c.id)
            m.switch(c.id, it)
        }
        is Control.Keys -> Stack {
            Label(c.label, Modifier.part(Part.TITLE))
            Keys(m, c.keys, Modifier.part(Part.CONTROL)) { m.pick(c.id) }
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
 * Export as the desktop's column lays it, a sheet under the photo, which stays in view: what it writes, the format and
 * what was written, then EXPORT alone at its foot, Stop in its place while it runs; its close key is its way out.
 */
@Composable
internal fun ExportSheet(m: RollModel, closed: () -> Unit) {
    var jpeg by remember { mutableStateOf(true) }
    var roll by remember { mutableStateOf(false) }
    // The open photo's whole decode starts as the sheet opens, while the format is chosen.
    LaunchedEffect(Unit) { m.readyExport() }
    val sheet = @Composable { modifier: Modifier, kind: SheetKind ->
        Sheet(
            stringResource(R.string.export),
            modifier,
            kind = kind,
            // A file being written is not left: the close key holds until it is done or stopped.
            closed = closed,
            closable = !m.exporting,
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
    // Over the photo, a tap closes the sheet unless a file is being written; nothing under it takes the touch.
    val away = Modifier.pointerInput(Unit) { detectTapGestures { if (!m.exporting) closed() } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On its side the sheet stands down the right edge, the photo in view beside it.
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            Box(away.weight(1f).fillMaxHeight())
            sheet(Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide), SheetKind.SIDE)
        } else Column(Modifier.fillMaxSize()) {
            Box(away.fillMaxWidth().weight(1f))
            sheet(Modifier.fillMaxWidth(), SheetKind.RISEN)
        }
    }
}
