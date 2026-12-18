package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import fr.courtillon.onimobile.ds.cap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.Chip
import fr.courtillon.onimobile.ds.ChipStyle
import fr.courtillon.onimobile.ds.Fine
import fr.courtillon.onimobile.ds.FineStyle
import fr.courtillon.onimobile.ds.BarKeyStyle
import fr.courtillon.onimobile.ds.IdleStyle
import fr.courtillon.onimobile.ds.OptionRail
import fr.courtillon.onimobile.ds.RailStyle
import fr.courtillon.onimobile.ds.ResetKey
import fr.courtillon.onimobile.ds.RestStyle
import fr.courtillon.onimobile.ds.TurnMotion
import fr.courtillon.onimobile.ds.railDrift
import fr.courtillon.onimobile.ds.railOvershoot
import fr.courtillon.onimobile.ds.Bound
import fr.courtillon.onimobile.ds.CarouselFit
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Detent
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Magnet
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Slider
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.peekable
import fr.courtillon.onimobile.ds.struck
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import fr.courtillon.onimobile.roll.RollModel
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
import kotlin.math.roundToInt

private const val MS_PER_S = 1000f

/** One thing a sideways drag on the photo turns: a control of the engine's panel, a slider's keys riding its row. */
internal data class Dial(val block: String, val control: Control) {
    val id: String get() = control.id()
    val keys: List<Key>
        get() = when (control) {
            is Control.Slider -> control.keys
            is Control.Keys -> control.keys
            else -> emptyList()
        }
    /** The control itself moves nothing on this photo: a turn is refused, and `reason` says why. */
    val still: Boolean
        get() = when (control) {
            is Control.Slider -> control.idle
            is Control.Choice -> control.idle
            is Control.Switch -> control.idle
            is Control.Keys -> false
        }
    val reason: String?
        get() = when (control) {
            is Control.Slider -> control.idleReason
            is Control.Choice -> control.idleReason
            is Control.Switch -> control.idleReason
            is Control.Keys -> null
        }?.said
    /** Its row has nothing to give: a still control with no key to press either. */
    val idle: Boolean get() = still && (control !is Control.Slider || control.keys.isEmpty())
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

/** The panel's controls in the order the panel lays them, the colour's blocks first, one row a control. */
internal fun dials(m: RollModel): List<Dial> = ordered(m).flatMap { b -> b.controls.map { Dial(b.name, it) } }

/** The row nearest `at` that is not idle, the one `travel` heads to where two are as near; `at` itself where none is. */
internal fun nearestLive(idle: List<Boolean>, at: Int, travel: Int): Int {
    if (idle.getOrNull(at) != true) return at
    for (far in 1..idle.size) {
        val back = idle.getOrNull(at - far) == false
        val on = idle.getOrNull(at + far) == false
        if (back && (!on || travel < 0)) return at - far
        if (on) return at + far
    }
    return at
}

/** What a dial stands on, as the carousel says it beside its name. */
@Composable
private fun said(d: Dial): String {
    val c = d.control
    return when (c) {
        is Control.Keys -> c.keys.firstOrNull { it.pressed }?.label ?: "—"
        is Control.Slider -> c.readout.text()
        is Control.Choice -> c.options.firstOrNull { it.key == c.chosen }?.name ?: "—"
        is Control.Switch -> stringResource(if (c.on) R.string.switch_on else R.string.switch_off)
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
    /** The half of the stage the turning thumb is in, 1 its right and -1 its left, until the readout has faded. */
    var turnSide by mutableIntStateOf(0)

    /** Where the turned slider stands under the finger, and the option or key a detent lights. */
    var live by mutableStateOf<Float?>(null)
    var aimed by mutableIntStateOf(-1)
    /** The dial whose `live` or `aimed` still stands over the engine's value once lifted, until the engine's own lands. */
    var pending by mutableStateOf<String?>(null)

    /** How far the rail under an option, a key or a switch leans to its next stop, −1 to 1, and gives past an end, in dp. */
    var drift by mutableFloatStateOf(0f)
    var overshoot by mutableFloatStateOf(0f)
    /** A slow hand's fine mode, the knob held by its rest, and each push refused, which shakes the readout. */
    var fine by mutableStateOf(false)
    var caught by mutableStateOf(false)
    var shook by mutableIntStateOf(0)

    private var dial: Dial? = null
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
    private val finer = Fine(haptics::now)
    /** A rail let go springing back to its stop, and a slider gliding to its rest. */
    private var easing: Job? = null
    private var resting: Job? = null
    private var gliding: Control.Slider? = null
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

    /** The row a hand come afresh starts on: the dial last picked, the nearest the photo uses where that one is idle. */
    private fun live(list: List<Dial>): Int = nearestLive(list.map { it.idle }, current(list), 0)

    /**
     * A finger on the photo edits nothing while the base is picked, the photo before its edits (or one's) is held,
     * or a turn's snapshot veils it.
     */
    fun free(): Boolean = !m.picking && !m.comparing && m.peeking == null && !m.veiled && m.blocks.isNotEmpty()

    /**
     * The column moved from row `was` to `now`: a row's detent, a chapter where it enters another block, an edge where
     * it arrives on either end.
     */
    private fun crossed(was: Int, now: Int) {
        val t = haptics.now()
        val rate = abs(now - was) * MS_PER_S / max(1L, t - crossedAt)
        crossedAt = t
        walked += abs(now - was)
        val all = all()
        rows.block(all.getOrNull(now)?.block != all.getOrNull(was)?.block)
        rows.idle(all.getOrNull(now)?.idle == true)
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
        settling?.cancel()
        settling = null
        if (listing) all().getOrNull(at.roundToInt())?.let { m.pick(it.id) }
        return listing
    }

    /** The column shown at once, on the dial the hand turns, or carried on from where it stands. */
    fun list() {
        if (!listing) {
            at = live(all()).toFloat()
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
        if (at.roundToInt() != was) crossed(was, at.roundToInt())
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
                        crossed(passed, at.roundToInt())
                        passed = at.roundToInt()
                    }
                    if (value != at) {
                        walled = true
                        atEnds()
                        cancelAnimation()
                    }
                }
            }
            // The lens rests on a row the photo uses, the nearest, ahead where two are as near; a column all idle keeps its row.
            val heading = (if (flung) speed else at - from).let { if (it < 0f) -1 else 1 }
            val home = nearestLive(all().map { it.idle }, at.roundToInt(), heading)
            var seen = at.roundToInt()
            animate(at, home.toFloat(), animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ ->
                at = v
                if (at.roundToInt() != seen) {
                    crossed(seen, at.roundToInt())
                    seen = at.roundToInt()
                }
            }
            // The lens catches its row: felt after a glide or a walk of a few rows, not a nudge to the next.
            if (!walled && (flung || walked >= DS.HapticStyle.landRows)) haptics.land()
            all().getOrNull(at.roundToInt())?.let { m.pick(it.id) }
            m.learnt()
            delay(st.lingerMs)
            close()
        }
    }

    /** The column put away, the dial it took said a moment at the photo's foot. */
    fun close() {
        settling = null
        if (!listing) return
        all().getOrNull(at.roundToInt())?.let { m.pick(it.id) }
        listing = false
        shown = true
        lifted++
        m.learnt()
    }

    /** A sideways drag takes the dial, at `x` across the photo where a finger on it began the turn. */
    fun grab(x: Float = Float.NaN) {
        // A glide to its rest ends where it was going before another step begins.
        land()
        // A sideways drag over the lingering column turns the row it lit.
        if (listing) close()
        val all = all()
        // A dial gone idle under its own readout is pushed as it stands, to be refused; unseen, the nearest live row stands for it.
        val d = all.getOrNull(if (shown) current(all) else live(all)) ?: return
        if (d.id != m.dial) m.pick(d.id)
        dial = d
        turning = true
        shown = true
        if (!x.isNaN()) turnSide = stageHalf(width, x)
        settled()
        easing?.cancel()
        drift = 0f
        overshoot = 0f
        step = 0
        refused = false
        if (d.still) return
        pending = d.id
        m.grab()
        when (val c = d.control) {
            is Control.Keys -> {
                start = c.keys.indexOfFirst { it.pressed }
                // A lone key is lit only once a detent arms it, a row of keys on the one the photo stands on.
                aimed = if (c.keys.size == 1) -1 else start
            }
            is Control.Slider -> {
                raw = c.position
                live = c.position
                magnet.start(abs(c.position - c.rest) < DS.DialStyle.magnet)
                caught = magnet.caught
                finer.reset()
            }
            is Control.Choice -> {
                start = max(0, c.options.indexOfFirst { it.key == c.chosen })
                aimed = start
            }
            is Control.Switch -> {
                start = if (c.on) 1 else 0
                aimed = start
            }
        }
    }

    /** The finger moved `dx` pixels in `ms`, `total` since the drag was taken for a turn. */
    fun turn(dx: Float, ms: Long, total: Float) {
        val d = dial ?: return
        // A parameter the photo does not use cannot be turned: the push is refused, once, and its readout shaken.
        if (d.still) {
            if (!refused && haptics.refuse()) {
                refused = true
                shook++
            }
            return
        }
        val st = DS.DialStyle
        val pos = total / (st.detent.value * density)
        if (pos > step + 0.5f + st.detentHold) step = floor(pos + 0.5f - st.detentHold).toInt()
        else if (pos < step - 0.5f - st.detentHold) step = ceil(pos - 0.5f + st.detentHold).toInt()
        when (val c = d.control) {
            is Control.Keys -> {
                val n = c.keys.size
                // A lone key is armed by a detent either way; a row of keys is walked, none pressed standing before the first.
                val next = when {
                    n == 1 -> if (step != 0 || aimed == 0) 0 else -1
                    start < 0 && step == 0 -> -1
                    else -> (start + step).coerceIn(0, n - 1)
                }
                // Each detent lays its key at once, the photo following under the finger.
                if (next != aimed && next >= 0) {
                    haptics.tick()
                    m.aim(c.keys[next].id)
                }
                aimed = next
                // With none pressed the walk stands before the first key, a detent either way lighting it.
                if (n > 1) lean(pos, if (start < 0) 1 else start, n - 1 - start)
                // From before the first key the rail leans to it alone, whichever way the push.
                if (start < 0 && step <= 0 || n == 1) drift = if (aimed < 0) abs(railDrift(pos, 0, st.detentHold)) else 0f
            }
            is Control.Slider -> {
                val speed = abs(dx) / ms.coerceAtLeast(1L) / density
                val swift = ((speed - st.fineSpeed) / (st.fastSpeed - st.fineSpeed)).coerceIn(0f, 1f)
                val gain = st.fine + (1f - st.fine) * swift
                val was = live ?: raw
                raw = (raw + dx / (width * st.reach) * gain).coerceIn(0f, 1f)
                // The rest lets go wider than it catches, so a tremor at its edge neither drops nor buzzes it again.
                val near = abs(raw - c.rest) < if (magnet.caught) st.magnetOff else st.magnet
                val now = if (near) c.rest else raw
                if (!magnet.near(near) && c.notches.any { n -> (was - n) * (now - n) < 0f || (now == n && was != n) }) haptics.tick()
                caught = magnet.caught
                fine = finer.feed(gain)
                live = now
                m.slide(c.id, now)
            }
            is Control.Choice -> {
                val next = (start + step).coerceIn(0, max(0, c.options.size - 1))
                if (next != aimed && c.options.isNotEmpty()) {
                    aimed = next
                    haptics.tick()
                    m.choose(c.id, c.options[next].key)
                }
                if (c.options.size > 1) lean(pos, start, c.options.size - 1 - start)
            }
            // A switch is a rail of two stops, off then on.
            is Control.Switch -> {
                val on = (start + step).coerceIn(0, 1)
                if (on != aimed) {
                    aimed = on
                    haptics.tick()
                    m.switch(c.id, on == 1)
                }
                lean(pos, start, 1 - start)
            }
        }
    }

    /** The rail under the hand, `back` stops behind where it started and `on` ahead: its lean, its give and its ends. */
    private fun lean(pos: Float, back: Int, on: Int) {
        drift = railDrift(pos, step.coerceIn(-back, on), DS.DialStyle.detentHold)
        overshoot = railOvershoot(pos, -back.toFloat(), on.toFloat(), DS.DialStyle.detent.value)
        railEnds(pos, back, on)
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
        fine = false
        ease()
        lifted++
        m.learnt()
        if (d == null || d.still) return settled()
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

    /** The rail let go springs back to its stop. */
    private fun ease() {
        val (lean, give) = drift to overshoot
        val scope = scope
        if (scope == null || lean == 0f && give == 0f) {
            drift = 0f
            overshoot = 0f
            return
        }
        easing = scope.launch {
            animate(1f, 0f, animationSpec = spring(TurnMotion.revealDamping, TurnMotion.revealStiffness)) { v, _ ->
                drift = lean * v
                overshoot = give * v
            }
        }
    }

    /**
     * Dial `d` back on its rest, one step: a slider glides there, the photo following at each frame, then lands on it
     * exactly; an option or a switch is laid at once. The rest is felt as it lands, unless `felt` already.
     */
    fun rest(d: Dial, felt: Boolean = false) {
        // Asked again while it glides there, it is on its way already.
        if (gliding?.id == d.id) return
        land()
        shown = true
        val c = d.control
        val scope = scope
        if (c !is Control.Slider || scope == null) {
            lifted++
            m.rest(d.id)
            if (!felt) haptics.rest()
            return
        }
        gliding = c
        turning = true
        pending = d.id
        live = c.position
        m.grab()
        resting = scope.launch {
            try {
                animate(c.position, c.rest, animationSpec = spring(TurnMotion.revealDamping, TurnMotion.revealStiffness)) { v, _ ->
                    live = v
                    m.slide(c.id, v)
                }
                if (!felt) haptics.rest()
            } finally {
                land()
            }
        }
    }

    /** A glide's end, reached or cut short: the slider on its rest exactly, the step it held ended. */
    private fun land() {
        val c = gliding ?: return
        gliding = null
        val glide = resting
        resting = null
        live = c.rest
        caught = true
        turning = false
        lifted++
        val job = m.rest(c.id)
        landing = job
        scope?.launch {
            job.join()
            if (landing === job) settled()
        }
        glide?.cancel()
    }
}

