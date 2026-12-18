package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import kotlin.math.ceil
import kotlin.math.floor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import uniffi.oni_mobile_ffi.Readout

/** How the rail fills up to the knob: the track's fill, a tint's ramp, two ends' gradient, or metal. */
sealed interface SliderFill {
    data object Level : SliderFill
    data class Ramp(val tint: Color) : SliderFill
    data class Bipolar(val low: Color, val high: Color) : SliderFill
    data object Metal : SliderFill
}

enum class Knob { GREY, WHITE, BLACK }

/** What a hand does to a slider; the owner holds the value and writes the readout. */
interface SliderHand {
    /** The hand on the knob, once as a drag begins, before its first `slide`. */
    fun grab()
    /** The knob at `position` on the track, 0 to 1, at every move of a held drag. */
    fun slide(position: Float)
    /** The hand off the knob. */
    fun release()
    /** A double tap: back where the desktop's double click returns it. */
    fun reset()
}

/** The slop's race against a hold: the drag it grabbed, none for a tap or a touch another hand took. */
private class Raced(val change: PointerInputChange?)

/**
 * `rail::row`: the label and its readout over a rail sunk in the panel, the knob a small keycap; label and rail alike
 * grab. A drag moves the knob by the finger's travel, never jumping to the touch; a double tap rests it. `turned`, it
 * stands as under the finger while a hand elsewhere moves it, which says when its rest has `caught` the knob and when
 * it moves `fine`; a value moved from elsewhere glides the knob to it. `lead` rides the label's line before the readout;
 * `rolling`, the readout's figures roll as they change. With `peek`, a finger held still on its first line shows the
 * photo without it; `peeked`, its value is struck, its knob back on the rest with a ghost where it stood. `said` is the
 * readout in words, for accessibility.
 */
@Composable
fun Slider(
    label: String,
    readout: Readout,
    said: String,
    fraction: Float,
    hand: SliderHand,
    modifier: Modifier = Modifier,
    fill: SliderFill = SliderFill.Level,
    knob: Knob = Knob.GREY,
    enabled: Boolean = true,
    rest: Float? = null,
    notches: List<Float> = emptyList(),
    turned: Boolean = false,
    caught: () -> Boolean = { false },
    fine: () -> Boolean = { false },
    rolling: Boolean = false,
    peek: ((Boolean) -> Unit)? = null,
    peeked: Boolean = false,
    entered: (() -> Unit)? = null,
    lead: @Composable RowScope.() -> Unit = {},
) {
    val without by animateFloatAsState(
        if (peeked && rest != null) 1f else 0f,
        tween(if (peeked) DS.Motion.fadeInMs else DS.Motion.fadeOutMs),
        label = "without",
    )
    Rail(
        label, said, fraction, hand, modifier, fill, knob, enabled, rest, notches, turned,
        caught = caught, fine = fine, peek = peek, peeked = peeked,
    ) { held ->
        Row(Modifier.heightIn(min = DS.EditorStyle.sliderLine), horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label(label, Modifier.weight(1f), tone = if (enabled) Tone.INK else Tone.OFF)
            lead()
            val struck = Modifier.struck { without }.then(if (entered != null && enabled) Modifier.entry(entered) else Modifier)
            if (rolling) {
                val tone = if (!enabled) Tone.OFF else if (peeked) Tone.INK2 else if (held || turned) Tone.INK else Tone.INK2
                val joiner = if (readout.spaced) UNIT_SPACE else ""
                Odometer(readout.value + joiner + readout.unit, figureStyle(FigureRole.BODY).copy(color = ink(tone)), struck)
            } else if (enabled) Figure(readout, struck)
            else BasicText(readout.value + (if (readout.spaced) UNIT_SPACE else "") + readout.unit, struck, style = figureStyle(FigureRole.BODY).copy(color = ink(Tone.OFF)), maxLines = 1)
        }
    }
}

/**
 * The slider's rail and its hand, bare: what lies `above` it (held or not) grabs as the rail does. Its hues show at
 * `chroma` of their own, whole `reveal` past the knob's sides; `label` and `readout` say it, unless a node round it does.
 */
