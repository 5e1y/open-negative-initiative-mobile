package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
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
 * stands as under the finger while a hand elsewhere moves it. With `peek`, a finger held still on its first line shows
 * the photo without it; `peeked`, its value is struck, its knob back on the rest with a ghost where it stood.
 */
@Composable
fun Slider(
    label: String,
    readout: String,
    fraction: Float,
    hand: SliderHand,
    modifier: Modifier = Modifier,
    fill: SliderFill = SliderFill.Level,
    knob: Knob = Knob.GREY,
    enabled: Boolean = true,
    rest: Float? = null,
    notches: List<Float> = emptyList(),
    turned: Boolean = false,
    peek: ((Boolean) -> Unit)? = null,
    peeked: Boolean = false,
) {
    var held by remember { mutableStateOf(false) }
    // The first line's height, below which a press races the slop against a hold.
    var line by remember { mutableIntStateOf(0) }
    val peeking by rememberUpdatedState(peek)
    val without = animateFloatAsState(
        if (peeked && rest != null) 1f else 0f,
        tween(if (peeked) DS.Motion.strikeMs else DS.Motion.peekOutMs),
        label = "without",
    )
    var dragged by remember { mutableFloatStateOf(0f) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val resting by rememberUpdatedState(fraction)
    // Read where it is drawn, so a drag or the well deepening redraws the rail and not the whole row.
    val at = { (if (held) dragged else resting).coerceIn(0f, 1f) }
    val owner by rememberUpdatedState(hand)
    // A notch crossed under the finger ticks, a rest by double tap lands on its rest.
    val haptics = LocalHaptics.current
    val marks by rememberUpdatedState(notches)
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    // Under the finger the well deepens, the knob grows and its edge darkens, and a rail's hues come out whole.
    val deep = animateFloatAsState(if (held || turned) 1f else 0f, tween(DS.Motion.riseMs.toInt()), label = "deep")
    val knobWidth = DS.SliderStyle.knobWidth

    Column(
        modifier
            .alpha(if (enabled) 1f else DS.State.disabled)
            .semantics {
                contentDescription = label
                stateDescription = readout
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
                        owner.reset()
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    val start = resting
                    var dx = 0f
                    val p = peeking
                    val race = withTimeoutOrNull(if (p != null && down.position.y < line) DS.SliderStyle.holdMs else Long.MAX_VALUE) {
                        Raced(
                            awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                change.consume()
                                dx = over
                            },
                        )
                    }
                    if (race == null) {
                        // Held still on the first line: the photo without this control, never a drag in this touch.
                        if (p != null) peekHeld(down.id, haptics, p)
                        return@awaitEachGesture
                    }
                    val grabbed = race.change
                    if (grabbed == null) {
                        // A tap, maybe a double tap's first; a vertical swipe is the page's scroll.
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && up.changedToUpIgnoreConsumed() && !up.isConsumed) lastTap = up.uptimeMillis
                        return@awaitEachGesture
                    }
                    held = true
                    dragged = (start + dx / travel).coerceIn(0f, 1f)
                    owner.grab()
                    // A drag cut off (the row scrolled away, the screen left) still lets the hand go.
                    try {
                        owner.slide(dragged)
                        horizontalDrag(grabbed.id) { change ->
                            dx += change.positionChange().x
                            change.consume()
                            val was = dragged
                            dragged = (start + dx / travel).coerceIn(0f, 1f)
                            if (marks.any { n -> (was - n) * (dragged - n) < 0f }) haptics.tick()
                            owner.slide(dragged)
                        }
                    } finally {
                        held = false
                        owner.release()
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(DS.SliderStyle.labelGap),
    ) {
        Row(
            Modifier.onSizeChanged { line = it.height },
            horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(label, Modifier.weight(1f))
            Label(
                readout,
                Modifier.struck { without.value },
                role = TextRole.VALUE,
                tone = if (peeked) Tone.TERTIARY else if (held || turned) Tone.PRIMARY else Tone.SECONDARY,
            )
        }
        val albedo = knobFace(knob)
        Box(
            Modifier
                .fillMaxWidth()
                .height(DS.SliderStyle.row)
                .drawWithCache {
                    val inks = RailInks(this, fill, size, DS.SliderStyle.track.toPx())
                    onDrawBehind {
                        val now = at()
                        // Without it, the lit stretch and the knob go back to the rest, a ghost left where it stood.
                        val away = without.value
                        val shown = if (rest != null) now + (rest - now) * away else now
                        drawRail(fill, inks, shown, rest, notches, deep.value, knobWidth.toPx())
                        if (away > 0f) drawKnob(albedo, now, deep.value, knobWidth.toPx(), DS.SliderStyle.ghost * away)
                        drawKnob(albedo, shown, deep.value, knobWidth.toPx())
                    }
                },
        )
    }
}

/** The relief's share `deep` of the way from rest to under the finger. */
private fun relief(deep: Float) = DS.State.relief + (1f - DS.State.relief) * deep

/** The rail's gradients that hang on its size alone, made once for it rather than at every frame drawn. */
private class RailInks(density: Density, fill: SliderFill, size: Size, thick: Float) {
    val top = (size.height - thick) / 2
    val well = density.hollow(Offset(0f, top), Size(size.width, thick), thick / 2, DS.HollowStyle.rail)
    val metal = Brush.verticalGradient(
        0f to DS.SliderStyle.metalDark, 1f / 3 to DS.SliderStyle.metalLight, 2f / 3 to DS.SliderStyle.metalLight, 1f to DS.SliderStyle.metalDark, startY = top, endY = top + thick,
    )
    val plain = (fill as? SliderFill.Bipolar)?.let { Brush.horizontalGradient(listOf(it.low, it.high)) }
}

/** `rail::well` and `rail::lit`: the rail's hollow, its floor and the stretch lit up to the knob under its rim, then the ticks. */
private fun DrawScope.drawRail(fill: SliderFill, inks: RailInks, at: Float, rest: Float?, notches: List<Float>, deep: Float, knob: Float) {
    val thick = DS.SliderStyle.track.toPx()
    val round = CornerRadius(thick / 2)
    val ends = DS.SliderStyle.hueRest + (1f - DS.SliderStyle.hueRest) * deep
    val well = Offset(0f, inks.top)
    val whole = Size(size.width, thick)
    // Two greys' gradient is the floor itself; a hue's ends lie over the rail's neutral.
    val plain = fill is SliderFill.Bipolar && !hued(fill.low) && !hued(fill.high)
    val floor = if (plain) Color.Transparent else DS.HollowStyle.rail.floor
    inks.well.under(this, floor)
    when {
        plain -> inks.plain?.let { drawRoundRect(it, well, whole, round) }
        fill is SliderFill.Bipolar -> {
            // Each end's hue fades out by the centre, so the centre is the rail's own neutral: low, grey, high.
            val reach = DS.SliderStyle.hueReach
            val hues = Brush.horizontalGradient(
                0f to fill.low.copy(alpha = ends), reach to fill.low.copy(alpha = deep), 0.5f to fill.low.copy(alpha = 0f),
                0.5f to fill.high.copy(alpha = 0f), 1f - reach to fill.high.copy(alpha = deep), 1f to fill.high.copy(alpha = ends),
            )
            drawRoundRect(hues, well, whole, round)
        }
    }
    // The lit stretch runs from the rail's left end to the knob's centre.
    val reachTo = knob / 2 + (size.width - knob) * at
    val stretch = Size(reachTo, thick)
    when (fill) {
        SliderFill.Level -> drawRoundRect(DS.Colour.railLit, well, stretch, round)
        is SliderFill.Ramp -> {
            val lift = if (hued(fill.tint)) ends else 1f
            val ramp = Brush.horizontalGradient(
                listOf(fill.tint.copy(alpha = DS.SliderStyle.rampStart * lift), fill.tint.copy(alpha = DS.SliderStyle.rampEnd * lift)), 0f, reachTo,
            )
            drawRoundRect(ramp, well, stretch, round)
        }
        SliderFill.Metal -> drawRoundRect(inks.metal, well, stretch, round)
        is SliderFill.Bipolar -> {}
    }
    inks.well.over(this, relief(deep))
    val tick = { x: Float, tall: Float, ink: Color ->
        val cx = knob / 2 + (size.width - knob) * x
        drawRect(ink, Offset(cx - 0.5.dp.toPx(), (size.height - tall) / 2), Size(1.dp.toPx(), tall))
    }
    for (n in notches) tick(n, DS.SliderStyle.notchTick.toPx(), DS.SliderStyle.notchInk)
    if (rest != null) tick(rest, DS.SliderStyle.restTick.toPx(), DS.Ink.secondary)
}

/** The rail's handle: a keycap of `albedo` growing under the finger, its two grips; seen through at `alpha` as a ghost. */
private fun DrawScope.drawKnob(albedo: Color, at: Float, deep: Float, width: Float, alpha: Float = 1f) {
    val grow = DS.SliderStyle.knobGrow.toPx() * deep
    val (w, h) = (width + 2 * grow) to (DS.SliderStyle.knobHeight.toPx() + 2 * grow)
    val cx = width / 2 + (size.width - width) * at
    val origin = Offset(cx - w / 2, (size.height - h) / 2)
    if (alpha < 1f) {
        // The cap and its grips faded as one, so the grips never show through the face.
        drawContext.canvas.saveLayer(Rect(origin, Size(w, h)), Paint().apply { this.alpha = alpha })
        drawKnob(albedo, at, deep, width)
        drawContext.canvas.restore()
        return
    }
    val rest = Size(width, DS.SliderStyle.knobHeight.toPx())
    cap(albedo, origin, Size(w, h), minOf(w, h) / 2, made = rest)
    val grip = if (lightness(albedo) > Studio.Sliders.gripTurn) Studio.Sliders.gripInk.second else Studio.Sliders.gripInk.first
    val tall = DS.SliderStyle.grip.toPx()
    val gap = DS.SliderStyle.gripGap.toPx()
    val line = 1.dp.toPx()
    for (side in -1..1 step 2) {
        drawRect(grip, Offset(cx + side * gap / 2 - line / 2, origin.y + (h - tall) / 2), Size(line, tall))
    }
}

/** Whether an ink is a hue rather than a grey: its HSV saturation past `HUED`. */
private fun hued(c: Color): Boolean {
    val most = maxOf(c.red, c.green, c.blue)
    val least = minOf(c.red, c.green, c.blue)
    return most > 0f && (most - least) / most > Studio.Sliders.hued
}

/** OKLab's lightness, past which a knob's grips turn dark. */
private fun lightness(c: Color): Float {
    val lin = { v: Float -> if (v <= 0.04045f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat() }
    val (r, g, b) = Triple(lin(c.red), lin(c.green), lin(c.blue))
    val l = Math.cbrt((0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b))
    val m = Math.cbrt((0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b))
    val s = Math.cbrt((0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b))
    return (0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s).toFloat()
}

private fun knobFace(knob: Knob): Color = when (knob) {
    Knob.WHITE -> DS.Colour.white
    Knob.BLACK -> DS.Colour.black
    Knob.GREY -> DS.SliderStyle.knob
}
