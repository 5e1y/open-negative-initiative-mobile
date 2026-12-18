package fr.courtillon.onimobile.ds

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.roundToInt
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize

/** A spring from the desktop's pair: `response` the seconds of one swing, so its stiffness is (2π / response)². */
private class Physics(val damping: Float, val stiffness: Float) {
    fun <T> spec(threshold: T? = null): SpringSpec<T> = spring(damping, stiffness, threshold)

    companion object {
        fun of(response: Float, damping: Float): Physics {
            val omega = 2 * PI / response
            return Physics(damping, (omega * omega).toFloat())
        }
    }
}

/** A timed run of what is not a place: an opacity, a colour, a loop's phase. */
private class Run(val ms: Int, val easing: Easing) {
    fun <T> spec(): TweenSpec<T> = tween(ms, easing = easing)
}

// A key down, a knob grabbed; a release, a chosen pill, a chevron, a landing; a held handle growing.
private val PRESS = Physics.of(Tokens.Motion.riseResponse, Tokens.Motion.riseDamping)
private val POP = Physics.of(Tokens.Motion.liftResponse, Tokens.Motion.liftDamping)
private val GRAB = Physics.of(Tokens.Motion.grabResponse, Tokens.Motion.grabDamping)
// The view and what is caught on a place, critically; chrome's content and folds; sheets; a screen coming in.
private val REVEAL = Physics.of(Tokens.Motion.revealResponse, Tokens.Motion.revealDamping)
private val SETTLE = Physics.of(Tokens.Motion.settleResponse, Tokens.Motion.settleDamping)
private val SHEET = Physics(DS.Motion.sheetDamping, DS.Motion.sheetStiffness)
private val TRAVEL = Physics.of(Tokens.Motion.travelResponse, Tokens.Motion.travelDamping)

private val FADE_IN = Run(DS.Motion.fadeInMs, LinearOutSlowInEasing)
private val FADE_OUT = Run(DS.Motion.fadeOutMs, FastOutLinearInEasing)
private val DISSOLVE = Run(DS.Motion.dissolveMs, FastOutSlowInEasing)
private val HANDOVER = Run(DS.Motion.handoverMs, LinearOutSlowInEasing)
private val SURFACE = Run(DS.Motion.surfaceMs, FastOutSlowInEasing)
private val DEVELOP = Run(DS.Motion.developMs, EaseOutCubic)
private val ROLL = Run(DS.Motion.rollMs, FastOutSlowInEasing)
private val SWEEP = Run(DS.Motion.sweepMs, LinearEasing)
private val BREATH = Run(DS.Motion.breathMs, EaseInOut)
// Every opacity's run while the system's animations are off; the measuring window's beam.
private val CROSSFADE = Run(DS.Motion.crossfadeMs, LinearEasing)
private val BEAM = Run(DS.FilmStyle.beamMs, LinearEasing)

/** Where a spring of a share may stop. */
private const val FLOAT = 0.001f

/** How the app moves: `reduced` while the system's animations are off, so only opacity and the finger's own motion play. */
data class MotionPolicy(val reduced: Boolean)

/** The policy every verb reads where it is composed, provided once at the root from the system's setting. */
val LocalMotion = staticCompositionLocalOf { MotionPolicy(false) }

