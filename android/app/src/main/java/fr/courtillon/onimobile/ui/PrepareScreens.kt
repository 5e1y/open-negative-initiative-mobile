package fr.courtillon.onimobile.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.documentOf
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.BackKey
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FilmStepStyle
import fr.courtillon.onimobile.ds.IconButton
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PocketStudioStyle
import fr.courtillon.onimobile.ds.SeekHead
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.WindowLook
import fr.courtillon.onimobile.ds.capped
import fr.courtillon.onimobile.ds.cardLane
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.shownWorking
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.ds.windowWidth
import fr.courtillon.onimobile.filePathOf
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.PrepEnd
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Trouble
import fr.courtillon.onimobile.roll.kindName
import fr.courtillon.onimobile.roll.shelves
import fr.courtillon.onimobile.roll.shortName
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.PrepareStep

/**
 * Prepare's two steps as one screen: the roll's pocket, then for a film that is measured the window on its first photo,
 * which climbs out of the pocket to its place under it, and goes back in the same way.
 */
@Composable
fun PrepareStage(m: RollModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // An idle control's way to Prepare opens it on the flat-field's picker.
        PrepareSteps(m, wide = maxWidth > maxHeight, flatOpen = m.prepareAt == PrepareStep.FLAT_FIELD)
    }
}

/** The two steps, one `leap` between them: 0 on the pocket, 1 on the window. */
@Composable
private fun PrepareSteps(m: RollModel, wide: Boolean, flatOpen: Boolean) {
    val s = FilmStepStyle
    val reduced = reducedMotion()
    // The step it was last on, drawn while another screen takes its place.
    var window by remember { mutableStateOf(m.step == Step.WINDOW) }
    if (m.step == Step.FILM || m.step == Step.WINDOW) window = m.step == Step.WINDOW
    val leap = remember { motionShare(if (window) 1f else 0f) }
    LaunchedEffect(window) {
        val to = if (window) 1f else 0f
        leap.easeTo(to, (s.leap * 1000 * abs(to - leap.value)).toInt(), reduced, Curve.LINEAR)
    }
    val onFilm by remember { derivedStateOf { leap.value < 1f } }
    val onWindow by remember { derivedStateOf { leap.value > 0f } }
    var frame by remember { mutableStateOf(Rect.Zero) }
    val scene = rememberFilmScene(m)
    val arrival = LocalArrival.current
    val path = m.folder
    // From the window the pocket comes up from under the screen, where it went.
    val measure = {
        scene.face?.let { if (path != null) arrival?.begin(path, it(), scene.under, fromHome = false) }
        m.prepare()
    }
    val seconds = { if (reduced) 0f else leap.value * s.leap }
    Box(Modifier.fillMaxSize()) {
        if (onFilm || !window) Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (reduced) 1f - leap.value else 1f }) {
            FilmPage(m, wide, scene, flatOpen = flatOpen, leap = seconds) { frame }
        }
        if (onWindow || window) Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (reduced) leap.value else span(seconds(), s.windowFrom, s.windowBy) }) {
            if (wide) PrepareSide(m, laid = { frame = it }, commit = measure)
            else Box(Modifier.capped(windowWidth(), DS.HomeStyle.formMost)) { WindowPage(m, laid = { frame = it }, commit = measure) }
        }
        // Between the two no key is where it is seen.
        if (onFilm && onWindow) Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
    }
}

/** The measuring window on a phone on its side: the roll's photo on the left, its words and its key in the column. */
@Composable
internal fun PrepareSide(m: RollModel, look: WindowLook? = null, detailed: Boolean = false, laid: (Rect) -> Unit = {}, commit: () -> Unit = m::prepare) {
    val hand = rememberWindowHand(m)
    remember(hand) { if (detailed && m.prepEnd == PrepEnd.FAILED) m.raise(Trouble(Trouble.Kind.MEASURE, m.prepWhy, fault = true), again = true) }
    Box(Modifier.fillMaxSize().safeVertical()) {
        TwoPane(
            film = { WindowStage(hand, look, Modifier.fillMaxSize(), laid) },
            column = { WindowColumn(hand, Modifier.cardLane(), commit) },
        )
        // Back over the photo's top-start corner, where the editor's rail holds it.
        BackKey(
            m::backToFilm,
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)).clearsCutout()
                .padding(start = DS.EditorStyle.railEnd, top = DS.EditorStyle.railEnd),
        )
    }
}

/** Prepare's first step alone, `stocksOpen` with every stock over it. */
@Composable
fun FilmStep(m: RollModel, stocksOpen: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        FilmPage(m, maxWidth > maxHeight, rememberFilmScene(m, stocksOpen), stocksOpen)
    }
}

/**
 * The open roll's pocket as this visit finds it: raw until a film was chosen for it, brought from its place on Home, or
 * risen from under the screen with its photos falling in when the roll was just picked in the system's folders.
 */
