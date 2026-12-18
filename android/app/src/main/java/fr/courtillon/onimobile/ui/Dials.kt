package fr.courtillon.onimobile.ui

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import fr.courtillon.onimobile.ds.cap
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.animateLanding
import fr.courtillon.onimobile.ds.catchOn
import fr.courtillon.onimobile.ds.glide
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
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.draw.clipToBounds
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
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Magnet
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Slider
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.snapshotFlow
import android.os.SystemClock
import fr.courtillon.onimobile.ds.crossfade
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

/** A slider's keys as a dial of their own: its id is the slider's with this mark. */
private const val KEYS = "#keys"

private const val MS_PER_S = 1000f

/** One thing a sideways drag on the photo turns: a control of the engine's panel, or the keys a slider carries. */
internal data class Dial(val block: String, val caps: String, val control: Control, val keyed: Boolean = false) {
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
}

internal fun Control.id(): String = when (this) {
    is Control.Slider -> id
    is Control.Choice -> id
    is Control.Switch -> id
    is Control.Keys -> id
}

/** The engine's readout in words, for accessibility: its lean, then its figure and unit as the engine spaces them. */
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
        val own = Dial(b.name, b.caps, c)
        if (c is Control.Slider && c.keys.isNotEmpty()) listOf(own, Dial(b.name, b.caps, c, keyed = true)) else listOf(own)
    }
}

