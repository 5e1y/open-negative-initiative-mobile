package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.StepHeader
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ValueRow
import fr.courtillon.onimobile.ds.WarningBand
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.measuringWindow
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Window
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** How the page last fitted: the room it gave back (0 none, 3 all of it) and whether it then had to scroll. */
class PageFit {
    var level = 0
    var scrolls = false
}

/** The page's own scroll, a column at a time, used only once it has given all its room back and still overflows. */
private class PageScroll {
    var left by mutableFloatStateOf(0f)
    var right by mutableFloatStateOf(0f)
    var leftMost = 0f
    var rightMost = 0f
    /** Where the two columns part, and where the finger went down: it scrolls the column it lies on. */
    var split = Float.MAX_VALUE
    var downX = 0f

    fun consume(delta: Float): Float {
        if (downX < split) {
            val old = left
            left = (left - delta).coerceIn(0f, leftMost)
            return old - left
        }
        val old = right
        right = (right - delta).coerceIn(0f, rightMost)
        return old - right
    }
}

private val unfoldSaver = Saver<Unfold, Float>({ it.value }, { Animatable(it) })

/**
 * Prepare's first step, full screen, in the desktop's order: the film type, its stock, then the roll's flat-field, on
 * one page that fits the window by measuring it; Back is the header's chevron, Continue the one key at its foot.
 */
@Composable
fun FilmStep(m: RollModel, stocksOpen: Boolean = false, unfolded: Float? = null, fit: PageFit = remember { PageFit() }) {
    val roll = m.roll ?: return
    var stocks by rememberSaveable { mutableStateOf(stocksOpen) }
    val unfold = rememberSaveable(saver = unfoldSaver) { Animatable(unfolded ?: if (m.flat == null) 1f else 0f) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (m.flat ?: -1) + 1)
    val peeking = remember { Peeking() }
    val films = listOf(Film.COLOUR, Film.MONOCHROME)
    val names = listOf(stringResource(R.string.colour_negative), stringResource(R.string.bw_negative))
    Box(Modifier.fillMaxSize()) {
        PreparePage(
            header = { StepHeader(1, 2, m::leaveFilm) },
            title = { role ->
                Column(verticalArrangement = Arranged.lines) {
                    Row {
                        Label(roll.name, Modifier.weight(1f, fill = false), role = TextRole.CAPTION, tone = Tone.SECONDARY)
                        Label(
                            " · " + pluralStringResource(R.plurals.photos, roll.photos.size, roll.photos.size),
                            role = TextRole.CAPTION, tone = Tone.SECONDARY,
                        )
                    }
                    Label(stringResource(R.string.prepare_title), role = role, wrap = true)
                }
            },
            film = {
                Field(stringResource(R.string.film_type)) {
                    // A second switch while the first one's stocks are asked takes over: the tabs never wait.
                    Tabs(names, films.indexOf(m.asked ?: m.film)) { m.chooseFilm(films[it]) }
                }
            },
            stock = { StockField(m) { stocks = true } },
            flatHead = { FlatHead() },
            strip = { FlatStrip(m, unfold, list, peeking, DS.Touch.edge) },
            flatFoot = { FlatLine(m, unfold) },
            foot = { Foot(m) { stocks = true } },
            overlay = { PeekLayer(m, peeking) },
            unfold = { unfold.value },
            fit = fit,
        )
        StockSheet(m, stocks) { stocks = false }
    }
}

/** A section: its caption, then its control a label's gap under it. */
@Composable
private fun Field(caption: String, end: @Composable () -> Unit = {}, control: @Composable () -> Unit) {
    Stack {
        Row(Modifier.part(Part.TITLE), verticalAlignment = Alignment.CenterVertically) {
            Label(caption, Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.SECONDARY)
            end()
        }
        Column(Modifier.part(Part.CONTROL), verticalArrangement = Arranged.lines) { control() }
    }
}

/** The stock in a value row that opens the sheet; said once when it is the one this type was last prepared on. */
@Composable
private fun StockField(m: RollModel, open: () -> Unit) {
    val title = stringResource(R.string.stock)
    val name = m.brands.flatMap { it.stocks }.firstOrNull { it.key == m.stock }?.name
    Field(
        title,
        end = {
            AnimatedVisibility(m.prep.choice.fromMemory, enter = EnterTransition.None, exit = fadeOut(tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing))) {
                Label(stringResource(R.string.same_as_last), role = TextRole.CAPTION, tone = Tone.TERTIARY)
            }
        },
    ) {
        ValueRow(title, name ?: stringResource(R.string.choose_stock), enabled = m.brands.isNotEmpty(), opened = open)
        if (m.brands.isEmpty()) Label(stringResource(R.string.no_stock_for_type), role = TextRole.CAPTION, tone = Tone.TERTIARY)
    }
}

