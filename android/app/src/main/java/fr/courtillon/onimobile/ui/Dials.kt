package fr.courtillon.onimobile.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.roll.KEYED
import fr.courtillon.onimobile.roll.id
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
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

/** One thing a sideways drag on the photo turns: a control of the engine's panel, or the keys a slider carries. */
internal data class Dial(val block: String, val control: Control, val keyed: Boolean = false) {
    val id: String get() = control.id() + if (keyed) KEYED else ""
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

    /** Where the turned slider stands under the finger, and the option or key a detent lights. */
    var live by mutableStateOf<Float?>(null)
    var aimed by mutableIntStateOf(-1)
    /** The dial whose `live` or `aimed` still stands over the engine's value once lifted, until the engine's own lands. */
    var pending by mutableStateOf<String?>(null)
    /** What the last undo or redo took back, said by the readout until a turn or a walk; the step last heard. */
    var told by mutableStateOf<Told?>(null)
    var heard = m.toldSerial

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

    /**
     * An undo or a redo said: the column put away without taking its lit row, then the dial it moved made the hand's,
     * so the readout says it and the next turn goes on from it.
     */
    suspend fun told(t: Told) {
        if (listing) {
            settling?.cancel()
            settling = null
            listing = false
            delay(DS.DialStyle.fadeMs.toLong())
        }
        if (t is Told.Moved) m.pick(t.dial)
        told = t
        shown = true
        lifted++
    }

    /** The column shown at once, on the dial the hand turns, or carried on from where it stands. */
    fun list() {
        told = null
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
            animate(at, at.roundToInt().toFloat(), animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> at = v }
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

    /** The column and the readout put away at once, the row lit taken, with no readout after: the photo is hidden. */
    fun hide() {
        settling?.cancel()
        settling = null
        if (listing) all().getOrNull(at.roundToInt())?.let { m.pick(it.id) }
        listing = false
        if (!turning) shown = false
    }

    fun grab() {
        told = null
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

/** Every parameter in a column over the dimmed photo, the one the finger lights in the middle, its block above. */
@Composable
internal fun Carousel(hand: Hand, m: RollModel) {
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
                    val on = i == lit
                    val tone = if (on) Tone.PRIMARY else Tone.SECONDARY
                    Label(d.label, Modifier.weight(1f), tone = if (d.idle) Tone.TERTIARY else tone, weight = if (on) DS.Type.strong else null)
                    Label(said(d), role = TextRole.VALUE, tone = if (on) Tone.SELECTED else tone)
                }
            }
        }
        // The block's name, sliding to the next as the column crosses into it.
        AnimatedContent(
            all[lit].block,
            Modifier.align(Alignment.TopCenter).padding(DS.DialStyle.blockMargin),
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

/**
 * The turned dial laid over the photo's foot: its name, its value and its own control, which a finger may take too (a
 * double tap rests a slider). It fades a moment after the hand lifts.
 */
@Composable
internal fun Readout(hand: Hand, m: RollModel, modifier: Modifier) {
    LaunchedEffect(hand.lifted) {
        if (hand.turning) return@LaunchedEffect
        delay(if (hand.told != null) DS.ReadoutStyle.afterUndoMs else DS.DialStyle.readoutMs)
        if (!hand.turning) hand.shown = false
    }
    val all = hand.all()
    val d = all.getOrNull(hand.current(all))
    val told = hand.told
    AnimatedVisibility(hand.shown && !hand.listing && (d != null || told is Told.Named), modifier, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .widthIn(max = DS.DialStyle.readoutWidth)
                .fillMaxWidth()
                .padding(DS.DialStyle.readoutMargin)
                .background(DS.DialStyle.scrim, RoundedCornerShape(DS.Corner.card))
                .padding(horizontal = DS.Touch.edge, vertical = DS.DialStyle.readoutInset)
                // An undo is said as it lands, as a sighted hand reads it.
                .semantics { if (told != null) liveRegion = LiveRegionMode.Polite },
        ) {
            // A second undo while the first is said takes its place, never a second readout.
            Crossfade(told to m.toldSerial, animationSpec = tween(DS.Motion.handoverMs), label = "told") { (t, serial) ->
                when {
                    t is Told.Named -> Named(t)
                    t is Told.Moved -> all.firstOrNull { it.id == t.dial }?.let { Undone(hand, m, it, t, serial) }
                    else -> if (d != null) Turned(hand, m, d)
                }
            }
        }
    }
}

/** What the readout calls a step taken back: the undone or redone dial's name. */
@Composable
private fun toldName(t: Told, name: String): String =
    stringResource(if (t.redo) R.string.redone_named else R.string.undone_named, name)

/** The others a step moved with the one said, kept whole while the name gives way first. */
@Composable
private fun More(t: Told) {
    if (t.more > 0) Label(pluralStringResource(R.plurals.more_changes, t.more, t.more), role = TextRole.VALUE, tone = Tone.TERTIARY)
}

/** A step that moved nothing the panel lays, a turn or a mirror: its name alone, centred where a control would lie. */
@Composable
private fun Named(t: Told.Named) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = DS.Touch.target),
        horizontalArrangement = Arranged.inline,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(toldName(t, t.label), Modifier.weight(1f, fill = false), centred = true)
        More(t)
    }
}