/**
 * One finger edits and two frame: a vertical drag walks the carousel, a sideways one turns the dial, a second finger
 * ends the edit and pinches or pans the view through `pinch`, `pinched` once it lifts, at the speed the pan left it,
 * in pixels a second. Taps are the view's own.
 */
internal suspend fun PointerInputScope.hands(hand: Hand, pinch: (Float, Offset, Offset) -> Unit, pinched: (Offset) -> Unit) {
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
        // The pan's own travel, which no finger lifting makes jump as their centroid does, and its speed.
        var panned = Offset.Zero
        val framing = VelocityTracker()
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
                    panned += pan
                    event.changes.firstOrNull()?.let { framing.addPosition(it.uptimeMillis, panned) }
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
                        if (mode == 1) hand.list() else hand.grab(c.position.x)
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
                3 -> pinched(framing.calculateVelocity().let { Offset(it.x, it.y) })
            }
            mode = -1
        } finally {
            // A gesture cut off (the phone turned, the editor left) still puts the column away and ends its step.
            when (mode) {
                0, 1 -> hand.close()
                2 -> hand.lift()
                3 -> pinched(Offset.Zero)
            }
        }
    }
}

/**
 * Every parameter in a column over the dimmed photo, the one the finger lights in the middle, its block above. On its
 * side, `wide`, the column keeps to the rail and shows the odd count of rows the short stage holds.
 */
