package fr.courtillon.onimobile.ui

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import fr.courtillon.onimobile.ds.DialRow
import fr.courtillon.onimobile.ds.dialFaces
import fr.courtillon.onimobile.ds.reducedMotion
import kotlinx.coroutines.coroutineScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.min
import fr.courtillon.onimobile.ds.Rail
import fr.courtillon.onimobile.ds.ReadoutCapsule
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.key
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import fr.courtillon.onimobile.ds.cap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.Bound
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Detent
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Magnet
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.RollModel
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.clearAndSetSemantics
import fr.courtillon.onimobile.ds.Lesson
import fr.courtillon.onimobile.ds.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.ghost
import fr.courtillon.onimobile.roll.Whisper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.ui.input.pointer.util.VelocityTracker
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Readout
import uniffi.oni_mobile_ffi.Block
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A slider's keys as a dial of their own: its id is the slider's with this mark. */
private const val KEYS = "#keys"

private const val MS_PER_S = 1000f

/** One thing a sideways drag on the photo turns: a control of the engine's panel, or the keys a slider carries. */
internal data class Dial(val block: String, val control: Control, val keyed: Boolean = false) {
    val id: String get() = control.id() + if (keyed) KEYS else ""
    val keys: List<Key>
        get() = when (control) {
            is Control.Slider -> control.keys
            is Control.Keys -> control.keys
            else -> emptyList()
        }
    val label: String
        get() = when {
            keyed -> "${control.label()} · ${keys.joinToString(" / ") { it.label }}"
            else -> control.label()
        }
    val idle: Boolean
        get() = when (control) {
            is Control.Slider -> control.idle && !keyed
            is Control.Choice -> control.idle
            is Control.Switch -> control.idle
            is Control.Keys -> false
        }
    /** Changed on this frame, as the engine tells each control and key against a fresh frame of the roll. */
    val departed: Boolean
        get() = when {
            keyed || control is Control.Keys -> keys.any { it.departed }
            control is Control.Slider -> control.departed
            control is Control.Choice -> control.departed
            control is Control.Switch -> control.departed
            else -> false
        }
}

internal fun Control.id(): String = when (this) {
    is Control.Slider -> id
    is Control.Choice -> id
    is Control.Switch -> id
    is Control.Keys -> id
}

/** The engine's readout on one line: the end it leans to, then its figure, the unit held to it where the engine spaces it. */
internal fun Readout.text(): String = listOfNotNull(lean, value + (if (spaced) "\u202F" else "") + unit).joinToString(" ")

internal fun Control.label(): String = when (this) {
    is Control.Slider -> label
    is Control.Choice -> label
    is Control.Switch -> label
    is Control.Keys -> label
}

/** The panel's controls in the order the panel lays them, the colour's blocks first, each slider's keys after it. */
internal fun dials(m: RollModel): List<Dial> = ordered(m).flatMap { b ->
    b.controls.flatMap { c ->
        val own = Dial(b.name, c)
        if (c is Control.Slider && c.keys.isNotEmpty()) listOf(own, Dial(b.name, c, keyed = true)) else listOf(own)
    }
}

/** What a dial stands on, as the carousel says it beside its name. */
@Composable
private fun said(d: Dial): String {
    val c = d.control
    return when {
        // A slider's lone key is already in the dial's name: beside it, whether it is pressed, as a switch says it.
        d.keyed && d.keys.size == 1 -> stringResource(if (d.keys[0].pressed) R.string.switch_on else R.string.switch_off)
        d.keyed || c is Control.Keys -> d.keys.firstOrNull { it.pressed }?.label ?: "—"
        c is Control.Slider -> c.readout.text()
        c is Control.Choice -> c.options.firstOrNull { it.key == c.chosen }?.name ?: "—"
        c is Control.Switch -> stringResource(if (c.on) R.string.switch_on else R.string.switch_off)
        else -> ""
    }
}

/**
 * The photo's hand: a vertical drag walks the carousel of every parameter and lifts on the one it lights, a sideways
 * drag turns that one, a slider by the finger's travel, an option, a key or a switch by detents, felt through `haptics`.
 */
@Stable
internal class Hand(private val m: RollModel, private val haptics: Grammar) {
    /** Where the column glides on and lingers once the finger lifts. */
    var scope: CoroutineScope? = null
    /** The photo's width and the screen's density, in pixels, which the travel is laid against. */
    var width = 1f
    var density = 1f

    /** The carousel shown, and where it stands, a row's index the finger may hold between two. */
    var listing by mutableStateOf(false)
    var at by mutableFloatStateOf(0f)

    /** A dial turned now, its readout shown over the photo, and each lift counted so the readout fades after it. */
    var turning by mutableStateOf(false)
    var shown by mutableStateOf(false)
    var lifted by mutableIntStateOf(0)
    /** Each landing the column made and each slow step it took, counted so the lens is seen to catch them. */
    var landed by mutableIntStateOf(0)
    var stepped by mutableIntStateOf(0)

