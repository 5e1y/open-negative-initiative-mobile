package fr.courtillon.onimobile.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.times
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.FilmScroll
import fr.courtillon.onimobile.ds.FilmStrip
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.OnItsSide
import fr.courtillon.onimobile.ds.PreparingStyle
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.RollingDigits
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.animateHandover
import fr.courtillon.onimobile.ds.animatePop
import fr.courtillon.onimobile.ds.beam
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.decidedWindow
import fr.courtillon.onimobile.ds.digitsOf
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.filmRect
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.holeX
import fr.courtillon.onimobile.ds.ink
import fr.courtillon.onimobile.ds.measuringWindow
import fr.courtillon.onimobile.ds.noticeRoom
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.rememberFilmScroll
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.Estimate
import fr.courtillon.onimobile.roll.Finale
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Said
import fr.courtillon.onimobile.roll.Shown
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.headFacts
import fr.courtillon.onimobile.roll.readyText
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Film

/**
 * The roll being prepared: the frame just read large under the measuring window, its beam making one pass for each
 * photo; the count turning over, the time left; the roll's strip of film filling with each negative as it is measured.
 * A stop is asked first, the question already up when `asked`; `still` holds the beam that far down the window. Once
 * ready, its finale, its clock frozen at `at` if given.
 */
@Composable
fun PreparingStep(m: RollModel, asked: Boolean = false, still: Float? = null, at: Float? = null) {
    val p = m.progress
    val finale = m.finale
    val photos = m.roll?.photos?.size ?: 0
    val total = finale?.total ?: p?.total?.toInt()?.takeIf { it > 0 } ?: (photos - if (m.flat != null) 1 else 0)
    val done = finale?.measured ?: max(m.measured.size, p?.done?.toInt() ?: 0).coerceAtMost(max(total, 0))
    val latest = m.measured.lastOrNull()
    val haptics = LocalHaptics.current
    // A light tick as each frame lands, so the hand feels the roll go by; frames landing close together are one tick.
    val ticked = remember { longArrayOf(Long.MIN_VALUE / 2) }
    LaunchedEffect(m.measured.size) {
        val now = haptics.now()
        if (m.measured.isNotEmpty() && now - ticked[0] >= PreparingStyle.tickGapMs) {
            ticked[0] = now
            haptics.tick()
        }
    }
    // The beam passes while the engine reads photos: not before its first, not while the settings are written.
    val sweeping = p?.begun == true && done < total && finale == null
    // The finale's one clock: every element reads its moment from it.
    val reduced = reducedMotion()
    val plain = reduced || finale?.cascade == false
    val clock = remember(finale) { Animatable(0f) }
    val t: () -> Float = { at ?: clock.value }
    LaunchedEffect(finale, m.foreground) {
        val f = finale ?: return@LaunchedEffect
        if (at != null || !m.foreground) return@LaunchedEffect
        clock.snapTo(0f)
        val end = Timeline.openAt(reduced)
        // Real time whatever the system's animator scale, which would end it at once: the hand-over waits on it.
        withContext(RealTime) {
            launch {
                snapshotFlow { clock.value >= Timeline.readyAt(f.frames.size, plain) }.first { it }
                m.ready()
            }
            clock.animateTo(end, tween(end.roundToInt(), easing = LinearEasing))
        }
        if (!f.held) m.handOver()
    }
    // A Prepare runs for minutes and a stop discards it: the key and the Back gesture both ask first. Once ready, both
    // open the roll, never the window.
    var stopping by remember { mutableStateOf(asked) }
    // The notification's Stop asks here too.
    LaunchedEffect(m.askingStop) {
        if (m.askingStop) {
            stopping = true
            m.askingStop = false
        }
    }
    val run by m.run.collectAsState()
    val readyBy by m.readyBy.collectAsState()
    val hint = leaveHint(m, run?.begunAt)
    val context = LocalContext.current
    val wall = LocalWall.current
    val time = remember(readyBy, context) { readyText(context, readyBy, wall()) }
    // A run that ends while the question is up, ready or refused, takes it away.
    LaunchedEffect(finale, m.step) { if (finale != null || m.step != Step.PREPARING) stopping = false }
    BackHandler(m.step == Step.PREPARING) { if (m.finale != null) m.handOver() else stopping = true }
    val type = stringResource(if (m.film == Film.COLOUR) R.string.film_colour else R.string.film_bw)
    val stock = m.brands.flatMap { it.stocks }.firstOrNull { it.key == m.stock }?.name
    val rollName = m.roll?.name?.takeIf { it.isNotBlank() } ?: m.folder?.substringAfterLast('/').orEmpty()
    val turned = { if (finale == null) 0f else Timeline.eyebrow(t()) }
    val developed = { if (finale == null) 0f else Timeline.hero(t(), plain) }
    val head = @Composable { wide: Boolean ->
        // The roll's name leads, what is done to it in grey under it; on its side the head gives its foot's air to the key.
        Column(
            Modifier.padding(start = DS.Touch.edge, end = DS.Touch.edge, top = if (wide) DS.Space.m else DS.Space.l, bottom = if (wide) DS.Space.none else DS.Space.l),
            verticalArrangement = Arrangement.spacedBy(DS.Space.xs),
        ) {
            // On its side a long name keeps to its lines, so the count under it never leaves the screen.
            if (wide) BasicText(m.roll?.name ?: "", style = textStyle(TextRole.HEADING), maxLines = OnItsSide.nameLines, overflow = TextOverflow.Ellipsis)
            else Label(m.roll?.name ?: "", role = TextRole.HEADING, wrap = true)
            Box {
                Label(
                    stringResource(R.string.prep_head, headFacts(type, stock, rollName), pluralStringResource(R.plurals.photos, total, total)),
                    Modifier.graphicsLayer { alpha = 1f - turned() },
                    role = TextRole.CAPTION,
                    tone = Tone.SECONDARY,
                )
                if (finale != null) Label(ready(finale), Modifier.graphicsLayer { alpha = turned() }, role = TextRole.CAPTION, tone = Tone.SECONDARY)
            }
            // Its notices just under it.
            Box(Modifier.fillMaxWidth().noticeRoom())
        }
    }
    // Until the first frame lands, the frame the window was laid on stands in; once ready, the editor's first photo.
    val hero = @Composable { modifier: Modifier ->
        Box(modifier, contentAlignment = Alignment.Center) {
            Hero(
                latest?.negative ?: m.frame,
                latest?.photo ?: -1,
                m,
                sweeping,
                still,
                finale?.let { m.tiles[it.first] },
                marks = { if (finale == null) 1f else Timeline.fadeOut(t()) },
                developed = developed,
            )
        }
    }
    val finish = Finish(finale, t, plain)
    val count = @Composable { wide: Boolean ->
        // The big frame's name, the editor's first photo once it develops there.
        val name = { i: Int? -> i?.let { m.roll?.photos?.getOrNull(it) }?.substringAfterLast('/') ?: "" }
        Box(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge)) {
            Label(name(latest?.photo), Modifier.graphicsLayer { alpha = 1f - developed() }, role = TextRole.CAPTION, tone = Tone.SECONDARY)
            if (finale != null) Label(name(finale.first), Modifier.graphicsLayer { alpha = developed() }, role = TextRole.CAPTION, tone = Tone.SECONDARY)
        }
        // The total and the time left stand on the big count's baseline; once ready, a check and the time it took.
        Row(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge)) {
            Count(done, total, Modifier.alignBy(FirstBaseline))
            Total(
                total,
                finale != null,
                out = { if (finale == null) 0f else Timeline.totalOut(t(), plain) },
                check = { Timeline.checkIn(t(), reduced) },
                modifier = Modifier.alignBy(FirstBaseline).padding(start = PreparingStyle.totalGap),
            )
            // What is left takes the rest of the line, a gap from the total, so a long reading never meets it.
            Box(Modifier.weight(1f).padding(start = DS.Space.s).alignBy(LastBaseline), contentAlignment = Alignment.BottomEnd) {
                Column(Modifier.graphicsLayer { alpha = 1f - turned() }, horizontalAlignment = Alignment.End) {
                    Label(if (total > 0) stringResource(R.string.percent, (100f * done / total).roundToInt()) else "", role = TextRole.HEADING)
                    Time(time)
                }
                if (finale != null) Label(took(finale), Modifier.graphicsLayer { alpha = turned() }, role = TextRole.CAPTION)
            }
        }
        Progress(if (finale != null) 1f else if (total > 0) done.toFloat() / total else null, Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge, vertical = DS.Space.s))
        // On its side the film stays in its column, and Stop hugs its word at the column's start, off the swipe zone.
        if (wide) ContainedStrip(m, photos, latest, finish) else Strip(m, photos, latest, finish)
        // The leave hint's room is kept whether it shows or not, so nothing moves as it comes and goes.
        Label(
            stringResource(R.string.prep_leave),
            Modifier.padding(start = DS.Touch.edge, end = DS.Touch.edge, top = DS.Space.s).graphicsLayer { alpha = hint.value },
            role = TextRole.CAPTION,
            tone = Tone.SECONDARY,
            wrap = true,
        )
        Box(Modifier.fillMaxWidth().padding(start = DS.Touch.edge, top = if (wide) DS.Space.s else DS.Touch.edge, end = DS.Touch.edge).footKeys()) {
            val width = if (wide) Modifier.widthIn(min = OnItsSide.stopMin) else Modifier.fillMaxWidth()
            val held = finale?.held == true
            // Nothing is left to stop once ready: the key fades, and a tap on it opens the roll as anywhere else.
            Button(
                stringResource(R.string.stop),
                width.graphicsLayer {
                    alpha = when {
                        finale == null -> 1f
                        held -> 1f - Timeline.held(t())
                        else -> Timeline.fadeOut(t())
                    }
                },
                kind = ButtonKind.KEYCAP,
            ) { if (m.finale != null) m.handOver() else stopping = true }
            // Ready while the person was away: the roll waits on its one blue.
            if (held) Button(stringResource(R.string.finale_open), Modifier.graphicsLayer { alpha = Timeline.held(t()) }, kind = ButtonKind.ACCENT) { m.handOver() }
        }
    }
    // Once ready, a tap anywhere opens the roll at once.
    val skip = if (finale != null) Modifier.pointerInput(finale) { detectTapGestures { m.handOver() } } else Modifier
    BoxWithConstraints(Modifier.fillMaxSize().safeVertical().then(skip)) {
        // On its side the frame being read takes the height, the count and the film a column beside it.
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            hero(Modifier.weight(1f).fillMaxHeight())
            BoxWithConstraints(Modifier.width(DS.DialStyle.sheetSide).fillMaxHeight()) {
                // The head at the top, the count at the foot; too tall for the height (large type), it scrolls, Stop whole.
                Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight), verticalArrangement = Arrangement.SpaceBetween) {
                    head(true)
                    Column { count(true) }
                }
            }
        } else Column(Modifier.fillMaxSize()) {
            head(false)
            hero(Modifier.weight(1f).fillMaxWidth())
            count(false)
        }
    }
    if (stopping && finale == null) {
        if (m.measured.isEmpty()) StopQuestion(m, done, total, time, readyBy) { stopping = false } else CommitDialog(m, total) { stopping = false }
    }
}
/**
 * Once frames are measured, a stop can keep them: the roll written from those read, the rest taking their reference,
 * once enough of them voted; going on stays the blue, a discard back to the window the plainest key.
 */
