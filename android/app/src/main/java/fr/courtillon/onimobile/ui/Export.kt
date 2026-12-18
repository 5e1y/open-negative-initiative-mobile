package fr.courtillon.onimobile.ui

import android.graphics.BitmapFactory
import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import fr.courtillon.onimobile.roll.Phase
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
 * Export, a floating card over the photo that leaves the strip under it in view, so each file is seen landing: the
 * roll's name, what it writes and in which format, then the run, then what was written, one key at its foot through
 * every phase. On its side, a column down the right before the strip. While it writes nothing closes it; `under` is
 * the room the strip and what lies past it take at the screen's foot, or at its end on its side.
 */
@Composable
internal fun ExportSheet(m: RollModel, under: Dp, closed: () -> Unit) {
    val session = m.export
    // The open photo's whole decode starts as the sheet opens, while the choices are read.
    LaunchedEffect(session) { m.readyExport() }
    val running = session.running
    val shown = shownPhase(session)
    val away = Modifier.pointerInput(running) { detectTapGestures { if (!running) closed() } }
    val sheet = @Composable { modifier: Modifier, kind: SheetKind, handle: Boolean ->
        Sheet(
            m.roll?.name.orEmpty(),
            modifier,
            kind = kind,
            closed = closed,
            closable = !running,
            handle = handle,
            foot = { Foot(m, session, shown) },
        ) {
            Phased(shown, key = { it::class }) { p -> Body(m, session, p, closed) }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize().padding(end = under)) {
            Box(away.weight(1f).fillMaxHeight())
            sheet(Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide), SheetKind.SIDE, false)
        } else Column(Modifier.fillMaxSize().padding(bottom = under)) {
            Box(away.fillMaxWidth().weight(1f))
            sheet(Modifier.fillMaxWidth().padding(DS.SheetStyle.float), SheetKind.FLOATING, true)
        }
    }
}