/** Whether the system's animations are off: Remove animations sets the animator scale to 0. */
fun animationsOff(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/**
 * The app's motion clock. Springs ride the system's animator scale, so they cut at once when animations are off; only
 * what the finger drives and the opacity crossfade run on [Driven], at their own pace.
 */
object Motion {
    /** A clock at its own pace whatever the system's scale. */
    val Driven: MotionDurationScale = object : MotionDurationScale {
        override val scaleFactor = 1f
    }

    private const val MS = 1_000_000L
    private val ZERO = AnimationVector1D(0f)
    private val ONE = AnimationVector1D(1f)

    /** A named motion as the specimen draws it: its spring's pair or its run's length, sampled from its own spec. */
    class Named internal constructor(
        val name: String,
        val damping: Float,
        val stiffness: Float,
        /** A run's length, or how long a spring takes to settle from 0 to 1. */
        val ms: Int,
        internal val spec: FiniteAnimationSpec<Float>,
    ) {
        private val vector = spec.vectorize(Float.VectorConverter)

        /** Where it stands `t` ms after leaving 0 for 1. */
        fun at(t: Long): Float = vector.getValueFromNanos(t * MS, ZERO, ONE, ZERO).value
    }

    /** The named springs and runs as specs, for what moves on them outside a verb. */
    fun <T> press(threshold: T? = null): SpringSpec<T> = PRESS.spec(threshold)
    fun <T> pop(threshold: T? = null): SpringSpec<T> = POP.spec(threshold)
    fun <T> settle(threshold: T? = null): SpringSpec<T> = SETTLE.spec(threshold)
    fun <T> reveal(threshold: T? = null): SpringSpec<T> = REVEAL.spec(threshold)
    fun <T> sheet(threshold: T? = null): SpringSpec<T> = SHEET.spec(threshold)
    fun <T> fadeIn(): TweenSpec<T> = FADE_IN.spec()
    fun <T> fadeOut(): TweenSpec<T> = FADE_OUT.spec()

    val springs: List<Named> = listOf(
        "PRESS" to PRESS, "POP" to POP, "GRAB" to GRAB, "REVEAL" to REVEAL, "SETTLE" to SETTLE, "SHEET" to SHEET, "TRAVEL" to TRAVEL,
    ).map { (name, p) ->
        val spec = p.spec(FLOAT)
        val settles = spec.vectorize(Float.VectorConverter).getDurationNanos(ZERO, ONE, ZERO)
        Named(name, p.damping, p.stiffness, (settles / MS).toInt(), spec)
    }

    val runs: List<Named> = listOf(
        "FADE_IN" to FADE_IN, "FADE_OUT" to FADE_OUT, "DISSOLVE" to DISSOLVE, "HANDOVER" to HANDOVER, "SURFACE" to SURFACE,
        "DEVELOP" to DEVELOP, "ROLL" to ROLL, "SWEEP" to SWEEP, "BREATH" to BREATH,
    ).map { (name, r) -> Named(name, 0f, 0f, r.ms, r.spec()) }

}

/** An opacity run to `target`, at the system's pace; the crossfade alone, at its own pace, when animations are off. */
private suspend fun Animatable<Float, AnimationVector1D>.fadeTo(target: Float, run: Run, reduced: Boolean) {
    if (value == target && !isRunning) return
    if (reduced) withContext(Motion.Driven) { animateTo(target, CROSSFADE.spec()) } else animateTo(target, run.spec())
}

/** A share run to `target` on `rise` going up and `fall` going down. */
@Composable
private fun runTo(target: Float, rise: Run, fall: Run): State<Float> {
    val reduced = LocalMotion.current.reduced
    val share = remember { Animatable(target) }
    LaunchedEffect(target) { share.fadeTo(target, if (target >= share.value) rise else fall, reduced) }
    return share.asState()
}

/**
 * A press's depth, 0 at rest to 1 down: down on PRESS, back on POP; POP's swing past rest draws as rest, so the keycap
 * never rises above its socket.
 */
@Composable
fun pressDepth(down: Boolean): State<Float> {
    val depth = animateFloatAsState(if (down) 1f else 0f, if (down) PRESS.spec(FLOAT) else POP.spec(FLOAT), label = "press")
    return remember(depth) { derivedStateOf { depth.value.coerceIn(0f, 1f) } }
}

/** A place a choice moves to, on POP: the tabs' pill, a switch's knob, a chevron, a frame landing. */
@Composable
fun animatePop(target: Float): State<Float> = animateFloatAsState(target, POP.spec(FLOAT), label = "pop")

@Composable
fun animatePop(target: Dp): State<Dp> = animateDpAsState(target, POP.spec(Dp.VisibilityThreshold), label = "pop")

/** A sheet and what it moves, on SHEET: the photo rising above the panel. */
@Composable
fun animateSheet(target: Float): State<Float> = animateFloatAsState(target, SHEET.spec(FLOAT), label = "sheet")

/** Chrome's content coming to rest, on SETTLE: a progress filling, a fold. */
@Composable
fun animateSettle(target: Float): State<Float> = animateFloatAsState(target, SETTLE.spec(FLOAT), label = "settle")

@Composable
fun animateSettle(target: Dp): State<Dp> = animateDpAsState(target, SETTLE.spec(Dp.VisibilityThreshold), label = "settle")

/** Something the finger drags along one axis and lets go: it follows the finger at once, then settles on SETTLE. */
@Stable
class Pull internal constructor() {
    private val at = Animatable(0f)

    /** How far it lies from its place, in pixels. */
    val value: Float get() = at.value

    /** Moved to `to` at once, under the finger. */
    suspend fun follow(to: Float) = at.snapTo(to)

    /** Let go at `velocity` pixels a second: back to its place, or on to `to`, on SETTLE. */
    suspend fun release(to: Float, velocity: Float) {
        at.animateTo(to, SETTLE.spec(FLOAT), velocity)
    }
}

@Composable
fun rememberPull(): Pull = remember { Pull() }

/**
 * `content` folded open while `open`, its height unrolled and its opacity raised on SETTLE, rolled up again on the
 * same; laid only while some of it shows.
 */
@Composable
fun Fold(open: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val share by animateSettle(if (open) 1f else 0f)
    val seen by fade(open)
    if (!open && share <= 0f) return
    Box(
        modifier
            .clipToBounds()
            .layout { measurable, constraints ->
                val placed = measurable.measure(constraints.copy(minHeight = 0))
                val tall = (placed.height * share.coerceIn(0f, 1f)).roundToInt()
                layout(placed.width, tall) { placed.place(0, 0) }
            }
            .graphicsLayer { alpha = seen },
    ) { content() }
}

/** A list brought to `index`, `offset` past its start, on REVEAL at the system's pace; cut at once when animations are off. */
suspend fun LazyListState.settleTo(index: Int, offset: Int = 0) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) {
        // Out of view, it is laid at once a screen short of its place (the list measured again there), then caught on it.
        val near = if (index > firstVisibleItemIndex) index - layoutInfo.visibleItemsInfo.size.coerceAtLeast(1) else index + 1
        scrollToItem(near.coerceAtLeast(0))
    }
    val at = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return scrollToItem(index, offset)
    animateScrollBy((at.offset - offset).toFloat(), REVEAL.spec(FLOAT))
}