/** Whether what a dial stands on is its rest, as the engine tells it: its value then in the quiet ink. */
private fun atRest(d: Dial): Boolean = when (val c = d.control) {
    is Control.Slider -> if (d.keyed) d.keys.none { it.departed } else c.readout.atRest
    is Control.Choice -> c.atRest
    is Control.Switch -> c.atRest
    is Control.Keys -> !c.departed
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

    /** Where the turned slider stands under the finger, and the option or key a detent lights. */
    var live by mutableStateOf<Float?>(null)
    var aimed by mutableIntStateOf(-1)
    /** The dial whose `live` or `aimed` still stands over the engine's value once lifted, until the engine's own lands. */
    var pending by mutableStateOf<String?>(null)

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

    /** A finger held still may show Before: no column nor readout up, no base being picked, a photo with edits to undo. */
    fun comparable(): Boolean = !listing && !shown && !m.picking && m.blocks.isNotEmpty()

    /** Before's tag shown: from the first frame of its blend, or once the photo before has lagged its backstop. */
    var before by mutableStateOf(false)
    private var blending: Job? = null
    private var spoken: Job? = null

    /**
     * Before held or let go: the photo before any edit crossfaded over it, `hold` felt on the first frame it shows,
     * nothing on release; `snap` lets it go at once, a gesture cut off.
     */
    fun compare(on: Boolean, snap: Boolean = false) {
        blending?.cancel()
        m.compare(on)
        if (!on) before = false
        val scope = scope
        if (scope == null || snap) {
            if (!on) m.compareAt(0f)
            return
        }
        blending = scope.launch {
            if (!on) return@launch crossfade(m.share, 0f) { m.compareAt(it) }
            // As pictures, the photo before is rendered first: its tag shows by the backstop, its blend once it lands.
            if (m.pictures && m.before == null) {
                val landed = withTimeoutOrNull(DS.CompareStyle.backstopMs) { snapshotFlow { m.before }.first { it != null } }
                if (landed == null) {
                    before = true
                    snapshotFlow { m.before }.first { it != null }
                }
            }
            var felt = false
            crossfade(m.share, 1f) { t ->
                if (!felt && t > 0f) {
                    felt = true
                    haptics.hold()
                    before = true
                }
                m.compareAt(t)
            }
        }
    }

    /** Before asked by a screen reader: shown `spokenMs`, or until asked again. */
    fun spoken() {
        val scope = scope ?: return
        if (spoken?.isActive == true) {
            spoken?.cancel()
            return compare(false)
        }
        compare(true)
        spoken = scope.launch {
            delay(DS.CompareStyle.spokenMs)
            compare(false)
        }
    }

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
            at = current(all()).toFloat()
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
            var rows = speed
            if (flung) {
                var passed = at.roundToInt()
                // An end of the column stops the glide dead; else the row is caught at the speed the glide left.
                rows = glide(at, speed, st.friction) { value ->
                    at = value.coerceIn(0f, last)
                    if (at.roundToInt() != passed) {
                        crossed(passed, at.roundToInt())
                        passed = at.roundToInt()
                    }
                    if (value != at) {
                        walled = true
                        atEnds()
                    }
                    value == at
                }
            }
            catchOn(at, at.roundToInt().toFloat(), rows) { at = it }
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
        lifted++
        m.learnt()
        if (d == null || d.idle) return settled()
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

/** What a finger held on the photo has become: still waiting, Before engaged, handed to the hand, or none of it. */
internal sealed interface Held {
    data object Wait : Held
    data object Engage : Held
    data class Handoff(val vertical: Boolean) : Held
    data object Gone : Held
}

/**
 * Before's recogniser, pure: a finger kept within `slop` of where it landed for `holdMs` engages it; once engaged, a
 * move past `handoff` hands the drag on, vertical or not; a second finger, or the slop left before, ends it.
 */
internal class Press(private val holdMs: Long, private val slop: Float, private val handoff: Float, private val clock: () -> Long) {
    private var down = Offset.Zero
    private var last = Offset.Zero
    private var at = 0L
    private var gone = false
    var engaged = false
        private set
    /** Where Before was engaged, then where the drag was handed on. */
    var origin = Offset.Zero
        private set

    fun down(p: Offset) {
        down = p
        last = p
        origin = p
        at = clock()
        engaged = false
        gone = false
    }

    /** Milliseconds left before a finger held still engages Before. */
    fun remaining(): Long = max(0L, holdMs - (clock() - at))

    /** No move, the time alone. */
    fun still(): Held = move(last, 1)

    fun move(p: Offset, pointers: Int): Held {
        if (gone) return Held.Gone
        last = p
        if (pointers > 1) return end()
        if (!engaged) {
            if ((p - down).getDistance() > slop) return end()
            if (clock() - at < holdMs) return Held.Wait
            engaged = true
            origin = p
            return Held.Engage
        }
        val d = p - origin
        if (d.getDistance() <= handoff) return Held.Wait
        origin = p
        gone = true
        return Held.Handoff(abs(d.y) >= abs(d.x))
    }

    private fun end(): Held {
        gone = true
        return Held.Gone
    }
}

/**
 * One finger edits and two frame: a vertical drag walks the carousel, a sideways one turns the dial, a second finger
 * ends the edit and pinches or pans the view through `pinch`, `pinched` once it lifts; held still, it shows Before
 * and hands the same drag on once it moves. Taps are the view's own, never one that held Before.
 */
internal suspend fun PointerInputScope.hands(hand: Hand, pinch: (Float, Offset, Offset) -> Unit, pinched: () -> Unit) {
    awaitEachGesture {
        hand.width = size.width.toFloat()
        hand.density = density
        val down = awaitFirstDown(requireUnconsumed = false)
        val stopped = hand.hold()
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        val press = Press(DS.CompareStyle.holdMs, viewConfiguration.touchSlop, DS.CompareStyle.handoff.toPx(), SystemClock::uptimeMillis)
        press.down(down.position)
        // A finger that caught a gliding column, or lands with a readout up, never shows Before.
        var armed = !stopped && hand.comparable()
        // Undecided, walking, turning, framing, comparing; ended once the lift has been dealt with.
        var mode = 0
        var travel = Offset.Zero
        // The travel when the drag was taken, so the slop is not counted into the walk or the detents.
        var origin = Offset.Zero
        var last = down.uptimeMillis
        val engage = {
            if (hand.comparable()) {
                mode = 4
                hand.compare(true)
            } else armed = false
        }
        try {
            while (true) {
                val event = if (mode == 0 && armed) withTimeoutOrNull(max(1L, press.remaining())) { awaitPointerEvent() } else awaitPointerEvent()
                if (event == null) {
                    if (press.still() == Held.Engage) engage() else armed = false
                    continue
                }
                val pointers = event.changes.count { it.pressed }
                if (pointers > 1 && mode != 3) {
                    // The column goes at once and a turn ends, so neither covers nor edits the photo being framed.
                    when (mode) {
                        0, 1 -> hand.close()
                        2 -> hand.lift()
                        4 -> hand.compare(false)
                    }
                    mode = 3
                }
                if (mode == 3) {
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    if (zoom != 1f || pan != Offset.Zero) pinch(zoom, event.calculateCentroid(), pan)
                    event.changes.forEach { it.consume() }
                    if (event.changes.none { it.pressed }) break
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
                if (mode == 0 && armed) when (press.move(c.position, pointers)) {
                    Held.Engage -> engage()
                    Held.Gone -> armed = false
                    else -> Unit
                }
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
                    4 -> {
                        // Every change taken while Before shows, its lift too, so it ends as no tap.
                        event.changes.forEach { it.consume() }
                        val held = press.move(c.position, pointers)
                        if (held is Held.Handoff) {
                            hand.compare(false)
                            origin = travel
                            mode = if (held.vertical) 1 else 2
                            if (mode == 1) hand.list() else hand.grab()
                        }
                    }
                }
                if (event.changes.none { it.pressed }) break
            }
            when (mode) {
                0 -> if (stopped) hand.close()
                1 -> hand.chosen(tracker.calculateVelocity().y)
                2 -> hand.lift()
                3 -> pinched()
                4 -> hand.compare(false)
            }
            mode = -1
        } finally {
            // A gesture cut off (the phone turned, the editor left) still puts the column away and ends its step.
            when (mode) {
                0, 1 -> hand.close()
                2 -> hand.lift()
                3 -> pinched()
                4 -> hand.compare(false, snap = true)
            }
        }
    }
}

/** Every parameter in a column over the dimmed photo, the one the finger lights in the middle, its block above. */
@Composable
internal fun Carousel(hand: Hand, m: RollModel) {
    val all = hand.all()
    if (all.isEmpty()) return
    // Read once a row changes, not on every pixel the column glides: the rows' depth reads `at` in their layers.
    val lit by remember(all.size) { derivedStateOf { hand.at.roundToInt().coerceIn(0, all.lastIndex) } }
    val item = with(LocalDensity.current) { DS.DialStyle.item.toPx() }
    // The lens swells a breath as each row lands in it, so a detent is seen as well as felt.
    val pop = animateLanding(lit, DS.DialStyle.pop)
    Box(Modifier.fillMaxSize().background(DS.DialStyle.scrim).clipToBounds(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.widthIn(max = DS.DialStyle.width).fillMaxWidth().padding(horizontal = DS.DialStyle.inset).height(DS.DialStyle.lens)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                }
                .drawBehind { cap(DS.Colour.lifted, Offset.Zero, size, size.height / 2) },
        )
        Column(
            Modifier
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
                            alpha = max(DS.DialStyle.floor, 1f - far * DS.DialStyle.fade)
                            val shrink = max(DS.DialStyle.shrinkFloor, 1f - far * DS.DialStyle.shrink)
                            scaleX = shrink
                            scaleY = shrink
                            rotationX = (-off * DS.DialStyle.tilt).coerceIn(-DS.DialStyle.tiltMax, DS.DialStyle.tiltMax)
                            cameraDistance = DS.DialStyle.camera * density
                        }
                        .drawBehind { if (first) drawRect(DS.Colour.separator, Offset(size.width * 0.3f, 0f), size.copy(width = size.width * 0.4f, height = DS.Stroke.hairline.toPx())) }
                        .padding(horizontal = DS.DialStyle.inset + DS.BarStyle.ends),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arranged.inline,
                ) {
                    // The lit row reads a step above the column, its value a size above its name; every value is quiet at rest.
                    val on = i == lit
                    val tone = if (on) Tone.PRIMARY else Tone.SECONDARY
                    Label(d.label, Modifier.weight(1f), role = if (on) TextRole.HEADING else TextRole.BODY, tone = if (d.idle) Tone.TERTIARY else tone)
                    val c = d.control
                    if (c is Control.Slider && !d.keyed) Figure(c.readout, role = if (on) FigureRole.LIT else FigureRole.BODY)
                    else Label(said(d), role = if (on) TextRole.HEADING else TextRole.BODY, tone = if (atRest(d)) Tone.TERTIARY else Tone.PRIMARY)
                }
            }
        }
        // The block's name, sliding to the next as the column crosses into it.
        Handover(
            all[lit].block,
            Modifier.align(Alignment.TopCenter).padding(DS.DialStyle.blockMargin),
            align = Alignment.TopCenter,
            rise = { from, to -> if (all.indexOfFirst { it.block == to } > all.indexOfFirst { it.block == from }) 1f else -1f },
        ) { block ->
            // The one caps site: the carousel's eyebrow names the engine's block, its capitals the engine's.
            Label(all.first { it.block == block }.caps, role = TextRole.MICRO, tone = Tone.TERTIARY, caps = true)
        }
    }
}