@Composable
private fun CommitDialog(m: RollModel, total: Int, close: () -> Unit) {
    val read = m.measured.size
    val voted = m.measured.count { it.voted }
    val enough = voted >= DS.PrepareStyle.commitAtLeast
    val note = pluralStringResource(if (enough) R.plurals.stop_commit_note else R.plurals.stop_measured_note, read, read, total)
    val words = if (enough) note else note + " " + stringResource(R.string.stop_too_few)
    Dialog(stringResource(R.string.stop_now), words, close) {
        Key(stringResource(R.string.keep_going), ButtonKind.ACCENT, close)
        if (enough) Key(pluralStringResource(R.plurals.stop_commit, read, read)) { m.commit() }
        Key(stringResource(R.string.stop_discard)) { m.stop() }
    }
}

/** The finale's clock in real time: a system animator scale of 0 would end it at its first frame. */
private object RealTime : MotionDurationScale {
    override val scaleFactor = 1f
}

/** The eyebrow once ready: Ready, or how many photos a run ended early had measured. */
@Composable
private fun ready(f: Finale): String =
    if (f.partial) pluralStringResource(R.plurals.prep_ready_partial, f.measured, f.measured, f.total) else stringResource(R.string.prep_ready)

/** What the Prepare took: its photos in minutes, or in seconds under one. */
@Composable
private fun took(f: Finale): String =
    if (f.seconds < 60) pluralStringResource(R.plurals.prep_took_seconds, f.total, f.total, f.seconds)
    else pluralStringResource(R.plurals.prep_took_minutes, f.total, f.total, (f.seconds + 30) / 60)

