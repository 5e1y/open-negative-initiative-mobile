package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.fillMaxHeight

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.Finale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LastBaseline
import fr.courtillon.onimobile.ds.safeVertical
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.times
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.measuringWindow
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Shown
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.delay
import uniffi.oni_mobile_ffi.Film
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The roll being prepared: the frame just read under the window's beam, the count, the time left, the strip filling
 * with negatives; a stop asked first (up when `asked`). Once ready, its finale, its clock frozen at `at` if given.
 */
@Composable
fun PreparingStep(m: RollModel, asked: Boolean = false, at: Float? = null) {
    val p = m.progress
    val finale = m.finale
    val photos = m.roll?.photos?.size ?: 0
    val total = finale?.total ?: p?.total?.toInt()?.takeIf { it > 0 } ?: (photos - if (m.flat != null) 1 else 0)
    val done = finale?.measured ?: max(m.measured.size, p?.done?.toInt() ?: 0).coerceAtMost(max(total, 0))
    val latest = m.measured.lastOrNull()
    val haptics = LocalHaptics.current
    // A light tick as each frame lands, so the hand feels the roll go by.
    LaunchedEffect(m.measured.size) { if (m.measured.isNotEmpty()) haptics.tick() }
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
    // A run that ends while the question is up, ready or refused, takes it away.
    LaunchedEffect(finale, m.step) { if (finale != null || m.step != Step.PREPARING) stopping = false }
    BackHandler(m.step == Step.PREPARING) { if (m.finale != null) m.handOver() else stopping = true }
    val film = stringResource(if (m.film == Film.COLOUR) R.string.film_colour else R.string.film_bw)
    val turned = { if (finale == null) 0f else Timeline.eyebrow(t()) }
    val developed = { if (finale == null) 0f else Timeline.hero(t(), plain) }
    val head = @Composable {
        Column(Modifier.padding(horizontal = DS.Touch.edge, vertical = DS.Space.l), verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
            Box {
                Label(
                    stringResource(R.string.prep_head, film, pluralStringResource(R.plurals.photos, total, total)),
                    Modifier.graphicsLayer { alpha = 1f - turned() },
                    role = TextRole.VALUE,
                    tone = Tone.SECONDARY,
                )
                if (finale != null) Label(ready(finale), Modifier.graphicsLayer { alpha = turned() }, role = TextRole.VALUE, tone = Tone.SECONDARY)
            }
            Label(m.roll?.name ?: "", role = TextRole.HEADING, wrap = true)
        }
    }
    // Until the first frame lands, the frame the window was laid on stands in; once ready, the editor's first photo.
    val hero = @Composable { modifier: Modifier ->
        Box(modifier.padding(DS.Touch.edge), contentAlignment = Alignment.Center) {
            Hero(
                latest?.negative ?: m.frame,
                latest?.photo ?: -1,
                m,
                finale?.let { m.tiles[it.first] },
                marks = { if (finale == null) 1f else Timeline.fadeOut(t()) },
                developed = developed,
            )
        }
    }
    val count = @Composable {
        // The big frame's name, the editor's first photo once it develops there.
        val name = { i: Int? -> i?.let { m.roll?.photos?.getOrNull(it) }?.substringAfterLast('/') ?: "" }
        Box(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge)) {
            Label(name(latest?.photo), Modifier.graphicsLayer { alpha = 1f - developed() }, role = TextRole.VALUE, tone = Tone.SECONDARY)
            if (finale != null) Label(name(finale.first), Modifier.graphicsLayer { alpha = developed() }, role = TextRole.VALUE, tone = Tone.SECONDARY)
        }
        // The total and the time left stand on the big count's baseline; once ready, a check and the time it took.
        Row(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge)) {
            Count(done, Modifier.alignByBaseline())
            Total(
                total,
                finale != null,
                out = { if (finale == null) 0f else Timeline.totalOut(t(), plain) },
                check = { Timeline.checkIn(t(), reduced) },
                modifier = Modifier.alignByBaseline(),
            )
            Box(Modifier.weight(1f))
            Box(Modifier.alignBy(LastBaseline), contentAlignment = Alignment.BottomEnd) {
                Column(Modifier.graphicsLayer { alpha = 1f - turned() }, horizontalAlignment = Alignment.End) {
                    Label(if (total > 0) stringResource(R.string.percent, (100f * done / total).roundToInt()) else "", role = TextRole.SECTION)
                    TimeLeft(m, done, total)
                }
                if (finale != null) Label(took(finale), Modifier.graphicsLayer { alpha = turned() }, role = TextRole.VALUE)
            }
        }
        Progress(if (finale != null) 1f else if (total > 0) done.toFloat() / total else null, Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge, vertical = DS.Space.s))
        Strip(m, photos, latest, finale, t, plain)
        Box(Modifier.fillMaxWidth().padding(DS.Touch.edge)) {
            val held = finale?.held == true
            // Nothing is left to stop once ready: the key fades, and a tap on it opens the roll as anywhere else.
            Button(
                stringResource(R.string.stop),
                Modifier.fillMaxWidth().graphicsLayer {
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
            Column(Modifier.width(DS.DialStyle.sheetSide).fillMaxHeight()) {
                head()
                Box(Modifier.weight(1f))
                count()
            }
        } else Column(Modifier.fillMaxSize()) {
            head()
            hero(Modifier.weight(1f).fillMaxWidth())
            count()
        }
    }
    if (stopping && finale == null) {
        if (m.measured.isEmpty()) StopDialog(m) { stopping = false } else CommitDialog(m, total) { stopping = false }
    }
}