/** The one key: Continue, never greyed; at work it turns where its chevron was. With no stock it opens the sheet. */
@Composable
private fun Foot(m: RollModel, choose: () -> Unit) {
    Stack {
        if (m.flatUnread) WarningBand(stringResource(R.string.flat_unread))
        val none = m.stock == null
        Button(
            stringResource(if (none) R.string.choose_stock else R.string.continue_step),
            Modifier.fillMaxWidth(),
            icon = if (none) null else Icons.chevronRight,
            iconAfter = true,
            kind = ButtonKind.ACCENT,
            working = m.busy,
        ) { if (none) choose() else m.toWindow() }
    }
}

/** Every stock of the film type under its maker's name, the chosen one lifted with a check; a pick lands, then it goes. */
@Composable
private fun StockSheet(m: RollModel, open: Boolean, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    var picked by remember { mutableStateOf<String?>(null) }
    val type = stringResource(if (m.film == Film.MONOCHROME) R.string.bw_negative else R.string.colour_negative)
    Sheet(open, stringResource(R.string.stock), close, trailing = {
        Label(type, role = TextRole.CAPTION, tone = Tone.TERTIARY)
    }) {
        for (brand in m.brands) {
            Label(
                brand.name,
                Modifier.padding(start = DS.SheetStyle.gutter, top = DS.SheetStyle.brandTop, bottom = DS.SheetStyle.brandBottom),
                role = TextRole.CAPTION, tone = Tone.SECONDARY,
            )
            for (s in brand.stocks) StockRow(s.name, s.key == m.stock, picked == s.key) {
                picked = s.key
                m.chooseStock(s.key)
                haptics.tick()
                scope.launch {
                    delay(DS.SheetStyle.pickedMs)
                    close()
                }
            }
        }
        Spacer(Modifier.height(DS.Space.s))
    }
}

/** A stock's row: its name whole as the engine gives it; chosen, lifted a step with a check that pops in as it lands. */
@Composable
private fun StockRow(name: String, chosen: Boolean, landed: Boolean, picked: () -> Unit) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(chosen, landed) {
        if (chosen && landed) {
            pop.snapTo(DS.SheetStyle.popFrom)
            pop.animateTo(1f, DS.Motion.POP.spec())
        }
    }
    Box(Modifier.fillMaxWidth().height(DS.SheetStyle.row).padding(horizontal = DS.SheetStyle.rowInset)) {
        Row(
            Modifier.fillMaxSize()
                .background(if (chosen) DS.Colour.lifted else Color.Transparent, RoundedCornerShape(DS.Corner.card))
                .clickable(onClick = picked)
                .padding(horizontal = DS.SheetStyle.gutter - DS.SheetStyle.rowInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(
                name, Modifier.weight(1f), role = TextRole.BODY, tone = if (chosen) Tone.PRIMARY else Tone.SECONDARY,
                weight = if (chosen) FontWeight.Medium else null,
            )
            if (chosen) Icon(Icons.check, Modifier.size(DS.SheetStyle.check).graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }, DS.Ink.primary)
        }
    }
}

/**
 * Prepare's first step laid on one page by measuring it: upright a column, header and title over the film, the stock
 * and the flat-field, the key at the foot; on its side the same slots in two columns, the flat-field and the key on
 * the right. Too tall, it gives room back in order (section air, the found photo, the title's size) before it scrolls.
 */
