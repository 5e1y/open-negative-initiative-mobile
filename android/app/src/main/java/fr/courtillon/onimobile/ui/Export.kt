package fr.courtillon.onimobile.ui

import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.ProgressLine
import fr.courtillon.onimobile.ds.Resting
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.clearsGestures
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.runTo
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.ds.tallest
import fr.courtillon.onimobile.roll.Cause
import fr.courtillon.onimobile.roll.Ending
import fr.courtillon.onimobile.roll.Estimate
import fr.courtillon.onimobile.roll.ExportMark
import fr.courtillon.onimobile.roll.ExportPhase
import fr.courtillon.onimobile.roll.ExportSession
import fr.courtillon.onimobile.roll.How
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.EXPORTS_HOME
import fr.courtillon.onimobile.roll.plan
import fr.courtillon.onimobile.roll.readyText
import fr.courtillon.onimobile.roll.scope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Stage
import kotlin.math.max
import kotlin.math.min

/**
 * Export (direction §3.7), a sheet floating over the panel: idle, what comes out and where, one key; running, the one
 * Progress and Stop; done, the roll exported. It closes in every phase: an export runs on behind it.
 */
@Composable
internal fun ExportSheet(
    m: RollModel,
    modifier: Modifier,
    resting: Resting?,
    pinned: Boolean,
    side: Boolean = resting?.vertical == true,
    kind: SheetKind = SheetKind.RESTING,
    closed: () -> Unit,
) {
    // The details sheet, when asked, covers the export from above; the export stays docked at the foot.
    BoxWithConstraints(contentAlignment = Alignment.BottomCenter) {
        // On its side the pile goes first from a sheet measured too low for it; the words then scroll over pinned keys.
        val parts = exportParts(m, side, titled = true, short = side && maxHeight < DS.ExportStyle.heroRoomSide)
        // A run on its side is one group, its progress and its Stop held in the middle of the sheet's height.
        val inline = side && parts.running
        // Upright it stands as tall as what it says, up to its most; past it the body scrolls under a fade.
        Sheet(
            parts.title,
            if (kind == SheetKind.DOCKED && !side) modifier.tallest() else modifier,
            kind = kind,
            closed = closed,
            resting = resting,
            handle = resting?.vertical == true,
            pinned = pinned || side,
            cut = parts.cut,
            centred = inline,
            foot = if (inline) null else ({ Box(if (side) Modifier.clearsGestures() else Modifier) { parts.foot() } }),
        ) {
            parts.body()
            if (inline) parts.foot()
        }
        parts.over()
    }
}

/**
 * Export in the island on a phone on its side, under the island's own title: its body scrolls, its keys stay pinned
 * under it, so the one blue never lies below the fold.
 */
@Composable
internal fun ExportPane(m: RollModel, modifier: Modifier, @Suppress("UNUSED_PARAMETER") closed: () -> Unit) {
    val parts = exportParts(m, true, titled = false)
    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).verticalScroll(rememberScrollState()).gutters()) { parts.body() }
            Box(Modifier.fillMaxWidth().gutters().padding(top = DS.Rhythm.keyFoot, bottom = DS.Rhythm.keyFoot)) { parts.foot() }
        }
        parts.over()
    }
}

/** What an export shows: its title, its body and its pinned keys, read from the session and the ending as they move. */
private class ExportParts(
    val title: String,
    val body: @Composable () -> Unit,
    val foot: @Composable () -> Unit,
    val over: @Composable () -> Unit = {},
    val cut: Boolean = true,
    val running: Boolean = false,
)

/** On its side a done ending's quiet keys scroll with its words, its two keys pinned; `short`, its pile is dropped. */
@Composable
private fun exportParts(m: RollModel, side: Boolean, titled: Boolean, short: Boolean = false): ExportParts {
    val session = m.export
    // The open photo's whole decode starts as the sheet opens, while the choices are read, and both are weighed.
    LaunchedEffect(session) {
        m.readyExport()
        m.weigh()
    }
    val shown = shownPhase(session)
    // An end is told by its ending, the model's once read, else the session's; a lone photo's by a notice alone.
    val told = m.ending?.takeIf { shown.ended || (shown is ExportPhase.Idle && !session.again) }
    val ending = (told ?: shown.ending(session))?.takeIf { !it.lone }
    // The sheet is the export; a stop or a failure is its title instead, said whole, never over a second one.
    val title = stringResource(R.string.export_title)
    var details by rememberSaveable { mutableStateOf(false) }
    val halted = titled && ending != null && ending.how != How.DONE
    if (ending != null) return ExportParts(
        if (halted) head(ending, m) else title,
        body = {
            EndingBlock(m, ending, side, titled = halted, short = short) { details = true }
            if (side && titled) EndingKeys(m, ending, EndKeys.REST) { session.reconsider() }
        },
        foot = { EndingKeys(m, ending, if (side && titled) EndKeys.MAIN else EndKeys.ALL) { session.reconsider() } },
        over = { if (details) EndingDetails(m, ending) { details = false } },
        cut = !halted,
    )
    // A lone photo just written stays full until the notice takes over from the sheet.
    val phase = if (shown.ended) ExportPhase.Idle else shown
    val running = phase as? ExportPhase.Running
    return ExportParts(
        title,
        body = { if (running != null) Running(session, running) else Choices(m, session) },
        foot = { if (running != null) StopKey(session) else Foot(m, session) },
        running = running != null,
    )
}

