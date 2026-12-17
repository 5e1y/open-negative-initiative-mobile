package fr.courtillon.onimobile.ui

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
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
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

/** The editor: the photo on top, the roll's strip under it, the parameters below. */
@Composable
fun EditorScreen(m: RollModel) {
    var exporting by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Bar(m) { exporting = true }
        Surface(Modifier.fillMaxWidth().weight(1f), ground = Ground.CANVAS) { Viewer(m) }
        Label(
            m.photo?.name ?: "",
            Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge, vertical = DS.Space.xxs),
            role = TextRole.VALUE,
            tone = Tone.TERTIARY,
            centred = true,
        )
        Strip(m)
        if (m.photo?.awaitingBase == true) BaseBand(m)
        Panel(m, Modifier.weight(1f))
    }
    if (exporting) ExportSheet(m) { exporting = false }
}

/** Back on the left, the photo's keys on the right, scrolled sideways on a phone too narrow to hold them. */
@Composable
private fun Bar(m: RollModel, export: () -> Unit) {
    val p = m.photo
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DS.Space.s, vertical = DS.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.ButtonStyle.groupGap),
    ) {
        IconButton(Icons.chevronLeft, stringResource(R.string.back), size = ButtonSize.SMALL) { m.home() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DS.ButtonStyle.groupGap),
            ) {
                IconButton(Icons.undo, stringResource(R.string.undo), size = ButtonSize.SMALL, enabled = p?.canUndo == true) { m.undo() }
                IconButton(Icons.redo, stringResource(R.string.redo), size = ButtonSize.SMALL, enabled = p?.canRedo == true) { m.redo() }
                IconButton(Icons.rotate, stringResource(R.string.rotate), size = ButtonSize.SMALL) { m.rotate(1) }
                IconButton(Icons.mirror, stringResource(R.string.mirror), size = ButtonSize.SMALL) { m.mirror() }
                Button(stringResource(R.string.export), size = ButtonSize.SMALL, kind = ButtonKind.ACCENT) { export() }
            }
        }
    }
}

/**
 * The photo, drawn by the engine straight on a surface: pinched to zoom and dragged to pan, the region shown rendered at
 * the screen's own definition; a double tap goes to 100 % and back; held, it shows the photo before any edit; while the
 * base is picked, a tap reads the bare film under the finger. Until its first frame lands, its tile stands in for it.
 */
@Composable
private fun Viewer(m: RollModel) {
    val model by rememberUpdatedState(m)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { context ->
                SurfaceView(context).apply {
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
        if (standIn != null) Image(standIn, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var moved = false
                        var slop = 0f
                        do {
                            val event = awaitPointerEvent()
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (!moved) {
                                slop += pan.getDistance() + kotlin.math.abs(zoom - 1f) * size.width
                                moved = slop > viewConfiguration.touchSlop
                            }
                            if (moved && (zoom != 1f || pan != Offset.Zero)) {
                                val at = event.calculateCentroid()
                                model.gesture(zoom, at.x, at.y, pan.x, pan.y)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (moved) model.settle()
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { at -> model.toggleZoom(at.x, at.y) },
                        onLongPress = { if (!model.picking) model.compare(true) },
                        onPress = {
                            tryAwaitRelease()
                            if (model.comparing) model.compare(false)
                        },
                        onTap = { at -> model.tapped(at.x, at.y) },
                    )
                },
        )
        if (waiting != null || m.busy) Progress(null, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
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
        Modifier.fillMaxWidth().height(DS.StripStyle.height),
        state = list,
        contentPadding = PaddingValues(horizontal = DS.Space.s),
        horizontalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
    ) {
        itemsIndexed(roll.photos) { i, _ ->
            LaunchedEffect(i) { m.tile(i) }
            val tile = m.tiles[i]
            val ring = if (i == open) Modifier.border(DS.StripStyle.ring, DS.Colour.accent) else Modifier
            Box(Modifier.fillMaxHeight().width(DS.StripStyle.tile).clickable { if (i != open) m.open(i) }.then(ring)) {
                if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON)
            }
        }
    }
}

/** The film base asked: what it is for, PICK FILM BASE and Skip. */
@Composable
private fun BaseBand(m: RollModel) {
    Column(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge, vertical = DS.Space.s), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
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
        if (tabs.size > 1) Tabs(tabs, at, Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge, vertical = DS.Space.s)) { tab = it }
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
        is Control.Choice -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Label(c.label, tone = Tone.SECONDARY)
            Choices(c.options.map { it.key to it.name }, c.chosen) { m.choose(c.id, it) }
        }
        is Control.Switch -> Button(c.label, Modifier.fillMaxWidth(), on = c.on, enabled = !c.idle, lamp = c.on) { m.switch(c.id, !c.on) }
        is Control.Keys -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Label(c.label, tone = Tone.SECONDARY)
            Keys(m, c.keys)
        }
    }
}

@Composable
private fun Keys(m: RollModel, keys: List<Key>) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(DS.ButtonStyle.groupGap)) {
        for (k in keys) Button(k.label, size = ButtonSize.SMALL, on = k.pressed, enabled = !m.busy) { m.press(k.id) }
    }
}

/** Export: the format, then the open photo or the whole roll, written in sRGB to the roll's exports folder. */
@Composable
private fun ExportSheet(m: RollModel, closed: () -> Unit) {
    var jpeg by remember { mutableStateOf(true) }
    Surface(Modifier.fillMaxSize().clickable(enabled = false) {}, ground = Ground.GROUND) {
        Column(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge, vertical = DS.Space.l), verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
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