/** Before a frame is measured: going on is the safe choice, so it is the dialog's blue; a stop discards the Prepare. */
@Composable
private fun StopDialog(m: RollModel, close: () -> Unit) {
    Dialog(stringResource(R.string.stop_title), stringResource(R.string.stop_note), close) {
        Button(stringResource(R.string.stop), kind = ButtonKind.KEYCAP) {
            close()
            m.stop()
        }
        Button(stringResource(R.string.keep_going), kind = ButtonKind.ACCENT) { close() }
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
    val note = if (enough) R.plurals.stop_commit_note else R.plurals.stop_measured_note
    Dialog(stringResource(R.string.stop_now), pluralStringResource(note, read, read, total), close, stacked = true) {
        Button(stringResource(R.string.keep_going), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { close() }
        Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Button(pluralStringResource(R.plurals.stop_commit, read, read), Modifier.fillMaxWidth(), kind = ButtonKind.KEYCAP, enabled = enough) {
                close()
                m.commit()
            }
            if (!enough) Label(stringResource(R.string.stop_too_few), Modifier.fillMaxWidth(), role = TextRole.VALUE, tone = Tone.SECONDARY, centred = true)
        }
        Button(stringResource(R.string.stop_discard), Modifier.fillMaxWidth(), kind = ButtonKind.PLAIN) {
            close()
            m.stop()
        }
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
            Label(
                " / $total",
                Modifier.graphicsLayer { alpha = 1f - out() }.drawWithContent { translate(top = out() * s.slide.toPx()) { this@drawWithContent.drawContent() } },
                role = TextRole.SECTION,
                tone = Tone.SECONDARY,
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
        val gap = DS.Space.s.roundToPx()
        // The disc stands on the words' baseline, where the total stood.
        val base = words[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: words.height
        layout(max(words.width, gap + (disc?.width ?: 0)), words.height) {
            words.place(0, 0)
            disc?.place(gap, base - disc.height)
        }
    }
}

/** What the Prepare has left to do, its clock ticking here alone so the screen around it is not composed again. */
@Composable
private fun TimeLeft(m: RollModel, done: Int, total: Int) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            now = SystemClock.elapsedRealtime()
        }
    }
    val spent = (now - m.prepareBegan) / 1000f
    val said = when {
        done == 0 -> stringResource(R.string.prep_reading)
        done >= total -> stringResource(R.string.prep_writing)
        else -> left(max(1, (spent / done * (total - done)).roundToInt()))
    }
    Label(said, role = TextRole.VALUE, tone = Tone.SECONDARY)
}