/** The finale as the strip reads it: the positives over the frames in view, wiped one after another or faded. */
private class Finish(val finale: Finale?, val t: () -> Float, val plain: Boolean)

/**
 * The count's total, sliding down and out once ready as a check in a white disc springs in on its baseline; `out` and
 * `check` read the finale's clock where they are drawn.
 */
@Composable
private fun Total(total: Int, ready: Boolean, out: () -> Float, check: () -> Float, modifier: Modifier = Modifier) {
    val s = DS.FinaleStyle
    Layout(
        {
            // Slid where it is drawn, so the words' baseline, which the row stands on, stays put.
            BasicText(
                "/ $total",
                Modifier.clearAndSetSemantics {}.graphicsLayer { alpha = 1f - out() }.drawWithContent { translate(top = out() * s.slide.toPx()) { this@drawWithContent.drawContent() } },
                style = textStyle(TextRole.HEADING, Tone.SECONDARY).copy(fontSize = PreparingStyle.total, lineHeight = PreparingStyle.total, fontFeatureSettings = "tnum"),
            )
            if (ready) Box(
                Modifier.graphicsLayer {
                    alpha = out()
                    scaleX = check()
                    scaleY = check()
                }.size(s.check).background(DS.Colour.white.copy(alpha = s.checkFill), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.check, Modifier.size(s.checkGlyph), ink = DS.Colour.white) }
        },
        modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val words = measurables[0].measure(loose)
        val disc = measurables.getOrNull(1)?.measure(loose)
        // The disc stands on the words' baseline, where the total stood.
        val base = words[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: words.height
        layout(max(words.width, disc?.width ?: 0), words.height, mapOf(FirstBaseline to base, LastBaseline to base)) {
            words.place(0, 0)
            disc?.place(0, base - disc.height)
        }
    }
}

/** The count in the title face, turning over a figure at a time; read aloud as "9 of 24", no more often than `countSayMs`. */
@Composable
private fun Count(done: Int, total: Int, modifier: Modifier = Modifier) {
    val style = textStyle(TextRole.HEADING).copy(fontSize = DS.FilmStyle.count, lineHeight = DS.FilmStyle.countLine)
    val latest by rememberUpdatedState(done)
    var told by remember { mutableIntStateOf(done) }
    LaunchedEffect(Unit) {
        snapshotFlow { latest }.collect {
            told = it
            delay(PreparingStyle.countSayMs)
        }
    }
    val said = stringResource(R.string.prep_count, told, total)
    RollingDigits(
        done,
        digitsOf(total),
        style,
        PreparingStyle.padInk,
        idle = done == 0,
        modifier = modifier.clearAndSetSemantics {
            contentDescription = said
            liveRegion = LiveRegionMode.Polite
        },
    )
}

/**
 * The frame just measured under the measuring window, a new one dissolving over the last. While `sweeping` the beam makes
 * one pass for each photo and lands as it does, the window's whites brightening; `still` holds it that far down instead.
 * Once ready, the marks fade and `positive` develops over it in the same place.
 */
@Composable
private fun Hero(
    picture: ImageBitmap?,
    key: Int,
    m: RollModel,
    sweeping: Boolean,
    still: Float?,
    positive: ImageBitmap?,
    marks: () -> Float,
    developed: () -> Float,
) {
    val s = DS.FilmStyle
    val t = PreparingStyle
    val reduced = reducedMotion()
    // The beam's place down the window, its presence, its glow's ink and the whites' rise: a new frame resets none.
    val y = remember { Animatable(still ?: 0f) }
    val lit = remember { Animatable(if (still != null) 1f else 0f) }
    val glow = remember { Animatable(s.beamGlowInk) }
    val bright = remember { Animatable(0f) }
    val passing by rememberUpdatedState(sweeping && !reduced && still == null)
    LaunchedEffect(Unit) {
        while (true) {
            snapshotFlow { passing }.first { it }
            val seen = m.measured.size
            y.snapTo(0f)
            glow.snapTo(s.beamGlowInk)
            val pass = launch {
                launch { lit.animateTo(1f, tween(DS.Motion.fadeInMs)) }
                // The beam is a clock, not a body: its pass is the one move timed, by the pace the roll keeps.
                y.animateTo(t.beamHold, tween(m.pace.passMs, easing = t.beamEasing))
                // The engine is late: the beam waits near the foot, its glow breathing.
                while (true) {
                    glow.animateTo(t.beamGlowLow, tween(t.beamBreathMs / 2, easing = t.breathEasing))
                    glow.animateTo(s.beamGlowInk, tween(t.beamBreathMs / 2, easing = t.breathEasing))
                }
            }
            snapshotFlow { m.measured.size != seen || !passing }.first { it }
            pass.cancelAndJoin()
            // The photo lands: the beam falls to the foot and goes out there.
            coroutineScope {
                launch { glow.animateTo(s.beamGlowInk, tween(t.beamLandMs)) }
                y.animateTo(1f, tween(t.beamLandMs, easing = FastOutLinearInEasing))
            }
            lit.animateTo(0f, tween(DS.Motion.fadeOutMs))
        }
    }
    // Each landing lifts the window's whites to full for a moment, a turned phone's new layout landing nothing.
    val landed = remember { intArrayOf(m.measured.size) }
    LaunchedEffect(m.measured.size) {
        val more = m.measured.size > landed[0]
        landed[0] = m.measured.size
        if (!more) return@LaunchedEffect
        bright.animateTo(1f, tween(t.brightInMs))
        delay(t.brightHoldMs)
        bright.animateTo(0f, tween(t.brightOutMs, easing = FastOutSlowInEasing))
    }
    Crossfade(picture to key, animationSpec = if (reduced) tween(t.stillFadeMs) else tween(), label = "hero") { (shown, _) ->
        if (shown == null) return@Crossfade Progress(null, Modifier.fillMaxWidth(0.5f))
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val density = LocalDensity.current
            // Laid as the measuring step lays it, so the frame stays where that step left it.
            val at = with(density) { filmRect(Size(maxWidth.toPx(), maxHeight.toPx()), IntSize(shown.width, shown.height), DS.Touch.edge.toPx()) }
            val (w, h) = at.width to at.height
            val sized = with(density) { Modifier.size(w.toDp(), h.toDp()) }
            val r = m.window
            val window = Rect(Offset((r.x * w).toFloat(), (r.y * h).toFloat()), Size((r.width * w).toFloat(), (r.height * h).toFloat()))
            // The negative on a light table: its light spilling softly past the frame.
            Box(sized.drawWithCache {
                val paint = android.graphics.Paint().apply {
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(DS.FilmStyle.tableGlow.toPx(), 0f, 0f, DS.Colour.white.copy(alpha = DS.FilmStyle.tableInk).toArgb())
                }
                onDrawBehind { drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) } }
            }) {
                Image(shown, null, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - developed() }, contentScale = ContentScale.Fit)
                val paths = remember { WindowPaths() }
                // The whites' rise is read as they are drawn: a landing draws the window again, composing nothing.
                Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = marks() }) {
                    measuringWindow(Rect(Offset.Zero, size), window, paths, bracketAlpha = lerp(t.bracketRest, 1f, bright.value))
                }
                // The beam, a line in its glow, kept inside the window and in a layer of its own: each frame of its
                // pass draws it again, not the picture under it.
                Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = marks() }) {
                    val on = lit.value
                    if (on <= 0f) return@Canvas
                    clipRect(window.left, window.top, window.right, window.bottom) {
                        val at = window.top + y.value * window.height
                        val reach = s.beamGlow.toPx()
                        val line = s.beamLine.toPx()
                        val dark = DS.Colour.white.copy(alpha = 0f)
                        drawRect(
                            Brush.verticalGradient(listOf(dark, DS.Colour.white.copy(alpha = glow.value * on), dark), at - reach / 2, at + reach / 2),
                            Offset(window.left, at - reach / 2),
                            Size(window.width, reach),
                        )
                        drawRect(DS.Ink.primary, Offset(window.left, at - line / 2), Size(window.width, line), alpha = on)
                    }
                }
                if (positive != null) Image(positive, null, Modifier.fillMaxSize().graphicsLayer { alpha = developed() }, contentScale = ContentScale.Fit)
            }
        }
    }
}

