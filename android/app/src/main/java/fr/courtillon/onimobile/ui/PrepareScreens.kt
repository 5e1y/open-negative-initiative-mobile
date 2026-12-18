package fr.courtillon.onimobile.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import fr.courtillon.onimobile.ds.GiveWay
import fr.courtillon.onimobile.ds.StepSlide
import fr.courtillon.onimobile.ds.shownWorking
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.PaneColumn
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.WindowLook
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.roll.Step
import uniffi.oni_mobile_ffi.PrepareStep
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FlatDiagramStyle
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.StepHeader
import fr.courtillon.onimobile.roll.PrepEnd
import fr.courtillon.onimobile.roll.Trouble
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ValueRow
import fr.courtillon.onimobile.ds.WarningBand
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Film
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

private val unfoldSaver = Saver<Unfold, Float>({ it.value }, { motionShare(it) })

/**
 * Prepare's two steps as one screen: upright each step whole, exchanged; on its side two panes, the film held in place
 * while only the column's words change.
 */
@Composable
fun PrepareStage(m: RollModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // An idle control's way to Prepare opens it on the flat-field.
        val flat = m.prepareAt == PrepareStep.FLAT_FIELD
        if (maxWidth > maxHeight) PrepareSide(m, flatOpen = flat)
        else StepExchange(m.step) { if (it == Step.FILM) FilmPage(m, unfolded = if (flat) 1f else null) else WindowPage(m) }
    }
}

/** A step's content leaving one way as the next comes from the other, both fading; Back runs it the other way. */
@Composable
internal fun StepExchange(step: Step, modifier: Modifier = Modifier, content: @Composable (Step) -> Unit) {
    val shift = with(LocalDensity.current) { DS.PaneStyle.shift.roundToPx() }
    val mirrored = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    StepSlide(step, modifier, mirrored * shift, { from, to -> to.ordinal > from.ordinal }, content)
}

/**
 * Prepare on a phone on its side: the roll's photo on the left, alive across both steps, and the step's column on the
 * right; the stock and the flat-field each open their sheet over both.
 */
@Composable
internal fun PrepareSide(
    m: RollModel,
    look: WindowLook? = null,
    detailed: Boolean = false,
    stocksOpen: Boolean = false,
    flatOpen: Boolean = false,
    unfolded: Float? = null,
    whyOpen: Boolean = false,
) {
    val hand = rememberWindowHand(m)
    remember(hand) { if (detailed && m.prepEnd == PrepEnd.FAILED) m.raise(Trouble(Trouble.Kind.OTHER, m.prepWhy, fault = true), again = true) }
    var stocks by rememberSaveable { mutableStateOf(stocksOpen) }
    var flats by rememberSaveable { mutableStateOf(flatOpen) }
    val unfold = rememberSaveable(saver = unfoldSaver) { motionShare(unfolded ?: if (m.flat == null) 1f else 0f) }
    val peeking = remember { Peeking() }
    Box(Modifier.fillMaxSize().safeVertical()) {
        TwoPane(
            film = { PrepareFilm(hand, look) },
            column = {
                StepExchange(m.step) { if (it == Step.FILM) FilmColumn(m, { stocks = true }, { flats = true }) else WindowColumn(hand) }
            },
        )
    }
    StockSheet(m, stocks) { stocks = false }
    var why by rememberSaveable { mutableStateOf(whyOpen) }
    FlatSheet(m, flats, unfold, peeking, { why = true }) { flats = false }
    PeekLayer(m, peeking)
    if (why) FlatWhySheet(m) { why = false }
}

/**
 * Step one's column: Back and the step, the title, then the film type, its stock and the flat-field each in a row,
 * Continue at the foot; the rows scroll only when large words leave them no room.
 */
