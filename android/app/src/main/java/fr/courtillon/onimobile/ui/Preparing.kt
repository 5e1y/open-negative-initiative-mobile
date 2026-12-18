package fr.courtillon.onimobile.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.roll.readyText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.FilmScroll
import fr.courtillon.onimobile.ds.FilmStrip
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.WindowLook
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.ink
import fr.courtillon.onimobile.ds.measuringWindow
import fr.courtillon.onimobile.ds.rememberFilmScroll
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.Estimate
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Said
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.headFacts
import kotlinx.coroutines.flow.drop
import uniffi.oni_mobile_ffi.Film
import kotlin.math.max
import kotlin.math.min

/** The wall clock a finish is said against: the phone's, a fixed one in the shots so their times never drift. */
val LocalWall = staticCompositionLocalOf<() -> Long> { System::currentTimeMillis }

/**
 * The roll being prepared: its name and what it is, the frame just read under the decided window, then at the foot
 * its file, the count and the finish, the film filling frame by frame over its gauge, and a quiet Stop that asks
 * first, the question already up when `asked` or when the notification asks it. `scroll` lays the film where told.
 */
@Composable
fun PreparingStep(m: RollModel, asked: Boolean = false, scroll: FilmScroll? = null) {
    val run by m.run.collectAsState()
    val readyBy by m.readyBy.collectAsState()
    val photos = m.roll?.photos?.size ?: 0
    val total = run?.total?.takeIf { it > 0 } ?: (photos - if (m.flat != null) 1 else 0)
    val begun = run?.begun == true
    // Away, the film holds what it last showed; back on screen it catches up at once, felt once.
    val here = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.STARTED)
    val heldAt = remember(here) { m.measured.size }
    val seen = if (here) m.measured.size else heldAt
    val done = max(seen, if (here) run?.done ?: 0 else 0).coerceAtMost(max(total, 0))
    val latest = m.measured.getOrNull(seen - 1)
    val haptics = LocalHaptics.current
    val landings by rememberUpdatedState(seen)
    // One tick a landing, a burst read in one poll felt once.
    LaunchedEffect(m, haptics) {
        var last = 0L
        snapshotFlow { landings }.drop(1).collect {
            val now = SystemClock.uptimeMillis()
            if (it > 0 && now - last >= DS.FilmStyle.landTickMs) {
                haptics.tick()
                last = now
            }
        }
    }
    // A Prepare runs for minutes and a stop discards it: the key, Back and the notification all ask first.
    var stopping by remember { mutableStateOf(asked) }
    LaunchedEffect(m.askingStop) {
        if (m.askingStop) {
            stopping = true
            m.askingStop = false
        }
    }
    LaunchedEffect(run?.over) { if (run?.over == true) stopping = false }
    BackHandler(m.step == Step.PREPARING) { stopping = true }
    val hint = leaveHint(m, run?.begunAt)

    val name = m.roll?.name?.takeIf { it.isNotBlank() } ?: m.folder?.substringAfterLast('/').orEmpty()
    val stock = m.brands.flatMap { it.stocks }.firstOrNull { it.key == m.stock }?.name
    val type = stringResource(if (m.film == Film.COLOUR) R.string.film_colour else R.string.film_bw)
    val eyebrow = stringResource(R.string.prep_head, headFacts(type, stock, name), pluralStringResource(R.plurals.photos, total, total))
    val context = LocalContext.current
    val wall = LocalWall.current
    val time = remember(readyBy, context) { readyText(context, readyBy, wall()) }
    val file = latest?.let { m.roll?.photos?.getOrNull(it.photo)?.substringAfterLast('/') }
        ?: if ((readyBy as? Estimate.Estimating)?.slow == true) stringResource(R.string.prep_slow_first) else ""
    val landed = remember(seen) { m.measured.take(seen).associateBy { it.photo } }
    val film = scroll ?: rememberFilmScroll(max(0, (latest?.photo ?: 0) - 1))
    val side = gutter()

    PreparingLayout(
        gutter = side,
        header = {
            Column(verticalArrangement = Arranged.lines) {
                Label(eyebrow, role = TextRole.CAPTION, tone = Tone.SECONDARY)
                BasicText(name, style = textStyle(TextRole.HEADING), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        // Until the first frame lands, the frame the window was laid on stands in.
        hero = { Hero(latest?.negative ?: m.frame, latest?.photo ?: -1, m, begun) },
        filename = { Readout(file) },
        count = {
            Row {
                Count(done, Modifier.alignByBaseline())
                Label(" / $total", Modifier.alignByBaseline(), role = TextRole.SECTION, tone = Tone.SECONDARY)
            }
        },
        time = { Time(time) },
        film = {
            FilmStrip(
                frames = photos,
                flat = m.flat,
                landed = { landed[it] },
                colour = m.film == Film.COLOUR,
                scroll = film,
                description = pluralStringResource(R.plurals.strip_a11y, done, done, total),
                latest = latest?.photo,
                pad = side,
            )
        },
        hint = { Label(stringResource(R.string.prep_leave), Modifier.graphicsLayer { alpha = hint.value }, role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true) },
        stop = { Button(stringResource(R.string.stop), icon = Icons.cross, kind = ButtonKind.QUIET) { stopping = true } },
        modifier = Modifier.fillMaxSize().safeVertical().clearsCutout(),
    )
    if (stopping) StopQuestion(m, done, total, time, readyBy) { stopping = false }
}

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
    Dialog(stringResource(R.string.stop_title), note, kept) {
        Column(Modifier.weight(1f), verticalArrangement = Arranged.keys) {
            Button(stringResource(R.string.keep_going), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT, clicked = kept)
            Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.KEYCAP) {
                kept()
                m.stop()
            }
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
    return animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) DS.Motion.fadeInMs else DS.Motion.fadeOutMs), label = "leave")
}

