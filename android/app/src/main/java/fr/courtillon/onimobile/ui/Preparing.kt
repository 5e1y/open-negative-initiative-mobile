package fr.courtillon.onimobile.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.PreparingStyle
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.Spinner
import fr.courtillon.onimobile.ds.StepWords
import fr.courtillon.onimobile.ds.filled
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.swept
import fr.courtillon.onimobile.ds.turned
import fr.courtillon.onimobile.roll.Band
import fr.courtillon.onimobile.roll.Estimate
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.RunClock
import fr.courtillon.onimobile.roll.Said
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.readyText
import uniffi.oni_mobile_ffi.Act
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * The roll being prepared, on the grid it will be opened on: each negative leaves its pocket for its place as it is read,
 * then turns positive there, one after the other, and the grid is left to the hand. What is done is said in words under
 * the roll's name. A stop is asked first, the question already up when `asked`; `at` holds the turning that many seconds in.
 */
@Composable
fun PreparingStep(m: RollModel, asked: Boolean = false, at: Float? = null) {
    val finale = m.finale
    val reduced = reducedMotion()
    val arrival = LocalArrival.current
    val roll = m.roll
    val frames = remember(roll?.photos?.size, m.flat) { roll?.photos?.indices?.filter { it != m.flat }.orEmpty() }
    val state = rememberLazyGridState()
    val seen = { state.layoutInfo.visibleItemsInfo.mapNotNull { frames.getOrNull(it.index) } }
    val turning = remember { Converting(reduced) }
    // Bumped each frame: whatever turns reads it as it is drawn.
    var frame by remember { mutableIntStateOf(0) }
    val share: (Int) -> Float = { i -> frame.let { turning.share(i) } }
    LaunchedEffect(m) {
        snapshotFlow { m.finale != null && state.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        if (at != null) {
            turning.laid(at, seen())
            frame++
            return@LaunchedEffect
        }
        var was = withFrameNanos { it }
        while (!turning.over || arrival?.active == true) {
            val now = withFrameNanos { it }
            val laid = { i: Int -> arrival?.shows(frames.indexOf(i)) ?: true }
            turning.step((now - was) / NANOS, seen(), laid) { i -> m.tiles[i] != null || i in m.failed }
            was = now
            frame++
        }
        m.handOver()
    }
    // The tiles in sight are asked first, as the grid's own are.
    LaunchedEffect(state, frames, finale) {
        if (finale == null || frames.isEmpty()) return@LaunchedEffect
        snapshotFlow { seen().let { it.firstOrNull() to it.lastOrNull() } }.collect { (a, b) -> if (a != null && b != null) m.want(a, a..b) }
    }
    PocketFromBelow(m)
    DisposableEffect(m) { onDispose { m.preparingGone() } }

    val total = finale?.total ?: m.progress?.total?.toInt()?.takeIf { it > 0 } ?: frames.size
    val done = max(m.measured.size, m.progress?.done?.toInt() ?: 0).coerceAtMost(total)
    // Every photo measured, the roll still being written: nothing left to stop.
    val finishing = finale == null && total > 0 && done >= total
    // A Prepare can run for minutes and a stop discards it: Stop asks first, the notification's too.
    var stopping by remember { mutableStateOf(asked) }
    LaunchedEffect(m.askingStop) {
        if (m.askingStop) {
            stopping = true
            m.askingStop = false
        }
    }
    LaunchedEffect(finale, m.step) { if (finale != null || m.step != Step.PREPARING) stopping = false }
    val readyBy by m.readyBy.collectAsState()
    val context = LocalContext.current
    val wall = LocalWall.current
    val time = remember(readyBy, context, m.measured.size) { prepTime(context, readyBy, m.measured.size, wall()) }
    // The run outlives this screen: Back goes Home with it running on, Stop alone ends it; once ready, Back opens the roll.
    val back = { if (m.finale != null) m.handOver() else m.leavePrepare() }
    BackHandler(m.step == Step.PREPARING) { back() }

    val turned = remember { derivedStateOf { frame.let { turning.turned(seen()) } } }
    val over by remember { derivedStateOf { turned.value >= 1f } }
    val measuring = m.prepRunning && !finishing
    val converting = finale != null || !m.prepRunning && m.measured.isEmpty()
    val line: (@Composable () -> Unit)? = if (converting && over) null else { { RunLine(m, done, total, measuring, turned.takeIf { converting }) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val home = min(maxWidth - gutter() * 2, PileStyle.mostCell)
        // Its pocket in the bar, where the grid it opens on then has it come down from.
        val plan = headPlan(m, frames.size, home, Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), shut = true)
        // Once ready, a tap ends the wait and is answered: the photo under it opens; off them all, the grid.
        val photos by rememberUpdatedState(frames)
        val skip = Modifier.pointerInput(m) {
            detectTapGestures { at ->
                if (m.finale == null) return@detectTapGestures
                arrival?.hurry()
                m.handOver(state.under(at)?.let(photos::getOrNull))
            }
        }
        PhotoGrid(frames, state, plan, skip, scrolls = arrival?.active != true && finale == null) { k, i -> TurningTile(m, i, k, share) }
        RollHead(m, plan, headPocket(m, plan, home), state, back, picture = { k -> frames.getOrNull(k)?.let(m::asLaid) }, under = line) {
            if (measuring && shownLong(m)) GlyphKey(Icons.cross, stringResource(R.string.stop), disc = true) { stopping = true }
        }
    }
    if (stopping && finale == null && !finishing) {
        if (m.measured.isEmpty()) StopQuestion(m, done, total, time, readyBy) { stopping = false } else CommitDialog(m, total) { stopping = false }
    }
}

private const val NANOS = 1e9f

/**
 * The run under the roll's name: what is done, on which of its photos, and how far it all is. `turned` once the photos
 * turn. A roll not measured has its black looked for on a few of them, that search and their turning half the run each.
 */
@Composable
private fun RunLine(m: RollModel, done: Int, total: Int, measuring: Boolean, turned: State<Float>?) {
    val at by remember(turned, done, total) { derivedStateOf { turned?.let { (total * it.value).toInt() } ?: done } }
    val doing = m.doing?.takeIf { turned == null }
    val act = when {
        turned != null -> Act.CONVERTING
        doing?.act == Act.BLACK || doing?.act == Act.WRITING -> doing.act
        !m.measures -> Act.BLACK
        else -> if (measuring) Act.MEASURING else Act.WRITING
    }
    val head = if (m.measures) PreparingStyle.measures else PreparingStyle.looks
    val (n, of) = when (act) {
        Act.WRITING -> 0 to 0
        Act.BLACK -> (doing?.done?.toInt() ?: 0) to (doing?.total?.toInt() ?: 0)
        else -> at to total
    }
    val gone = n.toFloat() / max(1, of)
    val share = when (act) {
        Act.CONVERTING -> head + (1f - head) * gone
        Act.BLACK -> if (m.measures) head else head * gone
        Act.MEASURING -> head * gone
        else -> head
    }
    val step = said(act, n, of, share)
    StepWords(step, Modifier.said(listOfNotNull(step.name, step.count).joinToString(" ")), under = true)
}

/** Whether the run has lasted long enough for its Stop to be worth showing. */
@Composable
private fun shownLong(m: RollModel): Boolean {
    var long by remember(m.prepareBegan) { mutableStateOf(SystemClock.elapsedRealtime() - m.prepareBegan >= DS.Motion.stopAfterMs) }
    LaunchedEffect(m.prepareBegan) {
        delay(max(0L, m.prepareBegan + DS.Motion.stopAfterMs - SystemClock.elapsedRealtime()))
        long = true
    }
    return long
}

/** The progress read aloud no more often than `countSayMs`, however fast its figures run. */
@Composable
private fun Modifier.said(words: String): Modifier {
    val latest by rememberUpdatedState(words)
    var told by remember { mutableStateOf(words) }
    LaunchedEffect(Unit) {
        snapshotFlow { latest }.collect {
            told = it
            delay(PreparingStyle.countSayMs)
        }
    }
    return clearAndSetSemantics {
        contentDescription = told
        liveRegion = LiveRegionMode.Polite
    }
}

/** The roll's own pocket come up from under the screen, for a Prepare begun where none was on show to leave from. */
@Composable
private fun PocketFromBelow(m: RollModel) {
    val arrival = LocalArrival.current ?: return
    val path = m.folder ?: return
    // A run already under way as this screen comes back has its photos laid: no pocket brings them again.
    val fresh = remember { !arrival.active && SystemClock.elapsedRealtime() - m.prepareBegan < PreparingStyle.freshMs }
    if (!fresh) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = min(maxWidth - gutter() * 2, PileStyle.mostCell)
        // The film just chosen: the roll is kept with it once it is laid.
        val pocket = barePocket(m, path).wearing(FilmWorn(m.stock, m.film), wide)
        val sticker = pocket.sticker
        val density = LocalDensity.current
        val window = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        LaunchedEffect(sticker != null) {
            // Its sticker is cut off the main thread: waited for a moment, then done without.
            if (sticker == null) delay(DS.Motion.waitMs)
            val width = with(density) { wide.roundToPx() }
            val pile = m.pile().take(PocketStyle.prints)
            val prints = pile.map { i -> m.negatives[i]?.let { PilePrint.Photo(it, true) } ?: PilePrint.Blank }
            arrival.begin(path, PocketFace(pocket.recipe(width, density.fontScale), prints, sticker, 1f, Tilt()), Rect(Offset((window.width - width) / 2, window.height), Size(width.toFloat(), width.toFloat())), fromHome = false)
        }
    }
}