    /** How long the readout stays after the last lift, by what it was; a finger resting on it keeps it. */
    var life = DS.ReadoutStyle.afterPickMs
    var touched by mutableStateOf(false)

    /** Where the turned slider stands under the finger, and the option or key a detent lights. */
    var live by mutableStateOf<Float?>(null)
    var aimed by mutableIntStateOf(-1)
    /** The dial whose `live` or `aimed` still stands over the engine's value once lifted, until the engine's own lands. */
    var pending by mutableStateOf<String?>(null)

    /** Fingers landed on the photo, counted so a lesson's ghost plays again only over a photo left untouched. */
    var fingers = 0
        private set
    /** The lesson pill shown over the photo's foot, which `Lessons` brings and puts away. */
    var told by mutableStateOf(false)

    private var dial: Dial? = null
    /** The row a walk started on, and where a turn took its dial: a lesson is learnt only by moving off either. */
    private var walkFrom = 0
    private var grabbed = 0f
    private var aimedFrom = -1
    private var start = 0
    /** The detent the finger stands on, crossed a little past its half either way so a resting thumb does not flip it. */
    private var step = 0
    private var from = 0f
    private var settling: Job? = null
    private var landing: Job? = null
    private var raw = 0f
    /** The rows felt as the column runs, its two ends, an option rail's ends, a slider's rest. */
    private val rows = Detent(haptics)
    private val ends = Bound(haptics)
    private val rail = Bound(haptics)
    private val magnet = Magnet(haptics)
    /** When the last row was crossed, and the rows crossed since the column came. */
    private var crossedAt = 0L
    private var walked = 0
    /** The column arrived on an end row by crossing onto it, its edge felt then: pressing on past it says nothing more. */
    private var arrived = false
    /** An idle dial pushed sideways: refused once a push. */
    private var refused = false
    private var cached = emptyList<Dial>()
    private var cachedFor: List<Block>? = null

    /** The panel's dials, made again only when the engine's panel changes: a walk reads them on every move. */
    fun all(): List<Dial> {
        val blocks = m.blocks
        if (blocks !== cachedFor) {
            cached = dials(m)
            cachedFor = blocks
        }
        return cached
    }

    /** The dial the hand turns: the one last picked, else the first value it can move. */
    fun current(list: List<Dial>): Int =
        list.indexOfFirst { it.id == m.dial }.takeIf { it >= 0 } ?: max(0, list.indexOfFirst { !it.idle })

    /** A finger on the photo edits nothing while the base is picked or the photo before its edits is held. */
    fun free(): Boolean = !m.picking && !m.comparing && m.blocks.isNotEmpty()

    /**
     * The column moved from row `was` to `now`: a row's detent, a chapter where it enters another block, an edge where
     * it arrives on either end; a step under a slow finger, `walking`, swells the lens.
     */
    private fun crossed(was: Int, now: Int, walking: Boolean) {
        val t = haptics.now()
        val rate = abs(now - was) * MS_PER_S / max(1L, t - crossedAt)
        if (walking && rate <= DS.DialStyle.glideRows) stepped++
        crossedAt = t
        walked += abs(now - was)
        val all = all()
        rows.block(all.getOrNull(now)?.block != all.getOrNull(was)?.block)
        rows.end(now == 0 || now == all.size - 1)
        arrived = rows.cross(now, rate)
    }

    private val row: Float get() = DS.DialStyle.step.value * density
    private val last: Float get() = max(0, all().size - 1).toFloat()

    /**
     * A finger lands: a column still gliding or lingering stops under it, the row lit taken. Whether one was shown, so
     * a tap on it only puts it away.
     */
    fun hold(): Boolean {
        fingers++
        settling?.cancel()
        settling = null
        if (listing) all().getOrNull(at.roundToInt())?.let { m.pick(it.id) }
        return listing
    }

    /** The column shown at once, on the dial the hand turns, or carried on from where it stands. */
    fun list() {
        if (!listing) {
            at = current(all()).toFloat()
            walkFrom = at.roundToInt()
            arrived = false
            haptics.tick()
        }
        // Each drag walks anew, on a lingering column too, so a nudge after a long walk never lands.
        crossedAt = haptics.now()
        walked = 0
        from = at
        listing = true
        shown = false
    }

    /** The column follows the finger: dragged down, it brings the rows above under the light. */
    fun walk(dy: Float) {
        val was = at.roundToInt()
        at = (from - dy / row).coerceIn(0f, last)
        if (at.roundToInt() != was) crossed(was, at.roundToInt(), walking = true)
        atEnds()
    }

