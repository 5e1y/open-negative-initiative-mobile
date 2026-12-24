package fr.courtillon.onimobile.ds

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Two values as one point on a square (owner's call): its sizes, its rulers, its point and the places marked on it. */
object FieldStyle {
    /** Its side, a share of the window's height, within these and what the keys beside it leave of the width. */
    val least = 168.dp
    val most = 216.dp
    val leastBeside = 144.dp
    const val share = 0.26f
    /** The keys' two columns at their narrowest, with the square's air. */
    val keys = 172.dp
    val radius = BlobStyle.radius
    /** The values' ends off its sides, so the point stays whole on them. */
    val inset = DS.Space.m
    /** The two rulers crossing in its middle. */
    val tick = 5.dp
    val tickWhole = 10.dp
    val tickInk = DS.Colour.white.copy(alpha = 0.32f)
    val tickWholeInk = DS.Colour.white.copy(alpha = 0.5f)
    /** The point: its radius, what a press adds to it, and what a fine drag, opening it into a ring, adds again. */
    val point = 11.dp
    val pressed = 4.dp
    val fine = 5.dp
    val pointInk = DS.Colour.ink
    val ring = 2.5.dp
    val core = 2.dp
    val halo = 8.dp
    val haloInk = Color(0x80000000)
    /** A place: a dot, the one at rest hollow, the places joined by a hairline. */
    val place = 3.5.dp
    val home = 4.5.dp
    val homeRing = 1.5.dp
    val placeInk = DS.Colour.white
    val homeInk = DS.Colour.ground
    val joinInk = DS.Colour.white.copy(alpha = 0.3f)
    /** A point let go this near a place is laid on it. */
    val magnet = 11.dp
    /** Dragged past an end the square gives this much toward the finger, less and less. */
    val give = 7.dp
    const val giveRate = 2f
    /** The two readouts at its head. */
    val headTop = DS.Space.sm
    val headSide = DS.Space.ml
    val nameInk = DS.Colour.white.copy(alpha = 0.8f)
    val valueInk = DS.Colour.white

    /** Its side beside the photo on the phone's side, over its keys, in a window `tall` between the insets. */
    fun beside(tall: Dp): Dp = (tall - (DS.Touch.target + DS.Space.s) * KEY_ROWS - DS.Space.s * 2).coerceIn(leastBeside, most).value.toInt().dp

    /** Its side in a window `wide` by `tall` between the insets. */
    fun side(wide: Dp, tall: Dp): Dp = minOf(wide - keys, tall * share).coerceIn(least, most).value.roundToInt().dp
}

/** One of the square's two values: its name, its readout as shown, its place from 0 to 1 and its ruler's ticks, some whole. */
class FieldSide(val name: String, val value: String, val at: Float, val ticks: List<Pair<Float, Boolean>>)

/** A key's place on the square, and the one a hairline joins it to; none for the place at rest. */
class FieldPlace(val key: String, val across: Float, val up: Float, val from: String?)

/** What the square asks of its owner. */
interface FieldHand {
    /** The point taken where it stands, to be `carried` by the finger's travel; else laid under the finger. */
    fun grab(carried: Boolean)
    /** The point at `across`, `up`, both from 0 to 1. */
    fun slide(across: Float, up: Float)
    /** The hand off the square, on the place of key `on` when it let go beside it. */
    fun release(on: String?)
    /** A double tap: the square back on its rest. */
    fun reset()
}

/**
 * Two values as one point on a square, `across` its width and `up` its height: a tap lays the point under the finger, a
 * drag moves it by the finger's travel, never under it; held still first, at a quarter; a double tap rests it.
 */
@Composable
internal fun Field(
    label: String,
    said: String,
    across: FieldSide,
    up: FieldSide,
    places: List<FieldPlace>,
    inks: FieldInks,
    hand: FieldHand,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    val still = reducedMotion()
    val owner by rememberUpdatedState(hand)
    val target by rememberUpdatedState(Offset(across.at, up.at))
    val marks by rememberUpdatedState(places)
    val art = remember(inks) { FieldArt.of(inks) }
    var held by remember { mutableStateOf(false) }
    var finer by remember { mutableStateOf(false) }
    var dragged by remember { mutableStateOf(Offset.Zero) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val x = remember { motionShare(across.at) }
    val y = remember { motionShare(up.at) }
    var handed by remember { mutableStateOf(false) }
    // Let go, the point stays where the finger left it, then settles on the values read back, as Undo or a key moves them.
    LaunchedEffect(across.at, up.at, held) {
        if (held) return@LaunchedEffect
        if (handed) {
            handed = false
            x.snapTo(dragged.x)
            y.snapTo(dragged.y)
        }
        coroutineScope {
            launch { x.settleOn(across.at, still) }
            launch { y.settleOn(up.at, still) }
        }
    }
    val at = { if (held) dragged else Offset(x.value, y.value) }
    var pull by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    val press = animatePress(held)
    val ring = animateChrome(if (finer) 1f else 0f)
    val seen = fade(places.isNotEmpty())
    // How far down the readouts reach over the upright ruler, which starts under them; none where they stand clear of it.
    var head by remember { mutableFloatStateOf(0f) }
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    Box(
        modifier
            .semantics {
                contentDescription = label
                stateDescription = said
            }
            .graphicsLayer {
                translationX = pull.x * FieldStyle.give.toPx()
                translationY = -pull.y * FieldStyle.give.toPx()
            }
            .drawBehind { drawField(art, across.ticks, up.ticks, head, marks, seen.value, at(), press.value, ring.value) }
            .pointerInput(Unit) {
                val room = { (size.width - 2 * FieldStyle.inset.toPx()).coerceAtLeast(1f) }
                val near = { p: Offset -> nearestPlace(marks, p, FieldStyle.magnet.toPx() / room()) }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    if (down.uptimeMillis - lastTap <= doubleTap) {
                        lastTap = 0L
                        haptics.rest()
                        owner.reset()
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    val race = withTimeoutOrNull(DS.EditorStyle.fineMs) {
                        FieldRace(awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() })
                    }
                    val grabbed = if (race == null) currentEvent.changes.firstOrNull { it.id == down.id && it.pressed } else race.change
                    if (grabbed == null) {
                        val lift = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (lift == null || !lift.changedToUpIgnoreConsumed() || lift.isConsumed) return@awaitEachGesture
                        lastTap = lift.uptimeMillis
                        val inset = FieldStyle.inset.toPx()
                        val to = Offset((lift.position.x - inset) / room(), 1f - (lift.position.y - inset) / room()).within()
                        haptics.tick()
                        owner.grab(carried = false)
                        owner.slide(to.x, to.y)
                        owner.release(near(to))
                        return@awaitEachGesture
                    }
                    // A press held still first runs the drag at a quarter of the finger's travel, and no place draws it in.
                    val slow = race == null
                    val gain = if (slow) DS.EditorStyle.fine else 1f
                    if (slow) haptics.tick()
                    var raw = target
                    var on = if (slow) null else near(raw)
                    var bound = false
                    var lifted = false
                    dragged = raw
                    held = true
                    finer = slow
                    owner.grab(carried = true)
                    try {
                        lifted = drag(grabbed.id) { change ->
                            val by = change.positionChange() * gain / room()
                            change.consume()
                            raw += Offset(by.x, -by.y)
                            dragged = raw.within()
                            val over = raw - dragged
                            if (!still) pull = Offset(given(over.x), given(over.y))
                            if ((over != Offset.Zero) != bound) {
                                bound = over != Offset.Zero
                                if (bound) haptics.edge()
                            }
                            val beside = if (slow) null else near(dragged)
                            if (beside != on) {
                                on = beside
                                if (beside != null) haptics.tick()
                            }
                            owner.slide(dragged.x, dragged.y)
                        }
                    } finally {
                        handed = true
                        held = false
                        finer = false
                        val left = pull
                        if (left != Offset.Zero) scope.launch { catchOn(1f, 0f, 0f) { pull = left * it } }
                        owner.release(on.takeIf { lifted && !slow })
                    }
                }
            },
    ) {
        Layout(
            {
                Read(across, Alignment.Start)
                Read(up, Alignment.End)
            },
            Modifier.fillMaxSize().padding(horizontal = FieldStyle.headSide, vertical = FieldStyle.headTop).clearAndSetSemantics {},
        ) { (first, second), c ->
            val a = first.measure(Constraints())
            val b = second.measure(Constraints())
            // The square never grows with the type: past the size where both stand side by side, its words stop at it.
            val k = minOf(1f, c.maxWidth.toFloat() / (a.width + FieldStyle.headTop.roundToPx() + b.width))
            val clear = c.maxWidth / 2 - FieldStyle.tickWhole.toPx()
            head = if (maxOf(a.width, b.width) * k <= clear) 0f else FieldStyle.headTop.toPx() + a.height * k
            layout(c.maxWidth, c.maxHeight) {
                a.shrunk(this, 0f, k)
                b.shrunk(this, c.maxWidth - b.width * k, k)
            }
        }
    }
}

/** One side's name over its value. */
@Composable
private fun Read(side: FieldSide, align: Alignment.Horizontal) {
    Column(horizontalAlignment = align) {
        BasicText(side.name, style = textStyle(TextRole.CAPTION).copy(color = FieldStyle.nameInk), maxLines = 1)
        BasicText(side.value, style = textStyle(TextRole.BODY, emphasis = true, figures = true).copy(color = FieldStyle.valueInk), maxLines = 1)
    }
}

/** The slop's race against a hold: the drag it grabbed, none for a tap. */
private class FieldRace(val change: PointerInputChange?)

private fun Offset.within() = Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))

