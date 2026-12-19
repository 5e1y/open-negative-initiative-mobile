package fr.courtillon.onimobile.ui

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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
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
import fr.courtillon.onimobile.ds.ProgressLine
import fr.courtillon.onimobile.ds.BarHead
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.holeX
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
 * The roll being prepared: its name in Back's bar, its film large in the middle filling with each negative as it is
 * measured, one progress with its count and its time, Stop at the foot. A stop is asked first, the question already up
 * when `asked`. Once ready, the film's frames crossfade to their positives, the clock frozen at `at` if given, then the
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
        // Before the engine has begun there is no count to show yet: the bar sweeps.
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
    // Once ready, a tap anywhere opens the roll at once.
    val skip = if (finale != null) Modifier.pointerInput(finale) { detectTapGestures { skipToEnd() } } else Modifier
    BoxWithConstraints(Modifier.fillMaxSize().safeVertical().then(skip)) {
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
 * The one progress (direction §4.7) with what it counts: `words` and `time` over the bar; read aloud as `said`, no more
 * often than `countSayMs`, and as the bar's place.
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
    ProgressLine(
        words,
        fraction,
        modifier.clearAndSetSemantics {
            contentDescription = told
            liveRegion = LiveRegionMode.Polite
            progressBarRangeInfo = if (fraction == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(fraction, 0f..1f)
        },
        time,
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
 * The roll as a strip of bare film in a neutral base, its perforations even along both rails, as large as its room
 * allows: the frame being measured centred across all but `PreparingStyle.peek` each side, its neighbours peeking in.
 * Each frame carries its edge print and takes its negative as it lands; the strip glides one frame along to the last.
 */
@Composable
private fun Strip(
    m: RollModel,
    photos: Int,
    latest: Shown?,
    finish: Finish,
    // The film stands where the roll is from its first frame, a turned phone's new layout included.
    list: LazyListState = rememberLazyListState(latest?.photo ?: 0),
    modifier: Modifier = Modifier.fillMaxSize(),
) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val s = DS.FilmStyle
    val t = PreparingStyle
    // The film's scale: its frame across the room less the peeks, the whole strip within the room's height.
    val k = min((maxWidth - t.peek * 2) / (s.frameWidth + s.frameGap), maxHeight / (t.railTop + s.frameHeight + t.railBottom)).coerceAtLeast(1f)
    val (frameW, frameH, gap) = Triple(s.frameWidth * k, s.frameHeight * k, s.frameGap * k)
    val (holeW, holeH, holeDrop) = Triple(s.holeWidth * k, s.holeHeight * k, t.railHoleDrop * k)
    val (railTop, printGap, printBand) = Triple(t.railTop * k, t.printGap * k, t.printBand * k)
    // Room before the first frame and after the last, so either can stand centred.
    val side = ((maxWidth - frameW - gap) / 2).coerceAtLeast(DS.Space.none)
    val landed = remember(m.measured.size) { m.measured.associateBy { it.photo } }
    LaunchedEffect(latest?.photo) { latest?.let { list.glideToItem(it.photo, finish.reduced) } }
    // The frames in view, told to the model, which asks their positives for the finale.
    LaunchedEffect(list) { snapshotFlow { list.layoutInfo.visibleItemsInfo.map { it.index } }.collect { m.stripSeen = it } }
    val tall = (t.railTop + s.frameHeight + t.railBottom) * k
    val measurer = rememberTextMeasurer()
    val print = t.printAt(k)
    val flat = stringResource(R.string.prep_flat)
    LazyRow(
        Modifier.fillMaxWidth().height(tall).clearAndSetSemantics {}.drawBehind {
            drawRect(s.bare)
            // The perforations, drawn once under the whole film at the scroll's own phase: no frame parts them, and
            // each hole stands on whole pixels of the film.
            val cell = (frameW + gap).roundToPx().toFloat()
            val pitch = cell / ((s.frameWidth + s.frameGap) / s.holePitch).roundToInt()
            val pad = side.roundToPx().toFloat()
            val (hw, hh) = holeW.toPx() to holeH.toPx()
            val round = CornerRadius((s.holeRadius * k).toPx())
            val tops = floatArrayOf((railTop.toPx() - hh) / 2, (railTop + frameH + holeDrop).toPx())
            var n = 0
            while (true) {
                val x = holeX(n++, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset.toFloat(), cell, pad, pitch, hw).roundToInt().toFloat()
                if (x >= size.width) break
                for (top in tops) drawRoundRect(s.hole, Offset(x, top), Size(hw, hh), round)
            }
        },
        state = list,
        contentPadding = PaddingValues(horizontal = side),
    ) {
        items(photos, key = { it }) { i ->
            val word = if (i == m.flat) flat else null
            Box(
                Modifier.width(frameW + gap).height(tall).drawWithCache {
                    // The edge print, laid out once: the film's own marks, so the font's scale leaves it at its size.
                    val fixed = Density(density, 1f)
                    val first = measurer.measure(word ?: "${i + 1}", print, density = fixed)
                    // The flat-field frame's word is printed once; a photo's number twice, as film prints it.
                    val second = if (word != null) null else measurer.measure("${i + 1}A", print, density = fixed)
                    val frame = frameW.toPx()
                    val left = (size.width - frame) / 2
                    val band = (railTop + frameH + holeDrop + holeH + printGap).toPx()
                    // The figures stand on their cap height, centred in the band.
                    val cap = t.printCap * with(fixed) { print.fontSize.toPx() }
                    val baseline = band + (printBand.toPx() + cap) / 2
                    val one = Offset(left + (if (word != null) t.printOnly else t.printFirst) * frame - first.size.width / 2f, baseline - first.firstBaseline)
                    val two = second?.let { Offset(left + t.printSecond * frame - it.size.width / 2f, baseline - it.firstBaseline) }
                    // The arrow is drawn: the faces hold no such glyph, and another face's would break the print.
                    val tip = one.x - (t.arrowGap * k).toPx()
                    val middle = baseline - cap / 2
                    val (aw, ah) = (t.arrowWidth * k).toPx() to (t.arrowHeight * k).toPx()
                    val arrow = Path().apply {
                        moveTo(tip - aw, middle - ah / 2)
                        lineTo(tip, middle)
                        lineTo(tip - aw, middle + ah / 2)
                        close()
                    }
                    onDrawBehind {
                        drawPath(arrow, s.print)
                        drawText(first, topLeft = one)
                        if (second != null && two != null) drawText(second, topLeft = two)
                    }
                },
                contentAlignment = Alignment.TopCenter,
            ) {
                val finale = finish.finale
                Frame(landed[i], Modifier.padding(top = railTop).size(frameW, frameH), finale?.let { m.tiles[i] }) { if (finale == null) 0f else Timeline.fade(finish.t(), i - list.firstVisibleItemIndex + 1, finish.reduced) }
            }
        }
    }
}

/**
 * The strip on a phone on its side, the same within its pane's margins: both ends melting into the canvas over the
 * neighbours' peek, so no frame is cut hard and the frame measured stands whole.
 */
@Composable
private fun ContainedStrip(m: RollModel, photos: Int, latest: Shown?, finish: Finish) =
    Strip(m, photos, latest, finish, modifier = Modifier.fillMaxSize().gutters().fadeEnds(vertical = false, 1f, 1f, reach = PreparingStyle.sideFade))

/** One frame of the strip, sized by `modifier`: blank film until measured, its negative faded in then; its `positive` over it by `reveal`. */
@Composable
private fun Frame(shown: Shown?, modifier: Modifier = Modifier, positive: ImageBitmap? = null, reveal: () -> Float) {
    val s = DS.FilmStyle
    val landed by fade(shown != null)
    Box(modifier.clip(RoundedCornerShape(s.frameRadius)).drawBehind { drawRect(s.blank) }) {
        val negative = shown?.negative
        if (negative != null) {
            Image(
                negative,
                null,
                Modifier.fillMaxSize().graphicsLayer { alpha = landed * if (shown.voted) 1f else s.unvoted },
                contentScale = ContentScale.Crop,
            )
        }
        if (positive != null && shown != null) {
            Image(positive, null, Modifier.fillMaxSize().graphicsLayer { alpha = reveal() }, contentScale = ContentScale.Crop)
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
