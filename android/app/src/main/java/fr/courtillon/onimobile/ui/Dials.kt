package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** A slider's keys as a dial of their own: its id is the slider's with this mark. */
private const val KEYS = "#keys"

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
}

internal fun Control.id(): String = when (this) {
    is Control.Slider -> id
    is Control.Choice -> id
    is Control.Switch -> id
    is Control.Keys -> id
}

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
        d.keyed || c is Control.Keys -> d.keys.firstOrNull { it.pressed }?.label ?: "—"
        c is Control.Slider -> c.readout
        c is Control.Choice -> c.options.firstOrNull { it.key == c.chosen }?.name ?: "—"
        c is Control.Switch -> stringResource(if (c.on) R.string.switch_on else R.string.switch_off)
        else -> ""
    }
}

/**
 * The photo's hand: a vertical drag walks the carousel of every parameter and lifts on the one it lights, a sideways
 * drag turns that one, a slider by the finger's travel, an option, a key or a switch by detents. Each detent ticks.
 */
@Stable
internal class Hand(private val m: RollModel) {
    var haptic: HapticFeedback? = null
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

    private var dial: Dial? = null
    private var start = 0
    private var from = 0f
    private var settling: Job? = null
    private var raw = 0f
    private var magnetised = false

    /** The dial the hand turns: the one last picked, else the first value it can move. */
    fun current(list: List<Dial>): Int =
        list.indexOfFirst { it.id == m.dial }.takeIf { it >= 0 } ?: max(0, list.indexOfFirst { !it.idle })

    /** A finger on the photo edits nothing while the base is picked or the photo before its edits is held. */
    fun free(): Boolean = !m.picking && !m.comparing && m.blocks.isNotEmpty()

    private fun tick() = haptic?.performHapticFeedback(HapticFeedbackType.TextHandleMove)

    private val row: Float get() = DS.DialStyle.step.value * density
    private val last: Float get() = max(0, dials(m).size - 1).toFloat()

    /**
     * A finger lands: a column still gliding or lingering stops under it, the row lit taken. Whether one was shown, so
     * a tap on it only puts it away.
     */
    fun hold(): Boolean {
        settling?.cancel()
        settling = null
        if (listing) dials(m).getOrNull(at.roundToInt())?.let { m.pick(it.id) }
        return listing
    }

    /** The column shown at once, on the dial the hand turns, or carried on from where it stands. */
    fun list() {
        if (!listing) {
            at = current(dials(m)).toFloat()
            tick()
        }
        from = at
        listing = true
        shown = false
    }