/** How far the square gives for a point `over` past an end, a share of its most. */
private fun given(over: Float): Float = sign(over) * (1f - 1f / (1f + 2 * abs(over) * FieldStyle.giveRate))

/** The key whose place lies nearest `at`, within `reach` of it, both shares of the square; none further. */
internal fun nearestPlace(places: List<FieldPlace>, at: Offset, reach: Float): String? =
    places.minByOrNull { (Offset(it.across, it.up) - at).getDistance() }?.takeIf { (Offset(it.across, it.up) - at).getDistance() <= reach }?.key

private fun DrawScope.drawField(
    art: ImageBitmap, across: List<Pair<Float, Boolean>>, up: List<Pair<Float, Boolean>>, head: Float, places: List<FieldPlace>, seen: Float, at: Offset, press: Float, fine: Float,
) {
    val s = FieldStyle
    val inset = s.inset.toPx()
    val on = { x: Float, y: Float -> Offset(inset + x * (size.width - 2 * inset), size.height - inset - y * (size.height - 2 * inset)) }
    val hair = DS.Stroke.hairline.toPx()
    clipPath(squircle(Rect(Offset.Zero, size), minOf(s.radius.toPx(), size.minDimension / 2))) {
        drawImage(art, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
        val line = { c: Offset, whole: Boolean, wide: Boolean ->
            val long = (if (whole) s.tickWhole else s.tick).toPx()
            val box = if (wide) Size(long, hair) else Size(hair, long)
            drawRect(if (whole) s.tickWholeInk else s.tickInk, c - Offset(box.width / 2, box.height / 2), box)
        }
        // Nothing marks the middle but the place at rest.
        across.forEach { (t, whole) -> if (t != MIDDLE) line(on(t, MIDDLE), whole, false) }
        up.forEach { (t, whole) -> if (t != MIDDLE && on(MIDDLE, t).y > head) line(on(MIDDLE, t), whole, true) }
        if (seen > 0f) {
            for (p in places) places.firstOrNull { it.key == p.from }?.let { drawLine(s.joinInk, on(p.across, p.up), on(it.across, it.up), hair, alpha = seen) }
            for (p in places) {
                val c = on(p.across, p.up)
                if (p.from != null) drawCircle(s.placeInk, s.place.toPx(), c, alpha = seen) else {
                    drawCircle(s.homeInk, s.home.toPx(), c, alpha = seen)
                    drawCircle(s.placeInk, s.home.toPx(), c, alpha = seen, style = Stroke(s.homeRing.toPx()))
                }
            }
        }
        val c = on(at.x, at.y)
        val r = s.point.toPx() + s.pressed.toPx() * press + s.fine.toPx() * fine
        val halo = r + s.halo.toPx()
        drawCircle(Brush.radialGradient(0f to s.haloInk, r / halo to s.haloInk, 1f to Color.Transparent, center = c, radius = halo), halo, c, alpha = 1f - fine)
        if (fine < 1f) drawCircle(s.pointInk, r, c, alpha = 1f - fine)
        if (fine > 0f) {
            drawCircle(s.pointInk, r, c, alpha = fine, style = Stroke(s.ring.toPx()))
            drawCircle(s.pointInk, s.core.toPx(), c, alpha = fine)
        }
    }
}

/** The keys' rows under the square on the phone's side. */
private const val KEY_ROWS = 3

/** The middle of a side, where both values rest. */
private const val MIDDLE = 0.5f

/** The square's own glyph: a small square holding a dot where the point stands, both from 0 to 1. */
@Composable
internal fun FieldGlyph(across: Float, up: Float, ink: () -> Color, modifier: Modifier = Modifier) {
    val x = animateChrome(across)
    val y = animateChrome(up)
    Box(
        modifier.fillMaxSize().drawBehind {
            val u = size.minDimension / GLYPH_GRID
            val box = Rect(3 * u, 3 * u, 21 * u, 21 * u)
            drawPath(squircle(box, 7 * u), ink(), style = Stroke(1.5f * u))
            drawCircle(ink(), 2.25f * u, Offset((6.5f + 11f * x.value) * u, (17.5f - 11f * y.value) * u))
        },
    )
}

private const val GLYPH_GRID = 24f
