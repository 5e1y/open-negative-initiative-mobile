package fr.courtillon.onimobile.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.LayoutDirection
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.documentOf
import fr.courtillon.onimobile.filePathOf
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.capped
import fr.courtillon.onimobile.ds.windowWidth
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.IconButton
import fr.courtillon.onimobile.ds.TextField
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.BackKey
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
import fr.courtillon.onimobile.ds.Spinner
import fr.courtillon.onimobile.ds.ValueRow
import fr.courtillon.onimobile.ds.WindowLook
import fr.courtillon.onimobile.ds.cardLane
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.shownWorking
import fr.courtillon.onimobile.roll.PrepEnd
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Trouble
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.Normalizer
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.PrepareStep

/**
 * Prepare's two steps as one screen: upright each step whole, exchanged; on its side two panes, the film held in place
 * while only the column's words change.
 */
@Composable
fun PrepareStage(m: RollModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // An idle control's way to Prepare opens it on the flat-field's picker.
        val flat = m.prepareAt == PrepareStep.FLAT_FIELD
        if (maxWidth > maxHeight) PrepareSide(m, flatOpen = flat)
        // From a medium width the form keeps a phone's measure at the middle.
        else StepExchange(m.step, Modifier.capped(maxWidth, DS.HomeStyle.formMost)) { if (it == Step.FILM) FilmPage(m, flatOpen = flat) else WindowPage(m) }
    }
}

/** A step's content leaving one way as the next comes from the other, both fading; Back runs it the other way. */
@Composable
internal fun StepExchange(step: Step, modifier: Modifier = Modifier, content: @Composable (Step) -> Unit) {
    val shift = with(LocalDensity.current) { DS.PaneStyle.shift.roundToPx() }
    val mirrored = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    StepSlide(step, modifier, mirrored * shift, { from, to -> to.ordinal > from.ordinal }, content)
}

/** Whether the first step's sheet, the stocks, is up; `flat` asks the flat-field's picker once as the step comes. */
internal class FilmSheets(val stocks: MutableState<Boolean>, val flat: Boolean)

@Composable
private fun rememberFilmSheets(stocks: Boolean, flat: Boolean): FilmSheets {
    val s = rememberSaveable { mutableStateOf(stocks) }
    return remember { FilmSheets(s, flat) }
}

/**
 * Prepare on a phone on its side: the roll's photo on the left, alive across both steps, and the step's column on the
 * right; the stocks open their sheet over both.
 */
@Composable
internal fun PrepareSide(
    m: RollModel,
    look: WindowLook? = null,
    detailed: Boolean = false,
    stocksOpen: Boolean = false,
    flatOpen: Boolean = false,
) {
    val hand = rememberWindowHand(m)
    remember(hand) { if (detailed && m.prepEnd == PrepEnd.FAILED) m.raise(Trouble(Trouble.Kind.MEASURE, m.prepWhy, fault = true), again = true) }
    val sheets = rememberFilmSheets(stocksOpen, flatOpen)
    Box(Modifier.fillMaxSize().safeVertical()) {
        TwoPane(
            film = { PrepareFilm(hand, look) },
            column = {
                StepExchange(m.step, Modifier.fillMaxSize().cardLane()) { if (it == Step.FILM) FilmColumn(m, sheets, wide = true) else WindowColumn(hand) }
            },
        )
        // Back over the photo's top-start corner, where the editor's rail holds it, whichever step is up.
        BackKey(
            if (m.step == Step.FILM) m::leaveFilm else m::backToFilm,
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)).clearsCutout()
                .padding(start = DS.EditorStyle.railEnd, top = DS.EditorStyle.railEnd),
        )
    }
    FilmSheetsShown(m, sheets)
}

/**
 * Prepare's first step, full screen: the head, the film type, its stock and the flat-field, Continue at the foot. On a
 * phone on its side, the two panes.
 */
@Composable
fun FilmStep(m: RollModel, stocksOpen: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) PrepareSide(m, stocksOpen = stocksOpen)
        else FilmPage(m, stocksOpen)
    }
}

@Composable
private fun FilmPage(m: RollModel, stocksOpen: Boolean = false, flatOpen: Boolean = false) {
    val sheets = rememberFilmSheets(stocksOpen, flatOpen)
    val hand = rememberWindowHand(m)
    Box(Modifier.fillMaxSize().capped(windowWidth(), DS.HomeStyle.formMost).safeVertical()) { FilmColumn(m, sheets, wide = false, hand) }
    FilmSheetsShown(m, sheets)
}