/** Whether an export's phase is one of its ends. */
private val ExportPhase.ended: Boolean get() = this is ExportPhase.Done || this is ExportPhase.Stopped || this is ExportPhase.Failed

/** The session's end as the sheet tells it, before the model has read the marks again; none while not ended. */
private fun ExportPhase.ending(session: ExportSession): Ending? {
    val e = when (this) {
        is ExportPhase.Done -> exported
        is ExportPhase.Stopped -> exported
        is ExportPhase.Failed -> exported
        else -> return null
    }
    val asked = if (session.last?.first == true) session.exportable() else e.photos.map { it.toInt() }
    return Ending.of(asked, session.last?.second ?: session.jpeg, e)
}

/** The phase the sheet shows: the session's, but a single photo's shown fill finishes within `singleMs` once the engine is done. */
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

/**
 * What the export writes: this photo or the whole roll (only when the roll has more than one), JPEG or TIFF, both
 * remembered for the roll; one grey line, how many, about what weight, where; the photos awaiting their base said.
 */
@Composable
private fun Choices(m: RollModel, session: ExportSession) {
    val exportable = session.exportable()
    val asked = if (session.roll) exportable else listOfNotNull(m.photo?.index?.toInt())
    val waiting = session.awaiting.filter { it in asked }
    val haptics = LocalHaptics.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.Rhythm.keys)) {
        if (exportable.size > 1) Labelled(stringResource(R.string.export_which)) {
            Tabs(listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll)), if (session.roll) 1 else 0) {
                session.roll = it == 1
            }
        }
        Labelled(stringResource(R.string.format)) {
            Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), if (session.jpeg) 0 else 1) {
                session.jpeg = it == 0
            }
        }
        WhatLine(m, session, asked.size)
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
                val k = waiting.size
                Label(pluralStringResource(R.plurals.export_awaiting, k, k), Modifier.weight(1f), tone = Tone.INK2, wrap = true)
                TextKey(stringResource(if (k > 1) R.string.export_show_first else R.string.export_show_photo)) {
                    val first = waiting.firstOrNull() ?: return@TextKey
                    haptics.tick()
                    m.exportShown = false
                    m.pickBase(first)
                }
            }
        }
    }
}

/** A choice under its short name, as the panel lays one: the name in `ink2`, the control 8 dp under it. */
@Composable
private fun Labelled(name: String, control: @Composable () -> Unit) {
    Column(verticalArrangement = Arranged.lines) {
        Label(name, tone = Tone.INK2)
        control()
    }
}

/**
 * The idle sheet's one grey line: how many photos, about what they will weigh, the folder they go to. In `ink` where
 * the export cannot start: the phone short of room, or another roll's export under way.
 */