/**
 * The roll as a strip of film, its perforations even along both rails: each frame carries its edge print and takes its
 * negative as it lands; the strip runs on to keep the last landed in view.
 */
@Composable
private fun Strip(
    m: RollModel,
    photos: Int,
    latest: Shown?,
    finish: Finish,
    // The film stands where the roll is from its first frame, a turned phone's new layout included.
    list: LazyListState = rememberLazyListState(max(0, (latest?.photo ?: 0) - 1)),
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val colour = m.film == Film.COLOUR
    val base = if (colour) DS.FilmStyle.base else DS.FilmStyle.monoBase
    val edge = (if (colour) DS.FilmStyle.edgeInk else DS.FilmStyle.monoEdgeInk).let { it.copy(alpha = it.alpha * PreparingStyle.printInk) }
    val landed = remember(m.measured.size) { m.measured.associateBy { it.photo } }
    LaunchedEffect(latest?.photo) { latest?.let { list.animateScrollToItem(max(0, it.photo - 1)) } }
    // The frames in view, told to the model, which asks their positives for the finale.
    LaunchedEffect(list) { snapshotFlow { list.layoutInfo.visibleItemsInfo.map { it.index } }.collect { m.stripSeen = it } }
    val s = DS.FilmStyle
    val t = PreparingStyle
    val tall = t.railTop + s.frameHeight + t.railBottom
    val measurer = rememberTextMeasurer()
    val print = remember(edge) {
        TextStyle(color = edge, fontFamily = DS.Type.family, fontWeight = FontWeight.Medium, fontSize = t.printSize, letterSpacing = t.printTracking, fontFeatureSettings = "tnum")
    }
    val flat = stringResource(R.string.prep_flat)
    LazyRow(
        modifier.height(tall).drawBehind {
            drawRect(base)
            // The perforations, drawn once under the whole film at the scroll's own phase, the canvas showing
            // through: no frame parts them, and each hole stands on whole pixels of the film.
            val cell = (s.frameWidth + s.frameGap).roundToPx().toFloat()
            val pitch = cell / ((s.frameWidth + s.frameGap) / s.holePitch).roundToInt()
            val pad = (s.frameGap / 2).roundToPx().toFloat()
            val (hw, hh) = s.holeWidth.toPx() to s.holeHeight.toPx()
            val round = CornerRadius(s.holeRadius.toPx())
            val tops = floatArrayOf((t.railTop.toPx() - hh) / 2, (t.railTop + s.frameHeight + t.railHoleDrop).toPx())
            var k = 0
            while (true) {
                val x = holeX(k++, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset.toFloat(), cell, pad, pitch, hw).roundToInt().toFloat()
                if (x >= size.width) break
                for (top in tops) drawRoundRect(s.hole, Offset(x, top), Size(hw, hh), round)
            }
        },
        state = list,
        contentPadding = PaddingValues(horizontal = s.frameGap / 2),
    ) {
        items(photos, key = { it }) { i ->
            val word = if (i == m.flat) flat else null
            Box(
                Modifier.width(s.frameWidth + s.frameGap).height(tall).drawWithCache {
                    // The edge print, laid out once: decoration, so the font's scale leaves it at its size.
                    val fixed = Density(density, 1f)
                    val first = measurer.measure(word ?: "${i + 1}", print, density = fixed)
                    val second = measurer.measure(word ?: "${i + 1}A", print, density = fixed)
                    val frame = s.frameWidth.toPx()
                    val left = (size.width - frame) / 2
                    val band = (t.railTop + s.frameHeight + t.railHoleDrop + s.holeHeight + t.printGap).toPx()
                    // The figures stand on their cap height, centred in the band.
                    val cap = t.printCap * with(fixed) { t.printSize.toPx() }
                    val baseline = band + (t.printBand.toPx() + cap) / 2
                    val one = Offset(left + t.printFirst * frame - first.size.width / 2f, baseline - first.firstBaseline)
                    val two = Offset(left + t.printSecond * frame - second.size.width / 2f, baseline - second.firstBaseline)
                    // The arrow is drawn: the faces hold no such glyph, and another face's would break the print.
                    val tip = one.x - t.arrowGap.toPx()
                    val middle = baseline - cap / 2
                    val arrow = Path().apply {
                        moveTo(tip - t.arrowWidth.toPx(), middle - t.arrowHeight.toPx() / 2)
                        lineTo(tip, middle)
                        lineTo(tip - t.arrowWidth.toPx(), middle + t.arrowHeight.toPx() / 2)
                        close()
                    }
                    onDrawBehind {
                        drawPath(arrow, edge)
                        drawText(first, topLeft = one)
                        drawText(second, topLeft = two)
                    }
                },
                contentAlignment = Alignment.TopCenter,
            ) {
                val finale = finish.finale
                val slot = finale?.frames?.indexOf(i) ?: -1
                Frame(
                    landed[i],
                    Modifier.padding(top = t.railTop),
                    finale?.let { m.tiles[i] },
                    reveal = {
                        when {
                            finale == null -> 0f
                            finish.plain -> Timeline.fade(finish.t())
                            else -> Timeline.wipe(finish.t(), slot)
                        }
                    },
                    wipe = !finish.plain,
                )
            }
        }
    }
}