    /**
     * The finger lifts at `velocity` pixels a second downwards: a flick glides the column on and slows it, each row
     * passed ticking, then it rests on a row, takes it, lingers a moment and fades.
     */
    fun chosen(velocity: Float) {
        val scope = scope ?: return close()
        settling?.cancel()
        settling = scope.launch {
            val st = DS.DialStyle
            val speed = -velocity / row
            val flung = abs(speed) > st.flingFloor
            // A glide stopped by the column's end lands on its edge, which was the arrival.
            var walled = false
            if (flung) {
                var passed = at.roundToInt()
                AnimationState(at, speed).animateDecay(exponentialDecay(st.friction)) {
                    at = value.coerceIn(0f, last)
                    if (at.roundToInt() != passed) {
                        crossed(passed, at.roundToInt(), walking = false)
                        passed = at.roundToInt()
                    }
                    if (value != at) {
                        walled = true
                        atEnds()
                        cancelAnimation()
                    }
                }
            }
            animate(at, at.roundToInt().toFloat(), animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> at = v }
            // The lens catches its row: felt after a glide or a walk of a few rows, not a nudge to the next.
            if (!walled && (flung || walked >= DS.HapticStyle.landRows)) {
                haptics.land()
                landed++
            }
            all().getOrNull(at.roundToInt())?.let { m.pick(it.id) }
            if (at.roundToInt() != walkFrom) m.walked()
            delay(st.lingerMs)
            close()
        }
    }

    /** The column put away, the dial it took said a moment at the photo's foot. */
    fun close() {
        settling = null
        if (!listing) return
        all().getOrNull(at.roundToInt())?.let { m.pick(it.id) }
        if (at.roundToInt() != walkFrom) m.walked()
        listing = false
        shown = true
        life = DS.ReadoutStyle.afterPickMs
        lifted++
    }

    fun grab() {
        // A sideways drag over the lingering column turns the row it lit.
        if (listing) close()
        val all = all()
        val d = all.getOrNull(current(all)) ?: return
        dial = d
        turning = true
        shown = true
        settled()
        step = 0
        refused = false
        if (d.idle) return
        pending = d.id
        val c = d.control
        when {
            d.keyed || c is Control.Keys -> {
                m.grab()
                start = d.keys.indexOfFirst { it.pressed }
                // A lone key is lit only once a detent arms it, a row of keys on the one the photo stands on.
                aimed = if (d.keys.size == 1) -1 else start
            }
            c is Control.Slider -> {
                m.grab()
                raw = c.position
                grabbed = c.position
                live = c.position
                magnet.start(abs(c.position - c.rest) < DS.DialStyle.magnet)
            }
            c is Control.Choice -> {
                m.grab()
                start = max(0, c.options.indexOfFirst { it.key == c.chosen })
                aimed = start
            }
            c is Control.Switch -> {
                m.grab()
                aimed = if (c.on) 1 else 0
            }
        }
        aimedFrom = aimed
    }

    /** The finger moved `dx` pixels in `ms`, `total` since the drag was taken for a turn. */
    fun turn(dx: Float, ms: Long, total: Float) {
        val d = dial ?: return
        // A parameter the photo does not use cannot be turned: the push is refused, once.
        if (d.idle) {
            if (!refused) refused = haptics.refuse()
            return
        }
        val c = d.control
        val st = DS.DialStyle
        val pos = total / (st.detent.value * density)
        if (pos > step + 0.5f + st.detentHold) step = floor(pos + 0.5f - st.detentHold).toInt()
        else if (pos < step - 0.5f - st.detentHold) step = ceil(pos - 0.5f + st.detentHold).toInt()
        when {
            d.keyed || c is Control.Keys -> {
                val n = d.keys.size
                // A lone key is armed by a detent either way; a row of keys is walked, none pressed standing before the first.
                val next = when {
                    n == 1 -> if (step != 0 || aimed == 0) 0 else -1
                    start < 0 && step == 0 -> -1
                    else -> (start + step).coerceIn(0, n - 1)
                }
                // Each detent lays its key at once, the photo following under the finger.
                if (next != aimed && next >= 0) {
                    haptics.tick()
                    m.aim(d.keys[next].id)
                }
                aimed = next
                // With none pressed the walk stands before the first key, a detent either way lighting it.
                if (n > 1) railEnds(pos, if (start < 0) 1 else start, n - 1 - start)
            }
            c is Control.Slider -> {
                val speed = abs(dx) / ms.coerceAtLeast(1L) / density
                val swift = ((speed - st.fineSpeed) / (st.fastSpeed - st.fineSpeed)).coerceIn(0f, 1f)
                val gain = st.fine + (1f - st.fine) * swift
                val was = live ?: raw
                raw = (raw + dx / (width * st.reach) * gain).coerceIn(0f, 1f)
                // The rest lets go wider than it catches, so a tremor at its edge neither drops nor buzzes it again.
                val near = abs(raw - c.rest) < if (magnet.caught) st.magnetOff else st.magnet
                val now = if (near) c.rest else raw
                if (!magnet.near(near) && c.notches.any { n -> (was - n) * (now - n) < 0f || (now == n && was != n) }) haptics.tick()
                live = now
                m.slide(c.id, now)
            }
            c is Control.Choice -> {
                val next = (start + step).coerceIn(0, max(0, c.options.size - 1))
                if (next != aimed && c.options.isNotEmpty()) {
                    aimed = next
                    haptics.tick()
                    m.choose(c.id, c.options[next].key)
                }
                if (c.options.size > 1) railEnds(pos, start, c.options.size - 1 - start)
            }
            c is Control.Switch -> {
                val on = when {
                    step > 0 -> 1
                    step < 0 -> 0
                    else -> aimed
                }
                if (on != aimed) {
                    aimed = on
                    haptics.tick()
                    m.switch(c.id, on == 1)
                }
            }
        }
    }