@Composable
private fun FilmColumn(m: RollModel, openStocks: () -> Unit, openFlat: () -> Unit) {
    val films = listOf(Film.COLOUR, Film.MONOCHROME)
    val names = listOf(stringResource(R.string.colour_negative), stringResource(R.string.bw_negative))
    PaneColumn(
        head = {
            // A bar: the column's height goes to the film type, the stock and the flat-field, all three in view.
            StepHeader(1, 2, m::leaveFilm, Modifier.gutters().padding(bottom = DS.PaneStyle.titleBottom), title = stringResource(R.string.prepare_title)) {
                ReadOnlyChip(m.readOnly, bare = true)
            }
        },
        foot = {
            Box(Modifier.fillMaxWidth().gutters().footKeys(under = true), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.widthIn(max = DS.PaneStyle.keyMax)) { Foot(m, openStocks) }
            }
        },
    ) {
        Stack(Modifier.gutters()) {
            Field(stringResource(R.string.film_type)) {
                Tabs(names, films.indexOf(m.asked ?: m.film)) { m.chooseFilm(films[it]) }
            }
            StockField(m, openStocks)
            FlatField(m, openFlat)
        }
    }
}

/** The flat-field in the stock's row style: the file taken, or none, its photo small at the row's end. */
@Composable
private fun FlatField(m: RollModel, open: () -> Unit) {
    val title = stringResource(R.string.flat_caption)
    val flat = m.flat
    val name = flat?.let { m.roll?.photos?.getOrNull(it) }?.let { bare(it) } ?: stringResource(R.string.flat_none_tile)
    val tile = flat?.let { m.tiles[it] }
    Field(title) {
        ValueRow(title, name, trailing = tile?.let {
            {
                Image(
                    it, null,
                    Modifier.size(DS.PaneStyle.thumb).clip(RoundedCornerShape(DS.Corner.tile)).background(DS.FlatStyle.well),
                    contentScale = ContentScale.Crop,
                )
            }
        }, opened = open)
    }
}

/** The flat-field's choice in a sheet over both panes: what ONI found, unfolding into the roll's strip. */
@Composable
private fun FlatSheet(m: RollModel, open: Boolean, unfold: Unfold, peeking: Peeking, why: () -> Unit, close: () -> Unit) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (m.flat ?: -1) + 1)
    Sheet(open, stringResource(R.string.flat_caption), close) {
        FlatStrip(m, unfold, list, peeking, DS.SheetStyle.gutter, Modifier.fillMaxWidth().ownHeight(unfold))
        FlatLine(m, unfold, Modifier.padding(horizontal = DS.SheetStyle.gutter))
        Box(Modifier.padding(start = DS.SheetStyle.gutter, end = DS.SheetStyle.gutter, top = FlatDiagramStyle.noteAbove)) { FlatNote(m, wide = true, why) }
        Spacer(Modifier.height(DS.Space.m))
    }
}

/**
 * Prepare's first step, full screen, in the desktop's order: the film type, its stock, then the roll's flat-field, on
 * one page that fits the window by measuring it; Back is the header's chevron, Continue the one key at its foot. On a
 * phone on its side, the two panes.
 */
@Composable
fun FilmStep(m: RollModel, stocksOpen: Boolean = false, unfolded: Float? = null, fit: PageFit = remember { PageFit() }, why: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) PrepareSide(m, stocksOpen = stocksOpen, flatOpen = unfolded != null, unfolded = unfolded, whyOpen = why)
        else FilmPage(m, stocksOpen, unfolded, fit, why)
    }
}