@Composable
private fun rememberFilmScene(m: RollModel, drawn: Boolean = false): FilmScene {
    val still = reducedMotion() || LocalInspectionMode.current
    val path = m.folder
    val facts = pileFacts(m, path)
    val perch = LocalPerches.current.at[path]
    // A roll comes in once, never again as the phone turns; one parted since holds other photos, and comes in with them.
    var come by rememberSaveable(path, m.roll?.photos?.size) { mutableStateOf(false) }
    LaunchedEffect(path, m.roll?.photos?.size) { come = true }
    return remember(m.prep) {
        val from = m.filmFrom.takeIf { !still && !come && m.step == Step.FILM }
        FilmScene(
            filmCan(m, m.stock, m.film).takeIf { still || facts?.stock != null },
            Landing(m.pile().size).takeIf { from == From.KEY },
            perch.takeIf { from == From.HERO || from == From.CARD },
            drawn,
        )
    }
}

/** Stock `key` of film type `film`, by its names; none for a key no file defines. */
private fun filmCan(m: RollModel, key: String?, film: Film): FilmCan? =
    m.stocksOf(film).firstNotNullOfOrNull { b -> b.stocks.firstOrNull { it.key == key }?.let { FilmCan(it.key, film, shortName(b.name, it.name), it.name) } }

/** The step on the open roll: its pocket, every film in its maker's drawer, the flat-field and its keys. */
@Composable
private fun FilmPage(m: RollModel, wide: Boolean, scene: FilmScene, stocksOpen: Boolean = false, flatOpen: Boolean = false, leap: () -> Float = { 0f }, frame: () -> Rect = { Rect.Zero }) {
    val still = reducedMotion() || LocalInspectionMode.current
    // The roll as last seen here, drawn while the step leaves.
    val last = remember { arrayOfNulls<FilmRoll>(1) }
    val path = m.folder
    if (path != null && (m.step == Step.FILM || m.step == Step.WINDOW || last[0] == null)) last[0] = filmRoll(m, path)
    val roll = last[0] ?: return
    // The films' drawers: open, the type and the words they are read by; one picked in them is on its way to the pocket.
    var drawn by rememberSaveable { mutableStateOf(stocksOpen) }
    val before = remember(drawn) { roll.chosen }
    var film by rememberSaveable { mutableStateOf(m.film) }
    var query by rememberSaveable { mutableStateOf("") }
    var seeking by rememberSaveable { mutableStateOf(false) }
    val quiet = {
        query = ""
        seeking = false
    }
    val open = {
        film = m.film
        quiet()
        drawn = true
    }
    val shut = { drawn = false }
    val pick = { can: FilmCan -> if (can == roll.chosen) shut() else m.chooseStock(can.key, can.film) }
    val drawers = remember(film, query, drawn) {
        val brands = m.stocksOf(film)
        val whose = brands.flatMap { b -> b.stocks.map { it.key to b.name } }.toMap()
        shelves(brands, m.recentStocks(film), query).map { d -> FilmDrawer(d.brand, d.stocks.map { FilmCan(it.key, film, shortName(d.brand ?: whose[it.key].orEmpty(), it.name), it.name) }) }
    }
    // A key pressed while the photos still fall waits for the last of them.
    var pressed by remember { mutableStateOf(false) }
    val arrival = LocalArrival.current
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        scene.landing?.let { l -> snapshotFlow { l.over }.first { it } }
        // The scans still looked at come first: a pocket never leaves for a roll whose photos are about to be parted.
        m.splits.sought()
        if (m.splits.open != null) {
            pressed = false
            return@LaunchedEffect
        }
        // The pocket that leaves wears its film: drawn once so before it goes.
        if (scene.worn != roll.chosen) scene.dress(roll.chosen)
        repeat(2) { withFrameNanos {} }
        if (!measured(m)) scene.face?.let { arrival?.begin(roll.path, it(), scene.place, fromHome = false) }
        m.filmNext()
        pressed = false
    }
    val flat = rememberFlatPick(m, flatOpen)
    val focus = LocalFocusManager.current
    FilmBody(
        roll, scene, drawn, roll.chosen != before, wide, still,
        back = { if (seeking) quiet() else if (drawn) shut() else m.leaveFilm() },
        open = open, shut = shut,
        worn = { if (roll.chosen != before) shut() },
        leap = leap, frame = frame,
        drawers = { came -> FilmDrawers(drawers, film, roll.chosen, query.isNotBlank(), came, { key, at -> scene.cans[key] = at }, pick = pick) },
        seek = {
            SeekHead(
                stringResource(R.string.stock_search), seeking, query, seek = { seeking = true },
                // One film left is the one meant: the keyboard's key takes it.
                done = { drawers.flatMap { it.films }.singleOrNull()?.let { pick(it) } ?: focus.clearFocus() },
                edited = { query = it },
            ) {
                val films = listOf(Film.COLOUR, Film.MONOCHROME)
                Tabs(films.map { stringResource(kindName(it)) }, films.indexOf(film), Modifier.weight(1f)) { film = films[it] }
            }
        },
        end = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ReadOnlyChip(m.readOnly, bare = true)
                if (m.parted) TextKey(stringResource(R.string.split_key), clicked = m::partAgain)
                FlatKey(m, flat)
            }
        },
        reason = {
            Column {
                if (flat.elsewhere) Reason(stringResource(R.string.flat_elsewhere))
                if (m.flatUnread) Reason(stringResource(R.string.flat_unread))
            }
        },
        foot = {
            StepFoot(wide = wide) {
                Row(horizontalArrangement = Arranged.keys) {
                    if (m.stock != null) Button(stringResource(R.string.film_change), help = stringResource(R.string.choose_stock), clicked = open)
                    Box(Modifier.weight(1f)) { FilmCommit(m) { if (m.stock == null) open() else pressed = true } }
                }
            }
        },
    )
    if (LocalOnBackPressedDispatcherOwner.current != null) BackHandler(drawn) { if (seeking) quiet() else shut() }
}

