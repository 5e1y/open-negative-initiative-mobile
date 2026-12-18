package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.times
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.measuringWindow
import kotlin.math.max
import fr.courtillon.onimobile.ds.selectedRound
import fr.courtillon.onimobile.ds.tile
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.GlimpseStyle
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import fr.courtillon.onimobile.ds.Loupe
import fr.courtillon.onimobile.ds.LoupeProbe
import fr.courtillon.onimobile.ds.LoupeState
import fr.courtillon.onimobile.ds.rememberLoupeState
import fr.courtillon.onimobile.ds.filmRect
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.safeVertical
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Bound
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Section
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ValueRow
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.PrepareStep
import uniffi.oni_mobile_ffi.Window
import kotlin.math.abs

/**
 * Prepare's first step, full screen, in the desktop's order: the film type, its stock, then the roll's flat-field;
 * `why`, its sheet Why? open; `flatOpen`, opened on the flat-field, as an idle control's way to Prepare asks.
 */
@Composable
fun FilmStep(m: RollModel, stocksOpen: Boolean = false, why: Boolean = false, flatOpen: Boolean = m.prepareAt == PrepareStep.FLAT_FIELD) {
    val roll = m.roll ?: return
    var whyOpen by remember { mutableStateOf(why) }
    val list = rememberLazyListState()
    LaunchedEffect(flatOpen) { if (flatOpen) list.animateScrollToItem(FLAT_ITEM) }
    Column(Modifier.fillMaxSize().safeVertical()) {
        StepTitle(stringResource(R.string.prepare_title), 1)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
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
                Section(stringResource(R.string.flat_caption), separated = false, role = TextRole.CAPTION, end = { FlatTag() }) {
                    FlatNote(m, wide = LocalConfiguration.current.run { screenWidthDp > screenHeightDp }) { whyOpen = true }
                    FlatPicker(m, roll.photos.size)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = DS.Touch.edge, top = DS.Touch.edge, end = DS.Touch.edge).footKeys(), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.back), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { m.leaveFilm() }
            Button(stringResource(R.string.next), Modifier.weight(1f), kind = ButtonKind.ACCENT, enabled = !m.busy && m.stock != null) { m.toWindow() }
        }
    }
    // Over the whole step, laid on it by the box the step stands in.
    if (whyOpen) FlatWhySheet(m) { whyOpen = false }
}

/** The flat-field's place in the film step's list, after the film type and the stock. */
private const val FLAT_ITEM = 2

/** A step's title and where it stands among Prepare's two. */
@Composable
private fun StepTitle(title: String, step: Int) {
    Column(Modifier.padding(horizontal = DS.Touch.edge, vertical = DS.Space.l), verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
        Label(stringResource(R.string.step_of, step, 2), role = TextRole.VALUE, tone = Tone.SECONDARY)
        Label(title, role = TextRole.HEADING, wrap = true)
    }
}

