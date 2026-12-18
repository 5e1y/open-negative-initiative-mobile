package fr.courtillon.onimobile.ui

import android.graphics.BitmapFactory
import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.roll.NoticeKind
import fr.courtillon.onimobile.ds.Resting
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.animateSettle
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.runTo
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.CutLine
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.HoldKey
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Phased
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ink
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.Estimate
import fr.courtillon.onimobile.roll.ExportMark
import fr.courtillon.onimobile.roll.ExportSession
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.roll.plan
import fr.courtillon.onimobile.roll.scope
import fr.courtillon.onimobile.roll.ExportPhase
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.readyText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Stage
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Export, a card resting over the photo that leaves the strip under it in view, so each file is seen landing: the
 * roll's name, what it writes and in which format, then the run, then what was written, one key at its foot through
 * every phase. While it writes nothing closes it.
 */
@Composable
internal fun ExportSheet(m: RollModel, modifier: Modifier, resting: Resting?, pinned: Boolean, closed: () -> Unit) {
    val parts = exportParts(m, resting?.vertical == true, closed)
    // An export runs on behind its closed sheet: the sheet closes whatever its phase.
    Sheet(
        m.roll?.name.orEmpty(),
        modifier,
        kind = SheetKind.RESTING,
        closed = closed,
        resting = resting,
        handle = resting?.vertical == true,
        pinned = pinned,
        cut = true,
        foot = parts.foot,
    ) { parts.body() }
}

/**
 * Export in the island on a phone on its side, under the island's own title: its body scrolls, its keys stay pinned
 * under it, so the one blue never lies below the fold.
 */
@Composable
internal fun ExportPane(m: RollModel, modifier: Modifier, closed: () -> Unit) {
    val parts = exportParts(m, true, closed)
    Column(modifier) {
        // The keys stay at the island's foot in every phase, as the done phase lays them.
        Box(Modifier.weight(1f).verticalScroll(rememberScrollState()).gutters()) { Stack { parts.body() } }
        Box(Modifier.fillMaxWidth().gutters().padding(top = DS.Rhythm.keyFoot, bottom = DS.Rhythm.keyFoot)) { parts.foot() }
    }
}

/** What an export shows, its body and its pinned keys, read from the session and the ending as they move. */
private class ExportParts(val body: @Composable () -> Unit, val foot: @Composable () -> Unit)

@Composable
private fun exportParts(m: RollModel, side: Boolean, closed: () -> Unit): ExportParts {
    val session = m.export
    // The open photo's whole decode starts as the sheet opens, while the choices are read, and both are weighed.
    LaunchedEffect(session) {
        m.readyExport()
        m.weigh()
    }
    val shown = shownPhase(session)
    // An end is told by its ending once the run's marks are read again, and kept on a sheet opened later until
    // the person asks to export differently; one already told as the sheet opens is at rest.
    val ending = m.ending?.takeIf { shown.ended || (shown is ExportPhase.Idle && !session.again) }
    val laid = remember { m.ending }
    // A run just done stays full until its ending is read, so the end is celebrated once, by the ending.
    val ran = remember(session) { arrayOfNulls<ExportPhase.Running>(1) }
    if (shown is ExportPhase.Running) ran[0] = shown
    val phase = ran[0]?.takeIf { shown is ExportPhase.Done && ending == null } ?: shown
    return ExportParts(
        body = {
            if (ending != null) EndingBlock(m, ending, ending != laid, side, { session.reconsider() }, closed, sheeted = true)
            else Phased(phase, key = { it::class }) { p -> Body(m, session, p, closed) }
        },
        foot = { if (ending != null) EndingKeys(m, ending) else Foot(m, session, phase) },
    )
}

/** Whether an export's phase is one of its ends. */
private val ExportPhase.ended: Boolean get() = this is ExportPhase.Done || this is ExportPhase.Stopped || this is ExportPhase.Failed