/** The first step's sheet over whichever layout holds it. */
@Composable
private fun FilmSheetsShown(m: RollModel, sheets: FilmSheets) {
    StockSheet(sheets.stocks.value, m.film, m.brands, m.stock, { sheets.stocks.value = false }, choose = m::chooseStock)
}

/** The step's grey line: where it stands, then `fact`. */
@Composable
internal fun stepLine(step: Int, fact: String): String = stringResource(R.string.step_of, step, 2) + stringResource(R.string.dot_between) + fact

/**
 * Step one in one column, stacked from the top: the head (the title in Back's bar, the step under it), 24, the roll's
 * photo at its width, 24, the film type and the two value rows; Continue alone at the foot. What large type pushes past
 * the foot scrolls above it. On its side every word and control stands on the title's edge, beside Back.
 */
@Composable
private fun FilmColumn(m: RollModel, sheets: FilmSheets, wide: Boolean, hand: WindowHand? = null) {
    val beside = Modifier
    PaneColumn(foot = { Foot(m, beside, wide) { sheets.stocks.value = true } }) {
        // A colour roll prepared on the generic film has this one step: no count under the title.
        val steps = if (m.film == Film.COLOUR && !m.measuringRoll) null else stringResource(R.string.step_of, 1, 2)
        StepHead(stringResource(R.string.prepare_title), steps, if (wide) null else m::leaveFilm) { ReadOnlyChip(m.readOnly, bare = true) }
        // Upright, the roll's photo at the column's width, as tall as the room allows; large type takes it back.
        // Its height its own, right under the head: the room it leaves goes over the foot, not around the picture.
        if (hand != null) BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth().padding(top = DS.PrepareStyle.pictureTop)) {
            val tall = minOf(maxHeight, (maxWidth - DS.Touch.edge * 2) / m.frameAspect)
            if (tall >= DS.Touch.target * 2) PrepareFilm(hand, modifier = Modifier.height(tall), bare = true)
        }
        Column(beside.fillMaxWidth().padding(top = if (wide) DS.PrepareStyle.choiceTopWide else DS.PrepareStyle.choiceTop, bottom = if (wide) DS.Space.none else DS.PrepareStyle.choiceFoot)) {
            FilmChoice(m)
            Column(Modifier.clearsCutout().padding(top = if (wide) DS.PrepareStyle.rowsTopWide else DS.PrepareStyle.rowsTop)) {
                StockValue(m) { sheets.stocks.value = true }
                FlatRow(m, sheets.flat)
            }
        }
    }
}

/** The film type: its head in Body Medium `ink` (a section, above the rows' quieter labels), then the two choices. */
@Composable
private fun FilmChoice(m: RollModel) {
    val films = listOf(Film.COLOUR, Film.MONOCHROME)
    // A second switch while the first one's stocks are asked takes over: the choice never waits.
    val picked = m.asked ?: m.film
    Column(Modifier.gutters(), verticalArrangement = Arranged.headed) {
        Label(stringResource(R.string.film_type), emphasis = true)
        Tabs(listOf(stringResource(R.string.film_colour), stringResource(R.string.film_bw)), films.indexOf(picked)) { m.chooseFilm(films[it]) }
    }
}

/**
 * The stock in a value row that opens its list, its canister before its name; with none for the type, the row idle and
 * its reason under it. While a new type's stocks are asked the row waits, its spinner turning, and says no reason.
 */
@Composable
private fun StockValue(m: RollModel, open: () -> Unit) {
    val asking = m.asked != null
    // The last type's stock is not this one's: no name stands while the list is asked.
    val name = m.brands.flatMap { it.stocks }.firstOrNull { it.key == m.stock }?.name?.takeUnless { asking }
    val spinner: @Composable () -> Unit = { Spinner() }
    val can: @Composable () -> Unit = {
        CanisterArt(rememberCanister(m.stock, m.film, DS.PrepareStyle.thumb), developed = true, Modifier.size(DS.PrepareStyle.thumb))
    }
    ValueRow(
        stringResource(R.string.stock),
        name ?: stringResource(R.string.choose_stock),
        enabled = m.brands.isNotEmpty() && !asking,
        labelled = false,
        stacked = true,
        trailing = spinner.takeIf { asking },
        leading = can.takeIf { name != null },
        opened = open,
    )
    if (m.brands.isEmpty() && !asking) Reason(stringResource(R.string.no_stock_for_type))
}