@Composable
private fun WhatLine(m: RollModel, session: ExportSession, n: Int) {
    val context = LocalContext.current
    val format = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }
    val bytes = m.weight(session.roll, session.jpeg)
    val free = m.free
    val other = Exports.job?.takeIf { it.running && it.folder != m.folder }
    val words = when {
        other != null -> stringResource(R.string.export_busy, other.roll, other.progress?.done?.toInt() ?: 0, other.total)
        lacksRoom(bytes, free) && bytes != null && free != null ->
            stringResource(R.string.export_no_room, sizeText(significant(bytes), format), sizeText(free, format))
        else -> null
    }
    if (words != null) {
        Label(words, Modifier.padding(top = DS.Space.xs), wrap = true)
        // Short of room: the way to free some, and what JPEG would weigh where TIFF is chosen.
        if (other == null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
            val small = if (!session.jpeg) m.weight(session.roll, true) else null
            val about = stringResource(R.string.export_about)
            if (small != null) Label(stringResource(R.string.export_jpeg_instead, weightText(small, format, about)), Modifier.weight(1f), tone = Tone.INK2, wrap = true)
            else Spacer(Modifier.weight(1f))
            causeWords(Cause.ROOM)?.let { c -> TextKey(c.way.orEmpty()) { c.go?.invoke() } }
        }
        return
    }
    val name = m.roll?.name.orEmpty()
    // A read-only roll's photos go to the phone's Pictures, whose folder keeps its English name in every language.
    val to = if (m.readOnly != null) stringResource(R.string.export_pictures, EXPORTS_HOME) else stringResource(R.string.export_folder, name)
    val about = stringResource(R.string.export_about)
    // While the estimate is read its place says so, so the line keeps its words as it lands.
    val weighs = bytes?.let { weightText(it, format, about) } ?: stringResource(R.string.export_weighing).takeIf { m.weighingNow }
    val line = listOfNotNull(pluralStringResource(R.plurals.photos, n, n), weighs, to).joinToString(" · ")
    Label(line, Modifier.padding(top = DS.Space.xs), tone = Tone.INK2, wrap = true)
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
 * The run: "Export · n sur N" over the one Progress, the finish at its right by the runs' one clock; a single photo,
 * its fill alone under its words.
 */
@Composable
private fun Running(session: ExportSession, p: ExportPhase.Running) {
    val n = p.which.size
    val ending = session.phase !is ExportPhase.Running
    val fraction = if (ending) 1f else min(1f, (p.done + if (p.done < n) stageShare(p.stage) else 0f) / max(1, n))
    val readyBy by session.readyBy.collectAsState()
    val context = LocalContext.current
    val wall = LocalWall.current
    val time = remember(readyBy, context) { readyBy.takeIf { n > 1 && it !is Estimate.Writing }?.let { readyText(context, it, wall()) } }
    val words = if (n > 1) stringResource(R.string.exporting_photo, min(p.done + 1, n), n) else stringResource(R.string.exporting_one)
    ProgressLine(words, fraction, Modifier.padding(top = DS.Space.xs), time?.text)
}

/** While a run writes, its Stop: a neutral key, the files written kept. */
@Composable
private fun StopKey(session: ExportSession) {
    // Stop takes effect once the photo in hand is written: the key says it is stopping until then.
    val stopping = stringResource(R.string.stopping).takeIf { session.stopWanted }
    Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.NEUTRAL, enabled = stopping == null, working = stopping) { session.stop() }
}

/** The idle sheet's one key: it says what it will do (this photo, the roll's count, the changed ones, again). */
@Composable
private fun Foot(m: RollModel, session: ExportSession) {
    val count = session.exportable().size
    val open = m.photo?.index?.toInt()
    val p = plan(m.marks, m.flat, open, session.roll, session.jpeg)
    val changed = session.roll && p.partial
    val ask = notifyAsk()
    // One export at a time, of any roll; and none the phone has no room for, which waits for another choice.
    val free = !Exports.running && !lacksRoom(m.weight(session.roll, session.jpeg), m.free)
    val label = when {
        changed -> pluralStringResource(R.plurals.export_changed, p.changed, p.changed)
        session.again && session.last == (session.roll to session.jpeg) -> stringResource(R.string.export_again)
        !session.roll -> stringResource(R.string.export_one)
        else -> pluralStringResource(R.plurals.export_n, count, count)
    }
    Button(label, Modifier.fillMaxWidth(), icon = Icons.export, kind = ButtonKind.ACCENT, enabled = free) {
        val which = if (changed) p.which else null
        if (session.roll) ask { session.start(open, which) } else session.start(open, which)
    }
}

/**
 * A strip tile as an export marks it, read from `session` as it draws: waiting dimmed, the one being written traced
 * round in `ink` from its top-left corner as its file goes, written checked as the trace fades, changed since
 * ringed, the flat-field set aside; `ringed` the open photo's ring, which the trace replaces while it runs.
 */
@Composable
internal fun Modifier.exportMark(i: Int, session: ExportSession, ringed: Boolean, running: Boolean = true): Modifier {
    val s = DS.ExportStyle
    val trace = remember(session) { motionShare(0f) }
    val traced = remember(session) { motionShare(0f) }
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
                    // The trace closes and fades as the check settles in: no swell, no pop.
                    launch {
                        trace.runTo(1f, s.closeMs)
                        traced.runTo(0f, s.fadeMs)
                        trace.snapTo(0f)
                    }
                    launch { check.settleOn(1f) }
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
                drawPath(part, DS.Colour.ink, alpha = traced.value, style = Stroke(line, cap = StrokeCap.Round))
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