@Composable
private fun PreparePage(
    header: @Composable () -> Unit,
    title: @Composable (TextRole) -> Unit,
    film: @Composable () -> Unit,
    stock: @Composable () -> Unit,
    flatHead: @Composable () -> Unit,
    strip: @Composable () -> Unit,
    flatFoot: @Composable () -> Unit,
    foot: @Composable () -> Unit,
    overlay: @Composable () -> Unit,
    unfold: () -> Float,
    fit: PageFit,
) {
    val insets = WindowInsets.safeDrawing
    val scroll = remember { PageScroll() }
    val scrolling = rememberScrollableState { scroll.consume(it) }
    val ground = DS.Colour.ground
    Layout(
        contents = listOf(
            header, { title(TextRole.SCREEN) }, { title(TextRole.SCREEN_WIDE) }, film, stock, flatHead, strip, flatFoot, foot,
            { Box(Modifier.fillMaxSize().background(ground)) },
            { Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 1f to ground))) },
            overlay,
        ),
        modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture { scroll.downX = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position.x }
            }
            .scrollable(scrolling, Orientation.Vertical),
    ) { slots, c ->
        val w = c.maxWidth
        val h = c.maxHeight
        val wide = w > h
        val s = DS.PrepareStyle
        val g = DS.Touch.edge.roundToPx()
        val top = insets.getTop(this) + s.top.roundToPx()
        val bottom = insets.getBottom(this) + s.foot.roundToPx()
        val between = s.columnGap.roundToPx()
        val col = if (wide) min(s.column.roundToPx(), (w - 2 * g - between) / 2) else w - 2 * g
        val x0 = if (wide) (w - 2 * col - between) / 2 else g
        val x1 = x0 + col + between
        val loose = Constraints(maxWidth = col)
        fun measure(slot: Int, constraints: Constraints = loose): Placeable = slots[slot].first().measure(constraints)
        val head = measure(0)
        val titles = listOf(measure(1), measure(2))
        val filmP = measure(3)
        val stockP = measure(4)
        val flatHeadP = measure(5)
        val flatFootP = measure(7)
        val footW = if (wide) min(col, s.pillMax.roundToPx()) else col
        val footP = measure(8, Constraints(minWidth = footW, maxWidth = footW))
        val geo = FlatGeometry(this)
        val u = unfold()
        val headGap = DS.Space.s.roundToPx()
        val label = s.label.roundToPx()
        // The room given back, step by step: air, then the found photo, then the title's size.
        val airs = intArrayOf(s.air.roundToPx(), s.airTight.roundToPx(), s.airTight.roundToPx(), s.airTight.roundToPx())
        val tiles = floatArrayOf(s.foundTile.toPx(), s.foundTile.toPx(), s.foundTileSmall.toPx(), s.foundTileSmall.toPx())
        fun stripH(l: Int) = geo.height(tiles[l], u).roundToInt()
        fun titleOf(l: Int) = titles[if (l == 3) 1 else 0]
        fun left(l: Int) = head.height + headGap + titleOf(l).height + airs[l] + filmP.height + airs[l] + stockP.height
        fun right(l: Int) = flatHeadP.height + label + stripH(l) + flatFootP.height + airs[l] + footP.height
        fun fits(l: Int) = if (wide) top + max(left(l), head.height + headGap + right(l)) + bottom <= h else top + left(l) + airs[l] + right(l) + bottom <= h
        val fitting = (0..3).firstOrNull { fits(it) }
        val level = fitting ?: 3
        fit.level = level
        fit.scrolls = fitting == null
        val air = airs[level]
        val title = titleOf(level)
        val stripW = if (wide) w - x1 + g else w
        val stripP = measure(6, Constraints.fixed(stripW, stripH(level)))
        val fade = s.fade.roundToPx()
        // The pinned header's band and the foot's fade, laid only while the page scrolls.
        val pinned = top + head.height + headGap
        val leftW = if (wide) x0 + col + between / 2 else w
        val bandP = measure(9, Constraints.fixed(leftW, pinned))
        val footTop = h - bottom - footP.height
        val fadeW = if (wide) stripW else w
        val fadeP = measure(10, Constraints.fixed(fadeW, fade + (h - footTop) + air))
        val overlayP = slots[11].firstOrNull()?.measure(Constraints.fixed(w, h))
        val leftContent = left(level) - head.height - headGap
        val rightContent = right(level) - footP.height - air
        scroll.split = if (wide) (x1 - between / 2).toFloat() else Float.MAX_VALUE
        if (wide) {
            scroll.leftMost = max(0, leftContent - (h - bottom - pinned)).toFloat()
            scroll.rightMost = max(0, rightContent - (footTop - air - pinned)).toFloat()
        } else {
            scroll.leftMost = max(0, leftContent + air + rightContent - (footTop - air - pinned)).toFloat()
            scroll.rightMost = 0f
        }
        layout(w, h) {
            val dl = scroll.left.coerceAtMost(scroll.leftMost).roundToInt()
            val dr = scroll.right.coerceAtMost(scroll.rightMost).roundToInt()
            var y = pinned - dl
            title.place(x0, y)
            y += title.height + air
            filmP.place(x0, y)
            y += filmP.height + air
            stockP.place(x0, y)
            y += stockP.height + air
            var x = x0
            if (wide) {
                x = x1
                y = pinned - dr
            }
            flatHeadP.place(x, y)
            y += flatHeadP.height + label
            stripP.place(x - g, y)
            y += stripP.height
            flatFootP.place(x, y)
            val forward = if (wide) dr < scroll.rightMost else dl < scroll.leftMost
            if (fit.scrolls) {
                bandP.place(0, 0)
                if (forward) fadeP.place(if (wide) x1 - g else 0, footTop - air - fade)
            }
            head.place(x0, top)
            footP.place(if (wide) x1 + col - footW else x0, footTop)
            overlayP?.place(0, 0)
        }
    }
}
/** A short list of keys, one lit: the option the roll stands on. */
@Composable
fun <T> Choices(options: List<Pair<T, String>>, chosen: T, modifier: Modifier = Modifier, picked: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = options.firstOrNull { it.first == chosen }?.second ?: ""
    Stack(modifier) {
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
    // The picture keeps a finger's reach clear around it, so a corner on its edge is still taken whole.
    val picture = @Composable { modifier: Modifier ->
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val frame = m.frame
            if (frame == null) {
                Progress(null, Modifier.fillMaxWidth(0.5f))
            } else {
                val (bw, bh) = with(LocalDensity.current) { maxWidth.toPx() to maxHeight.toPx() }
                val margin = with(LocalDensity.current) { DS.Touch.edge.toPx() * 2 }
                val scale = min((bw - margin) / frame.width, (bh - margin) / frame.height)
                val (w, h) = frame.width * scale to frame.height * scale
                val sized = with(LocalDensity.current) { Modifier.size(w.toDp(), h.toDp()) }
                Image(frame, null, sized, contentScale = ContentScale.Fit)
                WindowFrame(m.window, Offset((bw - w) / 2, (bh - h) / 2), w, h) { m.moveWindow(it) }
            }
        }
    }
    val keys = @Composable {
        Row(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.previous_frame), Modifier.weight(1f), icon = Icons.chevronLeft) { m.showFrame(-1) }
            Button(stringResource(R.string.next_frame), Modifier.weight(1f), icon = Icons.chevronRight, iconAfter = true) { m.showFrame(1) }
        }
        Button(
            stringResource(R.string.prepare_roll),
            Modifier.fillMaxWidth().padding(DS.Touch.edge),
            kind = ButtonKind.ACCENT,
            working = m.busy,
        ) { m.prepare() }
    }
    // Step 2's head: Back to the film step, then the step's title.
    val WindowHead = @Composable {
        Column(Modifier.padding(horizontal = DS.Touch.edge).padding(top = DS.PrepareStyle.top, bottom = DS.Space.s)) {
            StepHeader(2, 2, m::backToFilm)
            Label(stringResource(R.string.window_title), Modifier.padding(top = DS.Space.s), role = TextRole.SCREEN, wrap = true)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeVertical()) {
        // On its side the frame takes the height, the words and keys a column beside it.
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            picture(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.width(DS.DialStyle.sheetSide).fillMaxHeight()) {
                WindowHead()
                Note(stringResource(R.string.window_note), Modifier.padding(horizontal = DS.Touch.edge))
                Box(Modifier.weight(1f))
                keys()
            }
        } else Column(Modifier.fillMaxSize()) {
            WindowHead()
            Note(stringResource(R.string.window_note), Modifier.padding(horizontal = DS.Touch.edge))
            picture(Modifier.weight(1f).fillMaxWidth())
            keys()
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
    var held by remember { mutableStateOf(false) }
    val paths = remember { WindowPaths() }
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
                    held = true
                },
                onDragEnd = { held = false },
                onDragCancel = { held = false },
            ) { change, by ->
                change.consume()
                moved(dragged(now, grip, by.x / w.toDouble(), by.y / h.toDouble()))
            }
        },
    ) {
        val r = now
        val (x, y, ww, hh) = listOf(r.x * w, r.y * h, r.width * w, r.height * h).map { it.toFloat() }
        // The window: the film it leaves out veiled, its border, brackets and edge bars in white.
        measuringWindow(Rect(at, Size(w, h)), Rect(Offset(at.x + x, at.y + y), Size(ww, hh)), paths, held)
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