/** An opacity shown or not: FADE_IN as it comes, FADE_OUT as it goes. */
@Composable
fun fade(shown: Boolean): State<Float> = runTo(if (shown) 1f else 0f, FADE_IN, FADE_OUT)

/** An opacity handed over to `target`, a word's: HANDOVER either way. */
@Composable
fun animateHandover(target: Float): State<Float> = runTo(target, HANDOVER, HANDOVER)

private val level: State<Float> = mutableStateOf(1f)

/** The lens's landing: `from` each time `key` changes, back to 1 on POP; a flourish, left out when animations are off. */
@Composable
fun animateLanding(key: Any?, from: Float): State<Float> {
    val reduced = LocalMotion.current.reduced
    val scale = remember { Animatable(1f) }
    LaunchedEffect(key, reduced) {
        if (reduced) return@LaunchedEffect scale.snapTo(1f)
        scale.snapTo(from)
        scale.animateTo(1f, POP.spec(FLOAT))
    }
    return if (reduced) level else scale.asState()
}

/** A value taken back, 0 to 1 each time `key` changes: the knob gliding home on SETTLE; at once when animations are off. */
@Composable
fun restoring(key: Any?): State<Float> {
    val reduced = LocalMotion.current.reduced
    val share = remember(key) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(key) { if (!reduced) share.animateTo(1f, SETTLE.spec(FLOAT)) }
    return share.asState()
}

/**
 * A flick's glide from `from` at `velocity` a second, slowed by `friction`, at the finger's pace even when animations
 * are off; it stops once `each` says no. The speed it is left with, none if stopped.
 */
suspend fun glide(from: Float, velocity: Float, friction: Float, each: (Float) -> Boolean): Float = withContext(Motion.Driven) {
    val state = AnimationState(from, velocity)
    var stopped = false
    state.animateDecay(exponentialDecay(friction)) {
        if (!each(value)) {
            stopped = true
            cancelAnimation()
        }
    }
    if (stopped) 0f else state.velocity
}

/** Caught on `to` from `from` at `velocity` a second, critically, on REVEAL: the dial's snap after a flick. */
/**
 * A flick's travel from nothing at `speed` a second, slowed by `friction`, until it is under `rest` or `each` says no;
 * the speed it was stopped at, none once it rests.
 */
suspend fun coast(speed: Float, friction: Float, rest: Float, each: (Float) -> Boolean): Float = withContext(Motion.Driven) {
    val state = AnimationState(0f, speed)
    var stopped = false
    state.animateDecay(exponentialDecay(friction, rest)) {
        if (!each(value)) {
            stopped = true
            cancelAnimation()
        }
    }
    if (stopped) state.velocity else 0f
}

suspend fun catchOn(from: Float, to: Float, velocity: Float, each: (Float) -> Unit) {
    animate(from, to, velocity, REVEAL.spec(FLOAT)) { value, _ -> each(value) }
}

/** The one loop while real work runs, 0 to 1 and back on SWEEP: kept when animations are off, the work's only sign. */
@Composable
fun sweep(): State<Float> {
    val phase = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        withContext(Motion.Driven) {
            while (true) {
                phase.animateTo(1f, SWEEP.spec())
                phase.animateTo(0f, SWEEP.spec())
            }
        }
    }
    return phase.asState()
}