/** The phase the sheet shows: the session's, but a single photo's fill is seen growing `singleMs` before it is done. */
@Composable
private fun shownPhase(session: ExportSession): ExportPhase {
    var shown by remember(session) { mutableStateOf(session.phase) }
    var since by remember(session) { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(session.phase) {
        val p = session.phase
        val was = shown
        if (p is ExportPhase.Running && was !is ExportPhase.Running) since = SystemClock.uptimeMillis()
        if (was is ExportPhase.Running && was.which.size == 1 && p !is ExportPhase.Running) {
            delay(max(0L, since + DS.ExportStyle.singleMs - SystemClock.uptimeMillis()))
        }
        shown = p
    }
    return shown
}

@Composable
private fun Body(m: RollModel, session: ExportSession, p: ExportPhase, closed: () -> Unit) {
    when (p) {
        ExportPhase.Idle -> Choices(m, session, closed)
        is ExportPhase.Running -> Running(session, p)
        is ExportPhase.Done -> Done(m, p)
        is ExportPhase.Stopped -> Ended(m, session, p.exported.photos.size, p.exported.folder, null)
        is ExportPhase.Failed -> Ended(m, session, p.exported.photos.size, p.exported.folder, p.exported.failure?.reason)
    }
}

/**
 * What the export writes, one card of two choices it remembers for the roll (the scope only when the roll has more
 * than one photo), the photos still awaiting their base said under it with the way to them, the output's facts.
 */
@Composable
private fun Choices(m: RollModel, session: ExportSession, closed: () -> Unit) {
    val exportable = session.exportable()
    val asked = if (session.roll) exportable else listOfNotNull(m.photo?.index?.toInt())
    val waiting = session.awaiting.filter { it in asked }
    val haptics = LocalHaptics.current
    Column(Modifier.fillMaxWidth()) {
        Group(modifier = Modifier.fillMaxWidth()) {
            if (exportable.size > 1) {
                Label(stringResource(R.string.export_as), Modifier.part(Part.TITLE), role = TextRole.CAPTION, tone = Tone.SECONDARY)
                Tabs(listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll)), if (session.roll) 1 else 0, Modifier.part(Part.CONTROL)) {
                    session.roll = it == 1
                }
            }
            Label(stringResource(R.string.format), Modifier.part(Part.TITLE), role = TextRole.CAPTION, tone = Tone.SECONDARY)
            Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), if (session.jpeg) 0 else 1, Modifier.part(Part.CONTROL)) {
                session.jpeg = it == 0
            }
            WeightLine(m, session.roll, session.jpeg)
        }
        ExportsNote(m)
        // Only the photos changed are offered once the roll holds its files: the whole roll again is the quiet choice.
        val open = m.photo?.index?.toInt()
        val p = plan(m.marks, m.flat, open, session.roll, session.jpeg)
        if (session.roll && p.partial) {
            val ask = notifyAsk()
            TextKey(stringResource(R.string.export_all_again, p.all), enabled = !Exports.running) {
                ask { session.start(open, scope(m.marks, m.flat, open, true)) }
            }
        }
        // Never a bar to the export: the note and the way to the photos, which the export does not wait for.
        Fold(waiting.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = DS.ExportStyle.note), horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.info, Modifier.size(DS.ExportStyle.chipIcon), DS.Ink.secondary)
                val k = waiting.size
                Label(pluralStringResource(R.plurals.export_awaiting, k, k), Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
                TextKey(stringResource(R.string.view), tone = Tone.PRIMARY) {
                    val first = waiting.firstOrNull() ?: return@TextKey
                    haptics.tick()
                    closed()
                    m.pickBase(first)
                }
            }
        }
        Label(stringResource(R.string.export_footer), Modifier.padding(top = DS.ExportStyle.note), role = TextRole.CAPTION, tone = Tone.TERTIARY, wrap = true)
    }
}

/** Where in its frame's file an export stands once the frame has reached `stage`: a rough share of the time each takes. */
internal fun stageShare(stage: Stage?): Float = when (stage) {
    Stage.DECODING -> 0.1f
    Stage.RENDERING -> 0.4f
    Stage.ENCODING -> 0.8f
    Stage.WRITING -> 0.95f
    else -> 0f
}

/**
 * The run, folded to one grey summary: what is written and in which format, a fill growing, the count and the finish
 * by the runs' one clock; its Stop is the foot's key. A single photo shows its fill alone.
 */
