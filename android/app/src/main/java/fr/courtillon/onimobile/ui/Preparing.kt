package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.fillMaxHeight

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.animateHandover
import fr.courtillon.onimobile.ds.animatePop
import fr.courtillon.onimobile.ds.beam
import fr.courtillon.onimobile.ds.settleTo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Head
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.part
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.times
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.noticeRoom
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.FigureRole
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
 * The roll being prepared: the frame just read large under the measuring window, its beam sweeping it while the next is
 * read; the count turning over, the time left; the roll's strip of film filling with each negative as it is measured.
 * A stop is asked first, the question already up when `asked`.
 */
@Composable
fun PreparingStep(m: RollModel, asked: Boolean = false) {
    val p = m.progress
    val photos = m.roll?.photos?.size ?: 0
    val total = p?.total?.toInt()?.takeIf { it > 0 } ?: (photos - if (m.flat != null) 1 else 0)
    val done = max(m.measured.size, p?.done?.toInt() ?: 0).coerceAtMost(max(total, 0))
    val latest = m.measured.lastOrNull()
    val haptics = LocalHaptics.current
    // A light tick as each frame lands, so the hand feels the roll go by.
    LaunchedEffect(m.measured.size) { if (m.measured.isNotEmpty()) haptics.tick() }
    // A Prepare runs for minutes and a stop discards it: the key and the Back gesture both ask first.
    var stopping by remember { mutableStateOf(asked) }
    BackHandler(m.step == Step.PREPARING) { stopping = true }
    val film = stringResource(if (m.film == Film.COLOUR) R.string.film_colour else R.string.film_bw)
    val head = @Composable {
        Head(stringResource(R.string.prep_head, film, pluralStringResource(R.plurals.photos, total, total)), m.roll?.name ?: "")
        // Its notices just under it.
        Box(Modifier.fillMaxWidth().noticeRoom())
    }
    // Until the first frame lands, the frame the window was laid on stands in.
    val hero = @Composable { modifier: Modifier ->
        Box(modifier.padding(DS.Touch.edge), contentAlignment = Alignment.Center) { Hero(latest?.negative ?: m.frame, latest?.photo ?: -1, m) }
    }
    // The count, the bar and the film one under another by their roles, the stop key at the screen's foot.
    val count = @Composable {
        Stack(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().gutters()) {
                val name = latest?.let { m.roll?.photos?.getOrNull(it.photo) }?.substringAfterLast('/') ?: ""
                Label(name, Modifier.fillMaxWidth(), role = TextRole.CAPTION, tone = Tone.SECONDARY)
                // The total and the time left stand on the big count's baseline, never closer than a line's air.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arranged.inline) {
                    Row(Modifier.alignBy(LastBaseline)) {
                        Count(done, total, Modifier.alignByBaseline())
                        Label(stringResource(R.string.count_of, total), Modifier.alignByBaseline(), role = TextRole.HEADING, tone = Tone.SECONDARY)
                    }
                    Column(Modifier.weight(1f).alignBy(LastBaseline), horizontalAlignment = Alignment.End) {
                        Figure(if (total > 0) stringResource(R.string.percent, (100f * done / total).roundToInt()) else "", stringResource(R.string.percent, 100))
                        TimeLeft(m, done, total)
                    }
                }
            }
            Progress(if (total > 0) done.toFloat() / total else null, Modifier.fillMaxWidth().gutters())
            Strip(m, photos, latest)
            Button(stringResource(R.string.stop), Modifier.fillMaxWidth().gutters().footKeys().part(Part.FOOT), kind = ButtonKind.KEYCAP) { stopping = true }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeVertical()) {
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
    // Going on is the safe choice, so it is the dialog's blue; a stop discards the Prepare.
    if (stopping) Dialog(stringResource(R.string.stop_title), stringResource(R.string.stop_note), { stopping = false }) {
        Key(stringResource(R.string.keep_going), ButtonKind.ACCENT) { stopping = false }
        Key(stringResource(R.string.stop)) {
            stopping = false
            m.stop()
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
    // Room for its longest words from the start, so the line's right edge holds as it counts down.
    val longest = listOf(stringResource(R.string.prep_reading), stringResource(R.string.prep_writing), left(LEFT_S), left(LEFT_MIN_S)).maxBy { it.length }
    Figure(said, longest, tone = Tone.SECONDARY)
}

/** The count in the title face, each new figure sliding up over the last, in a box as wide as the total's. */
@Composable
private fun Count(done: Int, total: Int, modifier: Modifier = Modifier) {
    Handover(done, modifier, rise = { _, _ -> DS.FilmStyle.countRise }) { n ->
        Figure(stringResource(R.string.count, n), stringResource(R.string.count, total), role = FigureRole.Z_FIGURE)
    }
}

/**
 * The frame just measured, as its negative was read, the measuring window laid over it and the beam sweeping the
 * window, a new frame dissolving over the last.
 */
@Composable
private fun Hero(picture: ImageBitmap?, key: Int, m: RollModel) {
    val across by beam()
    Handover(picture to key) { (shown, _) ->
        if (shown == null) return@Handover Progress(null, Modifier.fillMaxWidth(0.5f))
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val density = LocalDensity.current
            val (bw, bh) = with(density) { maxWidth.toPx() to maxHeight.toPx() }
            val scale = min(bw / shown.width, bh / shown.height)
            val (w, h) = shown.width * scale to shown.height * scale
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
                Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                val paths = remember { WindowPaths() }
                Canvas(Modifier.fillMaxSize()) { measuringWindow(Rect(Offset.Zero, size), window, paths) }
                // The beam, a line with its glow sweeping the window down and back while the roll is read, in a layer of
                // its own: each frame of its sweep draws it again, not the picture under it.
                Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                    val y = window.top + across * window.height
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
        }
    }
}

/**
 * The roll as a strip of film, perforated along both edges: each frame its number in the edge's print until its
 * negative lands and grows into its place; the strip runs on to keep the last landed in view.
 */
@Composable
private fun Strip(m: RollModel, photos: Int, latest: Shown?) {
    val colour = m.film == Film.COLOUR
    val base = if (colour) DS.FilmStyle.base else DS.FilmStyle.monoBase
    val edge = if (colour) DS.FilmStyle.edgeInk else DS.FilmStyle.monoEdgeInk
    val landed = remember(m.measured.size) { m.measured.associateBy { it.photo } }
    // The film stands where the roll is from its first frame, a turned phone's new layout included.
    val list = rememberLazyListState(max(0, (latest?.photo ?: 0) - 1))
    LaunchedEffect(latest?.photo) { latest?.let { list.settleTo(max(0, it.photo - 1)) } }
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
                Frame(landed[i], i, i == m.flat, edge)
            }
        }
    }
}