@Composable
internal fun Carousel(hand: Hand, m: RollModel, wide: Boolean) {
    val all = hand.all()
    if (all.isEmpty()) return
    // Read once a row changes, not on every pixel the column glides: the rows' depth reads `at` in their layers.
    val lit by remember(all.size) { derivedStateOf { hand.at.roundToInt().coerceIn(0, all.lastIndex) } }
    val item = with(LocalDensity.current) { DS.DialStyle.item.toPx() }
    // The lens swells a breath as each row lands in it, so a detent is seen as well as felt.
    val pop = remember { Animatable(1f) }
    LaunchedEffect(lit) {
        pop.snapTo(DS.DialStyle.pop)
        pop.animateTo(1f, spring(DS.DialStyle.popDamping, DS.DialStyle.popStiffness))
    }
    val lead = if (wide) Modifier.padding(start = CarouselFit.columnLead) else Modifier
    BoxWithConstraints(
        Modifier.fillMaxSize().background(DS.DialStyle.scrim).clipToBounds(),
        contentAlignment = if (wide) Alignment.CenterStart else Alignment.Center,
    ) {
        // Upright every row shows, fading with its distance; on its side, the rows the stage holds round the lens.
        val window = if (wide) with(LocalDensity.current) { sideRows(constraints.maxHeight.toFloat()) } else 0
        Box(
            lead.widthIn(max = DS.DialStyle.width).fillMaxWidth().padding(horizontal = DS.DialStyle.inset).height(DS.DialStyle.lens)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                }
                .drawBehind { cap(DS.Colour.lifted, Offset.Zero, size, size.height / 2) },
        )
        Column(
            lead
                .widthIn(max = DS.DialStyle.width)
                .fillMaxWidth()
                .wrapContentHeight(unbounded = true)
                .requiredHeight(DS.DialStyle.item * all.size)
                .graphicsLayer { translationY = item * all.size / 2 - (hand.at + 0.5f) * item },
        ) {
            all.forEachIndexed { i, d ->
                val first = i > 0 && all[i - 1].block != d.block
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(DS.DialStyle.item)
                        // Rows lean back and shrink as they leave the lens, as on a drum seen edge on.
                        .graphicsLayer {
                            val off = i - hand.at
                            val far = abs(off)
                            alpha = max(DS.DialStyle.floor, 1f - far * DS.DialStyle.fade) * if (window > 0) windowInk(far, window) else 1f
                            val shrink = max(DS.DialStyle.shrinkFloor, 1f - far * DS.DialStyle.shrink)
                            scaleX = shrink
                            scaleY = shrink
                            rotationX = (-off * DS.DialStyle.tilt).coerceIn(-DS.DialStyle.tiltMax, DS.DialStyle.tiltMax)
                            cameraDistance = DS.DialStyle.camera * density
                        }
                        .drawBehind { if (first) drawRect(DS.Colour.separator, Offset(size.width * 0.3f, 0f), size.copy(width = size.width * 0.4f, height = DS.Stroke.hairline.toPx())) }
                        .padding(horizontal = DS.DialStyle.inset + DS.Space.l),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
                ) {
                    val on = i == lit
                    val tone = if (on) Tone.PRIMARY else Tone.SECONDARY
                    // An idle row keeps its place, fainter than any the photo uses.
                    val faint = if (d.idle) Modifier.alpha(IdleStyle.ink) else Modifier
                    // The name gives way before its keys do: a chip is never cut.
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                        Label(d.control.label(), Modifier.weight(1f, fill = false).then(faint), tone = if (d.idle) Tone.TERTIARY else tone, weight = if (on) DS.Type.strong else null)
                        if (d.control is Control.Slider) Chips(d.keys, on, tone)
                    }
                    Label(said(d), faint, role = TextRole.VALUE, tone = if (d.idle) Tone.TERTIARY else if (on) Tone.SELECTED else tone)
                }
            }
        }
        // On its side the eyebrow stands over the column, not over the stage's middle.
        val over = Modifier.align(Alignment.TopStart).then(lead).widthIn(max = DS.DialStyle.width).fillMaxWidth().wrapContentWidth()
        // The block's name, sliding to the next as the column crosses into it.
        AnimatedContent(
            all[lit].block,
            (if (wide) over else Modifier.align(Alignment.TopCenter)).padding(DS.Space.m),
            transitionSpec = {
                val down = all.indexOfFirst { it.block == targetState } > all.indexOfFirst { it.block == initialState }
                (slideInVertically { if (down) it else -it } + fadeIn()) togetherWith (slideOutVertically { if (down) -it else it } + fadeOut())
            },
            label = "block",
        ) { block ->
            // The one caps site: the carousel's eyebrow names the engine's block over a moving column.
            Label(block.uppercase(), role = TextRole.CAPTION, tone = Tone.SECONDARY, tracking = DS.DialStyle.blockTrack)
        }
    }
}