/** The count in the title face, each new figure sliding up over the last. */
@Composable
private fun Count(done: Int, modifier: Modifier = Modifier) {
    val style = textStyle(TextRole.HEADING).copy(fontSize = DS.FilmStyle.count, lineHeight = DS.FilmStyle.countLine)
    AnimatedContent(
        done,
        modifier,
        transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
        label = "count",
    ) { n -> BasicText("%02d".format(n), style = style) }
}

/**
 * The frame just measured, as its negative was read, the measuring window laid over it and the beam sweeping the
 * window, a new frame dissolving over the last; once ready, the marks fading and `positive` developing over it.
 */
@Composable
private fun Hero(picture: ImageBitmap?, key: Int, m: RollModel, positive: ImageBitmap?, marks: () -> Float, developed: () -> Float) {
    val fading by rememberUpdatedState(marks)
    // The beam stops once its marks are gone, so a finale held for minutes draws nothing it cannot see.
    val swept by remember { derivedStateOf { fading() > 0f } }
    Crossfade(picture to key, label = "hero") { (shown, _) ->
        if (shown == null) return@Crossfade Progress(null, Modifier.fillMaxWidth(0.5f))
        OnTable(shown, Modifier.graphicsLayer { alpha = 1f - developed() }) { w, h ->
            val r = m.window
            val window = Rect(Offset((r.x * w).toFloat(), (r.y * h).toFloat()), Size((r.width * w).toFloat(), (r.height * h).toFloat()))
            val paths = remember { WindowPaths() }
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = marks() }) { measuringWindow(Rect(Offset.Zero, size), window, paths) }
            if (swept) Beam(window, marks)
        }
    }
    if (positive != null) OnTable(positive, Modifier.graphicsLayer { alpha = developed() })
}

/** `picture` fitted whole on a light table, its light spilling softly past the frame; `over` laid on it, `w` by `h` px. */
@Composable
private fun OnTable(picture: ImageBitmap, modifier: Modifier = Modifier, over: @Composable (w: Float, h: Float) -> Unit = { _, _ -> }) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val (bw, bh) = with(density) { maxWidth.toPx() to maxHeight.toPx() }
        val scale = min(bw / picture.width, bh / picture.height)
        val (w, h) = picture.width * scale to picture.height * scale
        val sized = with(density) { Modifier.size(w.toDp(), h.toDp()) }
        Box(sized.drawWithCache {
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(DS.FilmStyle.tableGlow.toPx(), 0f, 0f, DS.Colour.white.copy(alpha = DS.FilmStyle.tableInk).toArgb())
            }
            onDrawBehind { drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) } }
        }) {
            Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            over(w, h)
        }
    }
}

/**
 * The beam, a line with its glow sweeping the window down and back while the roll is read, in a layer of its own:
 * each frame of its sweep draws it again, not the picture under it.
 */
@Composable
private fun Beam(window: Rect, alpha: () -> Float) {
    val sweep = rememberInfiniteTransition(label = "beam")
    val beam by sweep.animateFloat(0f, 1f, infiniteRepeatable(tween(DS.FilmStyle.beamMs, easing = LinearEasing), RepeatMode.Reverse), label = "beam")
    Canvas(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha() }) {
        val y = window.top + beam * window.height
        val glow = DS.FilmStyle.beamGlow.toPx()
        val ink = DS.Ink.full
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, ink.copy(alpha = DS.FilmStyle.beamGlowInk), Color.Transparent), y - glow / 2, y + glow / 2),
            Offset(window.left, y - glow / 2),
            Size(window.width, glow),
        )
        drawRect(ink, Offset(window.left, y - DS.FilmStyle.beamLine.toPx() / 2), Size(window.width, DS.FilmStyle.beamLine.toPx()))
    }
}

/**
 * The roll as a strip of perforated film, each frame's number in the edge's print until its negative grows in, the last
 * landed kept in view; once ready, the frames in view wipe to positives one after another.
 */