    /** The column pressed against its first or last row, unless it arrived there by a crossing that said so. */
    private fun atEnds() {
        if (last > 0f && !arrived) ends.within(at, 0f, last)
    }

    /** A rail walked `pos` detents, `back` steps behind where it started and `on` ahead: each end felt half a detent past. */
    private fun railEnds(pos: Float, back: Int, on: Int) {
        val (lo, hi) = -back - 0.5f to on + 0.5f
        rail.within(pos.coerceIn(lo, hi), lo, hi)
    }

    fun lift() {
        val d = dial
        dial = null
        turning = false
        life = DS.ReadoutStyle.afterTurnMs
        lifted++
        if (d == null || d.idle) return settled()
        // A turn is learnt once it moved the value: a slider by a share of its track, anything else by a detent.
        val moved = if (d.control is Control.Slider && !d.keyed) abs((live ?: grabbed) - grabbed) else if (aimed != aimedFrom) 1f else 0f
        if (moved > 0f) m.edited()
        // A track's position is a float, good to its last bit at 1: a share is read to that bit.
        if (moved + Math.ulp(1f) >= DS.LessonStyle.turnShare) m.turned()
        // The value under the finger stays shown until the step it ends lands, the engine's panel still behind it.
        val job = m.release()
        landing = job
        val scope = scope ?: return settled()
        scope.launch {
            job.join()
            if (landing === job) settled()
        }
    }

    private fun settled() {
        landing = null
        pending = null
        live = null
        aimed = -1
    }
}

/**
 * One finger edits and two frame: a vertical drag walks the carousel, a sideways one turns the dial, a second finger
 * ends the edit and pinches or pans the view through `pinch`, `pinched` once it lifts. Taps are the view's own.
 */
internal suspend fun PointerInputScope.hands(hand: Hand, pinch: (Float, Offset, Offset) -> Unit, pinched: () -> Unit) {
    awaitEachGesture {
        hand.width = size.width.toFloat()
        hand.density = density
        val down = awaitFirstDown(requireUnconsumed = false)
        val stopped = hand.hold()
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        // Undecided, walking, turning, framing; ended once the lift has been dealt with.
        var mode = 0
        var travel = Offset.Zero
        // The travel when the drag was taken, so the slop is not counted into the walk or the detents.
        var origin = Offset.Zero
        var last = down.uptimeMillis
        try {
            do {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } > 1 && mode != 3) {
                    // The column goes at once and a turn ends, so neither covers nor edits the photo being framed.
                    when (mode) {
                        0, 1 -> hand.close()
                        2 -> hand.lift()
                    }
                    mode = 3
                }
                if (mode == 3) {
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    if (zoom != 1f || pan != Offset.Zero) pinch(zoom, event.calculateCentroid(), pan)
                    // Taken from the first event, so the photo's long press never fires under two fingers held still.
                    event.changes.forEach { it.consume() }
                    continue
                }
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                // A drag a control over the photo took (the readout's own) is that control's, not a turn as well.
                if (mode == 0 && c.isConsumed) break
                val d = c.positionChange()
                tracker.addPosition(c.uptimeMillis, c.position)
                travel += d
                val ms = c.uptimeMillis - last
                last = c.uptimeMillis
                when (mode) {
                    0 -> if (travel.getDistance() > viewConfiguration.touchSlop && hand.free()) {
                        mode = if (abs(travel.y) > abs(travel.x)) 1 else 2
                        origin = travel
                        if (mode == 1) hand.list() else hand.grab()
                        c.consume()
                    }
                    1 -> {
                        hand.walk(travel.y - origin.y)
                        c.consume()
                    }
                    2 -> {
                        hand.turn(d.x, ms, travel.x - origin.x)
                        c.consume()
                    }
                }
            } while (event.changes.any { it.pressed })
            when (mode) {
                0 -> if (stopped) hand.close()
                1 -> hand.chosen(tracker.calculateVelocity().y)
                2 -> hand.lift()
                3 -> pinched()
            }
            mode = -1
        } finally {
            // A gesture cut off (the phone turned, the editor left) still puts the column away and ends its step.
            when (mode) {
                0, 1 -> hand.close()
                2 -> hand.lift()
                3 -> pinched()
            }
        }
    }
}