/** A slider's keys on its row: every one where the row is lit, the pressed alone in the row's ink elsewhere, the rest counted. */
@Composable
private fun Chips(keys: List<Key>, lit: Boolean, tone: Tone) {
    val shown = if (lit) keys else keys.filter { it.pressed }
    for (k in shown.take(ChipStyle.most)) Chip(k.label, k.pressed, tone = tone)
    if (shown.size > ChipStyle.most) Chip(stringResource(R.string.keys_more, shown.size - ChipStyle.most), false)
}

/**
 * The turned dial laid over the photo's foot: its name, its value and its own control, which a finger may take too (a
 * double tap rests a slider). It fades a moment after the hand lifts, and shakes at a push it refuses; `wide`, it
 * keeps off the foot and off the thumb.
 */
@Composable
internal fun Readout(hand: Hand, m: RollModel, wide: Boolean, modifier: Modifier) {
    LaunchedEffect(hand.lifted) {
        if (hand.turning) return@LaunchedEffect
        delay(DS.DialStyle.readoutMs)
        if (!hand.turning) hand.shown = false
    }
    val all = hand.all()
    val d = all.getOrNull(hand.current(all))
    val shake = remember { Animatable(0f) }
    LaunchedEffect(hand.shook) {
        if (hand.shook == 0) return@LaunchedEffect
        // A refusal shakes the readout as it shakes a bar key.
        val (stops, ms) = BarKeyStyle.shake to BarKeyStyle.shakeMs
        shake.snapTo(stops.first())
        shake.animateTo(stops.last(), keyframes {
            durationMillis = ms
            for (k in 1 until stops.lastIndex) stops[k] at ms * k / stops.lastIndex
        })
    }
    val showing = hand.shown && !hand.listing && d != null
    val visible = remember { MutableTransitionState(showing) }
    visible.targetState = showing
    val side = thumbSide(hand, visible)
    val foot = footFloor()
    AnimatedVisibility(visible, modifier, enter = fadeIn(), exit = fadeOut()) {
        if (d == null) return@AnimatedVisibility
        val upright = Modifier.widthIn(max = DS.DialStyle.readoutWidth).fillMaxWidth().padding(DS.Space.s)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Its gap to the capsule counted from the capsule's ground, inside the readout's own margin.
            PeekTag(m, d.control.id(), Modifier.offset(y = DS.Space.s - DS.DialStyle.peekGap))
            Box(
                (if (wide) Modifier.sideCapsule(foot, side) else upright)
                    .graphicsLayer { translationX = shake.value * density }
                    .background(DS.DialStyle.scrim, RoundedCornerShape(DS.Radius.card))
                    .padding(horizontal = DS.SectionStyle.inset, vertical = DS.Space.s),
            ) { Turned(hand, m, d) }
        }
    }
    // Held in the panel's sheet, the readout away: the tag alone at the photo's foot.
    if (!showing) PeekTag(m, null, modifier.padding(DS.Space.s))
}