    /** The column follows the finger: dragged down, it brings the rows above under the light. */
    fun walk(dy: Float) {
        val was = at.roundToInt()
        at = (from - dy / row).coerceIn(0f, last)
        if (at.roundToInt() != was) tick()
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
            val rows = -velocity / row
            if (abs(rows) > st.flingFloor) {
                var passed = at.roundToInt()
                AnimationState(at, rows).animateDecay(exponentialDecay(st.friction)) {
                    at = value.coerceIn(0f, last)
                    if (at.roundToInt() != passed) {
                        passed = at.roundToInt()
                        tick()
                    }
                    if (value != at) cancelAnimation()
                }
            }
            animate(at, at.roundToInt().toFloat(), animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> at = v }
            dials(m).getOrNull(at.roundToInt())?.let { m.pick(it.id) }
            m.learnt()
            delay(st.lingerMs)
            close()
        }
    }

    /** The column put away, the dial it took said a moment at the photo's foot. */
    fun close() {
        settling = null
        if (!listing) return
        dials(m).getOrNull(at.roundToInt())?.let { m.pick(it.id) }
        listing = false
        shown = true
        lifted++
        m.learnt()
    }

    fun grab() {
        // A sideways drag over the lingering column turns the row it lit.
        if (listing) close()
        val all = dials(m)
        val d = all.getOrNull(current(all)) ?: return
        dial = d
        turning = true
        shown = true
        if (d.idle) return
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
                magnetised = abs(c.position - c.rest) < DS.DialStyle.magnet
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

    /** The finger moved `dx` pixels in `ms`, `total` since it grabbed. */
    fun turn(dx: Float, ms: Long, total: Float) {
        val d = dial ?: return
        if (d.idle) return
        val c = d.control
        val detents = (total / (DS.DialStyle.detent.value * density)).roundToInt()
        when {
            d.keyed || c is Control.Keys -> {
                val n = d.keys.size
                // A lone key is armed by a detent either way; a row of keys is walked, the one lit pressed on the lift.
                val next = when {
                    n == 1 -> if (detents != 0 || aimed == 0) 0 else -1
                    start < 0 && detents == 0 -> -1
                    else -> (max(start, 0) + detents).coerceIn(0, n - 1)
                }
                // Each detent lays its key at once, the photo following under the finger.
                if (next != aimed && next >= 0) {
                    tick()
                    m.aim(d.keys[next].id)
                }
                aimed = next
            }
            c is Control.Slider -> {
                val speed = abs(dx) / ms.coerceAtLeast(1L) / density
                val st = DS.DialStyle
                val swift = ((speed - st.fineSpeed) / (st.fastSpeed - st.fineSpeed)).coerceIn(0f, 1f)
                val gain = st.fine + (1f - st.fine) * swift
                val was = live ?: raw
                raw = (raw + dx / (width * st.reach) * gain).coerceIn(0f, 1f)
                val near = abs(raw - c.rest) < st.magnet
                val now = if (near) c.rest else raw
                if (near && !magnetised) haptic?.performHapticFeedback(HapticFeedbackType.LongPress)
                else if (c.notches.any { n -> (was - n) * (now - n) < 0f || (now == n && was != n) }) tick()
                magnetised = near
                live = now
                m.slide(c.id, now)
            }
            c is Control.Choice -> {
                val next = (start + detents).coerceIn(0, max(0, c.options.size - 1))
                if (next != aimed && c.options.isNotEmpty()) {
                    aimed = next
                    tick()
                    m.choose(c.id, c.options[next].key)
                }
            }
            c is Control.Switch -> {
                val on = when {
                    detents > 0 -> 1
                    detents < 0 -> 0
                    else -> aimed
                }
                if (on != aimed) {
                    aimed = on
                    tick()
                    m.switch(c.id, on == 1)
                }
            }
        }
    }

    fun lift() {
        val d = dial
        dial = null
        turning = false
        lifted++
        live = null
        m.learnt()
        if (d == null || d.idle) return
        val c = d.control
        m.release()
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
        // Undecided, walking, turning, framing.
        var mode = 0
        var travel = Offset.Zero
        var last = down.uptimeMillis
        do {
            val event = awaitPointerEvent()
            if (event.changes.count { it.pressed } > 1 && mode != 3) {
                when (mode) {
                    1 -> hand.chosen(0f)
                    2 -> hand.lift()
                }
                mode = 3
            }
            if (mode == 3) {
                val zoom = event.calculateZoom()
                val pan = event.calculatePan()
                if (zoom != 1f || pan != Offset.Zero) {
                    pinch(zoom, event.calculateCentroid(), pan)
                    event.changes.forEach { it.consume() }
                }
                continue
            }
            val c = event.changes.firstOrNull { it.id == down.id } ?: break
            val d = c.positionChange()
            tracker.addPosition(c.uptimeMillis, c.position)
            travel += d
            val ms = c.uptimeMillis - last
            last = c.uptimeMillis
            when (mode) {
                0 -> if (travel.getDistance() > viewConfiguration.touchSlop && hand.free()) {
                    mode = if (abs(travel.y) > abs(travel.x)) 1 else 2
                    if (mode == 1) hand.list() else hand.grab()
                    c.consume()
                }
                1 -> {
                    hand.walk(travel.y)
                    c.consume()
                }
                2 -> {
                    hand.turn(d.x, ms, travel.x)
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
    }
}

/** Every parameter in a column over the dimmed photo, the one the finger lights in the middle, its block above. */
@Composable
internal fun Carousel(hand: Hand, m: RollModel) {
    val all = dials(m)
    if (all.isEmpty()) return
    val lit = hand.at.roundToInt().coerceIn(0, all.lastIndex)
    val item = with(LocalDensity.current) { DS.DialStyle.item.toPx() }
    Box(Modifier.fillMaxSize().background(DS.DialStyle.scrim).clipToBounds(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.widthIn(max = DS.DialStyle.width).fillMaxWidth().padding(horizontal = DS.DialStyle.inset).height(DS.DialStyle.item)
                .background(DS.Colour.raised, RoundedCornerShape(DS.Radius.control))
                .border(DS.Stroke.hairline, DS.Colour.inkTertiary, RoundedCornerShape(DS.Radius.control)),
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
                        .alpha(max(DS.DialStyle.floor, 1f - abs(i - hand.at) * DS.DialStyle.fade))
                        .drawBehind { if (first) drawRect(DS.Colour.separator, size = size.copy(height = DS.Stroke.hairline.toPx())) }
                        .padding(horizontal = DS.DialStyle.inset + DS.Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
                ) {
                    val tone = if (i == lit) Tone.PRIMARY else Tone.SECONDARY
                    Label(d.label, Modifier.weight(1f), tone = if (d.idle) Tone.TERTIARY else tone)
                    Label(said(d), role = TextRole.VALUE, tone = tone)
                }
            }
        }
        Label(
            all[lit].block.uppercase(),
            Modifier.align(Alignment.TopCenter).padding(DS.Space.m),
            role = TextRole.CAPTION,
            tone = Tone.SECONDARY,
        )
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
    val all = dials(m)
    val d = all.getOrNull(hand.current(all))
    AnimatedVisibility(hand.shown && !hand.listing && d != null, modifier, enter = fadeIn(), exit = fadeOut()) {
        if (d == null) return@AnimatedVisibility
        Box(
            Modifier
                .widthIn(max = DS.DialStyle.readoutWidth)
                .fillMaxWidth()
                .padding(DS.Space.s)
                .background(DS.DialStyle.scrim, RoundedCornerShape(DS.Radius.card))
                .padding(horizontal = DS.SectionStyle.inset, vertical = DS.Space.s),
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
        d.keyed || c is Control.Keys -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Label(d.control.label(), tone = Tone.SECONDARY)
            val keys = d.keys
            val lit = if (hand.turning) hand.aimed else keys.indexOfFirst { it.pressed }
            if (keys.size == 1) Button(keys[0].label, size = ButtonSize.SMALL, on = lit == 0, enabled = !m.busy) { m.press(keys[0].id) }
            else Tabs(keys.map { it.label }, lit, enabled = !m.busy) { m.press(keys[it].id) }
        }
        c is Control.Slider -> Slider(
            c.label,
            c.readout,
            hand.live ?: c.position,
            object : SliderHand {
                var on = false
                override fun slide(position: Float) {
                    if (!on) {
                        on = true
                        held(true)
                        m.grab()
                    }
                    m.slide(c.id, position)
                }
                override fun release() {
                    on = false
                    held(false)
                    m.release()
                }
                override fun reset() {
                    hand.haptic?.performHapticFeedback(HapticFeedbackType.LongPress)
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
        c is Control.Choice -> Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Label(c.label, tone = Tone.SECONDARY)
            val at = if (hand.turning && hand.aimed >= 0) hand.aimed else c.options.indexOfFirst { it.key == c.chosen }
            // The options either side, a tap taking one: the list goes on under the finger as it goes on here.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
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