/** The rows a window lit at `lit` composes out of `size`: those it shows and `spare` past each end, none past the roll's. */
internal fun composed(lit: Int, size: Int): IntRange {
    val reach = DS.DialStyle.window / 2 + DS.DialStyle.spare
    return max(0, lit - reach)..min(size - 1, lit + reach)
}

/** A row's ink `far` rows from the lens: the table's steps met linearly, none from one step past its last. */
internal fun inkAt(far: Float): Float {
    val table = DS.DialStyle.ink
    val f = abs(far)
    val i = f.toInt()
    if (i >= table.size) return 0f
    val next = table.getOrElse(i + 1) { 0f }
    return table[i] + (next - table[i]) * (f - i)
}

/**
 * Every parameter on a drum seen through a window of seven rows, its block named above. The lens holds still at the
 * window's middle and the rows turn through it: inside its shape they are drawn again lit, so a row turns semibold and
 * white exactly as it crosses the lens's edge. Only the rows near the window are composed; on its side the window
 * leads from the rail. `shown` is the column's coming: the lens fades in with the band, the rows just after.
 */
@Composable
internal fun Carousel(hand: Hand, m: RollModel, wide: Boolean, shown: Transition<EnterExitState>? = null) {
    val all = hand.all()
    if (all.isEmpty()) return
    val st = DS.DialStyle
    // Read once a row changes, not on every pixel the column glides: the rows' depth reads `at` in their layers.
    val lit by remember(all.size) { derivedStateOf { hand.at.roundToInt().coerceIn(0, all.lastIndex) } }
    val screen = LocalDensity.current
    val item = with(screen) { st.item.toPx() }
    val lensHeight = with(screen) { st.lens.toPx() }
    val gap = with(screen) { st.captionGap.roundToPx() }
    val rise = with(screen) { st.captionRise.roundToPx() }
    val lensIn = shown?.animateFloat({ tween(st.lensInMs, easing = LinearOutSlowInEasing) }, label = "lens") { if (it == EnterExitState.PreEnter) 0f else 1f }
    val rowsIn = shown?.animateFloat({ tween(st.rowsInMs, easing = LinearOutSlowInEasing) }, label = "rows") { if (it == EnterExitState.PreEnter) 0f else 1f }
    val squash = lensMotion(hand)
    // Every row of both copies on the same whole pixel, so the lit words never shimmer apart from the rest.
    val place = { i: Int -> Modifier.graphicsLayer { translationY = ((i - hand.at) * item).roundToInt().toFloat() } }
    Box(Modifier.fillMaxSize(), contentAlignment = if (wide) Alignment.CenterStart else Alignment.Center) {
        // The window's frame: the caption above it, its centre the stage's.
        Box(
            Modifier
                .then(if (wide) Modifier.padding(start = st.columnLead) else Modifier)
                .widthIn(max = st.width)
                .fillMaxWidth()
                .height(st.item * st.window),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Each end dissolves over its share of the window, the mask in the window's own space.
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val mask = Brush.verticalGradient(
                            0f to Color.Transparent, st.maskShare to Color.Black, 1f - st.maskShare to Color.Black, 1f to Color.Transparent,
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(mask, blendMode = BlendMode.DstIn)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                for (i in composed(lit, all.size)) key(i) {
                    val d = all[i]
                    DialRow(
                        d.label,
                        said(d),
                        dialFaces(d.idle, d.departed),
                        lit = false,
                        departed = d.departed,
                        off = { i - hand.at },
                        modifier = place(i).graphicsLayer {
                            alpha = inkAt(abs(i - hand.at)) * (rowsIn?.value ?: 1f)
                            // The label and the value never overlap: their ink is faded as drawn, no layer a row.
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                    )
                }
                // The lens, the owner's keycap, over the rows outside it; inside its shape the lit copies of the rows it holds.
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            alpha = lensIn?.value ?: 1f
                            scaleX = squash.first.value
                            scaleY = squash.second.value
                            shape = LensShape(lensHeight)
                            clip = true
                        }
                        .drawBehind {
                            val top = ((size.height - lensHeight) / 2).roundToInt().toFloat()
                            val lens = Size(size.width, lensHeight)
                            cap(DS.Colour.lens, Offset(0f, top), lens, lensHeight / 2)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    for (i in max(0, lit - 1)..min(all.lastIndex, lit + 1)) key(i) {
                        val d = all[i]
                        DialRow(d.label, said(d), dialFaces(d.idle, d.departed), lit = true, departed = d.departed, off = { i - hand.at }, modifier = place(i))
                    }
                }
            }
            // The block's name a gap above the window's top row, the next one rising into its place.
            Box(
                Modifier.align(Alignment.TopCenter).layout { measurable, constraints ->
                    val p = measurable.measure(constraints)
                    layout(p.width, p.height) { p.place(0, -p.height - gap) }
                },
            ) {
                AnimatedContent(
                    all[lit].block,
                    transitionSpec = {
                        (fadeIn(tween(st.captionInMs)) + slideInVertically(tween(st.captionInMs)) { rise }) togetherWith
                            fadeOut(tween(st.captionOutMs)) using SizeTransform(clip = false)
                    },
                    contentAlignment = Alignment.Center,
                    label = "block",
                ) { block ->
                    Label(block.uppercase(), role = TextRole.CAPTION, tone = Tone.TERTIARY, tracking = st.blockTrack)
                }
            }
        }
    }
}

