package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.times
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import kotlin.math.max
import fr.courtillon.onimobile.ds.selectedRound
import fr.courtillon.onimobile.ds.tile
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Section
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Window
import kotlin.math.abs
import kotlin.math.min

/** Prepare's first step, full screen, in the desktop's order: the film type, its stock, then the roll's flat-field. */
@Composable
fun FilmStep(m: RollModel, stocksOpen: Boolean = false) {
    val roll = m.roll ?: return
    Column(Modifier.fillMaxSize()) {
        StepTitle(stringResource(R.string.prepare_title), 1)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Section(stringResource(R.string.film_type), separated = false) {
                    val films = listOf(Film.COLOUR, Film.MONOCHROME)
                    Tabs(
                        listOf(stringResource(R.string.colour_negative), stringResource(R.string.bw_negative)),
                        films.indexOf(m.film),
                        enabled = !m.busy,
                    ) { m.chooseFilm(films[it]) }
                }
            }
            item {
                Section(stringResource(R.string.stock)) { StockPicker(m, stocksOpen) }
            }
            item {
                Section(stringResource(R.string.flat_field)) {
                    Note(stringResource(R.string.flat_note))
                    FlatPicker(m, roll.photos.size)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(DS.Touch.edge), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.back), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { m.home() }
            Button(stringResource(R.string.next), Modifier.weight(1f), kind = ButtonKind.ACCENT, enabled = !m.busy && m.stock != null) { m.toWindow() }
        }
    }
}

/** A step's title and where it stands among Prepare's two. */
@Composable
private fun StepTitle(title: String, step: Int) {
    Column(Modifier.padding(horizontal = DS.Touch.edge, vertical = DS.Space.l), verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
        Label(stringResource(R.string.step_of, step, 2), role = TextRole.VALUE, tone = Tone.TERTIARY)
        Label(title, role = TextRole.HEADING, wrap = true)
    }
}

/** The stock chosen, one key; pressed, every stock under its maker's name, the chosen one lit. */
@Composable
private fun StockPicker(m: RollModel, opened: Boolean) {
    var open by remember { mutableStateOf(opened) }
    val chosen = m.brands.flatMap { it.stocks }.firstOrNull { it.key == m.stock }?.name ?: ""
    Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
        Button(chosen, Modifier.fillMaxWidth(), enabled = !m.busy) { open = !open }
        if (open) for (brand in m.brands) {
            Label(brand.name, Modifier.padding(top = DS.Space.s), tone = Tone.SECONDARY)
            for (s in brand.stocks) {
                Button(s.name, Modifier.fillMaxWidth(), on = s.key == m.stock) {
                    m.stock = s.key
                    open = false
                }
            }
        }
    }
}

/** The roll's photos as tiles, the flat-field ringed, a press taking another; None leaves the roll without one. */
@Composable
private fun FlatPicker(m: RollModel, count: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Button(stringResource(R.string.no_flat), Modifier.fillMaxWidth(), on = m.flat == null) { m.flat = null }
        val list = rememberLazyListState()
        // The flat-field chosen stays in sight, wherever in the roll it lies.
        LaunchedEffect(Unit) { m.flat?.let { list.scrollToItem(max(0, it - 1)) } }
        val room = DS.StripStyle.ringGap + DS.StripStyle.ring
        LazyRow(
            Modifier.fillMaxWidth().height(DS.StripStyle.height + 2 * room),
            state = list,
            contentPadding = PaddingValues(room),
            horizontalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
        ) {
            items(count) { i ->
                LaunchedEffect(i) { m.load(i) }
                val tile = m.tiles[i]
                Box(Modifier.fillMaxHeight().width(DS.StripStyle.tile).selectedRound(i == m.flat).tile().clickable { m.flat = i }) {
                    if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    else Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON)
                }
            }
        }
        m.flat?.let { Label(m.roll?.photos?.getOrNull(it) ?: "", role = TextRole.VALUE, tone = Tone.SECONDARY) }
    }
}

/** A short list of keys, one lit: the option the roll stands on. */
@Composable
fun <T> Choices(options: List<Pair<T, String>>, chosen: T, picked: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = options.firstOrNull { it.first == chosen }?.second ?: ""
    Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
        Button(name, Modifier.fillMaxWidth(), on = open) { open = !open }
        if (open) for ((key, label) in options) {
            Button(label, Modifier.fillMaxWidth(), on = key == chosen) {
                open = false
                picked(key)
            }
        }
    }
}

private enum class Grip { MOVE, TL, TR, BL, BR }

/** Prepare's second step, full screen: the measuring window laid on the roll's frames, the frame shown walked. */
@Composable
fun WindowStep(m: RollModel) {
    Column(Modifier.fillMaxSize()) {
        StepTitle(stringResource(R.string.window_title), 2)
        Note(stringResource(R.string.window_note), Modifier.padding(horizontal = DS.Touch.edge))
        // The picture keeps a finger's reach clear around it, so a corner on its edge is still taken whole.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val picture = m.frame
            if (picture == null) {
                Progress(null, Modifier.fillMaxWidth(0.5f))
            } else {
                val (bw, bh) = with(LocalDensity.current) { maxWidth.toPx() to maxHeight.toPx() }
                val margin = with(LocalDensity.current) { DS.Touch.edge.toPx() * 2 }
                val scale = min((bw - margin) / picture.width, (bh - margin) / picture.height)
                val (w, h) = picture.width * scale to picture.height * scale
                val sized = with(LocalDensity.current) { Modifier.size(w.toDp(), h.toDp()) }
                Image(picture, null, sized, contentScale = ContentScale.Fit)
                WindowFrame(m.window, Offset((bw - w) / 2, (bh - h) / 2), w, h) { m.window = it }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.previous_frame), Modifier.weight(1f), icon = Icons.chevronLeft) { m.showFrame(-1) }
            Button(stringResource(R.string.next_frame), Modifier.weight(1f), icon = Icons.chevronRight) { m.showFrame(1) }
        }
        Row(Modifier.fillMaxWidth().padding(DS.Touch.edge), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.back), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { m.startPrepare() }
            Button(stringResource(R.string.prepare_roll), Modifier.weight(2f), kind = ButtonKind.ACCENT, enabled = !m.busy) { m.prepare() }
        }
    }
}