/** Roll `path` as the step draws it: its negatives as their files' previews are read, else as Home last kept them. */
@Composable
private fun filmRoll(m: RollModel, path: String): FilmRoll {
    val kept = pileShown(m, path, cover(m, path, with(LocalDensity.current) { PocketStudioStyle.most.roundToPx() } / 2), pileFacts(m, path)).prints
    val prints = m.pile().mapIndexed { k, i -> m.previewOf(i)?.let { PilePrint.Photo(it, negative = true) } ?: kept.getOrNull(k) ?: PilePrint.Blank }
    return FilmRoll(path, barePocket(m, path), prints, filmCan(m, m.stock, m.film))
}

/** Whether the roll's film is measured before it is laid: a black and white one. */
private fun measured(m: RollModel): Boolean = m.film != Film.COLOUR

/** The flat-field's picker, and whether the last file picked has no path the engine can read. */
private class FlatPick(val pick: () -> Unit, elsewhere: MutableState<Boolean>) {
    var elsewhere by elsewhere
}

/** Any file on the phone, taken in the system's picker opened at the roll's folder; `asked` opens it once. */
@Composable
private fun rememberFlatPick(m: RollModel, asked: Boolean): FlatPick {
    val elsewhere = rememberSaveable { mutableStateOf(false) }
    val pick = rememberFilePick((m.flatFile?.let { File(it).parent } ?: m.folder)) { path ->
        elsewhere.value = path == null
        if (path != null) m.chooseFlat(path)
    }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(asked) {
        if (asked && !opened) {
            opened = true
            pick()
        }
    }
    return FlatPick(pick, elsewhere)
}

/** The flat-field in one word that opens its picker; one chosen, a frame of the roll, the word and the key that takes it away share one capsule, so its × never passes for the screen's. */
@Composable
private fun FlatKey(m: RollModel, flat: FlatPick) {
    val s = FilmStepStyle
    val at = m.flat
    // Read as the strip reads its frames: a frame of the roll shows itself, never a stand-in.
    if (at != null) LaunchedEffect(at) { m.load(at) }
    val name = m.flatFile?.let { bare(File(it).name) } ?: stringResource(R.string.flat_value_none)
    val said = stringResource(R.string.flat_value, name)
    val chosen = m.flatFile != null
    Row(
        if (!chosen) Modifier else Modifier.padding(end = DS.StepHeadStyle.keyEdge - DS.StepHeadStyle.textEdge).height(DS.StepHeadStyle.disc).veil(DS.StepHeadStyle.disc / 2).padding(start = s.flatPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (at != null) {
            val shape = RoundedCornerShape(DS.Corner.tile)
            // The frame as read, undimmed: a flat-field is an evenly lit frame, so it shows as one, hairline-edged.
            Box(Modifier.size(s.flatWide, s.flatTall).clip(shape).background(DS.Colour.surface)) {
                m.tiles[at]?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                Box(Modifier.fillMaxSize().border(DS.Stroke.hairline, DS.Colour.lit, shape))
            }
        }
        TextKey(stringResource(R.string.flat_key), Modifier.semantics { contentDescription = said }, clicked = flat.pick)
        if (chosen) IconButton(Icons.cross, stringResource(R.string.flat_clear), size = ButtonSize.COMPACT) {
            flat.elsewhere = false
            m.chooseFlat(null)
        }
    }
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

/** Why the flat-field cannot do its work: one grey caption under the head. */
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
private fun FilmCommit(m: RollModel, press: () -> Unit) {
    val none = m.stock == null
    val generic = !measured(m)
    // A roll that cannot keep its edits is prepared knowingly.
    val next = if (m.readOnly != null) R.string.prepare_anyway else if (generic) R.string.roll_prepare_action else R.string.continue_step
    val words = stringResource(if (none) R.string.choose_stock else next)
    Button(
        words,
        Modifier.fillMaxWidth(),
        icon = if (none || generic) null else Icons.chevronRight,
        iconAfter = true,
        wide = true,
        kind = ButtonKind.ACCENT,
        working = words.takeIf { shownWorking(m.busy) },
        clicked = press,
    )
}