@Composable
internal fun Rail(
    label: String?,
    readout: String?,
    fraction: Float,
    hand: SliderHand,
    modifier: Modifier = Modifier,
    fill: SliderFill = SliderFill.Level,
    knob: Knob = Knob.GREY,
    enabled: Boolean = true,
    rest: Float? = null,
    notches: List<Float> = emptyList(),
    turned: Boolean = false,
    chroma: Float = 1f,
    reveal: Dp = 0.dp,
    tall: Dp = DS.SliderStyle.row,
    caught: () -> Boolean = { false },
    fine: () -> Boolean = { false },
    peek: ((Boolean) -> Unit)? = null,
    peeked: Boolean = false,
    arriving: Boolean = false,
    above: (@Composable (held: Boolean) -> Unit)? = null,
) {
    var held by remember { mutableStateOf(false) }
    // Arriving, the track draws out from its rest and the knob leaves the rest for its value (an effect opening).
    val drawn = trace(whole = !arriving || rest == null)
    val without = animateFloatAsState(
        if (peeked && rest != null) 1f else 0f,
        tween(if (peeked) DS.Motion.fadeInMs else DS.Motion.fadeOutMs),
        label = "without",
    )
    var dragged by remember { mutableFloatStateOf(0f) }
    var finer by remember { mutableStateOf(false) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val resting by rememberUpdatedState(fraction)
    // Read where it is drawn, so a drag or the well deepening redraws the rail and not the whole row.
    // The knob's place while no hand moves it: a value changed elsewhere (Undo, Reset, a preset) glides it there.
    val glide = remember(label) { mutableFloatStateOf(if (arriving && rest != null) rest else fraction) }
    val at = { (if (held) dragged else if (turned) resting else glide.floatValue).coerceIn(0f, 1f) }
    val owner by rememberUpdatedState(hand)
    // A notch crossed under the finger ticks, the rest crossed or landed on is its own word.
    val haptics = LocalHaptics.current
    val marks by rememberUpdatedState(notches)
    val home by rememberUpdatedState(rest)
    val detents = remember(haptics) { Detents(haptics) }
    val still = reducedMotion()
    LaunchedEffect(glide, fraction, held, turned) {
        if (held) return@LaunchedEffect
        if (turned || still) glide.floatValue = fraction
        else animate(glide.floatValue, fraction, animationSpec = Motion.reveal(SliderFeel.settled)) { now, _ -> glide.floatValue = now }
    }
    // The rest's mark lights as the knob crosses it or is caught on it, and dims again.
    var crossings by remember { mutableIntStateOf(0) }
    val lit = remember { Animatable(0f) }
    LaunchedEffect(crossings) {
        if (crossings == 0) return@LaunchedEffect
        lit.animateTo(1f, tween(SliderFeel.restLitMs))
        lit.animateTo(0f, tween(SliderFeel.restDimMs))
    }
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    // Under the finger the well deepens, the knob grows and its edge darkens, and a rail's hues come out whole.
    val deep = pressDepth(held || turned)
    val knobWidth = DS.SliderStyle.knobWidth
    // The rest catching the knob sinks it and lights its mark; pulled out, the knob stretches after the finger.
    val sink = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val pull = remember { Animatable(0f) }
    val grip = caught()
    // Only a catch under the hand is played: one the hand finds as it comes, or the panel lays, is no event.
    val live = held || turned
    val came = remember { booleanArrayOf(false) }
    val fresh = live && !came[0]
    SideEffect { came[0] = live }
    LaunchedEffect(grip) {
        if (fresh || !live) return@LaunchedEffect
        val pop = Motion.pop<Float>()
        if (grip) {
            launch {
                glow.animateTo(1f, tween(RestStyle.glowMs))
                glow.animateTo(0f, tween(RestStyle.glowMs))
            }
            sink.animateTo(1f, tween(DS.Motion.fadeInMs.toInt()))
            sink.animateTo(0f, pop)
        } else {
            pull.animateTo(1f, tween(RestStyle.pullMs))
            pull.animateTo(0f, pop)
        }
    }
    val ruled = animateFloatAsState(if (fine() || finer) 1f else 0f, tween(FineStyle.fadeMs), label = "ruler")

    // Idle, the words read in `inkOff` on their own and only the rail dims: never both, which falls under the floor.
    Column(
        modifier
            .semantics {
                if (label != null) contentDescription = label
                if (readout != null) stateDescription = readout
                progressBarRangeInfo = ProgressBarRangeInfo(at(), 0f..1f)
                if (enabled) {
                    setProgress { target ->
                        owner.grab()
                        owner.slide(target.coerceIn(0f, 1f))
                        owner.release()
                        true
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    // The label grabs as the track does, so the thumb need not find the rail; the travel is the rail's.
                    val travel = (size.width - knobWidth.toPx()).coerceAtLeast(1f)
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.uptimeMillis - lastTap <= doubleTap) {
                        lastTap = 0L
                        down.consume()
                        haptics.rest()
                        crossings++
                        owner.reset()
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    val start = resting
                    var dx = 0f
                    // A press held still on the band runs the drag at a quarter of the finger's travel.
                    val race = withTimeoutOrNull(DS.EditorStyle.fineMs) {
                        Raced(
                            awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                change.consume()
                                dx = over
                            },
                        )
                    }
                    val grabbed = if (race == null) {
                        finer = true
                        haptics.tick()
                        currentEvent.changes.firstOrNull { it.id == down.id && it.pressed } ?: run {
                            finer = false
                            return@awaitEachGesture
                        }
                    } else race.change
                    if (grabbed == null) {
                        // A tap, maybe a double tap's first; a vertical swipe is the page's scroll.
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && up.changedToUpIgnoreConsumed() && !up.isConsumed) lastTap = up.uptimeMillis
                        return@awaitEachGesture
                    }
                    val gain = if (finer) DS.EditorStyle.fine else 1f
                    held = true
                    dragged = (start + dx / travel).coerceIn(0f, 1f)
                    glide.floatValue = dragged
                    detents.start()
                    if (detents.move(start, dragged, home, marks)) crossings++
                    owner.grab()
                    var lifted = false
                    // A drag cut off (the row scrolled away, the screen left) still lets the hand go.
                    try {
                        owner.slide(dragged)
                        lifted = horizontalDrag(grabbed.id) { change ->
                            dx += change.positionChange().x * gain
                            change.consume()
                            val was = dragged
                            dragged = (start + dx / travel).coerceIn(0f, 1f)
                            glide.floatValue = dragged
                            if (detents.move(was, dragged, home, marks)) crossings++
                            owner.slide(dragged)
                        }
                    } finally {
                        // Let go beside the rest it crossed, the value is laid on it in the drag's own step.
                        val to = home
                        if (lifted && to != null && detents.catches(dragged, to, SliderFeel.catch.toPx() / travel)) {
                            haptics.rest()
                            crossings++
                            owner.slide(to)
                        }
                        held = false
                        finer = false
                        owner.release()
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(DS.SliderStyle.labelGap),
    ) {
        if (above != null) above(held)
        val albedo = knobFace(knob)
        // Under words, the band rises into their line's air: the knob 8 under them, its 48 target kept whole.
        val lift = if (above == null) 0.dp else (DS.SliderStyle.labelGap + (tall - DS.SliderStyle.knobHeight) / 2 - DS.SliderStyle.railAir).coerceAtLeast(0.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(tall)
                .rise(lift)
                .alpha(if (enabled) 1f else DS.State.disabled)
                .drawWithCache {
                    val inks = RailInks(fill, size, DS.SliderStyle.track.toPx(), rest)
                    onDrawBehind {
                        val now = at()
                        // Without it, the lit stretch and the knob go back to the rest, a ghost left where it stood.
                        val away = without.value
                        val shown = if (rest != null) now + (rest - now) * away else now
                        // The rest's mark lights as the knob crosses its rest or is caught there; the knob may pop
                        // past rest, but the rail's inks are shares, so they stop at it.
                        val t = drawn.value
                        if (t >= 1f || rest == null) drawRail(fill, inks, shown, notches, deep.value.coerceIn(0f, 1f), knobWidth.toPx(), max(glow.value, lit.value), ruled.value)
                        else {
                            val r = knobWidth.toPx() / 2 + (size.width - knobWidth.toPx()) * rest
                            clipRect(left = r - t * r, right = r + t * (size.width - r)) {
                                drawRail(fill, inks, shown, notches, deep.value.coerceIn(0f, 1f), knobWidth.toPx(), max(glow.value, lit.value), ruled.value)
                            }
                        }
                        if (away > 0f) drawKnob(albedo, now, deep.value, knobWidth.toPx(), 0f, 0f, DS.SliderStyle.ghost * away)
                        // The stretch reaches the way the knob left its rest, which is the finger's.
                        drawKnob(albedo, shown, deep.value, knobWidth.toPx(), sink.value, pull.value * sign(shown - (rest ?: shown)))
                    }
                },
        )
    }
}

/** Laid `by` higher than its slot, which shrinks as much: the touch keeps its height, the gap above it closes. */
private fun Modifier.rise(by: Dp): Modifier = if (by <= 0.dp) this else layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val up = by.roundToPx().coerceAtMost(p.height)
    layout(p.width, p.height - up) { p.place(0, -up) }
}

/**
 * The readout as a key that opens the typed entry (direction §4.9 c): its touch reaches a whole target, 48 tall,
 * about the line it is laid on, which keeps its own height.
 */
private fun Modifier.entry(opened: () -> Unit): Modifier = layout { measurable, constraints ->
    val over = DS.Space.sm.roundToPx()
    val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(p.width, (p.height - 2 * over).coerceAtLeast(0)) { p.place(0, -over) }
}.clickable(role = Role.Button, onClick = opened).padding(vertical = DS.Space.sm)

/** The relief's share `deep` of the way from rest to under the finger. */
private fun relief(deep: Float) = Studio.Sliders.reliefAtRest + (1f - Studio.Sliders.reliefAtRest) * deep

/** The rail's brushes that hang on its size alone, made once for it rather than at every frame drawn. */
private class RailInks(fill: SliderFill, size: Size, thick: Float, val rest: Float?) {
    val top = (size.height - thick) / 2
    val metal = Brush.verticalGradient(
        0f to DS.SliderStyle.metalDark, 1f / 3 to DS.SliderStyle.metalLight, 2f / 3 to DS.SliderStyle.metalLight, 1f to DS.SliderStyle.metalDark, startY = top, endY = top + thick,
    )
    val ramp = when (fill) {
        is SliderFill.Bipolar -> Brush.horizontalGradient(listOf(fill.low, fill.high))
        is SliderFill.Ramp -> Brush.horizontalGradient(listOf(DS.SliderStyle.trackFill, fill.tint))
        else -> null
    }
}

/**
 * `rail::well` and `rail::lit`: the rail's hollow, its floor and the stretch lit up to the knob under its rim, then the
 * ticks, the rest's mark lit by `glow` as it catches, and the fine ruler at `ruled` of its ink.
 */
private fun DrawScope.drawRail(fill: SliderFill, inks: RailInks, at: Float, notches: List<Float>, deep: Float, knob: Float, glow: Float, ruled: Float) {
    val thick = DS.SliderStyle.track.toPx()
    val round = CornerRadius(thick / 2)
    val well = Offset(0f, inks.top)
    // A ramp (two hues, or one filter's) is laid whole along the track, 6 dp, unmasked: it is the scale, not a fill.
    val ramp = inks.ramp
    if (ramp != null) {
        val tall = DS.EditorStyle.ramp.toPx()
        drawRoundRect(ramp, Offset(0f, (size.height - tall) / 2), Size(size.width, tall), CornerRadius(tall / 2))
    } else drawRoundRect(DS.SliderStyle.trackFill, well, Size(size.width, thick), round)
    // The lit stretch runs from its rest to the knob's centre, in `ink`; metal from the track's left end.
    val reachTo = knob / 2 + (size.width - knob) * at
    when (fill) {
        SliderFill.Level -> {
            val from = knob / 2 + (size.width - knob) * (inks.rest ?: 0f)
            drawRoundRect(DS.Colour.ink, Offset(minOf(from, reachTo), inks.top), Size(abs(reachTo - from), thick), round)
        }
        SliderFill.Metal -> drawRoundRect(inks.metal, well, Size(reachTo, thick), round)
        else -> Unit
    }
    val tick = { x: Float, tall: Float, ink: Color ->
        val cx = knob / 2 + (size.width - knob) * x
        drawRect(ink, Offset(cx - 0.5.dp.toPx(), (size.height - tall) / 2), Size(1.dp.toPx(), tall))
    }
    // A notch on the rest is the rest's own mark.
    for (n in notches) if (n != inks.rest) tick(n, DS.SliderStyle.notchTick.toPx(), DS.SliderStyle.notchInk)
    // The rest: a hairline across the rail, past its edges, so it reads as a mark and never as a second knob.
    if (inks.rest != null) {
        val line = RestStyle.tick.toPx()
        val tall = DS.SliderStyle.restTick.toPx()
        val cx = knob / 2 + (size.width - knob) * inks.rest
        val ink = RestStyle.ink.copy(alpha = RestStyle.ink.alpha + (RestStyle.inkLit - RestStyle.ink.alpha) * glow)
        drawRoundRect(ink, Offset(cx - line / 2, (size.height - tall) / 2), Size(line, tall), CornerRadius(line / 2))
    }
    if (ruled > 0f) drawRuler(at, knob, ruled)
}

/**
 * The fine ruler either side of the knob: its ticks stand on the value's own scale magnified, so they run past the
 * knob while it crawls, fading out toward the window's ends.
 */
private fun DrawScope.drawRuler(at: Float, knob: Float, ruled: Float) {
    val st = FineStyle
    val cx = knob / 2 + (size.width - knob) * at
    val (pitch, reach, line) = Triple(st.pitch.toPx(), st.reach.toPx(), st.line.toPx())
    val phase = (size.width - knob) * at * st.magnify
    for (k in ceil((phase - reach) / pitch).toInt()..floor((phase + reach) / pitch).toInt()) {
        val off = k * pitch - phase
        val x = cx + off
        if (x < 0f || x > size.width) continue
        val tall = (if (k % st.major == 0) st.tall else st.tick).toPx()
        val ink = st.ink.copy(alpha = st.ink.alpha * ruled * ((1f - abs(off) / reach) / st.edge).coerceIn(0f, 1f))
        drawRect(ink, Offset(x - line / 2, (size.height - tall) / 2), Size(line, tall))
    }
}

/**
 * The rail's knob: a `cap()` of `albedo` growing under the finger, sunk by `sink` as its rest catches it; never squeezed
 * or stretched (`pull` is kept for the caller). Seen through at `alpha`, it is a ghost.
 */
private fun DrawScope.drawKnob(albedo: Color, at: Float, deep: Float, width: Float, sink: Float, pull: Float, alpha: Float = 1f) {
    if (alpha < 1f) {
        // The cap and its grips faded as one, so the grips never show through the face.
        drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { this.alpha = alpha })
        drawKnob(albedo, at, deep, width, sink, pull)
        drawContext.canvas.restore()
        return
    }
    val grow = DS.SliderStyle.knobGrow.toPx() * deep
    val w = width + 2 * grow
    val h = DS.SliderStyle.knobHeight.toPx() + 2 * grow
    val cx = width / 2 + (size.width - width) * at
    val origin = Offset(cx - w / 2, (size.height - h) / 2)
    val rest = Size(width, DS.SliderStyle.knobHeight.toPx())
    cap(albedo, origin, Size(w, h), minOf(w, h) / 2, sink.coerceIn(0f, 1f), rest)
}

/** Whether an ink is a hue rather than a grey: its HSV saturation past `HUED`. */
private fun hued(c: Color): Boolean {
    val most = maxOf(c.red, c.green, c.blue)
    val least = minOf(c.red, c.green, c.blue)
    return most > 0f && (most - least) / most > Studio.Sliders.hued
}

/** OKLab's lightness, past which a knob's grips turn dark. */
private fun lightness(c: Color): Float = okLab(c)[0]

/** An sRGB colour in OKLab: its lightness, then its green-red and blue-yellow axes. */
internal fun okLab(c: Color): FloatArray {
    val lin = { v: Float -> if (v <= 0.04045f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat() }
    val (r, g, b) = Triple(lin(c.red), lin(c.green), lin(c.blue))
    val l = Math.cbrt((0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b))
    val m = Math.cbrt((0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b))
    val s = Math.cbrt((0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b))
    return floatArrayOf(
        (0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s).toFloat(),
        (1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s).toFloat(),
        (0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s).toFloat(),
    )
}

/** An OKLab colour back in sRGB, at `alpha`, held inside its gamut; kept in half floats, as 8 bits would shift its lightness. */
internal fun fromOkLab(lab: FloatArray, alpha: Float = 1f): Color {
    val (l0, a, b) = Triple(lab[0].toDouble(), lab[1].toDouble(), lab[2].toDouble())
    val l = (l0 + 0.3963377774 * a + 0.2158037573 * b).let { it * it * it }
    val m = (l0 - 0.1055613458 * a - 0.0638541728 * b).let { it * it * it }
    val s = (l0 - 0.0894841775 * a - 1.2914855480 * b).let { it * it * it }
    val gamma = { v: Double ->
        val c = v.coerceIn(0.0, 1.0)
        (if (c <= 0.0031308) 12.92 * c else 1.055 * Math.pow(c, 1 / 2.4) - 0.055).toFloat().coerceIn(0f, 1f)
    }
    return Color(
        gamma(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s),
        gamma(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s),
        gamma(-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s),
        alpha,
        ColorSpaces.ExtendedSrgb,
    )
}

/** `c` at `k` of its chroma: its OKLab lightness kept, its two hue axes scaled, so a grey stays the same grey. */
internal fun mute(c: Color, k: Float): Color {
    val lab = okLab(c)
    lab[1] *= k
    lab[2] *= k
    return fromOkLab(lab, c.alpha)
}

private fun knobFace(knob: Knob): Color = when (knob) {
    Knob.WHITE -> DS.Colour.white
    Knob.BLACK -> DS.Colour.black
    Knob.GREY -> DS.SliderStyle.knob
}
