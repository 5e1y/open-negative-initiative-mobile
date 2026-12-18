package fr.courtillon.onimobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.BlockHead
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PaneColumn
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.StepHead
import fr.courtillon.onimobile.ds.StepSlide
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.ValueRow
import fr.courtillon.onimobile.ds.WindowLook
import fr.courtillon.onimobile.ds.cardLane
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.settleSize
import fr.courtillon.onimobile.ds.shownWorking
import fr.courtillon.onimobile.roll.PrepEnd
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Trouble
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.PrepareStep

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
        else StepExchange(m.step) { if (it == Step.FILM) FilmPage(m, flatOpen = flat) else WindowPage(m) }
    }
}

/** A step's content leaving one way as the next comes from the other, both fading; Back runs it the other way. */
@Composable
internal fun StepExchange(step: Step, modifier: Modifier = Modifier, content: @Composable (Step) -> Unit) {
    val shift = with(LocalDensity.current) { DS.PaneStyle.shift.roundToPx() }
    val mirrored = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    StepSlide(step, modifier, mirrored * shift, { from, to -> to.ordinal > from.ordinal }, content)
}

/** Which of the first step's sheets is up: the stocks, the flat-field, and Why? unfolded in it. */
internal class FilmSheets(val stocks: MutableState<Boolean>, val flat: MutableState<Boolean>, val why: MutableState<Boolean>)

@Composable
private fun rememberFilmSheets(stocks: Boolean, flat: Boolean, why: Boolean): FilmSheets {
    val s = rememberSaveable { mutableStateOf(stocks) }
    val f = rememberSaveable { mutableStateOf(flat || why) }
    val w = rememberSaveable { mutableStateOf(why) }
    return remember { FilmSheets(s, f, w) }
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
    whyOpen: Boolean = false,
) {
    val hand = rememberWindowHand(m)
    remember(hand) { if (detailed && m.prepEnd == PrepEnd.FAILED) m.raise(Trouble(Trouble.Kind.MEASURE, m.prepWhy, fault = true), again = true) }
    val sheets = rememberFilmSheets(stocksOpen, flatOpen, whyOpen)
    Box(Modifier.fillMaxSize().safeVertical()) {
        TwoPane(
            film = { PrepareFilm(hand, look) },
            column = {
                StepExchange(m.step, Modifier.fillMaxSize().cardLane()) { if (it == Step.FILM) FilmColumn(m, sheets, wide = true) else WindowColumn(hand) }
            },
        )
    }
    FilmSheetsShown(m, sheets)
}

/**
 * Prepare's first step, full screen: the head, the film type, its stock and the flat-field, Continue at the foot. On a
 * phone on its side, the two panes.
 */
@Composable
fun FilmStep(m: RollModel, stocksOpen: Boolean = false, flatOpen: Boolean = false, why: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) PrepareSide(m, stocksOpen = stocksOpen, flatOpen = flatOpen, whyOpen = why)
        else FilmPage(m, stocksOpen, flatOpen, why)
    }
}

@Composable
private fun FilmPage(m: RollModel, stocksOpen: Boolean = false, flatOpen: Boolean = false, whyOpen: Boolean = false) {
    val sheets = rememberFilmSheets(stocksOpen, flatOpen, whyOpen)
    val hand = rememberWindowHand(m)
    Box(Modifier.fillMaxSize().safeVertical()) { FilmColumn(m, sheets, wide = false, hand) }
    FilmSheetsShown(m, sheets)
}

/** The first step's sheets over whichever layout holds it. */
@Composable
private fun FilmSheetsShown(m: RollModel, sheets: FilmSheets) {
    StockSheet(m, sheets.stocks.value) { sheets.stocks.value = false }
    FlatSheet(m, sheets.flat.value, sheets.why) { sheets.flat.value = false }
}

/** The step's grey line: where it stands, then `fact`. */
@Composable
internal fun stepLine(step: Int, fact: String): String = stringResource(R.string.step_of, step, 2) + stringResource(R.string.dot_between) + fact

