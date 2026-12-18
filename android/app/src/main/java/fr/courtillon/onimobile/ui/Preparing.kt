package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.fillMaxHeight

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LastBaseline
import fr.courtillon.onimobile.ds.safeVertical
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.times
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.PreparingStyle
import fr.courtillon.onimobile.ds.OnItsSide
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.RollingDigits
import fr.courtillon.onimobile.ds.digitsOf
import fr.courtillon.onimobile.ds.holeX
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.filmRect
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.measuringWindow
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Shown
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Film
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The roll being prepared: the frame just read large under the measuring window, its beam making one pass for each
 * photo; the count turning over, the time left; the roll's strip of film filling with each negative as it is measured.
 * A stop is asked first, the question already up when `asked`; `still` holds the beam that far down the window.
 */
@Composable
fun PreparingStep(m: RollModel, asked: Boolean = false, still: Float? = null) {
    val p = m.progress
    val photos = m.roll?.photos?.size ?: 0
    val total = p?.total?.toInt()?.takeIf { it > 0 } ?: (photos - if (m.flat != null) 1 else 0)
    val done = max(m.measured.size, p?.done?.toInt() ?: 0).coerceAtMost(max(total, 0))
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
    val sweeping = p?.begun == true && done < total
    // A Prepare runs for minutes and a stop discards it: the key and the Back gesture both ask first.
    var stopping by remember { mutableStateOf(asked) }
    BackHandler(m.step == Step.PREPARING) { stopping = true }
    val film = stringResource(if (m.film == Film.COLOUR) R.string.film_colour else R.string.film_bw)
    val head = @Composable { wide: Boolean ->
        Column(Modifier.padding(horizontal = DS.Touch.edge, vertical = DS.Space.l), verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
            Label(stringResource(R.string.prep_head, film, pluralStringResource(R.plurals.photos, total, total)), role = TextRole.VALUE, tone = Tone.SECONDARY)
            // On its side a long name keeps to its lines, so the count under it never leaves the screen.
            if (wide) BasicText(m.roll?.name ?: "", style = textStyle(TextRole.HEADING), maxLines = OnItsSide.nameLines, overflow = TextOverflow.Ellipsis)
            else Label(m.roll?.name ?: "", role = TextRole.HEADING, wrap = true)
        }
    }
    // Until the first frame lands, the frame the window was laid on stands in.
    val hero = @Composable { modifier: Modifier ->
        Box(modifier, contentAlignment = Alignment.Center) { Hero(latest?.negative ?: m.frame, latest?.photo ?: -1, m, sweeping, still) }
    }
    val count = @Composable { wide: Boolean ->
        val name = latest?.let { m.roll?.photos?.getOrNull(it.photo) }?.substringAfterLast('/') ?: ""
        Label(name, Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge), role = TextRole.VALUE, tone = Tone.SECONDARY)
        // The total and the time left stand on the big count's baseline.
        Row(Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge)) {
            Count(done, total, Modifier.alignBy(FirstBaseline))
            BasicText(
                "/ $total",
                Modifier.alignBy(FirstBaseline).padding(start = PreparingStyle.totalGap).clearAndSetSemantics {},
                style = textStyle(TextRole.HEADING, Tone.SECONDARY).copy(fontSize = PreparingStyle.total, lineHeight = PreparingStyle.total, fontFeatureSettings = "tnum"),
            )
            // What is left takes the rest of the line, a gap from the total, so a long reading never meets it.
            Column(Modifier.weight(1f).padding(start = DS.Space.s).alignBy(LastBaseline), horizontalAlignment = Alignment.End) {
                Label(if (total > 0) stringResource(R.string.percent, (100f * done / total).roundToInt()) else "", role = TextRole.SECTION)
                TimeLeft(m, done, total)
            }
        }
        Progress(if (total > 0) done.toFloat() / total else null, Modifier.fillMaxWidth().padding(horizontal = DS.Touch.edge, vertical = DS.Space.s))
        // On its side the film stays in its column, and Stop hugs its word at the column's start, off the swipe zone.
        if (wide) ContainedStrip(m, photos, latest) else Strip(m, photos, latest)
        Box(Modifier.fillMaxWidth().padding(start = DS.Touch.edge, top = DS.Touch.edge, end = DS.Touch.edge).footKeys()) {
            val width = if (wide) Modifier.widthIn(min = OnItsSide.stopMin) else Modifier.fillMaxWidth()
            Button(stringResource(R.string.stop), width, kind = ButtonKind.KEYCAP) { stopping = true }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeVertical()) {
        // On its side the frame being read takes the height, the count and the film a column beside it.
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            hero(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.width(DS.DialStyle.sheetSide).fillMaxHeight()) {
                head(true)
                Box(Modifier.weight(1f))
                count(true)
            }
        } else Column(Modifier.fillMaxSize()) {
            head(false)
            hero(Modifier.weight(1f).fillMaxWidth())
            count(false)
        }
    }
    // Going on is the safe choice, so it is the dialog's blue; a stop discards the Prepare.
    if (stopping) Dialog(stringResource(R.string.stop_title), stringResource(R.string.stop_note), { stopping = false }) {
        Button(stringResource(R.string.stop), kind = ButtonKind.KEYCAP) {
            stopping = false
            m.stop()
        }
        Button(stringResource(R.string.keep_going), kind = ButtonKind.ACCENT) { stopping = false }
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
 */
@Composable
private fun Hero(picture: ImageBitmap?, key: Int, m: RollModel, sweeping: Boolean, still: Float?) {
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
                Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                val paths = remember { WindowPaths() }
                // The whites' rise is read as they are drawn: a landing draws the window again, composing nothing.
                Canvas(Modifier.fillMaxSize()) {
                    measuringWindow(Rect(Offset.Zero, size), window, paths, bracketAlpha = lerp(t.bracketRest, 1f, bright.value))
                }
                // The beam, a line in its glow, kept inside the window and in a layer of its own: each frame of its
                // pass draws it again, not the picture under it.
                Canvas(Modifier.fillMaxSize().graphicsLayer()) {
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
    // The film stands where the roll is from its first frame, a turned phone's new layout included.
    list: LazyListState = rememberLazyListState(max(0, (latest?.photo ?: 0) - 1)),
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val colour = m.film == Film.COLOUR
    val base = if (colour) DS.FilmStyle.base else DS.FilmStyle.monoBase
    val edge = (if (colour) DS.FilmStyle.edgeInk else DS.FilmStyle.monoEdgeInk).let { it.copy(alpha = it.alpha * PreparingStyle.printInk) }
    val landed = remember(m.measured.size) { m.measured.associateBy { it.photo } }
    LaunchedEffect(latest?.photo) { latest?.let { list.animateScrollToItem(max(0, it.photo - 1)) } }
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
                Frame(landed[i], Modifier.padding(top = t.railTop))
            }
        }
    }
}

/**
 * The strip on a phone on its side: inside its column's margins, an end melting into the canvas while more of the roll
 * lies past it, whole at the roll's own ends.
 */
@Composable
private fun ContainedStrip(m: RollModel, photos: Int, latest: Shown?) {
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
        Strip(m, photos, latest, list, Modifier.fillMaxWidth().fadeEnds(vertical = false, back, ahead))
    }
}

/** One frame of the strip, its negative grown in once measured. */
@Composable
private fun Frame(shown: Shown?, modifier: Modifier = Modifier) {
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
    }
}

/** The time a Prepare has left, in seconds under two minutes, in minutes past them. */
@Composable
private fun left(seconds: Int): String =
    if (seconds < 120) stringResource(R.string.prep_left, seconds) else stringResource(R.string.prep_left_minutes, (seconds + 30) / 60)