/** The lens's shape inside the window: as wide as it, `tall` high about its middle on a whole pixel, fully rounded. */
private class LensShape(private val tall: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val top = ((size.height - tall) / 2).roundToInt().toFloat()
        return Outline.Rounded(RoundRect(0f, top, size.width, top + tall, CornerRadius(tall / 2)))
    }
}

/**
 * The lens's scale on each axis: a slow step swells it a breath, a landing squashes it once, wider and lower, each let
 * go on POP. A glide moves only the rows; with animations off the lens never moves, the haptics kept.
 */
@Composable
private fun lensMotion(hand: Hand): Pair<Animatable<Float, AnimationVector1D>, Animatable<Float, AnimationVector1D>> {
    val st = DS.DialStyle
    val x = remember { Animatable(1f) }
    val y = remember { Animatable(1f) }
    val still = reducedMotion()
    val pop = spring<Float>(st.popDamping, st.popStiffness)
    // Counts already reached when the column came are not caught again.
    val steps = remember { hand.stepped }
    val lands = remember { hand.landed }
    LaunchedEffect(hand.stepped) {
        if (still || hand.stepped == steps) return@LaunchedEffect
        x.snapTo(st.swell)
        y.snapTo(st.swell)
        coroutineScope {
            launch { x.animateTo(1f, pop) }
            launch { y.animateTo(1f, pop) }
        }
    }
    LaunchedEffect(hand.landed) {
        if (still || hand.landed == lands) return@LaunchedEffect
        val press = tween<Float>(st.landInMs, easing = FastOutSlowInEasing)
        coroutineScope {
            launch { x.animateTo(st.landX, press) }
            launch { y.animateTo(st.landY, press) }
        }
        coroutineScope {
            launch { x.animateTo(1f, pop) }
            launch { y.animateTo(1f, pop) }
        }
    }
    return x to y
}

/**
 * The turned dial in a capsule over the photo's foot, above the `covered` pixels a sheet takes from it: its name, its
 * value and its own control, which a finger may take too (a double tap rests a slider). It fades a while after the
 * hand lifts, never while a finger rests on it, nor while the screen is explored by touch.
 */
@Composable
internal fun Readout(hand: Hand, m: RollModel, wide: Boolean, covered: Float, modifier: Modifier) {
    val st = DS.ReadoutStyle
    val exploring = exploring()
    LaunchedEffect(hand.lifted, hand.touched, exploring) {
        if (hand.turning || hand.touched || exploring) return@LaunchedEffect
        delay(hand.life)
        if (!hand.turning && !hand.touched) hand.shown = false
    }
    val all = hand.all()
    val d = all.getOrNull(hand.current(all))
    val (enter, exit, swap) = with(LocalDensity.current) { Triple(st.enter.roundToPx(), st.exit.roundToPx(), st.swap.roundToPx()) }
    val settle = spring(st.settleDamping, st.settleStiffness, IntOffset.VisibilityThreshold)
    val under = with(LocalDensity.current) { covered.toDp() }
    BoxWithConstraints(modifier.fillMaxWidth().padding(bottom = (if (wide) st.liftSide else st.lift) + under), contentAlignment = Alignment.BottomCenter) {
        val width = if (maxWidth < st.narrow) maxWidth - st.narrowMargin else min(maxWidth - st.margin, st.widthMax)
        AnimatedVisibility(
            hand.shown && !hand.listing && d != null,
            Modifier.width(width).pointerInput(hand) { touches(hand) },
            enter = fadeIn(tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing)) + slideInVertically(settle) { enter },
            exit = fadeOut(tween(DS.Motion.dissolveMs, easing = FastOutSlowInEasing)) + slideOutVertically(settle) { exit },
        ) {
            // Another dial taking the capsule hands its content over: the old up and out, the new up from below.
            AnimatedContent(
                d?.id,
                transitionSpec = {
                    val inn = tween<Float>(DS.Motion.handoverMs, easing = LinearOutSlowInEasing)
                    val out = tween<Float>(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing)
                    (fadeIn(inn) + slideInVertically(tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing)) { swap }) togetherWith
                        (fadeOut(out) + slideOutVertically(tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing)) { -swap }) using
                        SizeTransform(clip = false)
                },
                label = "readout",
            ) { id ->
                hand.all().firstOrNull { it.id == id }?.let { Turned(hand, m, it) }
            }
        }
    }
}

/** A finger on the capsule, seen before its control takes it and never taken: the readout stays until it lifts. */
private suspend fun PointerInputScope.touches(hand: Hand) = awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    hand.touched = true
    try {
        while (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }) Unit
    } finally {
        hand.touched = false
        hand.life = DS.ReadoutStyle.afterTurnMs
        hand.lifted++
    }
}

