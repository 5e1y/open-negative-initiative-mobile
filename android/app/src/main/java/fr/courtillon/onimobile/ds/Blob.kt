package fr.courtillon.onimobile.ds

import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.withTimeoutOrNull

/** The zone's slider (owner, r27): one long squircle blob holding its −, its value and its +. */
object BlobStyle {
    /** The blob's least height (a large font grows it); its corners squircle (superellipse of `corner`), nearly half of it. */
    val tall = 60.dp
    /** Dragged past an end, the blob stretches toward the finger, at most this share of its width, giving less and less. */
    const val stretchMost = 0.05f
    /** How quickly the give runs out: past the end by a whole width, it has given 1 / (1 + this) short of its most. */
    const val stretchGive = 4f
    val radius = 28.dp
    const val corner = 4f
    /** Samples per squircle corner. */
    const val cornerSteps = 12
    /** Each end's key: the whole end of the blob, its glyph centred in it. */
    val end = 64.dp
    val glyph = 20.dp
    /** The face: a neutral key's, flat (the relief waits for the 2.5D pass). */
    val face = DS.Colour.control
    /** A level's fill, laid flat over the face from the rest to the value. */
    val fill = DS.Colour.ink.copy(alpha = 0.16f)
    const val hueFill = 0.42f
    /** The ruler (after the studio's rotation dial): a tick each `rulerStep` of the track, every `rulerWhole` tall. */
    const val rulerStep = 0.025f
    const val rulerWhole = 4
    /** The whole track spans this many of the blob's widths under the index. */
    const val rulerReach = 1.6f
    val tick = 6.dp
    val tickWhole = 12.dp
    val tickWidth = 1.dp
    val index = 2.dp
    /** The ruler's foot inset, and the room kept clear above and below the value so it never meets the ticks. */
    val foot = 3.dp
    val clear = 18.dp
    val ink = DS.Colour.ink2
    val indexInk = DS.Colour.ink
    /** A rest inside this share of an end is that end's: the control is an amount, not a middle. */
    const val endRest = 0.02f
}

/** Whether a slider resting at `rest` (its slider position) is a middle one: the ruler, its fill from the centre. */
fun middleRest(rest: Float?): Boolean = rest != null && rest > BlobStyle.endRest && rest < 1f - BlobStyle.endRest

/**
 * The blob: `less` and `more` at its two ends, `value` centred; a drag anywhere else moves the value by the finger's
 * travel (held still first, at a quarter), a double tap rests it. An amount fills flat from its rest; a middle one is a
 * dial's ruler the finger carries under a fixed index (the value's tick under it), filled from the index to the rest's tick.
 */