/**
 * The strip on a phone on its side: inside its column's margins, an end melting into the canvas while more of the roll
 * lies past it, whole at the roll's own ends.
 */
@Composable
private fun ContainedStrip(m: RollModel, photos: Int, latest: Shown?, finish: Finish) {
    val list = rememberLazyListState(max(0, (latest?.photo ?: 0) - 1))
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = OnItsSide.gutterWide)) {
        val cell = DS.FilmStyle.frameWidth + DS.FilmStyle.frameGap
        // How far the film runs past its window: until the row is laid, where it was set down says which ends have more.
        val past = cell * photos + DS.FilmStyle.frameGap - maxWidth
        val more by remember(list, past) {
            derivedStateOf {
                if (list.layoutInfo.totalItemsCount == 0) (list.firstVisibleItemIndex > 0 && past > Dp(0f)) to (cell * list.firstVisibleItemIndex < past)
                else list.canScrollBackward to list.canScrollForward
            }
        }
        val back by animateFloatAsState(if (more.first) 1f else 0f, tween(if (more.first) DS.Motion.fadeInMs else DS.Motion.fadeOutMs), label = "back")
        val ahead by animateFloatAsState(if (more.second) 1f else 0f, tween(if (more.second) DS.Motion.fadeInMs else DS.Motion.fadeOutMs), label = "ahead")
        Strip(m, photos, latest, finish, list, Modifier.fillMaxWidth().fadeEnds(vertical = false, back, ahead))
    }
}