/** The phase the sheet shows: the session's, but a single photo's groove is seen filling `singleMs` before it is done. */
@Composable
private fun shownPhase(session: ExportSession): Phase {
    var shown by remember(session) { mutableStateOf(session.phase) }
    var since by remember(session) { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(session.phase) {
        val p = session.phase
        val was = shown
        if (p is Phase.Running && was !is Phase.Running) since = SystemClock.uptimeMillis()
        if (was is Phase.Running && was.which.size == 1 && p !is Phase.Running) {
            delay(max(0L, since + DS.ExportStyle.singleMs - SystemClock.uptimeMillis()))
        }
        shown = p
    }
    return shown
}

@Composable
private fun Body(m: RollModel, session: ExportSession, p: Phase, closed: () -> Unit) {
    when (p) {
        Phase.Idle -> Choices(m, session, closed)
        is Phase.Running -> Running(session, p)
        is Phase.Done -> Done(m, p)
        is Phase.Stopped -> Ended(m, session, p.exported.photos.size, p.exported.folder, null)
        is Phase.Failed -> Ended(m, session, p.exported.photos.size, p.exported.folder, p.exported.failure?.reason)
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
        }
        // Never a bar to the export: the note and the way to the photos, which the export does not wait for.
        AnimatedVisibility(
            waiting.isNotEmpty(),
            enter = expandVertically(spring(DS.SheetStyle.sizeDamping, DS.SheetStyle.sizeStiffness)) + fadeIn(tween(DS.Motion.fadeInMs)),
            exit = shrinkVertically() + fadeOut(tween(DS.Motion.fadeOutMs)),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = DS.ExportStyle.note), horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.info, Modifier.size(DS.ExportStyle.chipIcon), DS.Ink.secondary)
                val k = waiting.size
                Label(pluralStringResource(R.plurals.export_awaiting, k, k), Modifier.weight(1f), role = TextRole.VALUE, tone = Tone.SECONDARY, wrap = true)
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
 * The run, folded to one grey summary: what is written and in which format, a groove filling, the count and the
 * finish by the runs' one clock, and a Stop that must be held. A single photo shows its groove alone.
 */
@Composable
private fun Running(session: ExportSession, p: Phase.Running) {
    val n = p.which.size
    val format = stringResource(if (session.jpeg) R.string.jpeg else R.string.tiff)
    val ending = session.phase !is Phase.Running
    Column(Modifier.fillMaxWidth()) {
        Label(stringResource(R.string.export_summary, pluralStringResource(R.plurals.photos, n, n), format), role = TextRole.VALUE, tone = Tone.SECONDARY)
        val fraction = if (ending) 1f else min(1f, (p.done + if (p.done < n) stageShare(p.stage) else 0f) / max(1, n))
        Progress(fraction, Modifier.padding(top = DS.ExportStyle.note))
        if (n > 1) {
            val readyBy by session.readyBy.collectAsState()
            val context = LocalContext.current
            val wall = LocalWall.current
            val time = remember(readyBy, context) { readyBy.takeIf { it !is Estimate.Writing }?.let { readyText(context, it, wall()) } }
            Row(Modifier.fillMaxWidth().padding(top = DS.ExportStyle.note), horizontalArrangement = Arranged.inline) {
                Label(stringResource(R.string.of_count, p.done, n), Modifier.weight(1f), role = TextRole.VALUE)
                Label(time?.text.orEmpty(), role = TextRole.VALUE, tone = Tone.SECONDARY)
            }
            HoldKey(
                stringResource(R.string.stop),
                stringResource(R.string.hold_to_stop),
                Modifier.fillMaxWidth().padding(top = DS.ExportStyle.choices),
            ) { session.stop() }
        }
    }
}

/**
 * What was written: a whole roll celebrated, its count arriving, a single photo shown small beside its facts; where
 * the files lie, the time each stage took folded under Details, and the way back to the choices.
 */
@Composable
private fun Done(m: RollModel, p: Phase.Done) {
    val e = p.exported
    val context = LocalContext.current
    val format = stringResource(if (e.files.firstOrNull()?.endsWith(".jpg", ignoreCase = true) != false) R.string.jpeg else R.string.tiff)
    val size = Formatter.formatShortFileSize(context, p.bytes)
    val n = e.photos.size
    Column(Modifier.fillMaxWidth()) {
        if (n == 1 && !p.whole) Row(horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
            Thumb(m, e.files.first(), e.photos.first().toInt())
            Column(verticalArrangement = Arranged.lines) {
                Label(stringResource(R.string.photo_developed), role = TextRole.SECTION)
                Label(stringResource(R.string.export_kind_size, format, size), role = TextRole.VALUE, tone = Tone.SECONDARY)
            }
            Arrived(n, counted = false)
        } else {
            Label(stringResource(if (p.whole) R.string.roll_developed else R.string.photo_developed), role = TextRole.SECTION)
            Arrived(n, counted = true)
            Label(pluralStringResource(R.plurals.developed_line, n, n, duration(e.total), size), role = TextRole.VALUE, tone = Tone.SECONDARY, wrap = true)
        }
        Folder(m, e.folder)
        Details(e.seconds)
        Again(m)
    }
}

/**
 * The count arriving from nought to `n` over `countMs`, felt as a commit on its last figure; a single photo has no
 * count to show, only the commit.
 */
@Composable
private fun Arrived(n: Int, counted: Boolean) {
    val haptics = LocalHaptics.current
    val count = remember { Animatable(0f) }
    LaunchedEffect(n) {
        count.animateTo(n.toFloat(), tween(if (counted) DS.ExportStyle.countMs else 0, easing = LinearEasing))
        haptics.commit()
    }
    if (!counted) return
    // A still (the shots) shows the count arrived.
    val shown = if (LocalInspectionMode.current) n else count.value.roundToInt()
    val style = textStyle(TextRole.HEADING).copy(fontSize = DS.FilmStyle.count, lineHeight = DS.FilmStyle.countLine)
    BasicText(shown.toString(), style = style)
}

/** An export ended short: how many were written of how many, or the engine's words for what refused, then the way back. */
@Composable
private fun Ended(m: RollModel, session: ExportSession, written: Int, folder: String, failure: String?) {
    val asked = session.last?.first?.let { if (it) session.exportable().size else 1 } ?: written
    Column(Modifier.fillMaxWidth()) {
        if (failure != null) {
            Label(stringResource(R.string.export_failed), role = TextRole.VALUE, wrap = true)
            Note(failure, Modifier.padding(top = DS.ExportStyle.note))
            val context = LocalContext.current
            TextKey(stringResource(R.string.share_log)) { shareLog(context) }
        } else Label(pluralStringResource(R.plurals.stopped_of, written, written, asked), role = TextRole.SECTION, wrap = true)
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
            .clickable(role = Role.Button) { if (!openFolder(context, folder)) m.tell(told) }
            .padding(horizontal = DS.ExportStyle.chipPadding),
        horizontalArrangement = Arranged.inline,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.folder, Modifier.size(DS.ExportStyle.chipIcon), DS.Ink.secondary)
        CutLine(stringResource(R.string.export_folder, m.roll?.name.orEmpty()), textStyle(TextRole.VALUE, Tone.SECONDARY), start = true)
    }
}