@Composable
private fun Running(session: ExportSession, p: ExportPhase.Running) {
    val n = p.which.size
    val format = stringResource(if (session.jpeg) R.string.jpeg else R.string.tiff)
    val ending = session.phase !is ExportPhase.Running
    Column(Modifier.fillMaxWidth()) {
        Label(stringResource(R.string.export_summary, pluralStringResource(R.plurals.photos, n, n), format), role = TextRole.CAPTION, tone = Tone.SECONDARY)
        val fraction = if (ending) 1f else min(1f, (p.done + if (p.done < n) stageShare(p.stage) else 0f) / max(1, n))
        Progress(fraction, Modifier.padding(top = DS.ExportStyle.note))
        if (n > 1) {
            val readyBy by session.readyBy.collectAsState()
            val context = LocalContext.current
            val wall = LocalWall.current
            val time = remember(readyBy, context) { readyBy.takeIf { it !is Estimate.Writing }?.let { readyText(context, it, wall()) } }
            Row(Modifier.fillMaxWidth().padding(top = DS.ExportStyle.note), horizontalArrangement = Arranged.inline) {
                Label(stringResource(R.string.of_count, p.done, n), Modifier.weight(1f), role = TextRole.CAPTION)
                Label(time?.text.orEmpty(), role = TextRole.CAPTION, tone = Tone.SECONDARY)
            }
        }
    }
}

/**
 * What was written: a whole roll celebrated, its count arriving, a single photo shown small beside its facts; where
 * the files lie, the time each stage took folded under Details, and the way back to the choices.
 */
@Composable
private fun Done(m: RollModel, p: ExportPhase.Done) {
    val e = p.exported
    val context = LocalContext.current
    val format = stringResource(if (e.files.firstOrNull()?.endsWith(".jpg", ignoreCase = true) != false) R.string.jpeg else R.string.tiff)
    val size = Formatter.formatShortFileSize(context, p.bytes)
    val n = e.photos.size
    Column(Modifier.fillMaxWidth()) {
        if (n == 1 && !p.whole) Row(horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
            Thumb(m, e.files.first(), e.photos.first().toInt())
            Column(verticalArrangement = Arranged.lines) {
                Label(stringResource(R.string.photo_developed), role = TextRole.HEADING)
                Label(stringResource(R.string.export_kind_size, format, size), role = TextRole.CAPTION, tone = Tone.SECONDARY)
            }
            Arrived(n, counted = false)
        } else {
            Label(stringResource(if (p.whole) R.string.roll_developed else R.string.photo_developed), role = TextRole.HEADING)
            Arrived(n, counted = true)
            Label(pluralStringResource(R.plurals.developed_line, n, n, duration(e.total), size), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
        }
        Folder(m, e.folder)
        Details(m, e.seconds)
    }
}

/**
 * The count arriving from nought to `n` over `countMs`, felt as a commit on its last figure; a single photo has no
 * count to show, only the commit.
 */
@Composable
private fun Arrived(n: Int, counted: Boolean) {
    val haptics = LocalHaptics.current
    val count = remember { motionShare(0f) }
    LaunchedEffect(n) {
        if (counted) count.runTo(n.toFloat(), DS.ExportStyle.countMs, linear = true) else count.snapTo(n.toFloat())
        haptics.commit()
    }
    if (!counted) return
    // A still (the shots) shows the count arrived.
    val shown = if (LocalInspectionMode.current) n else count.value.roundToInt()
    Figure(shown.toString(), n.toString(), role = FigureRole.Z_FIGURE)
}

/** An export ended short: how many were written of how many, or the engine's words for what refused, then the way back. */
@Composable
private fun Ended(m: RollModel, session: ExportSession, written: Int, folder: String, failure: String?) {
    val asked = session.last?.first?.let { if (it) session.exportable().size else 1 } ?: written
    Column(Modifier.fillMaxWidth()) {
        // A failure's words, Details and the log are the trouble card's; the sheet keeps the count.
        if (failure != null) Label(stringResource(R.string.export_failed), role = TextRole.BODY, wrap = true)
        else Label(pluralStringResource(R.plurals.stopped_of, written, written, asked), role = TextRole.HEADING, wrap = true)
        if (written > 0 && folder.isNotEmpty()) Folder(m, folder)
        Again(m)
    }
}

/** Back to the choices, a quiet key just above the foot. */
@Composable
private fun Again(m: RollModel) {
    TextKey(stringResource(R.string.export_differently), Modifier.padding(top = DS.ExportStyle.above)) { m.export.reconsider() }
}

/** Where the files lie, a chip that opens the folder in the Files app, or says where it is when none can. */
@Composable
private fun Folder(m: RollModel, folder: String) {
    val context = LocalContext.current
    val told = stringResource(R.string.in_folder, shownFolder(folder))
    Row(
        Modifier
            .padding(top = DS.ExportStyle.note)
            .height(DS.ExportStyle.chip)
            .clip(DS.Corner.full)
            .background(DS.Colour.lifted)
            .clickable(role = Role.Button) { if (!openFolder(context, folder)) m.notify(NoticeKind.UNLENT, words = told) }
            .padding(horizontal = DS.ExportStyle.chipPadding),
        horizontalArrangement = Arranged.inline,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.folder, Modifier.size(DS.ExportStyle.chipIcon), DS.Ink.secondary)
        CutLine(stringResource(R.string.export_folder, m.roll?.name.orEmpty()), textStyle(TextRole.CAPTION, Tone.SECONDARY), start = true)
    }
}

