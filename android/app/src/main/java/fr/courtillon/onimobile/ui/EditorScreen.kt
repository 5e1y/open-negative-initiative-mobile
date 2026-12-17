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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import fr.courtillon.onimobile.ds.DS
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
internal fun EditorScreen(m: RollModel, hand: Hand = remember(m) { Hand(m) }, sheet: Boolean = false) {
    var exporting by remember { mutableStateOf(false) }
    var listing by remember { mutableStateOf(sheet) }
    hand.haptic = LocalHapticFeedback.current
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
        if (wide) Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().weight(1f)) {
                Rail(m, { listing = !listing }) { exporting = true }
                Stage(m, hand, Modifier.weight(1f).fillMaxHeight(), 0f)
                if (listing) Docked(m) { listing = false } else Strip(m, vertical = true)
            }
            if (m.photo?.awaitingBase == true) BaseBand(m)
        } else Column(Modifier.fillMaxSize()) {
            Bar(m, { listing = true }) { exporting = true }
            Stage(m, hand, foot.fillMaxWidth().weight(1f), covered)
            Strip(m, vertical = false)
            if (m.photo?.awaitingBase == true) BaseBand(m)
        }
        if (listing && !wide) PanelSheet(m, Modifier.onGloballyPositioned { sheetTop = it.boundsInRoot().top }) { listing = false }
        if (exporting) ExportSheet(m) { exporting = false }
    }
}

/** The photo with what lies over it: the carousel, the turned dial's readout, the zoom, the hint until it is learnt. */
@Composable
private fun Stage(m: RollModel, hand: Hand, modifier: Modifier, covered: Float) {
    // The photo rises above the panel's sheet as it opens.
    val inset by animateFloatAsState(covered, tween(DS.Motion.slideMs.toInt()), label = "inset")
    Surface(modifier, ground = Ground.CANVAS) {
        Viewer(m, hand, inset, inset == covered)
        if (!m.taught && !hand.listing && !hand.shown && m.waiting == null) Hint(Modifier.align(Alignment.Center))
        // The column comes at once under the finger and fades once it has lingered.
        AnimatedVisibility(hand.listing, enter = EnterTransition.None, exit = fadeOut(tween(DS.DialStyle.fadeMs))) { Carousel(hand, m) }
        Readout(hand, m, Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * Back on the left; history, then the photo's turns, then the panel and Export on the right, each pair apart. Export
 * keeps its word while the bar's width holds it, and is its glyph alone on a phone too narrow, so no key ever leaves.
 */
@Composable
private fun Bar(m: RollModel, list: () -> Unit, export: () -> Unit) {
    val p = m.photo
    val word = stringResource(R.string.export)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = DS.Space.s, vertical = DS.Space.xs)) {
        val legend = with(density) { measurer.measure(word.uppercase(), textStyle(TextRole.CAPTION).copy(fontWeight = FontWeight.Bold)).size.width.toDp() }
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
            Button(if (worded) word else "", help = word, icon = Icons.share, size = ButtonSize.SMALL, kind = ButtonKind.ACCENT) { export() }
        }
    }
}

/** The bar down the photo's left on a phone on its side: Back at its top, Export at its foot, the photo's keys between. */
@Composable
private fun Rail(m: RollModel, list: () -> Unit, export: () -> Unit) {
    val p = m.photo
    Column(
        Modifier.fillMaxHeight().padding(horizontal = DS.Space.xs, vertical = DS.Space.s),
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
        Button("", help = word, icon = Icons.share, size = ButtonSize.SMALL, kind = ButtonKind.ACCENT) { export() }
    }
}

/**
 * The photo, drawn by the engine straight on a texture: one finger edits it (see `hands`), two pinch and pan it, the
 * region shown rendered at the screen's own definition; a double tap goes to 100 % and back; held, it shows the photo
 * before any edit; while the base is picked, a tap reads the bare film under the finger. Until its first frame lands,
 * its tile stands in for it.
 */
