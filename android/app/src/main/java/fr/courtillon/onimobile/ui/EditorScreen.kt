package fr.courtillon.onimobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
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
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Key
import kotlin.math.max
import kotlin.math.min

/** The editor: the photo on top, the roll's strip under it, the parameters below. */
@Composable
fun EditorScreen(m: RollModel) {
    var exporting by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Bar(m) { exporting = true }
        Surface(Modifier.fillMaxWidth().weight(1f), ground = Ground.CANVAS) { Viewer(m) }
        Strip(m)
        if (m.photo?.awaitingBase == true) BaseBand(m)
        Panel(m, Modifier.weight(1f))
    }
    if (exporting) ExportSheet(m) { exporting = false }
}

@Composable
private fun Bar(m: RollModel, export: () -> Unit) {
    val p = m.photo
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DS.Space.s, vertical = DS.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.Space.xs),
    ) {
        IconButton(Icons.chevronLeft, stringResource(R.string.back)) { m.home() }
        Label(p?.name ?: "", Modifier.weight(1f), tone = Tone.SECONDARY)
        IconButton(Icons.undo, stringResource(R.string.undo), enabled = p?.canUndo == true) { m.undo() }
        IconButton(Icons.redo, stringResource(R.string.redo), enabled = p?.canRedo == true) { m.redo() }
        Button("⟳", help = stringResource(R.string.rotate), size = ButtonSize.SMALL) { m.rotate(1) }
        Button("⇋", help = stringResource(R.string.mirror), size = ButtonSize.SMALL) { m.mirror() }
        Button(stringResource(R.string.export), size = ButtonSize.SMALL, kind = ButtonKind.ACCENT) { export() }
    }
}

/**
 * The photo, pinched to zoom and dragged to pan, a double tap fitting it again; held, it shows the photo before any
 * edit; while the base is picked, a tap reads the bare film under the finger.
 */
@Composable
private fun Viewer(m: RollModel) {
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
                    detectTransformGestures { _, by, scale, _ ->
                        zoom = (zoom * scale).coerceIn(1f, 8f)
                        val limitX = max(0f, (dw * zoom - bw) / 2)
                        val limitY = max(0f, (dh * zoom - bh) / 2)
                        pan = Offset((pan.x + by.x).coerceIn(-limitX, limitX), (pan.y + by.y).coerceIn(-limitY, limitY))
                    }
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

/** The roll's photos in a row, the open one ringed; a tap opens one. */
@Composable
private fun Strip(m: RollModel) {
    val roll = m.roll ?: return
    val open = m.photo?.index?.toInt()
    val list = rememberLazyListState()
    LaunchedEffect(open) { if (open != null) list.animateScrollToItem(max(0, open - 2)) }
    LazyRow(
        Modifier.fillMaxWidth().height(64.dp).padding(vertical = DS.Space.xxs),
        state = list,
        horizontalArrangement = Arrangement.spacedBy(DS.Space.xxs),
    ) {
        itemsIndexed(roll.photos) { i, _ ->
            LaunchedEffect(i) { m.tile(i) }
            val tile = m.tiles[i]
            val ring = if (i == open) Modifier.border(2.dp, DS.Colour.accent) else Modifier
            Box(ring.fillMaxHeight().width(88.dp).clickable { if (i != open) m.open(i) }) {
                if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON)
            }
        }
    }
}

/** The film base asked: what it is for, PICK FILM BASE and Skip. */
@Composable
private fun BaseBand(m: RollModel) {
    Column(Modifier.fillMaxWidth().padding(horizontal = DS.Space.l, vertical = DS.Space.xs), verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
        Note(stringResource(if (m.picking) R.string.picking_base else R.string.base_note))
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.pick_base), Modifier.weight(1f), kind = ButtonKind.ACCENT, on = m.picking) { m.picking = !m.picking }
            Button(stringResource(R.string.skip)) { m.skipBase() }
        }
    }
}

/** The parameters, tab by tab, block by block, as the engine lays them on the open photo. */
@Composable
private fun Panel(m: RollModel, modifier: Modifier) {
    val tabs = m.blocks.map { it.tab }.distinct()
    var tab by remember { mutableIntStateOf(1) }
    val at = tab.coerceIn(0, max(0, tabs.size - 1))
    Column(modifier.fillMaxWidth()) {
        if (tabs.size > 1) Tabs(tabs, at, Modifier.fillMaxWidth().padding(horizontal = DS.Space.l)) { tab = it }
        LazyColumn(Modifier.fillMaxSize()) {
            items(m.blocks.filter { it.tab == tabs.getOrNull(at) }) { block ->
                Section(block.name) {
                    for (c in block.controls) ControlRow(m, c)
                }
            }
            item { Box(Modifier.height(DS.Space.l)) }
        }
    }
}

@Composable
private fun ControlRow(m: RollModel, c: Control) {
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
                        m.rest(c.id)
                    }
                },
                enabled = !c.idle,
            )
            if (c.keys.isNotEmpty()) Keys(m, c.keys)
        }
        is Control.Choice -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
            Label(c.label, tone = Tone.SECONDARY)
            Choices(c.options.map { it.key to it.name }, c.chosen) { m.choose(c.id, it) }
        }
        is Control.Switch -> Button(c.label, Modifier.fillMaxWidth(), on = c.on, enabled = !c.idle, lamp = c.on) { m.switch(c.id, !c.on) }
        is Control.Keys -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
            Label(c.label, tone = Tone.SECONDARY)
            Keys(m, c.keys)
        }
    }
}

@Composable
private fun Keys(m: RollModel, keys: List<Key>) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
        for (k in keys) Button(k.label, size = ButtonSize.SMALL, on = k.pressed, enabled = !m.busy) { m.press(k.id) }
    }
}

/** Export: the format, then the open photo or the whole roll, written in sRGB to the roll's exports folder. */
@Composable
private fun ExportSheet(m: RollModel, closed: () -> Unit) {
    var jpeg by remember { mutableStateOf(true) }
    Surface(Modifier.fillMaxSize().clickable(enabled = false) {}, ground = Ground.GROUND) {
        Column(Modifier.fillMaxWidth().padding(DS.Space.l), verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Label(stringResource(R.string.export), role = TextRole.HEADING)
            Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), if (jpeg) 0 else 1, enabled = !m.exporting) { jpeg = it == 0 }
            Note(stringResource(R.string.export_note))
            if (m.exporting) {
                val p = m.progress
                Label(stringResource(R.string.exporting, p?.done?.toInt() ?: 0, p?.total?.toInt() ?: 0))
                Progress(p?.takeIf { it.total > 0u }?.let { it.done.toFloat() / it.total.toFloat() }, Modifier.fillMaxWidth())
                Button(stringResource(R.string.stop)) { m.stop() }
            } else {
                Button(stringResource(R.string.export_photo), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { m.export(false, jpeg) }
                Button(stringResource(R.string.export_roll), Modifier.fillMaxWidth()) { m.export(true, jpeg) }
                Button(stringResource(R.string.close), Modifier.fillMaxWidth()) { closed() }
            }
        }
    }
}