@Composable
private fun Strip(m: RollModel, photos: Int, latest: Shown?, finale: Finale?, t: () -> Float, plain: Boolean) {
    val colour = m.film == Film.COLOUR
    val base = if (colour) DS.FilmStyle.base else DS.FilmStyle.monoBase
    val edge = if (colour) DS.FilmStyle.edgeInk else DS.FilmStyle.monoEdgeInk
    val landed = remember(m.measured.size) { m.measured.associateBy { it.photo } }
    // The film stands where the roll is from its first frame, a turned phone's new layout included.
    val list = rememberLazyListState(max(0, (latest?.photo ?: 0) - 1))
    LaunchedEffect(latest?.photo) { latest?.let { list.animateScrollToItem(max(0, it.photo - 1)) } }
    // The frames in view, told to the model, which asks their positives for the finale.
    LaunchedEffect(list) { snapshotFlow { list.layoutInfo.visibleItemsInfo.map { it.index } }.collect { m.stripSeen = it } }
    val s = DS.FilmStyle
    LazyRow(
        Modifier.fillMaxWidth().height(s.frameHeight + 2 * s.rail).drawBehind { drawRect(base) },
        state = list,
        contentPadding = PaddingValues(horizontal = s.frameGap / 2),
    ) {
        items(photos, key = { it }) { i ->
            Box(
                Modifier.width(s.frameWidth + s.frameGap).height(s.frameHeight + 2 * s.rail).drawBehind {
                    // The perforations, a pitch apart along both rails, the canvas showing through.
                    val (hw, hh, pitch) = Triple(s.holeWidth.toPx(), s.holeHeight.toPx(), s.holePitch.toPx())
                    val rail = s.rail.toPx()
                    var x = (pitch - hw) / 2
                    while (x + hw <= size.width) {
                        for (top in listOf((rail - hh) / 2, size.height - rail + (rail - hh) / 2)) {
                            drawRoundRect(s.hole, Offset(x, top), Size(hw, hh), CornerRadius(s.holeRadius.toPx()))
                        }
                        x += pitch
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                val slot = finale?.frames?.indexOf(i) ?: -1
                Frame(
                    landed[i],
                    i,
                    i == m.flat,
                    edge,
                    finale?.let { m.tiles[i] },
                    reveal = {
                        when {
                            finale == null -> 0f
                            plain -> Timeline.fade(t())
                            else -> Timeline.wipe(t(), slot)
                        }
                    },
                    wipe = !plain,
                )
            }
        }
    }
}

/**
 * One frame of the strip: its negative grown in once measured, else its number; the flat-field's marked Flat. Its
 * `positive` drawn over it by `reveal`, wiped top to bottom, or faded in where the finale is plain.
 */
@Composable
private fun Frame(shown: Shown?, index: Int, flat: Boolean, edge: Color, positive: ImageBitmap?, reveal: () -> Float, wipe: Boolean) {
    val s = DS.FilmStyle
    val grown by animateFloatAsState(if (shown != null) 1f else 0f, tween(s.landMs), label = "land")
    // A frame landing flashes white, the flash fading as its negative settles.
    val flash = if (grown > 0f && grown < 1f) 1f - grown else 0f
    Box(
        Modifier.size(s.frameWidth, s.frameHeight).clip(RoundedCornerShape(s.frameRadius)).drawBehind { drawRect(DS.Colour.ground) }
            .drawWithContent {
                drawContent()
                if (flash > 0f) drawRect(DS.Ink.full.copy(alpha = flash), style = Stroke(DS.FilmStyle.beamLine.toPx() * 2))
            },
        contentAlignment = Alignment.Center,
    ) {
        val word = if (flat) stringResource(R.string.prep_flat) else "${index + 1}"
        BasicText(word, Modifier.alpha(1f - grown), style = textStyle(TextRole.VALUE).copy(color = edge))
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

/** The time a Prepare has left, in seconds under two minutes, in minutes past them. */
@Composable
private fun left(seconds: Int): String =
    if (seconds < 120) stringResource(R.string.prep_left, seconds) else stringResource(R.string.prep_left_minutes, (seconds + 30) / 60)