@Composable
private fun Viewer(m: RollModel, hand: Hand, inset: Float, settled: Boolean) {
    val model by rememberUpdatedState(m)
    val above = with(LocalDensity.current) { Modifier.padding(bottom = inset.toDp()) }
    if (m.pictures) return Box(above) { Pictures(m, hand) }
    // A photo with nothing over its foot, and none before, is drawn as it stands: no frame asked again.
    var told by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(inset, settled) {
        if (inset == 0f && told == 0f) return@LaunchedEffect
        told = inset
        model.inset(inset, settled)
    }
    val haptic = LocalHapticFeedback.current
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
                .pointerInput(Unit) {
                    hands(hand, { zoom, at, pan -> model.gesture(zoom, at.x, at.y, pan.x, pan.y) }) { model.settle() }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { at -> model.toggleZoom(at.x, at.y) },
                        onLongPress = {
                            if (!model.picking) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                model.compare(true)
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (model.comparing) model.compare(false)
                        },
                        onTap = { at -> model.tapped(at.x, at.y) },
                    )
                },
        )
        if (m.comparing) Badge(stringResource(R.string.before), Modifier.align(Alignment.TopStart))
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
        Badge(if (z.fitted) stringResource(R.string.fitted) else "${(z.scale * 100).roundToInt()} %")
    }
}

/** The photo as pictures the engine renders, zoomed and panned by the view, when the surface cannot be drawn on. */
@Composable
private fun Pictures(m: RollModel, hand: Hand) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val photo = m.photo?.index
    LaunchedEffect(photo) {
        zoom = 1f
        pan = Offset.Zero
    }
    val shown = if (m.comparing) m.before ?: m.picture else m.picture
    val model by rememberUpdatedState(m)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val (bw, bh) = with(LocalDensity.current) { maxWidth.toPx() to maxHeight.toPx() }
        if (shown == null) {
            Progress(null, Modifier.fillMaxWidth(0.4f))
            return@BoxWithConstraints
        }
        val fit = min(bw / shown.width, bh / shown.height)
        val (dw, dh) = shown.width * fit to shown.height * fit
        Image(
            shown,
            null,
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    hands(hand, { scale, _, by ->
                        zoom = (zoom * scale).coerceIn(1f, 8f)
                        val limitX = max(0f, (dw * zoom - bw) / 2)
                        val limitY = max(0f, (dh * zoom - bh) / 2)
                        pan = Offset((pan.x + by.x).coerceIn(-limitX, limitX), (pan.y + by.y).coerceIn(-limitY, limitY))
                    }) {}
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            zoom = 1f
                            pan = Offset.Zero
                        },
                        onLongPress = { if (!model.picking) model.compare(true) },
                        onPress = {
                            tryAwaitRelease()
                            if (model.comparing) model.compare(false)
                        },
                        onTap = { at ->
                            if (model.picking) {
                                val cx = (at.x - bw / 2 - pan.x) / zoom + bw / 2
                                val cy = (at.y - bh / 2 - pan.y) / zoom + bh / 2
                                val fx = (cx - (bw - dw) / 2) / dw
                                val fy = (cy - (bh - dh) / 2) / dh
                                if (fx in 0f..1f && fy in 0f..1f) model.pickAt(fx.toDouble(), fy.toDouble())
                            }
                        },
                    )
                }
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                },
            contentScale = ContentScale.Fit,
        )
        if (m.busy) Progress(null, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
    }
}

/** The roll's photos in a row, or a column beside a photo on its side, the open one ringed; a tap opens one. */
@Composable
private fun Strip(m: RollModel, vertical: Boolean) {
    val roll = m.roll ?: return
    val open = m.photo?.index?.toInt()
    val list = rememberLazyListState()
    LaunchedEffect(open) { if (open != null) list.animateScrollToItem(max(0, open - 2)) }
    // The open photo's ring lies a step out from its tile: the strip keeps that room free round every tile.
    val ringRoom = DS.StripStyle.ringGap + DS.StripStyle.ring
    val cell: @Composable (Int) -> Unit = { i ->
        LaunchedEffect(i) { m.load(i) }
        val tile = m.tiles[i]
        // A photo its roll has not measured opens nothing, and says so by its dimmed tile.
        val ready = roll.prepared[i] && i != m.flat
        Box(
            Modifier.width(DS.StripStyle.tile).height(DS.StripStyle.height).selectedRound(i == open).tile()
                .alpha(if (ready) 1f else DS.State.disabled).clickable(enabled = ready && i != open) { m.open(i) },
        ) {
            if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON)
        }
    }
    if (vertical) LazyColumn(
        Modifier.fillMaxHeight().width(DS.StripStyle.tile + 2 * ringRoom + 2 * DS.Space.xs),
        state = list,
        contentPadding = PaddingValues(horizontal = ringRoom + DS.Space.xs, vertical = DS.Space.s),
        verticalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
    ) { itemsIndexed(roll.photos) { i, _ -> cell(i) } }
    else LazyRow(
        Modifier.fillMaxWidth().height(DS.StripStyle.height + 2 * ringRoom),
        state = list,
        contentPadding = PaddingValues(horizontal = DS.Space.s, vertical = ringRoom),
        horizontalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
    ) { itemsIndexed(roll.photos) { i, _ -> cell(i) } }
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
        Panel(m, Modifier.weight(1f))
    }
}

