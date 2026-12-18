package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.Motion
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
import fr.courtillon.onimobile.ds.arrive
import fr.courtillon.onimobile.ds.animateCatch
import fr.courtillon.onimobile.ds.rememberGhost
import fr.courtillon.onimobile.ds.Rise
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.textStyle

import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import fr.courtillon.onimobile.ds.DialRow
import fr.courtillon.onimobile.ds.dialFaces
import kotlinx.coroutines.coroutineScope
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
import androidx.compose.runtime.key
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.roll.KEYED
import fr.courtillon.onimobile.roll.id
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import fr.courtillon.onimobile.ds.cap
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.animateLanding
import fr.courtillon.onimobile.ds.catchOn
import fr.courtillon.onimobile.ds.glide
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.part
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
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Magnet
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.peekable
import fr.courtillon.onimobile.ds.struck
import androidx.compose.animation.core.animateFloatAsState
import fr.courtillon.onimobile.roll.RollModel
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.clearAndSetSemantics
import fr.courtillon.onimobile.ds.Lesson
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.restoring
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.vector.ImageVector
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.ghost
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
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clipToBounds
import fr.courtillon.onimobile.ds.Slider
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tabs

private const val MS_PER_S = 1000f

/** One thing a sideways drag on the photo turns: a control of the engine's panel, or the keys a slider carries. */
internal data class Dial(val block: String, val caps: String, val control: Control, val keyed: Boolean = false) {
    val id: String get() = control.id() + if (keyed) KEYED else ""
    val label: String get() = control.label()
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
    /** Its row has nothing to give: a still control, its keys riding a row of their own. */
    val idle: Boolean get() = still && !keyed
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
    /** What the last undo or redo took back, said by the readout until a turn or a walk; the step last heard. */
    var told by mutableStateOf<Told?>(null)
    var heard = m.toldSerial

    /** Fingers landed on the photo, counted so a lesson's ghost plays again only over a photo left untouched. */
    var fingers = 0
        private set
    /** The lesson pill shown over the photo's foot, which `Lessons` brings and puts away. */
    var teaching by mutableStateOf(false)