/**
 * The turned dial laid over the photo's foot: its name, its value and its own control, which a finger may take too (a
 * double tap rests a slider). It fades a moment after the hand lifts.
 */
@Composable
internal fun Readout(hand: Hand, m: RollModel, modifier: Modifier) {
    LaunchedEffect(hand.lifted) {
        if (hand.turning) return@LaunchedEffect
        delay(DS.DialStyle.readoutMs)
        if (!hand.turning) hand.shown = false
    }
    val all = hand.all()
    val d = all.getOrNull(hand.current(all))
    Appear(hand.shown && !hand.listing && d != null, modifier) {
        if (d == null) return@Appear
        Box(
            Modifier
                .widthIn(max = DS.DialStyle.readoutWidth)
                .fillMaxWidth()
                .padding(DS.DialStyle.readoutMargin)
                .background(DS.DialStyle.scrim, RoundedCornerShape(DS.Corner.card))
                .padding(horizontal = DS.Touch.edge, vertical = DS.DialStyle.readoutInset),
        ) { Turned(hand, m, d) }
    }
}

@Composable
private fun Turned(hand: Hand, m: RollModel, d: Dial) {
    val c = d.control
    // A hand on the readout's own control keeps it shown, and lets it fade once it lifts.
    val held = { on: Boolean ->
        hand.turning = on
        hand.shown = true
        if (!on) hand.lifted++
    }
    when {
        d.keyed || c is Control.Keys -> Stack {
            Label(d.control.label(), Modifier.part(Part.TITLE), tone = Tone.SECONDARY)
            val keys = d.keys
            val lit = if (hand.turning || hand.pending == d.id) hand.aimed else keys.indexOfFirst { it.pressed }
            val control = Modifier.part(Part.CONTROL)
            if (keys.size == 1) Button(keys[0].label, control, size = ButtonSize.SMALL, on = lit == 0, enabled = !m.busy) { m.press(keys[0].id) }
            else Tabs(keys.map { it.label }, lit, control, enabled = !m.busy) { m.press(keys[it].id) }
        }
        c is Control.Slider -> Slider(
            c.label,
            c.readout,
            c.readout.text(),
            hand.live?.takeIf { hand.turning || hand.pending == d.id } ?: c.position,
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
            fill = painted(c.lit),
            knob = when (c.knob) { Ink.WHITE -> Knob.WHITE; Ink.BLACK -> Knob.BLACK; else -> Knob.GREY },
            enabled = !c.idle,
            rest = c.rest,
            notches = c.notches,
            turned = hand.turning,
        )
        c is Control.Choice -> Stack {
            Label(c.label, Modifier.part(Part.TITLE), tone = Tone.SECONDARY)
            val at = if ((hand.turning || hand.pending == d.id) && hand.aimed >= 0) hand.aimed else c.options.indexOfFirst { it.key == c.chosen }
            // The options either side, a tap taking one: the list goes on under the finger as it goes on here.
            Row(Modifier.fillMaxWidth().part(Part.CONTROL), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arranged.inline) {
                val side = @Composable { i: Int, mod: Modifier ->
                    c.options.getOrNull(i)?.let { o ->
                        Label(o.name, mod.clickable(enabled = !c.idle) { held(false); m.choose(c.id, o.key) }, tone = Tone.TERTIARY)
                    } ?: Box(mod)
                }
                side(at - 1, Modifier.weight(1f))
                val rested = c.atRest && c.options.getOrNull(at)?.key == c.chosen
                Label(c.options.getOrNull(at)?.name ?: "—", role = TextRole.HEADING, tone = if (rested) Tone.TERTIARY else Tone.PRIMARY, centred = true)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { side(at + 1, Modifier) }
            }
        }
        c is Control.Switch -> Switch(c.label, c.on, Modifier.fillMaxWidth(), enabled = !c.idle) { held(false); m.switch(c.id, it) }
    }
}

/** The photo's gestures said once over it, until the hand has used them. */
@Composable
internal fun Hint(modifier: Modifier) {
    Column(
        modifier
            .padding(DS.DialStyle.hintMargin)
            .widthIn(max = DS.DialStyle.readoutWidth)
            .background(DS.DialStyle.scrim, RoundedCornerShape(DS.Corner.card))
            .padding(DS.Touch.edge),
        verticalArrangement = Arranged.lines,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Label(stringResource(R.string.hint_choose), wrap = true, centred = true)
        Label(stringResource(R.string.hint_turn), wrap = true, centred = true)
        Label(stringResource(R.string.hint_more), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true, centred = true)
    }
}