/** The panel as a sheet over the photo's foot, the photo risen above it; a tap on the photo closes it. */
@Composable
private fun PanelSheet(m: RollModel, placed: Modifier, closed: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f - DS.DialStyle.sheetShare).pointerInput(Unit) { detectTapGestures { closed() } })
        Surface(placed.fillMaxWidth().weight(DS.DialStyle.sheetShare).clip(sheetTop()).pointerInput(Unit) { detectTapGestures { } }, alignment = Alignment.TopStart) {
            PanelColumn(m, Modifier.fillMaxSize(), closed)
        }
    }
}

/** The panel down the photo's edge on a phone on its side. */
@Composable
private fun Docked(m: RollModel, closed: () -> Unit) {
    Surface(Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide), alignment = Alignment.TopStart) {
        PanelColumn(m, Modifier.fillMaxSize(), closed)
    }
}

/** A sheet's top corners, rounded as it rises over the canvas. */
private fun sheetTop() = RoundedCornerShape(topStart = DS.SheetStyle.radius, topEnd = DS.SheetStyle.radius)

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
            item { Box(Modifier.height(DS.Space.l)) }
        }
    }
}

@Composable
private fun ControlRow(m: RollModel, c: Control) {
    val haptic = LocalHapticFeedback.current
    when (c) {
        is Control.Slider -> {
            Slider(
                c.label,
                c.readout,
                c.position,
                object : SliderHand {
                    var held = false
                    override fun slide(position: Float) {
                        if (!held) {
                            held = true
                            m.grab()
                        }
                        m.slide(c.id, position)
                    }
                    override fun release() {
                        held = false
                        m.release()
                    }
                    override fun reset() {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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

/** A hue as the desktop's palette paints it. */
private fun ink(i: Ink): Color = when (i) {
    Ink.RED -> DS.Colour.channelRed
    Ink.GREEN -> DS.Colour.channelGreen
    Ink.BLUE -> DS.Colour.channelBlue
    Ink.CYAN -> DS.Colour.channelCyan
    Ink.MAGENTA -> DS.Colour.channelMagenta
    Ink.YELLOW -> DS.Colour.channelYellow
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
private fun Written(e: Exported) {
    val n = e.files.size
    val said = if (e.stopped) stringResource(R.string.export_stopped, n) else LocalContext.current.resources.getQuantityString(R.plurals.export_done, n, n)
    Label(said, role = TextRole.SECTION, wrap = true)
    Label(shown(e.folder), role = TextRole.VALUE, tone = Tone.SECONDARY, wrap = true)
    // Where the time went, summed over the frames: the next speed-up is aimed at the longest.
    val s = e.seconds.map { "%.1f".format(it) }
    if (s.size == 4) Note(stringResource(R.string.export_times, "%.1f".format(e.total), s[0], s[1], s[2], s[3]))
    // What was written goes on at once: to another app, or to the Gallery to be seen whole.
    val context = LocalContext.current
    val files = e.files.map { java.io.File(it) }.filter { it.isFile }
    if (files.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = DS.Space.xs), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Button(stringResource(R.string.view), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { view(context, files.first()) }
        Button(stringResource(R.string.share), Modifier.weight(1f), icon = Icons.share, kind = ButtonKind.KEYCAP) { share(context, files) }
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
        Column(Modifier.fillMaxWidth()) {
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
                Label(stringResource(R.string.exporting_photo, at + 1, total, m.exportNames.getOrElse(at) { "" }), wrap = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(stageText(p?.stage)), Modifier.weight(1f), tone = Tone.SECONDARY)
                    Label(stringResource(R.string.elapsed, m.elapsed), role = TextRole.VALUE, tone = Tone.SECONDARY)
                }
                Progress(p?.let { (it.done.toFloat() + share(it.stage)) / it.total.toFloat() }, Modifier.fillMaxWidth())
            } else m.exported?.let { e -> Section("") { Written(e) } }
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
            Surface(Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide).pointerInput(Unit) { detectTapGestures { } }, alignment = Alignment.TopStart) {
                Box(Modifier.verticalScroll(rememberScrollState())) { sheet() }
            }
        } else Column(Modifier.fillMaxSize()) {
            Box(away.fillMaxWidth().weight(1f))
            Surface(Modifier.fillMaxWidth().clip(sheetTop()).pointerInput(Unit) { detectTapGestures { } }, alignment = Alignment.TopStart) { sheet() }
        }
    }
}