/**
 * The window over a picture of `w` by `h` pixels laid at `at` in the layer: the corner nearest a finger within
 * reach resizes it, any other touch moves it; the frame is shaded around it.
 */
@Composable
private fun WindowFrame(window: Window, at: Offset, w: Float, h: Float, moved: (Window) -> Unit) {
    val now by rememberUpdatedState(window)
    val density = LocalDensity.current
    val reach = with(density) { DS.Touch.reach.toPx() }
    val corner = with(density) { DS.WindowStyle.corner.toPx() }
    val thick = with(density) { DS.WindowStyle.cornerStroke.toPx() }
    val edge = with(density) { DS.WindowStyle.edge.toPx() }
    var grip by remember { mutableStateOf(Grip.MOVE) }
    Canvas(
        Modifier.fillMaxSize().pointerInput(at, w, h) {
            detectDragGestures(
                onDragStart = { touch ->
                    val r = now
                    val (left, top) = at.x + (r.x * w).toFloat() to at.y + (r.y * h).toFloat()
                    val (right, bottom) = at.x + ((r.x + r.width) * w).toFloat() to at.y + ((r.y + r.height) * h).toFloat()
                    val corners = listOf(
                        Grip.TL to Offset(left, top),
                        Grip.TR to Offset(right, top),
                        Grip.BL to Offset(left, bottom),
                        Grip.BR to Offset(right, bottom),
                    )
                    val near = corners.minBy { (it.second - touch).getDistance() }
                    grip = if ((near.second - touch).getDistance() < reach) near.first else Grip.MOVE
                },
            ) { change, by ->
                change.consume()
                moved(dragged(now, grip, by.x / w.toDouble(), by.y / h.toDouble()))
            }
        },
    ) {
        val r = now
        val (x, y, ww, hh) = listOf(r.x * w, r.y * h, r.width * w, r.height * h).map { it.toFloat() }
        val shade = DS.Colour.black.copy(alpha = DS.WindowStyle.shade)
        translate(at.x, at.y) {
            drawRect(shade, Offset.Zero, Size(w, y))
            drawRect(shade, Offset(0f, y + hh), Size(w, h - y - hh))
            drawRect(shade, Offset(0f, y), Size(x, hh))
            drawRect(shade, Offset(x + ww, y), Size(w - x - ww, hh))
            drawRect(DS.Colour.white, Offset(x, y), Size(ww, hh), style = Stroke(width = edge))
            // Each corner a bracket along its two sides, drawn inside the window so the frame's edge never hides it.
            val arm = min(corner, min(ww, hh) / 2)
            for ((cx, sx) in listOf(x to 1f, x + ww to -1f)) for ((cy, sy) in listOf(y to 1f, y + hh to -1f)) {
                drawRect(DS.Colour.white, Offset(if (sx > 0) cx else cx - arm, if (sy > 0) cy else cy - thick), Size(arm, thick))
                drawRect(DS.Colour.white, Offset(if (sx > 0) cx else cx - thick, if (sy > 0) cy else cy - arm), Size(thick, arm))
            }
        }
    }
}

/** The window moved or resized by a drag of `dx`, `dy` in fractions, kept inside the frame and never under 5 %. */
private fun dragged(r: Window, grip: Grip, dx: Double, dy: Double): Window {
    val least = 0.05
    var (left, top, right, bottom) = listOf(r.x, r.y, r.x + r.width, r.y + r.height)
    when (grip) {
        Grip.MOVE -> {
            val mx = dx.coerceIn(-left, 1 - right)
            val my = dy.coerceIn(-top, 1 - bottom)
            left += mx; right += mx; top += my; bottom += my
        }
        Grip.TL -> { left = (left + dx).coerceIn(0.0, right - least); top = (top + dy).coerceIn(0.0, bottom - least) }
        Grip.TR -> { right = (right + dx).coerceIn(left + least, 1.0); top = (top + dy).coerceIn(0.0, bottom - least) }
        Grip.BL -> { left = (left + dx).coerceIn(0.0, right - least); bottom = (bottom + dy).coerceIn(top + least, 1.0) }
        Grip.BR -> { right = (right + dx).coerceIn(left + least, 1.0); bottom = (bottom + dy).coerceIn(top + least, 1.0) }
    }
    if (abs(right - left) < least || abs(bottom - top) < least) return r
    return Window(left, top, right - left, bottom - top)
}

/** The roll measured: the count so far, and Stop. */
@Composable
fun PreparingStep(m: RollModel) {
    val p = m.progress
    Column(Modifier.fillMaxSize().padding(DS.Touch.edge), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Label(stringResource(R.string.preparing, p?.done?.toInt() ?: 0, p?.total?.toInt() ?: 0), centred = true)
        Progress(p?.takeIf { it.total > 0u }?.let { it.done.toFloat() / it.total.toFloat() }, Modifier.fillMaxWidth().padding(vertical = DS.Space.l))
        Button(stringResource(R.string.stop)) { m.stop() }
    }
}