/** A photo's cell: its negative once read, then its positive swept over it as the tile lifts off the grid and lies back. */
@Composable
private fun TurningTile(m: RollModel, i: Int, k: Int, share: (Int) -> Float) {
    val still = reducedMotion()
    val negative = remember(m, i) { derivedStateOf { m.asLaid(i)?.let(::Picture) } }
    val positive = remember(m, i) { derivedStateOf { m.tiles[i]?.let(::Picture) } }
    val shown = fade(negative.value != null)
    val moving by remember(i) { derivedStateOf { share(i).let { it > 0f && it < 1f } } }
    val said = stringResource(R.string.grid_frame, frameNumber(i, m.flat) ?: (i + 1))
    // Among those the roll's black is looked for on, until it is read.
    val looked = fade(remember(m, i) { derivedStateOf { m.finale == null && m.doing?.let { it.act == Act.BLACK && i.toUInt() in it.under } == true } }.value)
    Box(
        Modifier.zIndex(if (moving) 1f else 0f).arrivalTile(k).fillMaxWidth().aspectRatio(1f)
            .turned { if (still || negative.value == null) 0f else share(i) }
            .drawBehind {
                val x = share(i)
                val (was, now) = negative.value to positive.value
                if (shown.value < 1f) drawRect(DS.StripStyle.skeleton)
                when {
                    now != null && x >= 1f -> filled(now)
                    was == null -> {}
                    else -> {
                        filled(was, shown.value)
                        if (now != null && x > 0f) if (still) filled(now, x) else swept(now, x)
                    }
                }
            }
            .semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        val plate = DS.SpinnerStyle
        if (looked.value > 0f) Box(
            Modifier.size(plate.plate).graphicsLayer { alpha = looked.value }.drawBehind { drawCircle(DS.Colour.ground, alpha = plate.plateInk) }.clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) { Spinner(move = moveOf(Act.BLACK)) }
    }
}