/**
 * One frame of the strip, its negative grown in once measured; its `positive` drawn over it by `reveal`, wiped top to
 * bottom, or faded in where the finale is plain.
 */
@Composable
private fun Frame(shown: Shown?, modifier: Modifier = Modifier, positive: ImageBitmap? = null, reveal: () -> Float = { 0f }, wipe: Boolean = false) {
    val s = DS.FilmStyle
    val grown by animateFloatAsState(if (shown != null) 1f else 0f, tween(s.landMs), label = "land")
    // A frame landing flashes white, the flash fading as its negative settles.
    val flash = if (grown > 0f && grown < 1f) 1f - grown else 0f
    Box(
        modifier.size(s.frameWidth, s.frameHeight).clip(RoundedCornerShape(s.frameRadius)).drawBehind { drawRect(DS.Colour.ground) }
            .drawWithContent {
                drawContent()
                if (flash > 0f) drawRect(DS.Ink.full.copy(alpha = flash), style = Stroke(DS.FilmStyle.beamLine.toPx() * 2))
            },
        contentAlignment = Alignment.Center,
    ) {
        val negative = shown?.negative
        if (negative != null) {
            Image(
                negative,
                null,
                Modifier.fillMaxSize().scale(s.landFrom + (1f - s.landFrom) * grown).alpha(grown * if (shown.voted) 1f else s.unvoted),
                contentScale = ContentScale.Crop,
            )
        }
        if (positive != null && shown != null) {
            Image(
                positive,
                null,
                Modifier.fillMaxSize().graphicsLayer { alpha = if (wipe) 1f else reveal() }.drawWithContent {
                    if (wipe) clipRect(bottom = size.height * reveal()) { this@drawWithContent.drawContent() } else drawContent()
                },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** The wall clock a finish is said against: the phone's, a fixed one in the shots so their times never drift. */
val LocalWall = staticCompositionLocalOf<() -> Long> { System::currentTimeMillis }

/**
 * Whether to go on or stop, the safe choice the card's one blue: Continue full width over a neutral Stop, the note
 * saying from the run what a stop loses and when it would have been ready.
 */
@Composable
private fun StopQuestion(m: RollModel, done: Int, total: Int, time: Said?, readyBy: Estimate, kept: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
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
        Key(stringResource(R.string.stop)) {
            kept()
            m.stop()
        }
    }
}

/**
 * The leave hint's opacity: once a Prepare, `leaveAfterMs` after it began and only when the finish lies more than
 * `leaveOverMs` away, faded in, held `leaveHoldMs`, faded out, never again for that run.
 */
@Composable
private fun leaveHint(m: RollModel, begunAt: Long?): State<Float> {
    val s = DS.FilmStyle
    var hinted by rememberSaveable(begunAt) { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(begunAt) {
        val at = begunAt ?: return@LaunchedEffect
        if (hinted) return@LaunchedEffect
        delay(max(0L, at + s.leaveAfterMs - SystemClock.elapsedRealtime()))
        val e = m.readyBy.first { it !is Estimate.Estimating }
        if (e !is Estimate.Ready || e.at - SystemClock.elapsedRealtime() <= s.leaveOverMs) return@LaunchedEffect
        hinted = true
        shown = true
        delay(s.leaveHoldMs)
        shown = false
    }
    return fade(shown)
}

/** The finish: its words in the secondary ink, its time in the primary; a new one handed over as the old rises out. */
@Composable
private fun Time(said: Said?) {
    Handover(said, align = Alignment.BottomEnd, rise = { _, _ -> DS.FilmStyle.countRise }) { shown ->
        BasicText(shown?.let(::lit) ?: AnnotatedString(""), style = textStyle(TextRole.CAPTION, Tone.SECONDARY), maxLines = 1)
    }
}

/** `said` with its value in the primary ink. */
private fun lit(said: Said): AnnotatedString = buildAnnotatedString {
    val v = said.value
    if (v.isEmpty()) return@buildAnnotatedString append(said.text)
    append(said.text.substring(0, v.first))
    withStyle(SpanStyle(color = ink(Tone.PRIMARY))) { append(said.text.substring(v.first, v.last + 1)) }
    append(said.text.substring(v.last + 1))
}
