package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.safelight
import fr.courtillon.onimobile.ds.bathing
import fr.courtillon.onimobile.ds.bathed
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.cardLane
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.glideToItem
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.runTo
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.crossfade
import fr.courtillon.onimobile.ds.PaneColumn
import fr.courtillon.onimobile.ds.PreparingStyle
import fr.courtillon.onimobile.ds.ProgressWords
import fr.courtillon.onimobile.ds.Waiting
import androidx.compose.foundation.lazy.itemsIndexed
import fr.courtillon.onimobile.ds.BarHead
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.sideBySide
import fr.courtillon.onimobile.roll.Band
import fr.courtillon.onimobile.roll.Estimate
import fr.courtillon.onimobile.roll.RunClock
import fr.courtillon.onimobile.roll.Finale
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Said
import fr.courtillon.onimobile.roll.Shown
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.readyText
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The roll being prepared: its name in Back's bar, its scans end to end in one band, each negative landing as it is
 * measured, under the safelight, its count and its time, Stop at the foot. A stop is asked first, the question already up
 * when `asked`. Once ready, the photos come up in positive, the clock frozen at `at` if given, then the
 * editor.
 */
@Composable
fun PreparingStep(m: RollModel, asked: Boolean = false, at: Float? = null) {
    val p = m.progress
    val finale = m.finale
    val photos = m.roll?.photos?.size ?: 0
    val total = finale?.total ?: p?.total?.toInt()?.takeIf { it > 0 } ?: (photos - if (m.flat != null) 1 else 0)
    val done = finale?.measured ?: max(m.measured.size, p?.done?.toInt() ?: 0).coerceAtMost(max(total, 0))
    val latest = m.measured.lastOrNull()
    // Every frame measured, the roll still being written: nothing left to stop, the open key shown grey already.
    val finishing = finale == null && total > 0 && done >= total
    // The finale's one clock: the marks fade, the positives come in, then the editor takes over.
    val reduced = reducedMotion()
    val clock = remember(finale) { motionShare(0f) }
    // With animations off the clock runs on the one crossfade instead.
    val quick = remember(finale) { mutableFloatStateOf(0f) }
    val t: () -> Float = { at ?: if (reduced) quick.floatValue else clock.value }
    LaunchedEffect(finale, m.foreground) {
        if (finale == null || at != null || !m.foreground) return@LaunchedEffect
        clock.snapTo(0f)
        val end = Timeline.openAt(reduced)
        if (reduced) {
            // Animations off: the positives come in on the one crossfade, Ready is held, then the editor takes over.
            crossfade(0f, Timeline.readyAt(reduced = true)) { quick.floatValue = it }
            m.ready()
            delay((end - Timeline.readyAt(reduced = true)).toLong())
            quick.floatValue = end
        } else withContext(Motion.Driven) {
            // Real time whatever the system's animator scale, which would end it at once: the hand-over waits on it.
            launch {
                snapshotFlow { clock.value >= Timeline.readyAt() }.first { it }
                m.ready()
            }
            clock.runTo(end, end.roundToInt(), linear = true)
        }
        if (!finale.held) m.handOver()
    }
    // A tap once ready skips the rest: the clock laid at its end, the roll handed over at once.
    val scope = rememberCoroutineScope()
    val skipToEnd = {
        quick.floatValue = Timeline.openAt(reduced)
        scope.launch { clock.snapTo(Timeline.openAt(reduced)) }
        m.handOver()
    }
    // A Prepare runs for minutes and a stop discards it: Stop asks first.
    var stopping by remember { mutableStateOf(asked) }
    // The notification's Stop asks here too.
    LaunchedEffect(m.askingStop) {
        if (m.askingStop) {
            stopping = true
            m.askingStop = false
        }
    }
    val readyBy by m.readyBy.collectAsState()
    val context = LocalContext.current
    val wall = LocalWall.current
    val time = remember(readyBy, context, m.measured.size) { prepTime(context, readyBy, m.measured.size, wall()) }
    // A run that ends while the question is up, ready or refused, takes it away.
    LaunchedEffect(finale, m.step) { if (finale != null || m.step != Step.PREPARING) stopping = false }
    // The run outlives this screen: Back goes Home with it running on, Stop alone ends it; once ready, Back opens the roll.
    BackHandler(m.step == Step.PREPARING) { if (m.finale != null) m.handOver() else m.leavePrepare() }
    val rollName = m.roll?.name?.takeIf { it.isNotBlank() } ?: m.folder?.substringAfterLast('/').orEmpty()
    // The roll's name on Back's line, the screen's one bar; once ready Back stays, opening the roll as the system's does.
    val head = @Composable { BarHead(rollName, back = { if (m.finale != null) m.handOver() else m.leavePrepare() }) }
    // The key turns blue as the finale settles; until then the status says it is finishing, never Ready beside a grey key.
    val lit = { finale != null && (if (finale.held) Timeline.held(t()) else 1f - Timeline.marks(t())) >= 1f }
    val progress = @Composable { modifier: Modifier ->
        // Before the engine has begun there is no count to say yet.
        val fraction = when {
            finale != null -> 1f
            p?.begun != true -> null
            total > 0 -> done.toFloat() / total
            else -> null
        }
        Counted(
            when {
                finale != null -> if (lit()) ready(finale) else stringResource(R.string.prep_finishing)
                finishing -> stringResource(R.string.prep_finishing)
                else -> stringResource(R.string.prep_progress, done, total)
            },
            fraction,
            // The run's duration only beside Ready, never beside Finishing.
            if (finale != null) took(finale).takeIf { lit() } else time?.text,
            stringResource(R.string.prep_count, done, total),
            modifier.gutters(),
        )
    }
    val leave = @Composable {
        // The one fact that changes what the person does on a long wait; once ready it goes at once, its room kept.
        Label(
            stringResource(R.string.prep_leave),
            Modifier.gutters().padding(top = PreparingStyle.leaveTop).graphicsLayer { alpha = if (finale == null) 1f else 0f }
                .then(if (finale == null) Modifier else Modifier.clearAndSetSemantics {}),
            role = TextRole.BODY,
            tone = Tone.INK2,
            wrap = true,
        )
    }
    val foot = @Composable {
        StepFoot {
            // Once ready the key says Open and works at once; it turns blue as the finale settles.
            Button(
                stringResource(if (finale == null && !finishing) R.string.stop else R.string.finale_open),
                Modifier.fillMaxWidth(),
                wide = true,
                // Blue as soon as it opens the roll; grey only while it cannot.
                kind = if (finale != null) ButtonKind.ACCENT else ButtonKind.NEUTRAL,
                enabled = finale != null || !finishing,
            ) { if (m.finale != null) skipToEnd() else if (!finishing) stopping = true }
        }
    }
    val finish = Finish(finale, t, reduced)
    // The safelight is put out as the positives come: no photo is seen in its red.
    // Once ready, a tap anywhere opens the roll at once.
    val skip = if (finale != null) Modifier.pointerInput(finale) { detectTapGestures { skipToEnd() } } else Modifier
    BoxWithConstraints(Modifier.fillMaxSize().safelight { if (finale == null) 1f else Timeline.marks(t()) }.safeVertical().then(skip)) {
        // On its side the film holds the left pane, centred, the rest a column whose words scroll over Stop.
        if (sideBySide(maxWidth, maxHeight)) TwoPane(
            film = { ContainedStrip(m, photos, latest, finish) },
            column = {
                PaneColumn(foot = foot, modifier = Modifier.cardLane()) {
                    head()
                    progress(Modifier.padding(top = PreparingStyle.progressTop))
                    leave()
                }
            },
        ) else Column(Modifier.fillMaxSize()) {
            head()
            // The film as large as the band allows, the progress and the leave line under it, the three centred as one.
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                Strip(m, photos, latest, finish, modifier = Modifier.weight(1f, fill = false).fillMaxWidth())
                progress(Modifier.padding(top = PreparingStyle.progressTop))
                leave()
            }
            foot()
        }
    }
    if (stopping && finale == null && !finishing) {
        if (m.measured.isEmpty()) StopQuestion(m, done, total, time, readyBy) { stopping = false } else CommitDialog(m, total) { stopping = false }
    }
}