/**
 * Step one in one column: the head at the top, then, gathered by the foot within the thumb's reach, the film type and
 * the two value rows over Continue; what large type pushes past the foot scrolls above it, so no row lies under the
 * key. On its side every word and control stands on the title's edge, beside Back.
 */
@Composable
private fun FilmColumn(m: RollModel, sheets: FilmSheets, wide: Boolean, hand: WindowHand? = null) {
    val count = m.roll?.photos?.indices?.count { it != m.flat } ?: 0
    val beside = Modifier.padding(start = if (wide) DS.StepHeadStyle.besideBack else DS.Space.none)
    PaneColumn(foot = { Foot(m, beside) { sheets.stocks.value = true } }, arranged = Arrangement.SpaceBetween) {
        StepHead(
            stringResource(R.string.prepare_title),
            stepLine(1, pluralStringResource(R.plurals.photos, count, count)),
            m::leaveFilm,
            wide = wide,
        ) { ReadOnlyChip(m.readOnly, bare = true) }
        // Upright, the roll's photo and name fill the room between the head and the controls; large type takes it back.
        if (hand != null) BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if (maxHeight >= DS.Touch.target * 2) PrepareFilm(hand)
        }
        Column(beside.fillMaxWidth().padding(top = if (wide) DS.PrepareStyle.choiceTopWide else DS.PrepareStyle.choiceTop, bottom = if (wide) DS.Space.none else DS.PrepareStyle.choiceFoot)) {
            FilmChoice(m, named = !wide)
            Column(Modifier.clearsCutout().padding(top = if (wide) DS.PrepareStyle.rowsTopWide else DS.PrepareStyle.rowsTop)) {
                StockValue(m) { sheets.stocks.value = true }
                FlatRow(m) { sheets.flat.value = true }
            }
        }
    }
}

/**
 * The film type: its head in Body Medium `ink` (a section, above the rows' quieter labels), the two choices, and
 * `named`, the choice named in full under them.
 */
@Composable
private fun FilmChoice(m: RollModel, named: Boolean) {
    val films = listOf(Film.COLOUR, Film.MONOCHROME)
    // A second switch while the first one's stocks are asked takes over: the choice never waits.
    val picked = m.asked ?: m.film
    Column(Modifier.gutters(), verticalArrangement = Arranged.headed) {
        Label(stringResource(R.string.film_type), emphasis = true)
        Tabs(listOf(stringResource(R.string.film_colour), stringResource(R.string.film_bw)), films.indexOf(picked)) { m.chooseFilm(films[it]) }
        if (named) Label(
            stringResource(if (picked == Film.MONOCHROME) R.string.film_bw_full else R.string.film_colour_full),
            role = TextRole.CAPTION,
            tone = Tone.INK2,
            wrap = true,
        )
    }
}

/** The stock in a value row that opens its list; with none for the type, the row idle and its reason under it. */
@Composable
private fun StockValue(m: RollModel, open: () -> Unit) {
    val name = m.brands.flatMap { it.stocks }.firstOrNull { it.key == m.stock }?.name
    ValueRow(stringResource(R.string.stock), name ?: stringResource(R.string.choose_stock), enabled = m.brands.isNotEmpty(), stacked = true, opened = open)
    if (m.brands.isEmpty()) Reason(stringResource(R.string.no_stock_for_type))
}

/**
 * The flat-field in a value row laid as the stock's: its name over the file taken or none, its photo small before the
 * chevron; a file unread says so under it.
 */