/** The time each stage took, summed over the photos, folded until asked: the next speed-up is aimed at the longest. */
@Composable
private fun Details(seconds: List<Double>) {
    if (seconds.size != 4) return
    var open by remember { mutableStateOf(false) }
    TextKey(stringResource(R.string.details), Modifier.padding(top = DS.ExportStyle.note)) { open = !open }
    AnimatedVisibility(open, enter = expandVertically() + fadeIn(tween(DS.Motion.fadeInMs)), exit = shrinkVertically() + fadeOut(tween(DS.Motion.fadeOutMs))) {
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
 * The sheet's one accent key through every phase: it says what it will do (this photo, the roll's count, again),
 * holds its place unseen while the export runs, then becomes Share, View rising in beside it.
 */
@Composable
private fun Foot(m: RollModel, session: ExportSession, shown: Phase) {
    val context = LocalContext.current
    val files = when (shown) {
        is Phase.Done -> shown.exported.files
        is Phase.Stopped -> shown.exported.files
        else -> emptyList()
    }.map(::File)
    val offering = files.isNotEmpty()
    val running = shown is Phase.Running
    val t by animateFloatAsState(if (offering) 1f else 0f, spring(DS.SheetStyle.sizeDamping, DS.SheetStyle.sizeStiffness), label = "view")
    val unlent = stringResource(R.string.cannot_lend)
    val count = session.exportable().size
    val label = when {
        offering -> stringResource(R.string.share)
        session.again && session.last == (session.roll to session.jpeg) -> stringResource(R.string.export_again)
        !session.roll -> stringResource(R.string.export_one)
        else -> pluralStringResource(R.plurals.export_n, count, count)
    }
    val rise = with(LocalDensity.current) { DS.ExportStyle.roll.roundToPx() }
    // Unseen while it runs, its place kept, so nothing moves under the hand.
    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = if (running) 0f else 1f }, verticalAlignment = Alignment.CenterVertically) {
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
                if (files.isNotEmpty() && !view(context, files.first())) m.tell(unlent)
            }
        }
        Button(
            label,
            Modifier.weight(1f),
            icon = if (offering) Icons.share else Icons.exportTo,
            kind = ButtonKind.ACCENT,
            enabled = !running,
            face = { tone ->
                // The words roll as they change: the count when the scope does, Export into Share.
                AnimatedContent(
                    label,
                    transitionSpec = { (slideInVertically { rise } + fadeIn()) togetherWith (slideOutVertically { -rise } + fadeOut()) },
                    label = "label",
                ) { BasicText(it, style = textStyle(TextRole.BUTTON).copy(color = ink(tone), fontWeight = FontWeight.SemiBold), maxLines = 1) }
            },
        ) {
            if (offering) {
                if (!share(context, files)) m.tell(unlent)
            } else session.start(m.photo?.index?.toInt())
        }
    }
}

/** A key that is its words alone, a finger's height: quiet in the secondary ink, or white where it leads somewhere. */
@Composable
private fun TextKey(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.SECONDARY, clicked: () -> Unit) {
    Box(modifier.defaultMinSize(minHeight = DS.Touch.target).clickable(role = Role.Button, onClick = clicked), contentAlignment = Alignment.CenterStart) {
        Label(text, role = TextRole.VALUE, tone = tone, weight = FontWeight.SemiBold)
    }
}

/**
 * A strip tile as an export marks it, read from `session` as it draws: waiting dimmed, the one being written traced
 * round in the accent from its top-left corner as its file goes, written swelling once and checked, changed since
 * ringed, the flat-field set aside; `ringed` the open photo's ring, which the trace replaces while it runs.
 */
@Composable
internal fun Modifier.exportMark(i: Int, session: ExportSession, ringed: Boolean): Modifier {
    val s = DS.ExportStyle
    val trace = remember(session) { Animatable(0f) }
    val traced = remember(session) { Animatable(0f) }
    val scale = remember(session) { Animatable(1f) }
    val check = remember(session) { Animatable(if (session.marks.getOrNull(i) == ExportMark.WRITTEN) 1f else 0f) }
    LaunchedEffect(session, i) {
        var was = session.marks.getOrNull(i)
        snapshotFlow { session.marks.getOrNull(i) to (session.phase as? Phase.Running)?.takeIf { it.at == i }?.stage }.collect { (mark, stage) ->
            when (mark) {
                ExportMark.WRITING -> {
                    traced.snapTo(1f)
                    launch { trace.animateTo(stageShare(stage), spring(s.strokeDamping, s.strokeStiffness)) }
                }
                ExportMark.WRITTEN -> if (was != ExportMark.WRITTEN) {
                    // The trace closes and fades, the tile swells once and settles, its check pops in.
                    launch {
                        trace.animateTo(1f, tween(s.closeMs))
                        traced.animateTo(0f, tween(s.fadeMs))
                        trace.snapTo(0f)
                    }
                    launch {
                        scale.animateTo(s.pop, tween(s.popInMs))
                        scale.animateTo(1f, spring(s.landDamping, s.landStiffness))
                    }
                    launch { check.animateTo(1f, spring(s.checkDamping, s.checkStiffness)) }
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