/**
 * A step taken back on dial `d`: its name said undone or redone, the value it left seen, then the one restored as
 * the knob glides back, the control as it now stands. A hand on it turns it as the readout's control.
 */
@Composable
private fun Undone(hand: Hand, m: RollModel, d: Dial, t: Told.Moved, serial: Int) {
    val c = d.control
    val glide = remember(serial) { Animatable(0f) }
    LaunchedEffect(serial) { glide.animateTo(1f, tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing)) }
    val (left, restored) = said(Dial(d.block, t.before, d.keyed)) to said(d)
    Stack {
        Row(Modifier.fillMaxWidth().part(Part.TITLE), horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
            Label(toldName(t, d.label), Modifier.weight(1f), tone = Tone.SECONDARY)
            More(t)
            Crossfade(if (glide.value < 1f) left else restored, animationSpec = tween(DS.Motion.handoverMs), label = "value") {
                Label(it, role = TextRole.VALUE)
            }
        }
        val control = Modifier.part(Part.CONTROL)
        val keys = d.keys
        when {
            d.keyed || c is Control.Keys -> {
                val lit = keys.indexOfFirst { it.pressed }
                if (keys.size == 1) Button(keys[0].label, control, size = ButtonSize.SMALL, on = lit == 0, enabled = !m.busy) { m.press(keys[0].id) }
                else Tabs(keys.map { it.label }, lit, control, enabled = !m.busy) { m.press(keys[it].id) }
            }
            c is Control.Slider -> {
                val from = (t.before as? Control.Slider)?.position ?: c.position
                Slider(
                    "",
                    "",
                    from + (c.position - from) * glide.value,
                    object : SliderHand {
                        override fun grab() {
                            hand.told = null
                            hand.turning = true
                            m.grab()
                        }
                        override fun slide(position: Float) = m.slide(c.id, position)
                        override fun release() {
                            hand.turning = false
                            hand.lifted++
                            m.release()
                        }
                        override fun reset() {
                            hand.told = null
                            hand.lifted++
                            m.rest(c.id)
                        }
                    },
                    control,
                    fill = painted(c.lit),
                    knob = when (c.knob) { Ink.WHITE -> Knob.WHITE; Ink.BLACK -> Knob.BLACK; else -> Knob.GREY },
                    enabled = !c.idle,
                    rest = c.rest,
                    notches = c.notches,
                    bare = true,
                )
            }
            c is Control.Choice -> Label(c.options.firstOrNull { it.key == c.chosen }?.name ?: "—", control.fillMaxWidth(), role = TextRole.SECTION, centred = true)
            c is Control.Switch -> Switch("", c.on, control.fillMaxWidth(), enabled = !c.idle) { m.switch(c.id, it) }
        }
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
                        Label(o.name, mod.clickable(enabled = !c.idle) { held(false); m.choose(c.id, o.key) }, role = TextRole.VALUE, tone = Tone.TERTIARY)
                    } ?: Box(mod)
                }
                side(at - 1, Modifier.weight(1f))
                Label(c.options.getOrNull(at)?.name ?: "—", role = TextRole.SECTION, centred = true)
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