/**
 * What the band has come to, in words: `words` and `time` under it, which shows the rest; read aloud as `said`, no more
 * often than `countSayMs`, and as a progress's place.
 */
@Composable
private fun Counted(words: String, fraction: Float?, time: String?, said: String, modifier: Modifier = Modifier) {
    val latest by rememberUpdatedState(said)
    var told by remember { mutableStateOf(said) }
    LaunchedEffect(Unit) {
        snapshotFlow { latest }.collect {
            told = it
            delay(PreparingStyle.countSayMs)
        }
    }
    ProgressWords(
        words,
        time,
        modifier.clearAndSetSemantics {
            contentDescription = told
            liveRegion = LiveRegionMode.Polite
            progressBarRangeInfo = if (fraction == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(fraction, 0f..1f)
        },
    )
}

/**
 * Once frames are measured, a stop can keep them: the roll written from those read, the rest taking their reference,
 * once enough of them voted; going on stays the blue, Stop and discard (back to the window) a red text key at the foot.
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

/** The progress's words once ready: Ready, or how many photos a run ended early had measured. */
@Composable
private fun ready(f: Finale): String =
    if (f.partial) pluralStringResource(R.plurals.prep_ready_partial, f.measured, f.measured, f.total) else stringResource(R.string.prep_ready)

/** What the Prepare took: its photos in minutes, or in seconds under one. */
@Composable
private fun took(f: Finale): String =
    if (f.seconds < 60) pluralStringResource(R.plurals.prep_took_seconds, f.total, f.total, f.seconds)
    else pluralStringResource(R.plurals.prep_took_minutes, f.total, f.total, (f.seconds + 30) / 60)

/** The finale as the strip reads it: the positives faded in over the frames in view. */
private class Finish(val finale: Finale?, val t: () -> Float, val reduced: Boolean = false)

/**
 * The roll as one band, its scans end to end as they are, with no film drawn round them: a scan already shows its own
 * edges. The photo being measured stands centred across all but `PreparingStyle.peek` each side, its neighbours peeking
 * in; each comes up behind the bath as it lands, and the band glides one photo along. Until the first, the tank turns.
 */
@Composable
private fun Strip(
    m: RollModel,
    photos: Int,
    latest: Shown?,
    finish: Finish,
    modifier: Modifier = Modifier.fillMaxSize(),
) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val t = PreparingStyle
    // The flat-field's shot is no photo: the band has no hole where it stood.
    val order = remember(photos, m.flat) { (0 until photos).filter { it != m.flat } }
    val at = { photo: Int -> order.indexOf(photo).coerceAtLeast(0) }
    // The band stands where the roll is from its first frame, a turned phone's new layout included.
    val list = rememberLazyListState(latest?.let { at(it.photo) } ?: 0)
    // The roll's own shape, read on its first scan; the screen shows nothing of it before.
    val shape = m.measured.firstOrNull()?.negative?.let { it.width.toFloat() / it.height }?.coerceIn(t.shapeLeast, t.shape) ?: t.shape
    val wide = min(maxWidth - t.peek * 2, maxHeight * shape).coerceAtLeast(DS.Space.xs)
    val tall = wide / shape
    // Room before the first photo and after the last, so either can stand centred.
    val side = ((maxWidth - wide) / 2).coerceAtLeast(DS.Space.none)
    val landed = remember(m.measured.size) { m.measured.associateBy { it.photo } }
    LaunchedEffect(latest?.photo) { latest?.let { list.glideToItem(at(it.photo), finish.reduced) } }
    // The photos in view, told to the model, which asks their positives for the finale.
    LaunchedEffect(list, order) { snapshotFlow { list.layoutInfo.visibleItemsInfo.mapNotNull { order.getOrNull(it.index) } }.collect { m.stripSeen = it } }
    LazyRow(
        Modifier.fillMaxWidth().height(tall).clearAndSetSemantics {},
        state = list,
        contentPadding = PaddingValues(horizontal = side),
    ) {
        itemsIndexed(order, key = { _, i -> i }) { place, i ->
            val finale = finish.finale
            Photo(landed[i], Modifier.size(wide, tall), finale?.let { m.tiles[i] }) { if (finale == null) 0f else Timeline.fade(finish.t(), place - list.firstVisibleItemIndex + 1, finish.reduced) }
        }
    }
    val waiting by fade(latest == null && finish.finale == null)
    if (waiting > 0f) Waiting(Modifier.graphicsLayer { alpha = waiting })
}