/**
 * Once frames are measured, a stop can keep them: the roll written from those read, the rest taking their reference,
 * once enough of them voted; going on stays the accent, Stop and discard (back to the window) a red text key at the foot.
 */
@Composable
private fun CommitDialog(m: RollModel, total: Int, close: () -> Unit) {
    val read = m.measured.size
    val voted = m.measured.count { it.voted }
    val enough = voted >= DS.PrepareStyle.commitAtLeast
    val note = pluralStringResource(if (enough) R.plurals.stop_commit_note else R.plurals.stop_measured_note, read, read, total)
    Dialog(stringResource(R.string.stop_title), note, close) {
        Key(stringResource(R.string.keep_going), ButtonKind.ACCENT, close)
        if (enough) Key(pluralStringResource(R.plurals.stop_commit, read, read)) { m.commit() }
        Discard(stringResource(R.string.stop_discard)) { m.stop() }
    }
}

/**
 * The Prepare's finish as a run of minutes says it: nothing sure before `etaAfter` frames are measured, then about so
 * many minutes, or the time of day for a long wait, never a count of seconds that a slow frame would belie.
 */
private fun prepTime(context: android.content.Context, e: Estimate, measured: Int, wall: Long): Said? {
    val read = e.readAt(android.os.SystemClock.elapsedRealtime())
    if (read !is Estimate.Ready) return readyText(context, e, wall)
    if (measured < PreparingStyle.etaAfter) return readyText(context, Estimate.Estimating(), wall)
    if (Band.of(read.left, wall) is Band.Clock) return readyText(context, e, wall)
    val value = context.getString(R.string.dur_min, ((read.left + RunClock.MINUTE - 1) / RunClock.MINUTE).coerceAtLeast(1).toInt())
    val text = context.getString(R.string.prep_eta, value)
    val at = text.indexOf(value)
    return Said(text, if (at < 0) IntRange.EMPTY else at until at + value.length)
}

/** The wall clock a finish is said against: the phone's, a fixed one in the shots so their times never drift. */
val LocalWall = staticCompositionLocalOf<() -> Long> { System::currentTimeMillis }

/**
 * Whether to go on or stop, the safe choice the card's one accent: Continue, then Stop and discard in red text, the note
 * saying from the run what a stop loses and when it would have been ready.
 */
@Composable
private fun StopQuestion(m: RollModel, done: Int, total: Int, time: Said?, readyBy: Estimate, kept: () -> Unit) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val note = when {
        done == 0 -> stringResource(R.string.prep_stop_none)
        done >= total -> stringResource(R.string.prep_stop_saving)
        readyBy is Estimate.Ready && time != null ->
            pluralStringResource(R.plurals.prep_stop_note, done, done, total, time.text.replaceFirstChar { it.lowercase(locale) })
        else -> pluralStringResource(R.plurals.prep_stop_counted, done, done, total)
    }
    // Going on is the safe choice, so it is the card's accent; a stop discards the Prepare.
    Dialog(stringResource(R.string.stop_title), note, kept) {
        Key(stringResource(R.string.keep_going), ButtonKind.ACCENT, kept)
        Discard(stringResource(R.string.stop_discard)) {
            kept()
            m.stop()
        }
    }
}