/**
 * What a hold on a control shows, over the photo: Without this setting while the photo is shown without it, Already at
 * rest awhile when it stood there; for control `id` alone, or any when null.
 */
@Composable
internal fun PeekTag(m: RollModel, id: String?, modifier: Modifier) {
    val peeking = m.peeking?.takeIf { id == null || it == id }
    val rested = m.atRest?.takeIf { id == null || it == id }
    // The last words kept while the tag fades, so it never goes blank on its way out.
    var words by remember { mutableStateOf<Int?>(null) }
    val now = if (peeking != null) R.string.without_setting else if (rested != null) R.string.already_rest else null
    if (now != null) words = now
    AnimatedVisibility(
        now != null,
        modifier,
        enter = fadeIn(tween(DS.Motion.peekOutMs)),
        exit = fadeOut(tween(DS.Motion.peekOutMs)),
    ) { words?.let { Tag(stringResource(it)) } }
}

/** A readout's first line: the dial's name, then what rides beside it, on one height whatever it holds. */
@Composable
private fun Line(
    name: String,
    tone: Tone = Tone.SECONDARY,
    peek: ((Boolean) -> Unit)? = null,
    peeked: Boolean = false,
    trailing: @Composable RowScope.() -> Unit,
) {
    // A hold on the name shows the photo without the control; the name struck while it does.
    val without by animateFloatAsState(if (peeked) 1f else 0f, tween(if (peeked) DS.Motion.strikeMs else DS.Motion.peekOutMs), label = "without")
    Row(Modifier.fillMaxWidth().height(ChipStyle.keyHeight), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Label(name, Modifier.weight(1f).peekable(peek = peek).struck { without }, tone = if (peeked) Tone.TERTIARY else tone)
        trailing()
    }
}