/**
 * Details and the way back to the choices, two quiet keys on one line; the time each stage took, summed over the
 * photos, folds open under them: the next speed-up is aimed at the longest.
 */
@Composable
private fun Details(m: RollModel, seconds: List<Double>) {
    val timed = seconds.size == 4
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = DS.ExportStyle.above), horizontalArrangement = Arrangement.SpaceBetween) {
        if (timed) TextKey(stringResource(R.string.details)) { open = !open }
        TextKey(stringResource(R.string.export_differently)) { m.export.reconsider() }
    }
    if (timed) Fold(open) {
        val s = seconds.map { decimal(it, 1) }
        Note(stringResource(R.string.export_stages, s[0], s[1], s[2], s[3]))
    }
}

/** A single photo written, small: its file decoded off the main thread, its strip tile standing in until then. */
@Composable
private fun Thumb(m: RollModel, file: String, index: Int) {
    val decoded by produceState<ImageBitmap?>(null, file) { value = withContext(Dispatchers.IO) { thumbnail(file) } }
    val picture = decoded ?: m.tiles[index]
    Box(Modifier.size(DS.ExportStyle.thumb).clip(RoundedCornerShape(DS.ExportStyle.thumbRadius)).background(DS.Colour.ground)) {
        if (picture != null) Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** `path` decoded no larger than it is shown, its short side halved down toward `thumbPx`; none for a file it cannot read. */
private fun thumbnail(path: String): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= DS.ExportStyle.thumbPx) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()

/**
 * The sheet's one key through every phase: it says what it will do (this photo, the roll's count, again), turns to
 * a held Stop while a roll's export runs, then becomes Share, View rising in beside it.
 */
@Composable
private fun Foot(m: RollModel, session: ExportSession, shown: ExportPhase) {
    val context = LocalContext.current
    val files = when (shown) {
        is ExportPhase.Done -> shown.exported.files
        is ExportPhase.Stopped -> shown.exported.files
        else -> emptyList()
    }.map(::File)
    val offering = files.isNotEmpty()
    val running = shown is ExportPhase.Running
    val t by animateSettle(if (offering) 1f else 0f)
    val count = session.exportable().size
    val open = m.photo?.index?.toInt()
    val p = plan(m.marks, m.flat, open, session.roll, session.jpeg)
    val changed = session.roll && p.partial
    val ask = notifyAsk()
    // One export at a time, of any roll; and none the phone has no room for, which waits for another choice.
    val free = !Exports.running && !lacksRoom(m.weight(session.roll, session.jpeg), m.free)
    val label = when {
        offering -> stringResource(R.string.share)
        changed -> pluralStringResource(R.plurals.export_changed, p.changed, p.changed)
        session.again && session.last == (session.roll to session.jpeg) -> stringResource(R.string.export_again)
        !session.roll -> stringResource(R.string.export_one)
        else -> pluralStringResource(R.plurals.export_n, count, count)
    }
    // A roll's run holds Stop where its key was, so the foot is never empty; a single photo's keeps its key, at rest.
    if (shown is ExportPhase.Running && shown.which.size > 1) return HoldKey(
        stringResource(R.string.stop),
        stringResource(R.string.hold_to_stop),
        Modifier.fillMaxWidth(),
    ) { session.stop() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (t > 0f) Box(
            Modifier
                .width((DS.ExportStyle.view + DS.CapStyle.gap) * t)
                .clipToBounds()
                .graphicsLayer {
                    alpha = t
                    scaleX = t
                    scaleY = t
                    transformOrigin = TransformOrigin(0f, 0.5f)
                },
        ) {
            Button(stringResource(R.string.view), Modifier.wrapContentWidth(Alignment.Start, unbounded = true).width(DS.ExportStyle.view), kind = ButtonKind.KEYCAP) {
                if (files.isNotEmpty() && !view(context, files.first())) m.notify(NoticeKind.UNLENT)
            }
        }
        Button(
            label,
            Modifier.weight(1f),
            icon = if (offering) Icons.share else Icons.exportTo,
            kind = ButtonKind.ACCENT,
            enabled = !running && (offering || free),
            face = { tone ->
                // The words roll as they change: the count when the scope does, Export into Share.
                Handover(label, rise = { _, _ -> DS.FilmStyle.countRise }) { BasicText(it, style = textStyle(TextRole.KEY, tone), maxLines = 1) }
            },
        ) {
            if (offering) {
                if (!share(context, files)) m.notify(NoticeKind.UNLENT)
            } else {
                val which = if (changed) p.which else null
                if (session.roll) ask { session.start(open, which) } else session.start(open, which)
            }
        }
    }
}

/** A key that is its words alone, a finger's height: quiet in the secondary ink, or white where it leads somewhere. */
@Composable
private fun TextKey(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.SECONDARY, enabled: Boolean = true, clicked: () -> Unit) {
    Box(modifier.defaultMinSize(minHeight = DS.Touch.target).clickable(enabled = enabled, role = Role.Button, onClick = clicked), contentAlignment = Alignment.CenterStart) {
        Label(text, role = TextRole.CAPTION, tone = if (enabled) tone else Tone.TERTIARY, emphasis = true)
    }
}

/**
 * A strip tile as an export marks it, read from `session` as it draws: waiting dimmed, the one being written traced
 * round in the accent from its top-left corner as its file goes, written swelling once and checked, changed since
 * ringed, the flat-field set aside; `ringed` the open photo's ring, which the trace replaces while it runs.
 */
@Composable
internal fun Modifier.exportMark(i: Int, session: ExportSession, ringed: Boolean, running: Boolean = true): Modifier {
    val s = DS.ExportStyle
    val trace = remember(session) { motionShare(0f) }
    val traced = remember(session) { motionShare(0f) }
    val scale = remember(session) { motionShare(1f) }
    val check = remember(session) { motionShare(if (session.marks.getOrNull(i) == ExportMark.WRITTEN) 1f else 0f) }
    LaunchedEffect(session, i) {
        var was = session.marks.getOrNull(i)
        snapshotFlow { session.marks.getOrNull(i) to (session.phase as? ExportPhase.Running)?.takeIf { it.at == i }?.stage }.collect { (mark, stage) ->
            when (mark) {
                ExportMark.WRITING -> {
                    traced.snapTo(1f)
                    launch { trace.settleOn(stageShare(stage)) }
                }
                ExportMark.WRITTEN -> if (was != ExportMark.WRITTEN) {
                    // The trace closes and fades, the tile swells once and settles, its check pops in.
                    launch {
                        trace.runTo(1f, s.closeMs)
                        traced.runTo(0f, s.fadeMs)
                        trace.snapTo(0f)
                    }
                    launch {
                        scale.runTo(s.pop, s.popInMs)
                        scale.popTo(1f)
                    }
                    launch { check.popTo(1f) }
                }
                else -> {
                    traced.snapTo(0f)
                    trace.snapTo(0f)
                    check.snapTo(0f)
                }
            }
            was = mark
        }
    }
    // Once the run is over its marks give way to the strip's own.
    if (!running) return this
    return graphicsLayer {
        alpha = when (session.marks.getOrNull(i)) {
            ExportMark.WAITING -> s.waitingAlpha
            ExportMark.ASIDE -> s.asideAlpha
            else -> 1f
        }
        scaleX = scale.value
        scaleY = scale.value
    }.drawWithCache {
        val line = s.stroke.toPx()
        val out = DS.StripStyle.ringGap.toPx() + line / 2
        val outline = outline(Rect(-out, -out, size.width + out, size.height + out), DS.StripStyle.radius.toPx() + out)
        val measure = PathMeasure().apply { setPath(outline, false) }
        val part = Path()
        val ring = DS.StripStyle.ring.toPx()
        val ringOut = DS.StripStyle.ringGap.toPx() + ring / 2
        val disc = s.check.toPx()
        val inset = s.checkInset.toPx()
        val centre = Offset(size.width - inset - disc / 2, size.height - inset - disc / 2)
        val tick = Path().apply {
            moveTo(centre.x - disc * 0.22f, centre.y + disc * 0.02f)
            lineTo(centre.x - disc * 0.06f, centre.y + disc * 0.17f)
            lineTo(centre.x + disc * 0.22f, centre.y - disc * 0.14f)
        }
        onDrawWithContent {
            drawContent()
            val mark = session.marks.getOrNull(i)
            if (traced.value > 0f) {
                part.rewind()
                measure.getSegment(0f, measure.length * trace.value, part, true)
                drawPath(part, DS.Signal.accent, alpha = traced.value, style = Stroke(line, cap = StrokeCap.Round))
            } else if (ringed) drawRoundRect(
                DS.StripStyle.ringInk, Offset(-ringOut, -ringOut), Size(size.width + 2 * ringOut, size.height + 2 * ringOut),
                CornerRadius(DS.StripStyle.radius.toPx() + ringOut), style = Stroke(ring),
            )
            val c = check.value
            if (c > 0f && mark == ExportMark.WRITTEN) {
                val r = disc / 2 * c
                drawCircle(s.checkDisc, r, centre)
                if (c > 0.5f) drawPath(tick, DS.Colour.white, alpha = (c - 0.5f) * 2f, style = Stroke(s.checkStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (mark == ExportMark.CHANGED) {
                drawCircle(DS.Colour.white.copy(alpha = s.changedInk), s.changed.toPx() / 2, centre, style = Stroke(DS.Stroke.emphasis.toPx()))
            }
        }
    }
}

/** A round rect's outline from its top-left corner's end, clockwise, so a share of its length traces from there. */
private fun outline(box: Rect, r: Float): Path = Path().apply {
    val d = 2 * r
    moveTo(box.left + r, box.top)
    lineTo(box.right - r, box.top)
    arcTo(Rect(box.right - d, box.top, box.right, box.top + d), -90f, 90f, false)
    lineTo(box.right, box.bottom - r)
    arcTo(Rect(box.right - d, box.bottom - d, box.right, box.bottom), 0f, 90f, false)
    lineTo(box.left + r, box.bottom)
    arcTo(Rect(box.left, box.bottom - d, box.left + d, box.bottom), 90f, 90f, false)
    lineTo(box.left, box.top + r)
    arcTo(Rect(box.left, box.top, box.left + d, box.top + d), 180f, 90f, false)
    close()
}

/** A tile's export mark in words, for TalkBack; none outside an export. */
@Composable
internal fun markWords(mark: ExportMark?): String? = when (mark) {
    ExportMark.WRITTEN -> stringResource(R.string.mark_written)
    ExportMark.WRITING -> stringResource(R.string.mark_writing)
    ExportMark.WAITING -> stringResource(R.string.mark_waiting)
    else -> null
}