@Composable
private fun FlatRow(m: RollModel, open: () -> Unit) {
    val flat = m.flat
    val name = flat?.let { m.roll?.photos?.getOrNull(it) }?.let { bare(it) } ?: stringResource(R.string.flat_none_value)
    val tile = flat?.let { m.tiles[it] }
    ValueRow(stringResource(R.string.flat_caption), name, stacked = true, trailing = {
        Box(Modifier.size(DS.PrepareStyle.thumb).clip(RoundedCornerShape(DS.Corner.tile)).background(DS.Colour.control)) {
            if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }, opened = open)
    if (m.flatUnread) Reason(stringResource(R.string.flat_unread))
}

/** Why the row above cannot do its usual work: one grey caption at the text's edge. */
@Composable
private fun Reason(words: String) {
    Label(words, Modifier.gutters().padding(bottom = DS.PrepareStyle.reason), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
}

/** A step's foot: its one key across the content's width, 16 above the screen's foot. */
@Composable
internal fun StepFoot(modifier: Modifier = Modifier, key: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().gutters().footKeys(under = true)) { key() }
}

/** The one key: Continue, never greyed, at work a bar along its foot. With no stock it opens the stocks instead. */
@Composable
private fun Foot(m: RollModel, modifier: Modifier, choose: () -> Unit) {
    val none = m.stock == null
    // A roll that cannot keep its edits is prepared knowingly.
    val next = if (m.readOnly != null) R.string.prepare_anyway else R.string.continue_step
    val words = stringResource(if (none) R.string.choose_stock else next)
    StepFoot(modifier) {
        Button(
            words,
            Modifier.fillMaxWidth(),
            icon = if (none) null else Icons.chevronRight,
            iconAfter = true,
            wide = true,
            kind = ButtonKind.ACCENT,
            working = words.takeIf { shownWorking(m.busy) },
        ) { if (none) choose() else m.toWindow() }
    }
}

/**
 * The flat-field's choice in a sheet: the roll's photos and None in a strip, the one taken ringed, a line on what it
 * means, and Why? unfolding the plain words under it.
 */
@Composable
private fun FlatSheet(m: RollModel, open: Boolean, why: MutableState<Boolean>, close: () -> Unit) {
    val unfold = remember { motionShare(1f) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (m.flat ?: -1) + 1)
    val peeking = remember { Peeking() }
    Sheet(open, stringResource(R.string.flat_caption), close) {
        FlatStrip(m, unfold, list, peeking, DS.SheetStyle.gutter, Modifier.fillMaxWidth().ownHeight(unfold))
        FlatLine(m, unfold, Modifier.padding(horizontal = DS.SheetStyle.gutter))
        BlockHead(stringResource(R.string.flat_why), why.value, Modifier.padding(top = DS.PrepareStyle.rows), fill = DS.Colour.control) { why.value = !why.value }
        Appear(why.value, Modifier.settleSize()) { FlatWhy(m, Modifier.padding(horizontal = DS.SheetStyle.gutter)) }
        Spacer(Modifier.height(DS.Space.m))
    }
    if (open) PeekLayer(m, peeking)
}

/** Every stock of the film type under its maker's name, the chosen one lifted with a check; a pick lands, then it goes. */
@Composable
private fun StockSheet(m: RollModel, open: Boolean, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    var picked by remember { mutableStateOf<String?>(null) }
    val type = stringResource(if (m.film == Film.MONOCHROME) R.string.film_bw_full else R.string.film_colour_full)
    Sheet(open, stringResource(R.string.stock), close, trailing = {
        Label(type, role = TextRole.CAPTION, tone = Tone.INK2)
    }) {
        for (brand in m.brands) {
            Label(
                brand.name,
                Modifier.padding(start = DS.SheetStyle.gutter, top = DS.SheetStyle.brandTop, bottom = DS.SheetStyle.brandBottom),
                role = TextRole.CAPTION, tone = Tone.INK2,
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
                .background(if (chosen) DS.Colour.control else Color.Transparent, RoundedCornerShape(DS.Corner.inner(DS.Corner.sheet, DS.SheetStyle.rowInset)))
                .clickable(onClick = picked)
                .padding(horizontal = DS.SheetStyle.gutter - DS.SheetStyle.rowInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(
                name, Modifier.weight(1f), role = TextRole.BODY, tone = if (chosen) Tone.INK else Tone.INK2,
                emphasis = chosen,
            )
            if (chosen) Icon(Icons.check, Modifier.size(DS.SheetStyle.check).graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }, DS.Colour.ink)
        }
    }
}