    /** How far the rail under an option, a key or a switch leans to its next stop, −1 to 1, and gives past an end, in dp. */
    var drift by mutableFloatStateOf(0f)
    var overshoot by mutableFloatStateOf(0f)
    /** A slow hand's fine mode, the knob held by its rest, and each push refused, which shakes the readout. */
    var fine by mutableStateOf(false)
    var caught by mutableStateOf(false)
    var shook by mutableIntStateOf(0)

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
            if (!on) return@launch crossfade(m.blend, 0f) { m.compareAt(it) }
            // As pictures, the photo before is rendered first: its tag shows by the backstop, its blend once it lands.
            if (m.pictures && m.before == null) {
                val landed = withTimeoutOrNull(DS.CompareStyle.backstopMs) { snapshotFlow { m.before }.first { it != null } }
                if (landed == null) {
                    before = true
                    snapshotFlow { m.before }.first { it != null }
                }
            }
            var felt = false
            crossfade(m.blend, 1f) { t ->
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
        fingers++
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
            delay(DS.Motion.dissolveMs.toLong())
        }
        if (t is Told.Moved) m.pick(t.dial)
        told = t
        shown = true
        life = DS.ReadoutStyle.afterUndoMs
        lifted++
    }

    /** The column shown at once, on the dial the hand turns, or carried on from where it stands. */
    fun list() {
        told = null
        if (!listing) {
            at = live(all()).toFloat()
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
            var rows = speed
            if (flung) {
                var passed = at.roundToInt()
                // An end of the column stops the glide dead; else the row is caught at the speed the glide left.
                rows = glide(at, speed, st.friction) { value ->
                    at = value.coerceIn(0f, last)
                    if (at.roundToInt() != passed) {
                        crossed(passed, at.roundToInt(), walking = false)
                        passed = at.roundToInt()
                    }
                    if (value != at) {
                        walled = true
                        atEnds()
                    }
                    value == at
                }
            }
            // The lens rests on a row the photo uses, the nearest, ahead where two are as near; a column all idle keeps its row.
            val heading = (if (flung) speed else at - from).let { if (it < 0f) -1 else 1 }
            val home = nearestLive(all().map { it.idle }, at.roundToInt(), heading)
            var seen = at.roundToInt()
            catchOn(at, home.toFloat(), rows) {
                at = it
                if (at.roundToInt() != seen) {
                    crossed(seen, at.roundToInt(), walking = false)
                    seen = at.roundToInt()
                }
            }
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

    /** The column and the readout put away at once, the row lit taken, with no readout after: the photo is hidden. */
    fun hide() {
        settling?.cancel()
        settling = null
        if (listing) all().getOrNull(at.roundToInt())?.let { m.pick(it.id) }
        listing = false
        if (!turning) shown = false
    }

    /** A sideways drag takes the dial, at `x` across the photo where a finger on it began the turn. */
    fun grab(x: Float = Float.NaN) {
        told = null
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
                grabbed = c.position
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
        aimedFrom = aimed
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
        life = DS.ReadoutStyle.afterTurnMs
        lifted++
        if (d == null || d.still) return settled()
        // What the turn moved teaches the lesson: a slider's travel, a choice's step.
        val moved = if (d.control is Control.Slider && !d.keyed) abs((live ?: grabbed) - grabbed) else if (aimed != aimedFrom) 1f else 0f
        if (moved > 0f) m.edited()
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
            animate(1f, 0f, animationSpec = Motion.reveal()) { v, _ ->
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
                animate(c.position, c.rest, animationSpec = Motion.reveal()) { v, _ ->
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
 * ends the edit and pinches or pans the view through `pinch`, `pinched` once it lifts, at the speed the pan left it,
 * in pixels a second; held still, it shows Before and hands the same drag on once it moves. Taps are the view's own,
 * never one that held Before.
 */
internal suspend fun PointerInputScope.hands(hand: Hand, pinch: (Float, Offset, Offset) -> Unit, pinched: (Offset) -> Unit) {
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
        // The pan's own travel, which no finger lifting makes jump as their centroid does, and its speed.
        var panned = Offset.Zero
        val framing = VelocityTracker()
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
                    panned += pan
                    event.changes.firstOrNull()?.let { framing.addPosition(it.uptimeMillis, panned) }
                    // Taken from the first event, so the photo's long press never fires under two fingers held still.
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
                3 -> pinched(framing.calculateVelocity().let { Offset(it.x, it.y) })
                4 -> hand.compare(false)
            }
            mode = -1
        } finally {
            // A gesture cut off (the phone turned, the editor left) still puts the column away and ends its step.
            when (mode) {
                0, 1 -> hand.close()
                2 -> hand.lift()
                3 -> pinched(Offset.Zero)
                4 -> hand.compare(false, snap = true)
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
 * leads from the rail. The lens arrives with the band, the rows just after.
 */
@Composable
internal fun Carousel(hand: Hand, m: RollModel, wide: Boolean) {
    val all = hand.all()
    if (all.isEmpty()) return
    val st = DS.DialStyle
    // Read once a row changes, not on every pixel the column glides: the rows' depth reads `at` in their layers.
    val lit by remember(all.size) { derivedStateOf { hand.at.roundToInt().coerceIn(0, all.lastIndex) } }
    val screen = LocalDensity.current
    val item = with(screen) { st.item.toPx() }
    val lensHeight = with(screen) { st.lens.toPx() }
    val gap = with(screen) { st.captionGap.roundToPx() }
    // The caption rises its own rise into place: that rise as a share of its line.
    val rise = with(screen) { st.captionRise.toPx() / textStyle(TextRole.MICRO).lineHeight.toPx() }
    val lensIn by arrive()
    val rowsIn by arrive(follows = true)
    val squash = animateCatch(hand.stepped, hand.landed, st.swell, st.landX, st.landY, st.landInMs)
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
                            alpha = inkAt(abs(i - hand.at)) * rowsIn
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
                            alpha = lensIn
                            scaleX = squash.x.value
                            scaleY = squash.y.value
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
                Handover(all[lit].block, align = Alignment.Center, rise = { _, _ -> rise }) { block ->
                    // The one caps site: the carousel's eyebrow names the engine's block, its capitals the engine's.
                    Label(all.first { it.block == block }.caps, role = TextRole.MICRO, tone = Tone.TERTIARY, caps = true)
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
    val told = hand.told
    val (enter, exit, swap) = with(LocalDensity.current) { Triple(st.enter.roundToPx(), st.exit.roundToPx(), st.swap.toPx() / st.height.toPx()) }
    val under = with(LocalDensity.current) { covered.toDp() }
    BoxWithConstraints(modifier.fillMaxWidth().padding(bottom = (if (wide) st.liftSide else st.lift) + under), contentAlignment = Alignment.BottomCenter) {
        val width = if (maxWidth < st.narrow) maxWidth - st.narrowMargin else min(maxWidth - st.margin, st.widthMax)
        // An undo is said as it lands, as a sighted hand reads it.
        val said = Modifier.semantics { if (told != null) liveRegion = LiveRegionMode.Polite }
        Rise(hand.shown && !hand.listing && (d != null || told is Told.Named), Modifier.width(width).pointerInput(hand) { touches(hand) }.then(said), from = enter, to = exit) {
            // Another dial taking the capsule hands its content over, the old up and out, the new up from below; a
            // second undo while the first is said takes its place.
            Handover(if (told != null) told to m.toldSerial else d?.id, rise = { _, _ -> swap }) { key ->
                when (val t = (key as? Pair<*, *>)?.first) {
                    is Told.Named -> Named(t)
                    is Told.Moved -> hand.all().firstOrNull { it.id == t.dial }?.let { Undone(hand, m, it, t, key.second as Int) }
                    else -> hand.all().firstOrNull { it.id == key }?.let { Turned(hand, m, it) }
                }
            }
        }
    }
}

/** What the readout calls a step taken back: the undone or redone dial's name. */
@Composable
private fun toldName(t: Told, name: String): String =
    stringResource(if (t.redo) R.string.redone_named else R.string.undone_named, name)

/** The others a step moved with the one said. */
@Composable
private fun More(t: Told) {
    if (t.more > 0) Label(pluralStringResource(R.plurals.more_changes, t.more, t.more), role = TextRole.CAPTION, tone = Tone.TERTIARY)
}

/** A step that moved nothing the panel lays, a turn or a mirror: its name, and its glyph where a control would lie. */
@Composable
private fun Named(t: Told.Named) {
    ReadoutCapsule(toldName(t, t.label), "", trailing = { More(t) }) {
        Icon(if (t.redo) Icons.redo else Icons.undo, Modifier.size(DS.ButtonStyle.icon), DS.Ink.secondary)
    }
}

/**
 * A step taken back on dial `d`: its name said undone or redone, the value it left giving way to the one restored as
 * the knob glides back, the control as it now stands. A hand on it turns it as the readout's control.
 */
@Composable
private fun Undone(hand: Hand, m: RollModel, d: Dial, t: Told.Moved, serial: Int) {
    val c = d.control
    val glide by restoring(serial)
    val (left, restored) = said(Dial(d.block, d.caps, t.before, d.keyed)) to said(d)
    val from = (t.before as? Control.Slider)?.position
    val glided = if (c is Control.Slider && !d.keyed && from != null) from + (c.position - from) * glide else null
    ReadoutCapsule(
        toldName(t, d.label),
        "",
        well = welled(d),
        trailing = {
            More(t)
            Handover(if (glide < 1f) left else restored) { Label(it, role = TextRole.BODY) }
        },
    ) { DialControl(hand, m, d, glided) }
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
    // What a detent lights stands for the value until the engine's own lands, as the control shows it.
    val live = hand.turning || hand.pending == d.id
    val keys = d.keys
    val lit = if (live) hand.aimed else keys.indexOfFirst { it.pressed }
    val at = chosenAt(hand, d)
    val value = when {
        d.keyed && keys.size == 1 -> said(d)
        d.keyed || c is Control.Keys -> keys.getOrNull(lit)?.label ?: said(d)
        c is Control.Choice -> c.options.getOrNull(at)?.name ?: said(d)
        else -> said(d)
    }
    ReadoutCapsule(d.label, value, modifier, well = welled(d)) { DialControl(hand, m, d) }
}

/** Whether `d`'s control is a row of keys, laid in a well. */
private fun welled(d: Dial): Boolean = (d.keyed || d.control is Control.Keys) && d.keys.size > 1

/** The option a choice shows: the one a detent lights while the hand is on it, else the engine's. */
private fun chosenAt(hand: Hand, d: Dial): Int {
    val c = d.control as? Control.Choice ?: return -1
    val live = hand.turning || hand.pending == d.id
    return if (live && hand.aimed >= 0) hand.aimed else c.options.indexOfFirst { o -> o.key == c.chosen }
}

/** The control of dial `d` on the capsule's second line; a slider's knob at `glided` while a step taken back lands. */
@Composable
private fun DialControl(hand: Hand, m: RollModel, d: Dial, glided: Float? = null) {
    val c = d.control
    // A hand on the readout's own control keeps it shown, and lets it fade once it lifts.
    val held = { on: Boolean ->
        hand.told = null
        hand.turning = on
        hand.shown = true
        if (!on) {
            hand.life = DS.ReadoutStyle.afterTurnMs
            hand.lifted++
        }
    }
    val line = Modifier.fillMaxWidth().height(DS.ReadoutStyle.control)
    val live = hand.turning || hand.pending == d.id
    val keys = d.keys
    val lit = if (live) hand.aimed else keys.indexOfFirst { it.pressed }
    val at = chosenAt(hand, d)
    when {
        d.keyed || c is Control.Keys -> {
            if (keys.size == 1) Button(keys[0].label, Modifier.height(DS.ReadoutStyle.control), size = ButtonSize.SMALL, on = lit == 0, enabled = !m.busy) { m.press(keys[0].id) }
            else Tabs(keys.map { it.label }, lit, Modifier.height(DS.ReadoutStyle.control), enabled = !m.busy) { m.press(keys[it].id) }
        }
        c is Control.Slider -> Rail(
            null,
            null,
            glided ?: hand.live?.takeIf { live } ?: c.position,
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
                        Label(o.name, mod.clickable(enabled = !c.idle) { held(false); m.choose(c.id, o.key) }, tone = Tone.TERTIARY)
                    } ?: Box(mod)
                }
                side(at - 1, Modifier.weight(1f))
                val rested = c.atRest && c.options.getOrNull(at)?.key == c.chosen
                Label(c.options.getOrNull(at)?.name ?: "—", role = TextRole.HEADING, tone = if (rested) Tone.TERTIARY else Tone.PRIMARY, centred = true)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { side(at + 1, Modifier) }
            }
        }
        c is Control.Switch -> Switch(c.on, line, enabled = !c.idle) { held(false); m.switch(c.id, it) }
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
            hand.teaching = false
            return@LaunchedEffect
        }
        if (hand.teaching) return@LaunchedEffect
        delay(if (first) st.appearMs else st.returnMs)
        first = false
        hand.teaching = true
    }
    val haptics = LocalHaptics.current
    LaunchedEffect(hand.teaching, due) {
        val was = on ?: return@LaunchedEffect
        if (!hand.teaching || due == was) return@LaunchedEffect
        // Learnt while the pill was away: its check traces, holds, then the next lesson's words come in, or it goes.
        ticked = true
        if (due == null) haptics.land()
        delay(st.checkMs + st.doneHoldMs)
        on = due
        ticked = false
    }
    val reduced = LocalMotion.current.reduced
    val density = LocalDensity.current
    val finger = rememberGhost()
    LaunchedEffect(hand.teaching, on, ticked) {
        val lesson = on
        if (!hand.teaching || ticked || reduced || lesson == null) return@LaunchedEffect
        // Out one way, through the centre to the other, and back, in one run; once more if the photo stays untouched.
        val (out, back) = with(density) {
            if (lesson == Taught.WALK) Offset(0f, -st.travelWalk.toPx()) to Offset(0f, st.travelWalkBack.toPx() - st.travelWalk.toPx())
            else Offset(st.travelTurn.toPx(), 0f) to Offset(st.travelTurn.toPx() - st.travelTurnBack.toPx(), 0f)
        }
        finger.show(out, back, st.legMs, st.ghostFadeMs)
        val fingers = hand.fingers
        delay(st.replayMs)
        if (hand.fingers == fingers) finger.show(out, back, st.legMs, st.ghostFadeMs)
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
            if (hand.teaching && !ticked) ghost(center + finger.at, finger.alpha)
        }
        val rise = with(density) { st.rise.roundToPx() }
        Rise(hand.teaching, Modifier.align(Alignment.BottomCenter).padding(bottom = st.lift), from = rise) {
            Lesson(words.text, words.said, words.glyph, checked = checked)
        }
    }
}

/** A lesson's words, what TalkBack says for them, and the glyph they lead with. */
private data class Said(val text: String, val said: String, val glyph: ImageVector?)