@Composable
internal fun Blob(
    label: String,
    said: String,
    fraction: Float,
    hand: SliderHand,
    less: StepHand,
    more: StepHand,
    lessHelp: String,
    moreHelp: String,
    lessGlyph: ImageVector,
    moreGlyph: ImageVector,
    stepping: Boolean,
    modifier: Modifier = Modifier,
    fill: SliderFill = SliderFill.Level,
    rest: Float? = null,
    notches: List<Float> = emptyList(),
    arriving: Boolean = false,
    value: @Composable () -> Unit,
) {
    val haptics = LocalHaptics.current
    val owner by rememberUpdatedState(hand)
    val resting by rememberUpdatedState(fraction)
    val home by rememberUpdatedState(rest)
    val marks by rememberUpdatedState(notches)
    var held by remember { mutableStateOf(false) }
    var dragged by remember { mutableFloatStateOf(0f) }
    var lastTap by remember { mutableLongStateOf(0L) }
    // A value moved from elsewhere (Undo, a step, another frame) settles the fill there.
    val glide = remember(label) { motionShare(if (arriving && rest != null) rest else fraction) }
    val still = reducedMotion()
    // Let go, the fill stays where the finger left it, then settles on the value read back.
    var handed by remember { mutableStateOf(false) }
    LaunchedEffect(glide, fraction, held) {
        if (held) return@LaunchedEffect
        if (handed) {
            handed = false
            glide.snapTo(dragged)
        }
        glide.settleOn(fraction, still)
    }
    val at = { (if (held) dragged else glide.value).coerceIn(0f, 1f) }
    // Past an end the blob gives like rubber toward the finger and springs back once let go, rather than refusing.
    var pull by remember { mutableFloatStateOf(0f) }
    var back by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val stretch = { if (held) pull else back }
    val detents = remember(haptics) { Detents(haptics) }
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    // Another control on the same blob: its value traced again from its rest, the face kept.
    val drawn = trace(whole = !arriving || rest == null, key = label)
    val face = LocalControlFace.current ?: BlobStyle.face
    val middle = middleRest(rest)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = BlobStyle.tall)
            .semantics {
                contentDescription = label
                stateDescription = said
                progressBarRangeInfo = ProgressBarRangeInfo(at(), 0f..1f)
                setProgress { target ->
                    owner.grab()
                    owner.slide(target.coerceIn(0f, 1f))
                    owner.release()
                    true
                }
            }
            .graphicsLayer {
                val k = stretch()
                if (k != 0f) {
                    scaleX = 1f + abs(k)
                    transformOrigin = TransformOrigin(if (k > 0f) 0f else 1f, 0.5f)
                }
            }
            .drawBehind { drawBlob(face, fill, at(), rest, middle, notches, drawn.value) }
            .pointerInput(Unit) {
                // The ends' keys take their own touches first; the rest of the blob is the track.
                awaitEachGesture {
                    // A middle control's ruler sticks to the finger, as the dial's: the value runs against the drag.
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val travel = if (middleRest(home)) -width * BlobStyle.rulerReach else width
                    val down = awaitFirstDown(requireUnconsumed = true)
                    if (down.uptimeMillis - lastTap <= doubleTap) {
                        lastTap = 0L
                        down.consume()
                        haptics.rest()
                        owner.reset()
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    var dx = 0f
                    var finer = false
                    // A press held still on the blob runs the drag at a quarter of the finger's travel.
                    val race = withTimeoutOrNull(DS.EditorStyle.fineMs) {
                        BlobRace(awaitHorizontalTouchSlopOrCancellation(down.id) { change, over -> change.consume(); dx = over })
                    }
                    val grabbed = if (race == null) {
                        finer = true
                        haptics.tick()
                        currentEvent.changes.firstOrNull { it.id == down.id && it.pressed } ?: return@awaitEachGesture
                    } else race.change
                    if (grabbed == null) {
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && up.changedToUpIgnoreConsumed() && !up.isConsumed) lastTap = up.uptimeMillis
                        return@awaitEachGesture
                    }
                    // Read as the hand takes it: another photo's value may have come in since the finger landed.
                    val start = resting
                    val gain = if (finer) DS.EditorStyle.fine else 1f
                    var bound = false
                    pull = 0f
                    held = true
                    dragged = (start + dx / travel).coerceIn(0f, 1f)
                    detents.start()
                    detents.move(start, dragged, home, marks)
                    owner.grab()
                    var lifted = false
                    try {
                        owner.slide(dragged)
                        lifted = horizontalDrag(grabbed.id) { change ->
                            dx += change.positionChange().x * gain
                            change.consume()
                            val was = dragged
                            val raw = start + dx / travel
                            dragged = raw.coerceIn(0f, 1f)
                            // The finger's overshoot in widths, on the screen's side it went: the ruler runs against it.
                            val over = (raw - dragged) * travel / width
                            pull = if (still) 0f else kotlin.math.sign(over) * BlobStyle.stretchMost * (1f - 1f / (1f + abs(over) * BlobStyle.stretchGive))
                            if ((over != 0f) != bound) {
                                bound = over != 0f
                                if (bound) haptics.edge()
                            }
                            detents.move(was, dragged, home, marks)
                            owner.slide(dragged)
                        }
                    } finally {
                        // Let go beside the rest it crossed, the value is laid on it in the drag's own step.
                        val to = home
                        if (lifted && to != null && detents.catches(dragged, to, SliderFeel.catch.toPx() / abs(travel))) {
                            haptics.rest()
                            owner.slide(to)
                            dragged = to
                        }
                        handed = true
                        val left = pull
                        pull = 0f
                        if (left != 0f) scope.launch {
                            back = left
                            catchOn(left, 0f, 0f) { back = it }
                        }
                        held = false
                        owner.release()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.padding(horizontal = BlobStyle.end, vertical = BlobStyle.clear), contentAlignment = Alignment.Center) { value() }
        Row(Modifier.matchParentSize(), verticalAlignment = Alignment.CenterVertically) {
            BlobEnd(lessGlyph, lessHelp, stepping, less)
            Box(Modifier.weight(1f))
            BlobEnd(moreGlyph, moreHelp, stepping, more)
        }
    }
}