/** Whether the screen is explored by touch, as TalkBack does: then nothing it reads leaves on a timer. */
@Composable
private fun exploring(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var on by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val heard = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager?.addTouchExplorationStateChangeListener(heard)
        onDispose { manager?.removeTouchExplorationStateChangeListener(heard) }
    }
    return on
}

/** The dial `d` in its capsule: a slider's rail, a choice's options either side, a bare switch, or its keys. */
@Composable
internal fun Turned(hand: Hand, m: RollModel, d: Dial, modifier: Modifier = Modifier) {
    val c = d.control
    // A hand on the readout's own control keeps it shown, and lets it fade once it lifts.
    val held = { on: Boolean ->
        hand.turning = on
        hand.shown = true
        if (!on) {
            hand.life = DS.ReadoutStyle.afterTurnMs
            hand.lifted++
        }
    }
    val line = Modifier.fillMaxWidth().height(DS.ReadoutStyle.control)
    // What a detent lights stands for the value until the engine's own lands, as the control shows it.
    val live = hand.turning || hand.pending == d.id
    val keys = d.keys
    val lit = if (live) hand.aimed else keys.indexOfFirst { it.pressed }
    val at = (c as? Control.Choice)?.let { if (live && hand.aimed >= 0) hand.aimed else it.options.indexOfFirst { o -> o.key == it.chosen } } ?: -1
    val value = when {
        d.keyed && keys.size == 1 -> said(d)
        d.keyed || c is Control.Keys -> keys.getOrNull(lit)?.label ?: said(d)
        c is Control.Choice -> c.options.getOrNull(at)?.name ?: said(d)
        else -> said(d)
    }
    val row = (d.keyed || c is Control.Keys) && keys.size > 1
    ReadoutCapsule(d.label, value, modifier, well = row) {
        when {
            d.keyed || c is Control.Keys -> {
                if (keys.size == 1) Button(keys[0].label, Modifier.height(DS.ReadoutStyle.control), size = ButtonSize.SMALL, on = lit == 0, enabled = !m.busy) { m.press(keys[0].id) }
                else Tabs(keys.map { it.label }, lit, Modifier.height(DS.ReadoutStyle.control), enabled = !m.busy) { m.press(keys[it].id) }
            }
            c is Control.Slider -> Rail(
                null,
                null,
                hand.live?.takeIf { live } ?: c.position,
                object : SliderHand {
                    override fun grab() {
                        held(true)
                        m.grab()
                    }
                    override fun slide(position: Float) = m.slide(c.id, position)
                    override fun release() {
                        held(false)
                        m.release()
                    }
                    override fun reset() {
                        held(false)
                        m.rest(c.id)
                    }
                },
                line,
                fill = painted(c.lit),
                knob = when (c.knob) { Ink.WHITE -> Knob.WHITE; Ink.BLACK -> Knob.BLACK; else -> Knob.GREY },
                enabled = !c.idle,
                rest = c.rest,
                notches = c.notches,
                turned = hand.turning,
                chroma = DS.ReadoutStyle.chroma,
                reveal = DS.ReadoutStyle.reveal,
                tall = DS.ReadoutStyle.control,
            )
            c is Control.Choice -> {
                // The options either side, a tap taking one: the list goes on under the finger as it goes on here.
                Row(line, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arranged.inline) {
                    val side = @Composable { i: Int, mod: Modifier ->
                        c.options.getOrNull(i)?.let { o ->
                            Label(o.name, mod.clickable(enabled = !c.idle) { held(false); m.choose(c.id, o.key) }, role = TextRole.VALUE, tone = Tone.TERTIARY)
                        } ?: Box(mod)
                    }
                    side(at - 1, Modifier.weight(1f))
                    Label(c.options.getOrNull(at)?.name ?: "—", role = TextRole.SECTION, centred = true)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { side(at + 1, Modifier) }
                }
            }
            c is Control.Switch -> Switch(c.on, line, enabled = !c.idle) { held(false); m.switch(c.id, it) }
        }
    }
}

/** The two gestures a lesson teaches, one at a time. */
private enum class Taught { WALK, TURN }

/**
 * The photo's gestures taught by doing them, a pill at its foot and a ghost fingertip: walk onto another row, then turn
 * a value; each learnt shows its check. It waits while anything lies over the photo, a turn for a dial that moves.
 */