/**
 * The flat-field in a value row laid as the stock's: any file on the phone, taken in the system's picker opened at the
 * roll's folder; a frame of the roll shows small before the key that takes it away. `asked` opens the picker once.
 */
@Composable
private fun FlatRow(m: RollModel, asked: Boolean) {
    // A file another app serves has no path the engine can read: said under the row, the picker offered again.
    var elsewhere by rememberSaveable { mutableStateOf(false) }
    val pick = rememberFilePick((m.flatFile?.let { File(it).parent } ?: m.folder)) { path ->
        elsewhere = path == null
        if (path != null) m.chooseFlat(path)
    }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(asked) {
        if (asked && !opened) {
            opened = true
            pick()
        }
    }
    val file = m.flatFile
    val name = file?.let { bare(File(it).name) } ?: stringResource(R.string.flat_value_none)
    val flat = m.flat
    // Read as the strip reads its frames: a frame of the roll shows itself, never a stand-in.
    if (flat != null) LaunchedEffect(flat) { m.load(flat) }
    val tile = flat?.let { m.tiles[it] }
    val trailing: (@Composable () -> Unit)? = if (file == null) null else {
        {
            if (flat != null) {
                val shape = RoundedCornerShape(DS.Corner.tile)
                // The frame as read, undimmed: a flat-field is an evenly lit frame, so it shows as one, hairline-edged.
                Box(Modifier.size(DS.PrepareStyle.thumb).clip(shape).background(DS.Colour.surface)) {
                    if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().border(DS.Stroke.hairline, DS.Colour.lit, shape))
                }
            }
            IconButton(Icons.cross, stringResource(R.string.flat_clear), size = ButtonSize.COMPACT) {
                elsewhere = false
                m.chooseFlat(null)
            }
        }
    }
    ValueRow(stringResource(R.string.flat_caption), stringResource(R.string.flat_value, name), labelled = false, stacked = true, trailing = trailing, opened = pick)
    if (elsewhere) Reason(stringResource(R.string.flat_elsewhere))
    if (m.flatUnread) Reason(stringResource(R.string.flat_unread))
}

/** A file's name without its extension: what the person named it. */
internal fun bare(name: String) = name.substringBeforeLast('.')

/** The system's picker for one file of any kind, opened at the document its input names. */
private class OpenFileAt : ActivityResultContract<Uri?, Uri?>() {
    override fun createIntent(context: Context, input: Uri?): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        .apply { input?.let { putExtra(DocumentsContract.EXTRA_INITIAL_URI, it) } }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent?.data?.takeIf { resultCode == Activity.RESULT_OK }
}

/** A file asked of the system's picker opened in `folder`: `taken` hears its path, none for one no path names. */
@Composable
private fun rememberFilePick(folder: String?, taken: (String?) -> Unit): () -> Unit {
    // A shot has no activity to answer it: the key does nothing there.
    if (LocalActivityResultRegistryOwner.current == null) return {}
    val heard by rememberUpdatedState(taken)
    val picker = rememberLauncherForActivityResult(OpenFileAt()) { uri -> if (uri != null) heard(filePathOf(uri)) }
    return { picker.launch(folder?.let(::documentOf)) }
}