/** A slider's keys on the readout's first line, each a small keycap sunk while the photo stands on what it laid. */
@Composable
private fun Keycaps(keys: List<Key>, m: RollModel, tapped: () -> Unit) {
    for (k in keys) {
        Button(k.label, kind = ButtonKind.KEYCAP, size = ButtonSize.CHIP, on = k.pressed, enabled = !m.busy) {
            tapped()
            m.press(k.id)
        }
    }
}

@Composable
private fun Turned(hand: Hand, m: RollModel, d: Dial) {
    // A hand on the readout's own control keeps it shown, and lets it fade once it lifts.
    val held = { on: Boolean ->
        hand.turning = on
        hand.shown = true
        if (!on) hand.lifted++
    }
    // Held still on its first line: the photo without this control until the finger lifts.
    val peek = { on: Boolean ->
        held(on)
        m.peek(if (on) d.control.id() else null)
    }
    val peeked = m.peeking == d.control.id()
    val live = hand.turning || hand.pending == d.id
    val back = stringResource(R.string.reset_rest)
    // A dial gone idle hands its control's place over to the reason the engine gives.
    Crossfade(d.still, animationSpec = tween(TurnMotion.handoverMs), label = "idle") { still ->
        val c = d.control
        when {
            still -> Still(d, m) { held(false) }
            c is Control.Slider -> key(c.id) {
                val at = hand.live?.takeIf { live } ?: c.position
                Slider(
                    c.label,
                    (if (hand.fine) c.fine else c.readout).text(),
                    at,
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
                        // The double tap is felt by the rail as it is given.
                        override fun reset() = hand.rest(d, felt = true)
                    },
                    fill = painted(c.lit),
                    knob = when (c.knob) { Ink.WHITE -> Knob.WHITE; Ink.BLACK -> Knob.BLACK; else -> Knob.GREY },
                    rest = c.rest,
                    notches = c.notches,
                    turned = hand.turning,
                    caught = { hand.caught },
                    fine = { hand.fine },
                    rolling = true,
                    peek = peek,
                    peeked = peeked,
                ) {
                    // One height whatever rides the line, so a key coming or going moves nothing.
                    Row(Modifier.height(ChipStyle.keyHeight), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                        Keycaps(c.keys, m) { held(false) }
                        ResetKey(abs(at - c.rest) > RestStyle.off, back, enabled = !m.busy) { hand.rest(d) }
                        AnimatedVisibility(hand.fine, enter = fadeIn(tween(FineStyle.fadeMs)), exit = fadeOut(tween(FineStyle.fadeMs))) {
                            Label(stringResource(R.string.fine_mode), Modifier.nearer(DS.Space.s - FineStyle.gap), role = TextRole.CAPTION, tone = Tone.TERTIARY)
                        }
                    }
                }
            }
            c is Control.Keys -> Column(verticalArrangement = Arrangement.spacedBy(DS.SliderStyle.labelGap)) {
                Line(c.label) {}
                val lit = if (live && hand.aimed >= 0) hand.aimed else c.keys.indexOfFirst { it.pressed }
                OptionRail(c.keys.map { it.label }, lit, { hand.drift }, { hand.overshoot }, !m.busy, {
                    held(false)
                    m.press(c.keys[it].id)
                })
            }
            c is Control.Choice -> Column(verticalArrangement = Arrangement.spacedBy(DS.SliderStyle.labelGap)) {
                Line(c.label, peek = peek, peeked = peeked) { ResetKey(!c.atRest, back, enabled = !m.busy) { hand.rest(d) } }
                val at = if (live && hand.aimed >= 0) hand.aimed else c.options.indexOfFirst { it.key == c.chosen }
                OptionRail(c.options.map { it.name }, at, { hand.drift }, { hand.overshoot }, true, {
                    held(false)
                    m.choose(c.id, c.options[it].key)
                })
            }
            c is Control.Switch -> Column(verticalArrangement = Arrangement.spacedBy(DS.SliderStyle.labelGap)) {
                Line(c.label, peek = peek, peeked = peeked) { ResetKey(!c.atRest, back, enabled = !m.busy) { hand.rest(d) } }
                val on = if (live && hand.aimed >= 0) hand.aimed else if (c.on) 1 else 0
                OptionRail(listOf(stringResource(R.string.switch_off), stringResource(R.string.switch_on)), on, { hand.drift }, { hand.overshoot }, true, {
                    held(false)
                    m.switch(c.id, it == 1)
                })
            }
        }
    }
}