/** The stock chosen, a value row; pressed, every stock under its maker's name, the chosen one lit. */
@Composable
private fun StockPicker(m: RollModel, opened: Boolean) {
    var open by remember { mutableStateOf(opened) }
    val chosen = m.brands.flatMap { it.stocks }.firstOrNull { it.key == m.stock }?.name ?: ""
    Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
        ValueRow(stringResource(R.string.stock), chosen, enabled = !m.busy) { open = !open }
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
        val room = DS.StripStyle.ringRoom
        // The row runs out under the section's margins to the screen's edges, its first tile in line with the words.
        LazyRow(
            Modifier.layout { row, c ->
                val e = DS.SectionStyle.inset.roundToPx()
                val wide = c.maxWidth + 2 * e
                val p = row.measure(c.copy(minWidth = wide, maxWidth = wide))
                layout(c.maxWidth, p.height) { p.place(-e, 0) }
            }.height(DS.StripStyle.pickHeight + 2 * room),
            state = list,
            contentPadding = PaddingValues(horizontal = DS.SectionStyle.inset, vertical = room),
            horizontalArrangement = Arrangement.spacedBy(DS.StripStyle.gap),
        ) {
            items(count) { i ->
                LaunchedEffect(i) { m.load(i) }
                val tile = m.tiles[i]
                Box(Modifier.fillMaxHeight().width(DS.StripStyle.pickTile).selectedRound(i == m.flat).tile().clickable { m.flat = i }) {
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

/**
 * Prepare's second step, full screen: the measuring window laid on the roll's frames, the frame shown walked; a shot
 * takes it with a corner `held`, its loupe open.
 */
@Composable
fun WindowStep(m: RollModel, held: LoupeProbe? = null) {
    val loupe = rememberLoupeState(still = held != null)
    // The roll is prepared on a frame seen, never blind: the key wakes with the first frame read on this step.
    var seen by remember { mutableStateOf(m.frame != null) }
    LaunchedEffect(m.frame) { if (m.frame != null) seen = true }
    // The picture keeps a finger's reach clear around it, so a corner on its edge is still taken whole.
    val picture = @Composable { modifier: Modifier ->
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val frame = m.frame
            // The glimpse of the frame shown, never the last one's: it has Prepare's geometry, so the window lies true on it.
            val glimpse = m.glimpse?.takeIf { it.first == m.shown }?.second
            val rise by frameRise(frame)
            val density = LocalDensity.current
            val box = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
            val edge = with(density) { DS.Touch.edge.toPx() }
            // With neither, the slot keeps the last picture's shape.
            var last by remember { mutableFloatStateOf(GlimpseStyle.aspect) }
            val aspect = (frame ?: glimpse)?.let { held(box.width, box.height, 2 * edge, it.width.toFloat() / it.height, last) } ?: last
            SideEffect { last = aspect }
            // Laid by the rule Preparing lays it by, so the frame does not move from one step to the next.
            val at = filmRect(box, aspect, edge)
            val sized = with(density) { Modifier.size(at.width.toDp(), at.height.toDp()) }
            // Under the frame until it has wholly landed: its glimpse, else a skeleton, never a bar on the film.
            if (frame == null || rise < 1f) {
                if (glimpse != null) Glimpse(glimpse, sized) else Surface(sized, ground = Ground.SKELETON)
            }
            if (frame != null) Image(frame, null, sized.alpha(rise), contentScale = ContentScale.FillBounds)
            if (frame != null || glimpse != null) WindowFrame(m.window, at.topLeft, at.width, at.height, loupe, held) { m.window = it }
        }
    }
    val haptics = LocalHaptics.current
    val keys = @Composable {
        Row(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            // A frame stepped is a detent of the roll.
            Button(stringResource(R.string.previous_frame), Modifier.weight(1f), icon = Icons.chevronLeft) {
                haptics.tick()
                m.showFrame(-1)
            }
            Button(stringResource(R.string.next_frame), Modifier.weight(1f), icon = Icons.chevronRight, iconAfter = true) {
                haptics.tick()
                m.showFrame(1)
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = DS.Touch.edge, top = DS.Touch.edge, end = DS.Touch.edge).footKeys(), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.back), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { m.backToFilm() }
            Button(stringResource(R.string.prepare_roll), Modifier.weight(2f), kind = ButtonKind.ACCENT, enabled = !m.busy && seen) { m.prepare() }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeVertical()) {
        // On its side the frame takes the height, the words and keys a column beside it.
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            picture(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.width(DS.DialStyle.sheetSide).fillMaxHeight()) {
                StepTitle(stringResource(R.string.window_title), 2)
                Note(stringResource(R.string.window_note), Modifier.padding(horizontal = DS.Touch.edge))
                Box(Modifier.weight(1f))
                keys()
            }
        } else Column(Modifier.fillMaxSize()) {
            StepTitle(stringResource(R.string.window_title), 2)
            Note(stringResource(R.string.window_note), Modifier.padding(horizontal = DS.Touch.edge))
            picture(Modifier.weight(1f).fillMaxWidth())
            keys()
        }
        // The loupe is laid last, over the words, the keys and the column beside the frame.
        Loupe(loupe, m.frame)
    }
}

/**
 * The window over a picture of `w` by `h` pixels laid at `at` in the layer, the frame shaded around it: the corner nearest
 * a finger within reach resizes it, shown by `loupe` (`probe` holds one with no finger); any other touch moves it.
 */
@Composable
private fun WindowFrame(window: Window, at: Offset, w: Float, h: Float, loupe: LoupeState, probe: LoupeProbe?, moved: (Window) -> Unit) {
    val now by rememberUpdatedState(window)
    val density = LocalDensity.current
    val reach = with(density) { DS.Touch.reach.toPx() }
    val corner = with(density) { DS.WindowStyle.corner.toPx() }
    val thick = with(density) { DS.WindowStyle.cornerStroke.toPx() }
    val edge = with(density) { DS.WindowStyle.edge.toPx() }
    var grip by remember { mutableStateOf(Grip.MOVE) }
    var held by remember { mutableStateOf(probe != null) }
    val picture = remember(at, w, h) { Rect(at, Size(w, h)) }
    val paths = remember { WindowPaths() }
    // The frame's four sides, left, top, right, bottom: each felt as the window is pressed against it.
    val haptics = LocalHaptics.current
    val sides = remember(haptics) { List(4) { Bound(haptics) } }
    Canvas(
        Modifier.fillMaxSize().onPlaced {
            loupe.slotPlaced(it)
            val box = now.over(picture)
            if (probe != null) loupe.hold(picture, it.size.height.toFloat(), box, box.corner(probe.right, probe.bottom))
        }.pointerInput(at, w, h) {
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
                    held = true
                    // A corner alone opens the loupe, on the corner itself: moving the whole window needs none.
                    if (grip != Grip.MOVE) loupe.grab(picture, size.height.toFloat(), r.over(picture), near.second, touch)
                },
                onDragEnd = {
                    held = false
                    loupe.release()
                },
                onDragCancel = {
                    held = false
                    loupe.release()
                },
            ) { change, by ->
                change.consume()
                val (dx, dy) = by.x / w.toDouble() to by.y / h.toDouble()
                felt(sides, now, grip, dx, dy)
                val next = dragged(now, grip, dx, dy)
                moved(next)
                // The loupe shows the corner where the window keeps it, a clamp included, and follows the finger.
                if (grip != Grip.MOVE) {
                    val box = next.over(picture)
                    loupe.move(box, box.corner(grip == Grip.TR || grip == Grip.BR, grip == Grip.BL || grip == Grip.BR), change.position)
                }
            }
        },
    ) {
        val r = now
        val (x, y, ww, hh) = listOf(r.x * w, r.y * h, r.width * w, r.height * h).map { it.toFloat() }
        // The window: the film it leaves out veiled, its border, brackets and edge bars in white.
        measuringWindow(Rect(at, Size(w, h)), Rect(Offset(at.x + x, at.y + y), Size(ww, hh)), paths, held)
    }
}