/** Why the row above cannot do its usual work: one grey caption at the text's edge. */
@Composable
private fun Reason(words: String) {
    Label(words, Modifier.gutters().padding(bottom = DS.PrepareStyle.reason), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
}

/** A step's foot: its one key across the content's width, 16 above the screen's foot; on its side 8 under the rows. */
@Composable
internal fun StepFoot(modifier: Modifier = Modifier, wide: Boolean = false, key: @Composable () -> Unit) {
    val over = if (wide) DS.PrepareStyle.footOverWide else DS.PrepareStyle.footOver
    Box(modifier.fillMaxWidth().gutters().padding(top = over).footKeys(under = false)) { key() }
}

/**
 * The one key, never greyed, at work a bar along its foot: Prepare for a colour roll, laid on the generic film at once,
 * else Continue to the window. With no stock it opens the stocks instead.
 */
@Composable
private fun Foot(m: RollModel, modifier: Modifier, wide: Boolean, choose: () -> Unit) {
    val none = m.stock == null
    val generic = m.film == Film.COLOUR && !m.measuringRoll
    // A roll that cannot keep its edits is prepared knowingly.
    val next = if (m.readOnly != null) R.string.prepare_anyway else if (generic) R.string.roll_prepare_action else R.string.continue_step
    val words = stringResource(if (none) R.string.choose_stock else next)
    StepFoot(modifier, wide) {
        Button(
            words,
            Modifier.fillMaxWidth(),
            icon = if (none || generic) null else Icons.chevronRight,
            iconAfter = true,
            wide = true,
            kind = ButtonKind.ACCENT,
            working = words.takeIf { shownWorking(m.busy) },
        ) { if (none) choose() else m.filmNext() }
    }
}

/**
 * Every stock of the film type under its maker's name, each with its canister, the chosen one lifted with a check; a
 * search field over them keeps those whose maker and name hold every word typed. A pick lands, then it goes. With
 * `films`, the type's tabs lead it, a single photo's film read again from another.
 */
@Composable
internal fun StockSheet(
    open: Boolean,
    film: Film,
    brands: List<Brand>,
    chosen: String?,
    close: () -> Unit,
    films: List<Film>? = null,
    chooseFilm: (Film) -> Unit = {},
    choose: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val focus = LocalFocusManager.current
    var picked by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(open) { if (!open) query = "" }
    val words = folded(query).split(' ').filter { it.isNotEmpty() }
    // The type folded into the title, so nothing stands unexplained beside the close key.
    val type = stringResource(
        when (film) {
            Film.MONOCHROME -> R.string.film_bw_short
            Film.DIGITAL -> R.string.film_digital_short
            Film.COLOUR -> R.string.film_colour_short
        },
    )
    Sheet(open, if (films != null) stringResource(R.string.stock) else stringResource(R.string.stock) + stringResource(R.string.dot_between) + type, close) {
        if (films != null) {
            val names = films.map {
                stringResource(
                    when (it) {
                        Film.MONOCHROME -> R.string.film_bw
                        Film.DIGITAL -> R.string.film_digital
                        Film.COLOUR -> R.string.film_colour
                    },
                )
            }
            Tabs(names, films.indexOf(film), Modifier.padding(horizontal = DS.SheetStyle.rowInset).padding(bottom = DS.SheetStyle.brandBottom)) { chooseFilm(films[it]) }
        }
        TextField(
            query,
            stringResource(R.string.stock_search),
            Modifier.padding(horizontal = DS.SheetStyle.rowInset).padding(bottom = DS.SheetStyle.brandBottom),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        ) { query = it }
        val shown = brands.map { b -> b to b.stocks.filter { s -> folded(b.name + " " + s.name).let { hay -> words.all { it in hay } } } }
        if (shown.all { it.second.isEmpty() }) Label(
            stringResource(R.string.stock_none_found),
            Modifier.padding(horizontal = DS.SheetStyle.gutter, vertical = DS.SheetStyle.brandTop),
            tone = Tone.INK2, wrap = true,
        )
        for ((brand, stocks) in shown) {
            if (stocks.isEmpty()) continue
            Label(
                brand.name,
                Modifier.padding(start = DS.SheetStyle.gutter, top = DS.SheetStyle.brandTop, bottom = DS.SheetStyle.brandBottom),
                role = TextRole.CAPTION, tone = Tone.INK2, emphasis = true,
            )
            for (s in stocks) StockRow(s.name, rememberCanister(s.key, film, DS.SheetStyle.can), s.key == chosen, picked == s.key) {
                picked = s.key
                choose(s.key)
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

/** A text as a search reads it: no case, no accent. */
private fun folded(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "").lowercase()

private val MARKS = Regex("\\p{Mn}+")

/**
 * A stock's row: its canister, then its name whole as the engine gives it; chosen, lifted a step with a check that pops
 * in as it lands.
 */
@Composable
private fun StockRow(name: String, can: Canister?, chosen: Boolean, landed: Boolean, picked: () -> Unit) {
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
            horizontalArrangement = Arranged.inline,
        ) {
            CanisterArt(can, developed = true, Modifier.size(DS.SheetStyle.can))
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