/**
 * The blob's face under a slider or a wheel, kept while one hands over to the other so the face never fades (owner,
 * r33); come where no face lay, it opens from its centre, uncovering what it holds as it widens.
 */
@Composable
fun BlobFace(modifier: Modifier = Modifier, opening: Boolean = false, content: @Composable () -> Unit) {
    val colour = LocalControlFace.current ?: BlobStyle.face
    val still = reducedMotion()
    val open = remember { motionShare(if (opening && !still) 0f else 1f) }
    LaunchedEffect(open) { open.settleOn(1f, still) }
    Box(
        modifier.drawWithContent {
            val inset = (size.width * (1f - open.value) / 2).coerceIn(0f, size.width / 2)
            val face = squircle(Rect(inset, 0f, size.width - inset, size.height), minOf(BlobStyle.radius.toPx(), size.height / 2, (size.width - 2 * inset) / 2))
            drawPath(face, colour)
            if (inset <= 0f) drawContent() else clipPath(face) { this@drawWithContent.drawContent() }
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The slop's race against a hold: the drag it grabbed, none for a tap or a touch another hand took. */
private class BlobRace(val change: PointerInputChange?)

/** A wait for the hand's lift. */
private class BlobLift(val up: PointerInputChange?)

/**
 * One end of the blob, − or +: the press steps at once, held `stepHoldMs` it repeats every `stepRepeatMs`; the whole
 * press is one gesture (`held` then `lifted`), so one undo step.
 */
@Composable
internal fun BlobEnd(icon: ImageVector, help: String, enabled: Boolean, hand: StepHand) {
    val haptics = LocalHaptics.current
    val owner by rememberUpdatedState(hand)
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier
            .width(BlobStyle.end)
            .fillMaxHeight()
            .semantics {
                role = Role.Button
                contentDescription = help
                if (enabled) onClick { owner.tapped(); true } else disabled()
            }
            .pointerInput(enabled) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // The end is never the track: its touch stays its own even while the key is off.
                    down.consume()
                    if (!enabled) {
                        haptics.refuse()
                        return@awaitEachGesture
                    }
                    pressed = true
                    haptics.tick()
                    owner.held()
                    try {
                        var wait = ToolsStyle.stepHoldMs
                        while (withTimeoutOrNull(wait) { BlobLift(waitForUpOrCancellation()) } == null) {
                            haptics.tick()
                            owner.repeated()
                            wait = ToolsStyle.stepRepeatMs
                        }
                    } finally {
                        pressed = false
                        owner.lifted()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, Modifier.size(BlobStyle.glyph), if (!enabled) DS.Colour.inkOff else if (pressed) DS.Colour.ink else DS.Colour.ink2)
    }
}

/** The blob's flat squircle face, its fill and, for a middle control, its ruler and index. */
private fun DrawScope.drawBlob(face: Color, fill: SliderFill, at: Float, rest: Float?, middle: Boolean, notches: List<Float>, drawn: Float) {
    val foot = BlobStyle.foot.toPx()
    val clip = squircle(Rect(Offset.Zero, size), min(BlobStyle.radius.toPx(), size.height / 2))
    val from = rest ?: 0f
    val shown = from + (at - from) * drawn
    val span = size.width * BlobStyle.rulerReach
    val centre = size.width / 2
    clipPath(clip) {
        drawRect(face)
        if (middle) {
            // The value's tick under the index: the rest's tick stands off it by the value's way from rest.
            val restX = centre + (from - shown) * span
            drawRect(fillOf(fill, shown >= from), Offset(min(centre, restX), 0f), Size(abs(restX - centre), size.height))
            drawRuler(shown, span, notches)
        } else {
            val x0 = size.width * from
            val x1 = size.width * shown
            drawRect(fillOf(fill, true), Offset(min(x0, x1), 0f), Size(abs(x1 - x0), size.height))
        }
    }
    if (middle) {
        val tall = BlobStyle.tickWhole.toPx() + foot
        drawRect(BlobStyle.indexInk, Offset(centre - BlobStyle.index.toPx() / 2, size.height - tall), Size(BlobStyle.index.toPx(), tall))
    }
}

/** A rectangle with superellipse corners of `radius`: the curvature runs on into the sides, no circular arc. */
internal fun squircle(r: Rect, radius: Float): Path = Path().apply {
    val n = BlobStyle.corner
    val steps = BlobStyle.cornerSteps
    // Corner centres, each swept a quarter turn from its own start angle, clockwise from the top left.
    val corners = listOf(
        Offset(r.left + radius, r.top + radius) to Math.PI,
        Offset(r.right - radius, r.top + radius) to 1.5 * Math.PI,
        Offset(r.right - radius, r.bottom - radius) to 0.0,
        Offset(r.left + radius, r.bottom - radius) to 0.5 * Math.PI,
    )
    corners.forEachIndexed { i, (c, start) ->
        for (k in 0..steps) {
            val t = start + k * Math.PI / 2 / steps
            val x = c.x + radius * Math.signum(cos(t)).toFloat() * abs(cos(t)).pow(2.0 / n).toFloat()
            val y = c.y + radius * Math.signum(sin(t)).toFloat() * abs(sin(t)).pow(2.0 / n).toFloat()
            if (i == 0 && k == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    close()
}

/** The ruler's ticks along the blob's foot, the track's `at` under the index, fading toward the ends as the dial's. */
private fun DrawScope.drawRuler(at: Float, span: Float, notches: List<Float>) {
    val centre = size.width / 2
    val foot = BlobStyle.foot.toPx()
    val w = BlobStyle.tickWidth.toPx()
    val count = (1f / BlobStyle.rulerStep).toInt()
    // The track read left to right, the value's own tick under the index.
    val tickAt = { u: Float -> centre + (u - at) * span }
    for (k in 0..count) {
        val u = k * BlobStyle.rulerStep
        val x = tickAt(u)
        val off = abs(x - centre) / centre
        if (off >= 1f) continue
        val tall = (if (k % BlobStyle.rulerWhole == 0) BlobStyle.tickWhole else BlobStyle.tick).toPx()
        val ink = BlobStyle.ink.copy(alpha = BlobStyle.ink.alpha * cos(off * Math.PI.toFloat() / 2))
        drawRect(ink, Offset(x - w / 2, size.height - foot - tall), Size(w, tall))
    }
    notches.forEach { u ->
        val x = tickAt(u)
        val off = abs(x - centre) / centre
        if (off < 1f) drawRect(BlobStyle.indexInk.copy(alpha = cos(off * Math.PI.toFloat() / 2)), Offset(x - w, size.height - foot - BlobStyle.tickWhole.toPx()), Size(2 * w, BlobStyle.tickWhole.toPx()))
    }
}

/** The fill's flat ink: a level's light, a ramp's hue, a two-ended track's hue on the side it reaches. */
private fun fillOf(fill: SliderFill, high: Boolean): Color = when (fill) {
    is SliderFill.Ramp -> fill.tint.copy(alpha = BlobStyle.hueFill)
    is SliderFill.Bipolar -> (if (high) fill.high else fill.low).copy(alpha = BlobStyle.hueFill)
    else -> BlobStyle.fill
}