@Composable
private fun FilmPage(m: RollModel, stocksOpen: Boolean = false, unfolded: Float? = null, fit: PageFit = remember { PageFit() }, whyOpen: Boolean = false) {
    val roll = m.roll ?: return
    var stocks by rememberSaveable { mutableStateOf(stocksOpen) }
    val unfold = rememberSaveable(saver = unfoldSaver) { motionShare(unfolded ?: if (m.flat == null) 1f else 0f) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (m.flat ?: -1) + 1)
    val peeking = remember { Peeking() }
    var why by rememberSaveable { mutableStateOf(whyOpen) }
    val films = listOf(Film.COLOUR, Film.MONOCHROME)
    val names = listOf(stringResource(R.string.colour_negative), stringResource(R.string.bw_negative))
    Box(Modifier.fillMaxSize()) {
        PreparePage(
            header = { StepHeader(1, 2, m::leaveFilm) { ReadOnlyChip(m.readOnly, bare = true) } },
            title = { role ->
                // The title leads, the roll under it where the window step keeps its note: both steps read alike.
                Column {
                    Label(stringResource(R.string.prepare_title), role = role, wrap = true)
                    Row(Modifier.padding(top = DS.WindowStyle.noteTop)) {
                        Label(roll.name, Modifier.weight(1f, fill = false), role = TextRole.BODY, tone = Tone.SECONDARY)
                        Label(
                            stringResource(R.string.dot_between) + pluralStringResource(R.plurals.photos, roll.photos.size, roll.photos.size),
                            role = TextRole.BODY, tone = Tone.SECONDARY,
                        )
                    }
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
            flatNote = { Box(Modifier.padding(top = FlatDiagramStyle.noteAbove)) { FlatNote(m, wide = false) { why = true } } },
            foot = { Foot(m) { stocks = true } },
            overlay = { PeekLayer(m, peeking) },
            unfold = { unfold.value },
            fit = fit,
        )
        StockSheet(m, stocks) { stocks = false }
        if (why) FlatWhySheet(m) { why = false }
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
            GiveWay(m.prep.choice.fromMemory) {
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
        // A roll that cannot keep its edits is prepared knowingly.
        val next = if (m.readOnly != null) R.string.prepare_anyway else R.string.continue_step
        val words = stringResource(if (none) R.string.choose_stock else next)
        Button(
            words,
            Modifier.fillMaxWidth(),
            icon = if (none) null else Icons.chevronRight,
            iconAfter = true,
            kind = ButtonKind.ACCENT,
            working = words.takeIf { shownWorking(m.busy) },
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
    val pop = remember { motionShare(1f) }
    LaunchedEffect(chosen, landed) {
        if (chosen && landed) {
            pop.snapTo(DS.SheetStyle.popFrom)
            pop.popTo(1f)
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
                emphasis = chosen,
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
    flatNote: @Composable () -> Unit = {},
) {
    val insets = WindowInsets.safeDrawing
    val scroll = remember { PageScroll() }
    val scrolling = rememberScrollableState { scroll.consume(it) }
    val ground = DS.Colour.ground
    Layout(
        contents = listOf(
            header, { title(TextRole.Z_SCREEN) }, { title(TextRole.Z_SCREEN) }, film, stock, flatHead, strip, flatFoot, foot,
            { Box(Modifier.fillMaxSize().background(ground)) },
            { Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 1f to ground))) },
            overlay,
            flatNote,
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
        // The flat-field's note, given up last of all: the tightest page leaves it to the Why sheet.
        val noteP = slots[12].firstOrNull()?.measure(loose)
        fun note(l: Int) = if (l < 3) noteP?.height ?: 0 else 0
        val footW = if (wide) min(col, s.pillMax.roundToPx()) else col
        val footP = measure(8, Constraints(minWidth = footW, maxWidth = footW))
        val geo = FlatGeometry(this)
        val u = unfold()
        val headGap = s.headGap.roundToPx()
        val label = s.label.roundToPx()
        // The room given back, step by step: air, then the found photo, then the title's size.
        val airs = intArrayOf(s.air.roundToPx(), s.airTight.roundToPx(), s.airTight.roundToPx(), s.airTight.roundToPx())
        val tiles = floatArrayOf(s.foundTile.toPx(), s.foundTile.toPx(), s.foundTileSmall.toPx(), s.foundTileSmall.toPx())
        fun stripH(l: Int) = geo.height(tiles[l], u).roundToInt()
        fun titleOf(l: Int) = titles[if (l == 3) 1 else 0]
        fun left(l: Int) = head.height + headGap + titleOf(l).height + airs[l] + filmP.height + airs[l] + stockP.height
        fun right(l: Int) = flatHeadP.height + label + stripH(l) + flatFootP.height + note(l) + airs[l] + footP.height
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
            if (level < 3) noteP?.place(x, y + flatFootP.height)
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