/** One frame of the strip: its negative grown in once measured, else its number; the flat-field's marked Flat. */
@Composable
private fun Frame(shown: Shown?, index: Int, flat: Boolean, edge: Color) {
    val s = DS.FilmStyle
    // Its size lands on a pop; its light, the number giving way to the negative, is handed over.
    val grown by animatePop(if (shown != null) 1f else 0f)
    val seen by animateHandover(if (shown != null) 1f else 0f)
    // A frame landing flashes white, the flash fading as its negative comes in.
    val flash = if (seen > 0f && seen < 1f) 1f - seen else 0f
    Box(
        Modifier.size(s.frameWidth, s.frameHeight).clip(RoundedCornerShape(s.frameRadius)).drawBehind { drawRect(DS.Colour.ground) }
            .drawWithContent {
                drawContent()
                if (flash > 0f) drawRect(DS.Ink.full.copy(alpha = flash), style = Stroke(DS.FilmStyle.beamLine.toPx() * 2))
            },
        contentAlignment = Alignment.Center,
    ) {
        val word = if (flat) stringResource(R.string.prep_flat) else stringResource(R.string.frame_number, index + 1)
        BasicText(word, Modifier.alpha(1f - seen), style = DS.Type.clamped(DS.Type.railPrint).copy(color = edge))
        val negative = shown?.negative
        if (negative != null) {
            Image(
                negative,
                null,
                Modifier.fillMaxSize().scale(s.landFrom + (1f - s.landFrom) * grown).alpha(seen * if (shown.voted) 1f else s.unvoted),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** The longest time left said in seconds, and a long one in minutes: the widths a time left is given. */
private const val LEFT_S = 119
private const val LEFT_MIN_S = 5970

/** The time a Prepare has left, in seconds under two minutes, in minutes past them. */
@Composable
private fun left(seconds: Int): String =
    if (seconds < 120) stringResource(R.string.prep_left, seconds) else stringResource(R.string.prep_left_minutes, (seconds + 30) / 60)