/** A skeleton's breath, 0 to 1 and back on BREATH; a flourish, held at 1 when animations are off. */
@Composable
fun breath(): State<Float> {
    val phase = rememberInfiniteTransition(label = "breath").animateFloat(0f, 1f, infiniteRepeatable(BREATH.spec(), RepeatMode.Reverse), label = "breath")
    return if (LocalMotion.current.reduced) level else phase
}

/** The measuring window's beam, 0 to 1 and back, tied to the frames being read. */
@Composable
fun beam(): State<Float> =
    rememberInfiniteTransition(label = "beam").animateFloat(0f, 1f, infiniteRepeatable(BEAM.spec(), RepeatMode.Reverse), label = "beam")

/** `content` while `shown`, FADE_IN as it comes and FADE_OUT as it leaves, held until it has gone. */
@Composable
fun Appear(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Present(shown, modifier, FADE_IN, FADE_OUT, content)

/** `content` at once while `shown`, handed over to what lies under it on HANDOVER once it is not: a stand-in going. */
@Composable
fun GiveWay(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Present(shown, modifier, null, HANDOVER, content)

/** `content` at once while `shown`, dissolving once it is not. */
@Composable
fun Dissolve(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Present(shown, modifier, null, DISSOLVE, content)

@Composable
private fun Present(shown: Boolean, modifier: Modifier, rise: Run?, fall: Run, content: @Composable () -> Unit) {
    val reduced = LocalMotion.current.reduced
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(shown) {
        when {
            !shown -> alpha.fadeTo(0f, fall, reduced)
            rise == null -> alpha.snapTo(1f)
            else -> alpha.fadeTo(1f, rise, reduced)
        }
    }
    val there by remember { derivedStateOf { alpha.value > 0f } }
    if (!shown && !there) return
    val now = shown && rise == null
    // Its constraints passed on whole, as the platform's AnimatedVisibility does.
    Box(modifier.graphicsLayer { this.alpha = if (now) 1f else alpha.value }, propagateMinConstraints = true) { content() }
}

/** One content in an exchange, its opacity and how far it still lies from its place. */
private class Given<T>(val value: T, alpha: Float, shift: Float, var reach: Float) {
    val alpha = Animatable(alpha)
    val shift = Animatable(shift)
}

/**
 * One content handed to the next: the newcomer in on HANDOVER over the last leaving on FADE_OUT; with `rise`, the
 * newcomer comes from that share of its height below (above if negative) on REVEAL as the last leaves the other way.
 */
@Composable
fun <T> Handover(
    target: T,
    modifier: Modifier = Modifier,
    align: Alignment = Alignment.TopStart,
    rise: ((from: T, to: T) -> Float)? = null,
    content: @Composable (T) -> Unit,
) = Exchange(target, modifier, align, HANDOVER, REVEAL, rise, null, content)

/**
 * A passing fact handed to the next: the newcomer comes down from `from` of its height above its place on SETTLE as it
 * fades in, pressing the last down as it fades; once none follows (`null`), the last goes up the way it came.
 */
@Composable
fun <T : Any> Arrive(target: T?, modifier: Modifier = Modifier, align: Alignment = Alignment.TopCenter, from: Float, content: @Composable (T?) -> Unit) =
    Exchange(target, modifier, align, FADE_IN, SETTLE, { _, to -> if (to == null) from else -from }, null, content, clip = false)

/**
 * The screens: each comes in over the last on FADE_IN, from `screenFrom` of its size on TRAVEL, the last fading out;
 * held `still` under a picture in the air, they only fade.
 */
@Composable
fun <T> Screens(target: T, modifier: Modifier = Modifier, still: Boolean = false, content: @Composable (T) -> Unit) =
    Exchange(target, modifier, Alignment.TopStart, FADE_IN, TRAVEL, null, if (still) null else DS.Motion.screenFrom, content)

@Composable
private fun <T> Exchange(
    target: T,
    modifier: Modifier,
    align: Alignment,
    rise: Run,
    travel: Physics,
    slide: ((T, T) -> Float)?,
    grow: Float?,
    content: @Composable (T) -> Unit,
    clip: Boolean = true,
) {
    val reduced = LocalMotion.current.reduced
    // The contents held, the newest last; one leaves the list once it has faded.
    val held = remember { mutableStateListOf(Given(target, 1f, 0f, 0f)) }
    // The newcomer is derived here and joins the list once this composition is applied, never during it; one still
    // leaving comes back from where it is, and a new one lies in its place at once under reduced motion.
    val newest = remember(target) {
        held.firstOrNull { it.value == target }
            ?: Given(target, 0f, if (!reduced && (grow != null || slide != null)) 1f else 0f, slide?.invoke(held.last().value, target) ?: 0f)
    }
    SideEffect {
        if (held.lastOrNull() !== newest) {
            held.remove(newest)
            held.add(newest)
        }
    }
    val laid = held.filter { it !== newest } + newest
    val sliding = clip && slide != null && laid.size > 1
    // No size transform: the box takes the largest content held, so a leaving one never jumps as the newcomer lands.
    Box(if (sliding) modifier.clipToBounds() else modifier, contentAlignment = align) {
        for (h in laid) key(h.value) {
            val leaving = h !== newest
            LaunchedEffect(leaving) {
                coroutineScope {
                    if (!leaving) {
                        launch { h.alpha.fadeTo(1f, rise, reduced) }
                        launch { h.shift.animateTo(0f, travel.spec(FLOAT)) }
                    } else {
                        launch { h.alpha.fadeTo(0f, FADE_OUT, reduced) }
                        if (slide != null && !reduced) {
                            h.reach = newest.reach
                            launch { h.shift.animateTo(-1f, travel.spec(FLOAT)) }
                        } else launch { h.shift.animateTo(0f, travel.spec(FLOAT)) }
                    }
                }
                if (leaving) held.remove(h)
            }
            Box(
                Modifier.graphicsLayer {
                    alpha = h.alpha.value
                    if (grow != null) {
                        val s = 1f - h.shift.value * (1f - grow)
                        scaleX = s
                        scaleY = s
                    } else {
                        translationY = h.shift.value * h.reach * size.height
                    }
                },
            ) { content(h.value) }
        }
    }
}

/** A layer's opacity and size while it lies over the screen under it. */
class Layered internal constructor(val alpha: State<Float>, val scale: State<Float>)

/** A layer over a screen kept under it: in as a screen comes, FADE_IN from `screenFrom` of its size on TRAVEL; out on FADE_OUT. */
@Composable
fun layered(shown: Boolean): Layered {
    val reduced = LocalMotion.current.reduced
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(shown) {
        if (!shown) return@LaunchedEffect alpha.fadeTo(0f, FADE_OUT, reduced)
        if (!reduced && alpha.value == 0f) scale.snapTo(DS.Motion.screenFrom)
        coroutineScope {
            launch { alpha.fadeTo(1f, FADE_IN, reduced) }
            launch { scale.animateTo(1f, TRAVEL.spec(FLOAT)) }
        }
    }
    return remember { Layered(alpha.asState(), scale.asState()) }
}

/** A cue's opacity: in on FADE_IN once `on`, held `cueHoldMs`, out on DISSOLVE; whole and still if `held`, as a shot takes it. */
@Composable
fun cueing(on: Boolean, held: Boolean): State<Float> {
    val reduced = LocalMotion.current.reduced
    val share = remember { Animatable(if (held) 1f else 0f) }
    LaunchedEffect(on, held) {
        if (!on || held) return@LaunchedEffect
        share.fadeTo(1f, FADE_IN, reduced)
        delay(DS.PanelStyle.cueHoldMs)
        share.fadeTo(0f, DISSOLVE, reduced)
    }
    return share.asState()
}

/** A list moved `px` along, critically on REVEAL: the strip gliding its open frame into the gate; at once if `reduced`. */
suspend fun LazyListState.glideTo(px: Float, reduced: Boolean) {
    if (reduced) {
        scrollBy(px)
        return
    }
    withContext(Motion.Driven) { animateScrollBy(px, REVEAL.spec(FLOAT)) }
}

/** A toggle's motion: how deep its well is pressed, and how far its glyph's parts have traded places, both 0 to 1. */
class Toggled internal constructor(val depth: State<Float>, val swap: State<Float>)

/**
 * A toggle `on`, one transition: its well presses in on FADE_IN and lifts on FADE_OUT (a depth is shading), its glyph
 * trades on POP. It starts at its target, so a toggle composed on (after a turn) is lit with nothing replayed.
 */
@Composable
fun toggled(on: Boolean): Toggled {
    val lit = updateTransition(on, label = "toggle")
    val depth = lit.animateFloat({ if (targetState) FADE_IN.spec() else FADE_OUT.spec() }, label = "depth") { if (it) 1f else 0f }
    val swap = lit.animateFloat({ POP.spec(FLOAT) }, label = "swap") { if (it) 1f else 0f }
    return remember(depth, swap) { Toggled(depth, swap) }
}

/** An opacity crossfaded from `from` to `to`, linear on CROSSFADE, at its own pace even when animations are off. */
suspend fun crossfade(from: Float, to: Float, each: (Float) -> Unit) = withContext(Motion.Driven) {
    animate(from, to, animationSpec = CROSSFADE.spec()) { value, _ -> each(value) }
}

/**
 * A resting sheet's state, made again for each `key` from `initial`: let go past `closeShare` of the way to its next
 * rest, or flung past `flingClose`, it goes on there, settling on SHEET; `confirm` may hold it where it is.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberSheetState(initial: Rest, key: Any?, confirm: (Rest) -> Boolean = { true }): AnchoredDraggableState<Rest> {
    val density = LocalDensity.current
    val decay = rememberSplineBasedDecay<Float>()
    val confirmed by rememberUpdatedState(confirm)
    return remember(key, density) {
        AnchoredDraggableState(
            initialValue = initial,
            positionalThreshold = { it * DS.SheetStyle.closeShare },
            velocityThreshold = { with(density) { DS.SheetStyle.flingClose.toPx() } },
            snapAnimationSpec = SHEET.spec(FLOAT),
            decayAnimationSpec = decay,
            confirmValueChange = { confirmed(it) },
        )
    }
}

/** The chrome's opacity, stepping back to `receded` on HANDOVER while `on`, back whole on DISSOLVE. */
@Composable
fun animateRecede(on: Boolean): State<Float> {
    val reduced = LocalMotion.current.reduced
    val alpha = remember { Animatable(if (on) DS.State.receded else 1f) }
    LaunchedEffect(on) { if (on) alpha.fadeTo(DS.State.receded, HANDOVER, reduced) else alpha.fadeTo(1f, DISSOLVE, reduced) }
    return alpha.asState()
}

/** 0 at rest to 1 held, on GRAB: a handle widening under the thumb. */
@Composable
fun animateGrab(held: Boolean): State<Float> = animateFloatAsState(if (held) 1f else 0f, GRAB.spec(FLOAT), label = "grab")

/**
 * 1 while what `moves` reads holds still, 0 the moment it changes, back on FADE_IN once it has held `stillMs`: a line
 * drawn over the engine's surface lands a frame behind it, so it never trails a moving print.
 */
@Composable
fun stillness(moves: () -> Any?): State<Float> {
    val reduced = LocalMotion.current.reduced
    val alpha = remember { Animatable(1f) }
    val read by rememberUpdatedState(moves)
    LaunchedEffect(Unit) {
        snapshotFlow { read() }.drop(1).collectLatest {
            alpha.snapTo(0f)
            delay(DS.PrintStyle.stillMs)
            alpha.fadeTo(1f, FADE_IN, reduced)
        }
    }
    return alpha.asState()
}

/** 0 to 1 once, from the first frame it is composed: on FADE_IN, or on HANDOVER for what `follows` it in. */
@Composable
fun arrive(follows: Boolean = false): State<Float> {
    val reduced = LocalMotion.current.reduced
    val share = remember { Animatable(0f) }
    LaunchedEffect(Unit) { share.fadeTo(1f, if (follows) HANDOVER else FADE_IN, reduced) }
    return share.asState()
}

/** A band behind what comes at once and lingers: in on FADE_IN, out on DISSOLVE. */
@Composable
fun band(shown: Boolean): State<Float> = runTo(if (shown) 1f else 0f, FADE_IN, DISSOLVE)

/** A stroke drawn in from 0 to 1 on POP from the first frame it is composed; whole at once if `whole` or motion is off. */
@Composable
fun trace(whole: Boolean): State<Float> {
    val still = whole || LocalMotion.current.reduced
    val share = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { share.animateTo(1f, POP.spec(FLOAT)) }
    return share.asState()
}

/**
 * `content` floating in while `shown`: on FADE_IN, risen `from` pixels (negative from above) on SETTLE; gone on
 * DISSOLVE, sunk `to` pixels on SETTLE. Opacity alone when animations are off.
 */
@Composable
fun Rise(shown: Boolean, modifier: Modifier = Modifier, from: Int, to: Int = 0, content: @Composable () -> Unit) {
    val reduced = LocalMotion.current.reduced
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    val shift = remember { Animatable(0f) }
    LaunchedEffect(shown) {
        coroutineScope {
            if (shown) {
                if (alpha.value == 0f && !reduced) shift.snapTo(from.toFloat())
                launch { alpha.fadeTo(1f, FADE_IN, reduced) }
                launch { shift.animateTo(0f, SETTLE.spec(FLOAT)) }
            } else {
                launch { alpha.fadeTo(0f, DISSOLVE, reduced) }
                if (!reduced) launch { shift.animateTo(to.toFloat(), SETTLE.spec(FLOAT)) }
            }
        }
    }
    val there by remember { derivedStateOf { alpha.value > 0f } }
    if (!shown && !there) return
    Box(
        modifier.graphicsLayer {
            this.alpha = alpha.value
            translationY = shift.value
        },
        propagateMinConstraints = true,
    ) { content() }
}

/** Its size following its content's on SETTLE: a capsule growing with its words. */
fun Modifier.settleSize(): Modifier = composed { animateContentSize(SETTLE.spec(IntSize.VisibilityThreshold)) }

/** A lens's scale across and down: a breath swelled on POP as a row is stepped to, squashed once as one lands. */
class Catch internal constructor(val x: State<Float>, val y: State<Float>)

/**
 * The lens's catch: each new `steps` swells it to `swell` and lets it go on POP, each new `lands` squashes it to `landX`
 * by `landY` over `landMs` and lets it go on POP. Counts reached before it is composed are not caught; still when
 * animations are off.
 */
@Composable
fun animateCatch(steps: Int, lands: Int, swell: Float, landX: Float, landY: Float, landMs: Int): Catch {
    val still = LocalMotion.current.reduced
    val x = remember { Animatable(1f) }
    val y = remember { Animatable(1f) }
    val stepped = remember { steps }
    val landed = remember { lands }
    suspend fun to(ax: Float, ay: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>) = coroutineScope {
        launch { x.animateTo(ax, spec) }
        launch { y.animateTo(ay, spec) }
    }
    LaunchedEffect(steps) {
        if (still || steps == stepped) return@LaunchedEffect
        x.snapTo(swell)
        y.snapTo(swell)
        to(1f, 1f, POP.spec(FLOAT))
    }
    LaunchedEffect(lands) {
        if (still || lands == landed) return@LaunchedEffect
        to(landX, landY, Run(landMs, FastOutSlowInEasing).spec())
        to(1f, 1f, POP.spec(FLOAT))
    }
    return remember(x, y) { Catch(x.asState(), y.asState()) }
}

/** A ghost fingertip showing a gesture: where it lies off its start, and its opacity. */
class Ghost internal constructor() {
    private val place = Animatable(Offset.Zero, Offset.VectorConverter)
    private val seen = Animatable(0f)
    val at: Offset get() = place.value
    val alpha: Float get() = seen.value

    /** One run: in over `fadeMs`, out to `out`, through to `back`, home, out of sight; the legs a quarter, a half and a quarter of `legMs`. */
    suspend fun show(out: Offset, back: Offset, legMs: Int, fadeMs: Int) {
        val leg = { ms: Int -> Run(ms, FastOutSlowInEasing).spec<Offset>() }
        place.snapTo(Offset.Zero)
        seen.animateTo(1f, Run(fadeMs, LinearEasing).spec())
        place.animateTo(out, leg(legMs / 4))
        place.animateTo(back, leg(legMs / 2))
        place.animateTo(Offset.Zero, leg(legMs / 4))
        seen.animateTo(0f, Run(fadeMs, LinearEasing).spec())
    }
}

@Composable
fun rememberGhost(): Ghost = remember { Ghost() }

/** A share its owner keeps across frames and moves only through the verbs below. */
typealias Share = Animatable<Float, AnimationVector1D>

fun motionShare(initial: Float): Share = Animatable(initial)

/** On SETTLE to `target`: a gauge, a stroke, a sweep draining. */
suspend fun Share.settleOn(target: Float) {
    animateTo(target, SETTLE.spec(FLOAT))
}

/** On POP to `target`: a landing let go, a check popping in. */
suspend fun Share.popTo(target: Float) {
    animateTo(target, POP.spec(FLOAT))
}

/** To `target` over `ms`, eased out, or at an even pace where `linear` (a hold's sweep, a count arriving). */
suspend fun Share.runTo(target: Float, ms: Int, linear: Boolean = false) {
    animateTo(target, Run(ms, if (linear) LinearEasing else LinearOutSlowInEasing).spec())
}

/** A scroll moved by `px` on SETTLE; a hand taking it cancels the glide. */
suspend fun ScrollableState.settleBy(px: Float) {
    animateScrollBy(px, SETTLE.spec(FLOAT))
}

/** A turn, 0 to 360 degrees each `ms`, looping: a wait on a key; at 0 when animations are off. */
@Composable
fun turn(ms: Int): State<Float> {
    val angle = rememberInfiniteTransition(label = "turn").animateFloat(0f, 360f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), label = "turn")
    return if (LocalMotion.current.reduced) still else angle
}

private val still: State<Float> = mutableStateOf(0f)

/**
 * Shaken sideways through `DS.Shake`'s offsets, the refusal felt, each time `trigger` rises: an impossible act refused
 * on the object it started from. A trigger that falls (to 0 while not this object's) shakes nothing.
 */
fun Modifier.shake(trigger: Int): Modifier = composed {
    val haptics = LocalHaptics.current
    val x = remember { Animatable(0f) }
    var seen by remember { mutableIntStateOf(trigger) }
    LaunchedEffect(trigger) {
        val rose = trigger > seen
        seen = trigger
        if (!rose) return@LaunchedEffect
        haptics.refuse()
        val amps = DS.Shake.amps
        val step = DS.Shake.ms / (amps.size - 1)
        x.snapTo(0f)
        x.animateTo(
            0f,
            keyframes {
                durationMillis = DS.Shake.ms
                amps.forEachIndexed { i, a -> a.value at step * i }
            },
        )
    }
    graphicsLayer { translationX = x.value * density }
}

/** A stroke drawn to `target` over `ms`, easing out: a check written in. */
@Composable
fun animateStroke(target: Float, ms: Int): State<Float> = Run(ms, EaseOutCubic).let { runTo(target, it, it) }

/** A grid item moved to its new place on POP as the grid around it changes. */
fun LazyGridItemScope.placed(): Modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = POP.spec(IntOffset.VisibilityThreshold), fadeOutSpec = null)

/** A grid brought to `index` on its own scroll. */
suspend fun LazyGridState.settleTo(index: Int) {
    animateScrollToItem(index)
}

/** A lifted sheet's settle on SHEET, and the fling that carries it, for an anchored drag built where the sheet is. */
fun sheetSpec(): FiniteAnimationSpec<Float> = SHEET.spec(FLOAT)

fun sheetDecay(): androidx.compose.animation.core.DecayAnimationSpec<Float> = exponentialDecay()

/** A share grown on GRAB: a held thing's look coming in. */
suspend fun Share.grabTo(target: Float) {
    animateTo(target, GRAB.spec(FLOAT))
}

/** A share's opacity run to `target`: FADE_IN as it rises, FADE_OUT as it falls. */
suspend fun Share.fadeOn(target: Float) {
    animateTo(target, (if (target >= value) FADE_IN else FADE_OUT).spec())
}

/** A share caught on REVEAL: a ring gliding to a pick, a tile sinking under the finger. */
suspend fun Share.revealTo(target: Float) {
    animateTo(target, REVEAL.spec(FLOAT))
}

/** A scroll by `px` on REVEAL. */
suspend fun ScrollableState.revealBy(px: Float) {
    animateScrollBy(px, REVEAL.spec(FLOAT))
}

/**
 * A step's content leaving one way as the next comes from the other, `shift` pixels, both fading; `forward` says
 * which way the step went, Back running it the other way. At once when animations are off.
 */
@Composable
fun <T> StepSlide(target: T, modifier: Modifier, shift: Int, forward: (from: T, to: T) -> Boolean, content: @Composable (T) -> Unit) {
    val reduced = LocalMotion.current.reduced
    val s = DS.PaneStyle
    androidx.compose.animation.AnimatedContent(
        target,
        modifier,
        transitionSpec = {
            if (reduced) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            else {
                val on = if (forward(initialState, targetState)) 1 else -1
                (androidx.compose.animation.fadeIn(tween(s.inMs, s.inDelayMs)) + androidx.compose.animation.slideInHorizontally(tween(s.inMs, s.inDelayMs)) { on * shift }) togetherWith
                    (androidx.compose.animation.fadeOut(tween(s.outMs)) + androidx.compose.animation.slideOutHorizontally(tween(s.outMs)) { -on * shift })
            }
        },
        label = "step",
    ) { content(it) }
}

/** A glide from 0 to 1 on REVEAL, `each` share handed on as it runs: a window carried to its place. */
suspend fun reveal(each: (Float) -> Unit) {
    Animatable(0f).animateTo(1f, REVEAL.spec(FLOAT)) { each(value) }
}

/** A size caught on REVEAL: a frame refitted to its room. */
@Composable
fun animateReveal(target: androidx.compose.ui.geometry.Size): State<androidx.compose.ui.geometry.Size> =
    androidx.compose.animation.core.animateSizeAsState(target, REVEAL.spec(androidx.compose.ui.geometry.Size.VisibilityThreshold), label = "reveal")

/** A share handed over on HANDOVER: the next picture fading in over the last. */
suspend fun Share.handTo(target: Float) {
    animateTo(target, HANDOVER.spec())
}

/** Whether the system's animations are off where this is composed: motion gives way to plain fades. */
@Composable
@ReadOnlyComposable
fun reducedMotion(): Boolean = LocalMotion.current.reduced

/** This spring, or the move made at once while animations are off. */
fun <T> SpringSpec<T>.unless(reduced: Boolean): FiniteAnimationSpec<T> = if (reduced) snap() else this