/** A dial the photo does not use, lit all the same: its line as it stands, fainter, and why in its control's place. */
@Composable
private fun Still(d: Dial, m: RollModel, tapped: () -> Unit) {
    val c = d.control
    val reason = d.reason ?: stringResource(R.string.idle_fallback)
    Column(Modifier.semantics(mergeDescendants = true) { stateDescription = reason }, verticalArrangement = Arrangement.spacedBy(DS.SliderStyle.labelGap)) {
        Line(c.label(), Tone.TERTIARY) {
            Keycaps(d.keys, m, tapped)
            if (c is Control.Slider) Label(c.readout.text(), role = TextRole.VALUE, tone = Tone.TERTIARY)
        }
        Box(Modifier.fillMaxWidth().height(RailStyle.band), contentAlignment = Alignment.Center) {
            Label(reason, role = TextRole.CAPTION, tone = Tone.TERTIARY, centred = true)
        }
    }
}

/** A word drawn `by` nearer what follows it than its line's gap would lay it. */
private fun Modifier.nearer(by: Dp): Modifier = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    layout((placed.width - by.roundToPx()).coerceAtLeast(0), placed.height) { placed.place(0, 0) }
}

/** The photo's gestures said once over it, until the hand has used them. */
@Composable
internal fun Hint(modifier: Modifier) {
    Column(
        modifier
            .padding(DS.Space.l)
            .widthIn(max = DS.DialStyle.readoutWidth)
            .background(DS.DialStyle.scrim, RoundedCornerShape(DS.Radius.card))
            .padding(DS.SectionStyle.inset),
        verticalArrangement = Arrangement.spacedBy(DS.Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Label(stringResource(R.string.hint_choose), wrap = true, centred = true)
        Label(stringResource(R.string.hint_turn), wrap = true, centred = true)
        Label(stringResource(R.string.hint_more), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true, centred = true)
    }
}