/**
 * The screen in one measure: upright, the header, the hero hung under it, and the readout at the foot (name, count
 * and time on one baseline or the time under the count when they do not fit, the film edge to edge, Stop, the leave
 * hint just above it); on its side, the hero beside a column holding the header at its top and the readout at its foot,
 * the film running off right. Everything keeps `gutter` from the sides.
 */
@Composable
private fun PreparingLayout(
    gutter: Dp,
    header: @Composable () -> Unit,
    hero: @Composable () -> Unit,
    filename: @Composable () -> Unit,
    count: @Composable () -> Unit,
    time: @Composable () -> Unit,
    film: @Composable () -> Unit,
    hint: @Composable () -> Unit,
    stop: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(listOf(header, hero, filename, count, time, film, hint, stop), modifier) { slots, c ->
        val (w, h) = c.maxWidth to c.maxHeight
        val landscape = w > h
        val s = DS.FilmStyle
        val edge = gutter.roundToPx()
        val top = DS.FilmStyle.head.roundToPx()
        val column = if (landscape) min(DS.DialStyle.sheetSide.roundToPx(), w / 2) else w
        val left = w - column
        val words = Constraints(maxWidth = max(0, column - 2 * edge))
        val head = slots[0].first().measure(words)
        val name = slots[2].first().measure(words)
        val counted = slots[3].first().measure(words)
        val said = slots[4].first().measure(words)
        val strip = slots[5].first().measure(Constraints.fixedWidth(column))
        val told = slots[6].first().measure(words)
        val key = slots[7].first().measure(Constraints(maxWidth = column))
        // The time stands on the count's first baseline at the end, or under the count when the two do not fit a row.
        val gap = DS.Space.m.roundToPx()
        val fits = counted.width + gap + said.width <= column - 2 * edge
        val (countY, timeY, row) = if (fits) {
            val line = max(counted.baseline(), said.baseline())
            val (cy, ty) = line - counted.baseline() to line - said.baseline()
            Triple(cy, ty, max(cy + counted.height, ty + said.height))
        } else {
            val ty = counted.height + DS.Space.xs.roundToPx()
            Triple(0, ty, ty + said.height)
        }
        // The hint's room is kept whether it shows or not, so nothing moves as it comes and goes.
        val hintGap = s.hintGap.roundToPx()
        val stopGap = max(s.stopGap.roundToPx(), told.height + 2 * hintGap)
        val rest = row + s.countGap.roundToPx() + strip.height + stopGap + key.height + edge
        // Where the column cannot hold the header and the whole readout (on its side, large type), the file's name goes first.
        val named = top + head.height + top + name.height + s.nameGap.roundToPx() + rest <= h || !landscape
        val readout = rest + if (named) name.height + s.nameGap.roundToPx() else 0
        val heroTop = if (landscape) edge else top + head.height + top
        val heroBottom = if (landscape) h - edge else h - readout - top
        val heroWidth = (if (landscape) left else w) - 2 * edge
        val heroHeight = max(0, heroBottom - heroTop)
        val picture = slots[1].first().measure(Constraints(maxWidth = max(0, heroWidth), maxHeight = heroHeight))
        layout(w, h) {
            head.place(left + edge, top)
            // Upright the hero hangs under the header, the height it leaves falling as air above the readout.
            picture.place(edge + (heroWidth - picture.width) / 2, heroTop + if (landscape) (heroHeight - picture.height) / 2 else 0)
            var y = h - readout
            if (named) {
                name.place(left + edge, y)
                y += name.height + s.nameGap.roundToPx()
            }
            counted.place(left + edge, y + countY)
            said.place(if (fits) w - edge - said.width else left + edge, y + timeY)
            y += row + s.countGap.roundToPx()
            strip.place(left, y)
            y += strip.height + stopGap
            told.place(left + edge, y - hintGap - told.height)
            // The quiet key's glyph on the words' edge: its hollow's margin is the gutter itself.
            key.place(left + edge - DS.ButtonStyle.quietPadding.roundToPx(), y)
        }
    }
}