/**
 * The strip on a phone on its side, the same within its pane's margins: both ends melting into the canvas over the
 * neighbours' peek, so no frame is cut hard and the frame measured stands whole.
 */
@Composable
private fun ContainedStrip(m: RollModel, photos: Int, latest: Shown?, finish: Finish) =
    Strip(m, photos, latest, finish, modifier = Modifier.fillMaxSize().gutters().fadeEnds(vertical = false, 1f, 1f, reach = PreparingStyle.sideFade))

/** One photo of the band, sized by `modifier`: nothing until measured, its negative coming up behind the bath then; its `positive` over it the same way by `reveal`. */
@Composable
private fun Photo(shown: Shown?, modifier: Modifier = Modifier, positive: ImageBitmap? = null, reveal: () -> Float) {
    val landed = bathing(shown != null)
    Box(modifier) {
        val negative = shown?.negative
        if (negative != null) {
            Image(
                negative,
                null,
                Modifier.fillMaxSize().graphicsLayer { alpha = if (shown.voted) 1f else DS.FilmStyle.unvoted }.bathed { landed.value },
                contentScale = ContentScale.Crop,
            )
        }
        if (positive != null && shown != null) {
            Image(positive, null, Modifier.fillMaxSize().bathed(reveal), contentScale = ContentScale.Crop)
        }
    }
}

/** The wall clock a finish is said against: the phone's, a fixed one in the shots so their times never drift. */
val LocalWall = staticCompositionLocalOf<() -> Long> { System::currentTimeMillis }

/**
 * Whether to go on or stop, the safe choice the card's one blue: Continue, then Stop and discard in red text, the note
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
    // Going on is the safe choice, so it is the card's blue; a stop discards the Prepare.
    Dialog(stringResource(R.string.stop_title), note, kept) {
        Key(stringResource(R.string.keep_going), ButtonKind.ACCENT, kept)
        Discard(stringResource(R.string.stop_discard)) {
            kept()
            m.stop()
        }
    }
}