@Composable
internal fun Lessons(hand: Hand, m: RollModel, covered: Boolean) {
    val st = DS.LessonStyle
    val all = hand.all()
    val dial = all.getOrNull(hand.current(all))?.takeIf { !it.idle }
    val due = when {
        !m.walked -> Taught.WALK
        !m.turned -> Taught.TURN
        else -> null
    }
    // The lesson on the pill: it stays past its learning to show its check.
    var on by remember { mutableStateOf(due) }
    var ticked by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf(true) }
    val clear = on != null && hand.free() && !hand.listing && !hand.shown && !covered && m.waiting == null &&
        (on != Taught.TURN || dial != null || ticked)
    LaunchedEffect(clear) {
        if (!clear) {
            hand.told = false
            return@LaunchedEffect
        }
        if (hand.told) return@LaunchedEffect
        delay(if (first) st.appearMs else st.returnMs)
        first = false
        hand.told = true
    }
    val haptics = LocalHaptics.current
    LaunchedEffect(hand.told, due) {
        val was = on ?: return@LaunchedEffect
        if (!hand.told || due == was) return@LaunchedEffect
        // Learnt while the pill was away: its check traces, holds, then the next lesson's words come in, or it goes.
        ticked = true
        if (due == null) haptics.land()
        delay(st.checkMs + st.doneHoldMs)
        on = due
        ticked = false
    }
    val reduced = reducedMotion()
    val density = LocalDensity.current
    val ghost = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val ghostAlpha = remember { Animatable(0f) }
    LaunchedEffect(hand.told, on, ticked) {
        val lesson = on
        if (!hand.told || ticked || reduced || lesson == null) return@LaunchedEffect
        // Out one way, through the centre to the other, and back, in one run; once more if the photo stays untouched.
        val (out, back) = with(density) {
            if (lesson == Taught.WALK) Offset(0f, -st.travelWalk.toPx()) to Offset(0f, st.travelWalkBack.toPx() - st.travelWalk.toPx())
            else Offset(st.travelTurn.toPx(), 0f) to Offset(st.travelTurn.toPx() - st.travelTurnBack.toPx(), 0f)
        }
        suspend fun run() {
            ghost.snapTo(Offset.Zero)
            ghostAlpha.animateTo(1f, tween(st.ghostFadeMs))
            ghost.animateTo(out, tween(st.legMs / 4, easing = FastOutSlowInEasing))
            ghost.animateTo(back, tween(st.legMs / 2, easing = FastOutSlowInEasing))
            ghost.animateTo(Offset.Zero, tween(st.legMs / 4, easing = FastOutSlowInEasing))
            ghostAlpha.animateTo(0f, tween(st.ghostFadeMs))
        }
        run()
        val fingers = hand.fingers
        delay(st.replayMs)
        if (hand.fingers == fingers) run()
    }
    // What the pill says and leads with, kept as it fades away once its last lesson is learnt; the turn names the dial
    // as the engine does, and TalkBack hears the gesture's direction in words.
    var words by remember { mutableStateOf(Said("", "", null)) }
    var checked by remember { mutableStateOf(false) }
    val lesson = on
    if (lesson == Taught.WALK) words = Said(stringResource(R.string.lesson_walk), stringResource(R.string.lesson_walk_said), Icons.slideVertical)
    else if (lesson == Taught.TURN && dial != null) {
        words = Said(stringResource(R.string.lesson_turn, dial.label), stringResource(R.string.lesson_turn_said, dial.label), Icons.slideHorizontal)
    }
    if (lesson != null) checked = ticked
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            if (hand.told && !ticked) ghost(center + ghost.value, ghostAlpha.value)
        }
        Floated(hand.told, Modifier.align(Alignment.BottomCenter).padding(bottom = st.lift), from = 1) {
            Lesson(words.text, words.said, words.glyph, checked = checked)
        }
    }
}

/** A lesson's words, what TalkBack says for them, and the glyph they lead with. */
private data class Said(val text: String, val said: String, val glyph: ImageVector?)

/** A fact floating in: on SETTLE and FADE_IN, risen from `from` (1 below, −1 above) by its rise, gone on DISSOLVE. */
@Composable
private fun Floated(shown: Boolean, modifier: Modifier, from: Int, content: @Composable () -> Unit) {
    val st = DS.LessonStyle
    val rise = with(LocalDensity.current) { st.rise.roundToPx() }
    AnimatedVisibility(
        shown,
        modifier,
        enter = fadeIn(tween(st.inMs, easing = LinearOutSlowInEasing)) +
            slideInVertically(spring(st.settleDamping, st.settleStiffness, IntOffset.VisibilityThreshold)) { rise * from },
        exit = fadeOut(tween(st.outMs, easing = FastOutSlowInEasing)),
    ) { content() }
}

/** A gesture whispered once where a notice rests under the bar, for a notice's life, then gone. */
@Composable
internal fun Whispers(m: RollModel, modifier: Modifier) {
    val st = DS.LessonStyle
    val w = m.whispering
    var last by remember { mutableStateOf(w) }
    if (w != null) last = w
    LaunchedEffect(w) {
        if (w == null) return@LaunchedEffect
        delay(st.whisperLife)
        m.whispered()
    }
    val said = stringResource(if (last == Whisper.FULL) R.string.whisper_full else R.string.whisper_before)
    Floated(w != null, modifier.padding(top = st.below), from = -1) { Lesson(said, said, null) }
}