/** A placeable's first baseline, its foot if it has none. */
private fun Placeable.baseline(): Int = this[FirstBaseline].takeIf { it != androidx.compose.ui.layout.AlignmentLine.Unspecified } ?: height

/** A line of the readout that changes with each landing: the new rising in as the old rises out. */
@Composable
private fun Readout(text: String) {
    val rise = with(LocalDensity.current) { DS.FilmStyle.nameRise.roundToPx() }
    val s = DS.FilmStyle
    AnimatedContent(
        text,
        transitionSpec = {
            (slideInVertically(tween(s.readoutInMs, easing = FastOutSlowInEasing)) { rise } + fadeIn(tween(s.readoutInMs))) togetherWith
                (slideOutVertically(tween(s.readoutInMs, easing = FastOutSlowInEasing)) { -rise } + fadeOut(tween(s.readoutInMs)))
        },
        label = "file",
    ) { Label(it, role = TextRole.VALUE, tone = Tone.SECONDARY) }
}

/** The finish: its words in the secondary ink, its time in the primary; a new one fades in as the old rises out. */
@Composable
private fun Time(said: Said?) {
    val rise = with(LocalDensity.current) { DS.FilmStyle.timeRise.roundToPx() }
    val s = DS.FilmStyle
    AnimatedContent(
        said,
        transitionSpec = {
            fadeIn(tween(s.readoutInMs)) togetherWith (slideOutVertically(tween(s.readoutOutMs)) { -rise } + fadeOut(tween(s.readoutOutMs)))
        },
        contentAlignment = Alignment.BottomEnd,
        label = "time",
    ) { shown -> BasicText(shown?.let(::lit) ?: AnnotatedString(""), style = textStyle(TextRole.VALUE, Tone.SECONDARY), maxLines = 1) }
}

/** `said` with its value in the primary ink. */
private fun lit(said: Said): AnnotatedString = buildAnnotatedString {
    val v = said.value
    if (v.isEmpty()) return@buildAnnotatedString append(said.text)
    append(said.text.substring(0, v.first))
    withStyle(SpanStyle(color = ink(Tone.PRIMARY))) { append(said.text.substring(v.first, v.last + 1)) }
    append(said.text.substring(v.last + 1))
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
 * The frame just measured, as its negative was read, on a light table under the decided window, its brackets dimmed
 * until the engine has begun, then the beam sweeping the window; a new frame dissolves over the last.
 */
@Composable
private fun Hero(picture: ImageBitmap?, key: Int, m: RollModel, begun: Boolean) {
    Crossfade(picture to key, label = "hero") { (shown, _) ->
        if (shown == null) return@Crossfade Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Progress(null, Modifier.fillMaxWidth(0.5f)) }
        BoxWithConstraints(contentAlignment = Alignment.Center) {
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
                val brackets = if (begun) 1f else DS.WindowStyle.waiting
                Canvas(Modifier.fillMaxSize()) { measuringWindow(Rect(Offset.Zero, size), window, paths, WindowLook.DECIDED, brackets) }
                if (begun) Beam(window)
            }
        }
    }
}

/** The beam, a line with its glow sweeping the window while the roll is read, in a layer of its own. */
@Composable
private fun Beam(window: Rect) {
    val sweep = rememberInfiniteTransition(label = "beam")
    val beam by sweep.animateFloat(0f, 1f, infiniteRepeatable(tween(DS.FilmStyle.beamMs, easing = LinearEasing), RepeatMode.Reverse), label = "beam")
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        clipRect(window.left, window.top, window.right, window.bottom) { drawBeam(window, beam) }
    }
}

/** The beam's glow and line at `at` of the window's height. */
private fun DrawScope.drawBeam(window: Rect, at: Float) {
    val y = window.top + at * window.height
    val glow = DS.FilmStyle.beamGlow.toPx()
    val ink = DS.Ink.full
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, ink.copy(alpha = DS.FilmStyle.beamGlowInk), Color.Transparent), y - glow / 2, y + glow / 2),
        Offset(window.left, y - glow / 2),
        Size(window.width, glow),
    )
    drawRect(ink, Offset(window.left, y - DS.FilmStyle.beamLine.toPx() / 2), Size(window.width, DS.FilmStyle.beamLine.toPx()))
}