/** This window on a picture laid at `picture`, in that picture's layer. */
private fun Window.over(picture: Rect) = Rect(
    picture.left + (x * picture.width).toFloat(),
    picture.top + (y * picture.height).toFloat(),
    picture.left + ((x + width) * picture.width).toFloat(),
    picture.top + ((y + height) * picture.height).toFloat(),
)

/** One corner of this rect. */
private fun Rect.corner(right: Boolean, bottom: Boolean) = Offset(if (right) this.right else left, if (bottom) this.bottom else top)

/** The sides a drag of `dx`, `dy` moves, where it asks them, each against the frame's edge it may be held at. */
private fun felt(sides: List<Bound>, r: Window, grip: Grip, dx: Double, dy: Double) {
    val left = grip == Grip.MOVE || grip == Grip.TL || grip == Grip.BL
    val top = grip == Grip.MOVE || grip == Grip.TL || grip == Grip.TR
    val right = grip == Grip.MOVE || grip == Grip.TR || grip == Grip.BR
    val bottom = grip == Grip.MOVE || grip == Grip.BL || grip == Grip.BR
    val asked = { side: Double -> side.coerceIn(0.0, 1.0).toFloat() }
    if (left) sides[0].at(asked(r.x + dx), 0f)
    if (top) sides[1].at(asked(r.y + dy), 0f)
    if (right) sides[2].at(asked(r.x + r.width + dx), 1f)
    if (bottom) sides[3].at(asked(r.y + r.height + dy), 1f)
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

