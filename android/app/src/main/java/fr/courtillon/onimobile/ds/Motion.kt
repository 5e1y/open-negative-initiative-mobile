package fr.courtillon.onimobile.ds

import androidx.compose.runtime.mutableFloatStateOf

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
import androidx.compose.ui.platform.LocalInspectionMode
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
import androidx.compose.foundation.lazy.LazyItemScope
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
import kotlin.math.sin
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

// Direction v3 §5: the three springs and the fades; nothing else moves in ONI.
private val PRESS = Physics(DS.Motion.pressDamping, DS.Motion.pressStiffness)
private val CHROME = Physics(DS.Motion.chromeDamping, DS.Motion.chromeStiffness)
private val RELEASE = Physics(DS.Motion.releaseDamping, DS.Motion.releaseStiffness)

private val FADE_IN = Run(DS.Motion.fadeInMs, LinearOutSlowInEasing)
private val FADE_OUT = Run(DS.Motion.fadeOutMs, FastOutLinearInEasing)
private val ARRIVAL = Run(DS.Motion.arrivalMs, LinearOutSlowInEasing)
private val SCREEN_IN = Run(DS.Motion.screenInMs, LinearOutSlowInEasing)
private val SCREEN_OUT = Run(DS.Motion.screenOutMs, FastOutLinearInEasing)
// The fade while the system's animations are off; the indeterminate progress's pass, the only loop.
private val CROSSFADE = Run(DS.Motion.crossfadeMs, LinearEasing)
// Eased as a scanner's head: it gathers speed off one end and slows into the other.
private val SWEEP = Run(DS.Motion.sweepMs, FastOutSlowInEasing)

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
    fun <T> pop(threshold: T? = null): SpringSpec<T> = CHROME.spec(threshold)
    fun <T> settle(threshold: T? = null): SpringSpec<T> = CHROME.spec(threshold)
    fun <T> reveal(threshold: T? = null): SpringSpec<T> = CHROME.spec(threshold)
    fun <T> sheet(threshold: T? = null): SpringSpec<T> = CHROME.spec(threshold)
    fun <T> fadeIn(): TweenSpec<T> = FADE_IN.spec()
    fun <T> fadeOut(): TweenSpec<T> = FADE_OUT.spec()
    /** The leaving fade over `ms` alone: what is left of a fade already part run. */
    fun <T> fadeOut(ms: Int): TweenSpec<T> = Run(ms, FADE_OUT.easing).spec()

    val springs: List<Named> = listOf(
        "PRESS" to PRESS, "CHROME" to CHROME, "RELEASE" to RELEASE,
    ).map { (name, p) ->
        val spec = p.spec(FLOAT)
        val settles = spec.vectorize(Float.VectorConverter).getDurationNanos(ZERO, ONE, ZERO)
        Named(name, p.damping, p.stiffness, (settles / MS).toInt(), spec)
    }

    val runs: List<Named> = listOf(
        "FADE_IN" to FADE_IN, "FADE_OUT" to FADE_OUT, "ARRIVAL" to ARRIVAL, "SWEEP" to SWEEP,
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
 * A press's depth, 0 at rest to 1 down: down on PRESS, back on CHROME; CHROME's swing past rest draws as rest, so the keycap
 * never rises above its socket.
 */
@Composable
fun pressDepth(down: Boolean): State<Float> {
    val depth = animateFloatAsState(if (down) 1f else 0f, if (down) PRESS.spec(FLOAT) else CHROME.spec(FLOAT), label = "press")
    return remember(depth) { derivedStateOf { depth.value.coerceIn(0f, 1f) } }
}

/** Anything chrome moves to, on CHROME: the tabs' face, a switch's thumb, a chevron, a sheet, a fold. */
@Composable
fun animateChrome(target: Float): State<Float> = animateFloatAsState(target, CHROME.spec(FLOAT).unless(LocalMotion.current.reduced), label = "chrome")

@Composable
fun animateChrome(target: Dp): State<Dp> = animateDpAsState(target, CHROME.spec(Dp.VisibilityThreshold).unless(LocalMotion.current.reduced), label = "chrome")

/** Something the finger drags along one axis and lets go: it follows the finger at once, then settles on CHROME. */
@Stable
class Pull internal constructor() {
    private var at by mutableFloatStateOf(0f)

    /** How far it lies from its place, in pixels. */
    val value: Float get() = at

    /** Moved to `to` at once, under the finger: a plain state, no coroutine per move. */
    fun follow(to: Float) {
        at = to
    }

    /** Let go at `velocity` pixels a second: back to its place, or on to `to`, on RELEASE. */
    suspend fun release(to: Float, velocity: Float) {
        animate(at, to, velocity, RELEASE.spec(FLOAT)) { v, _ -> at = v }
    }
}

@Composable
fun rememberPull(): Pull = remember { Pull() }

/**
 * `content` folded open while `open`, its height unrolled and its opacity raised on CHROME, rolled up again on the
 * same; laid only while some of it shows.
 */
@Composable
fun Fold(open: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // The shares are read in layout and draw only, so an unrolling fold never recomposes its content.
    val share = animateChrome(if (open) 1f else 0f)
    val seen = fade(open)
    val rolled by remember(share) { derivedStateOf { share.value <= 0f } }
    if (!open && rolled) return
    Box(
        modifier
            .clipToBounds()
            .layout { measurable, constraints ->
                val placed = measurable.measure(constraints.copy(minHeight = 0))
                val tall = (placed.height * share.value.coerceIn(0f, 1f)).roundToInt()
                layout(placed.width, tall) { placed.place(0, 0) }
            }
            .graphicsLayer { alpha = seen.value },
    ) { content() }
}

/** A list brought to `index`, `offset` past its start, on CHROME at the system's pace; cut at once when animations are off. */
suspend fun LazyListState.settleTo(index: Int, offset: Int = 0) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) {
        // Out of view, it is laid at once a screen short of its place (the list measured again there), then caught on it.
        val near = if (index > firstVisibleItemIndex) index - layoutInfo.visibleItemsInfo.size.coerceAtLeast(1) else index + 1
        scrollToItem(near.coerceAtLeast(0))
    }
    val at = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return scrollToItem(index, offset)
    animateScrollBy((at.offset - offset).toFloat(), CHROME.spec(FLOAT))
}

/** A glide of `by` on CHROME at the system's pace, `each` handed each step's share; cut at once when animations are off. */
suspend fun glideBy(by: Float, each: (Float) -> Unit) {
    var was = 0f
    animate(0f, by, animationSpec = CHROME.spec(FLOAT)) { v, _ -> each(v - was); was = v }
}

/** An opacity shown or not: FADE_IN as it comes, FADE_OUT as it goes. */
@Composable
fun fade(shown: Boolean): State<Float> = runTo(if (shown) 1f else 0f, FADE_IN, FADE_OUT)

/** An opacity handed over to `target`, a word's: ARRIVAL either way. */
@Composable
fun animateArrival(target: Float): State<Float> = runTo(target, ARRIVAL, ARRIVAL)

private val level: State<Float> = mutableStateOf(1f)

/** A value taken back, 0 to 1 each time `key` changes: the knob gliding home on CHROME; at once when animations are off. */
@Composable
fun restoring(key: Any?): State<Float> {
    val reduced = LocalMotion.current.reduced
    val share = remember(key) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(key) { if (!reduced) share.animateTo(1f, CHROME.spec(FLOAT)) }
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

/** Caught on `to` from `from` at `velocity` a second, critically, on CHROME: the dial's snap after a flick. */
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
    animate(from, to, velocity, RELEASE.spec(FLOAT)) { value, _ -> each(value) }
}

/** The one loop while real work runs, 0 to 1 on SWEEP and again, one way: kept when animations are off, the work's only sign. */
@Composable
fun sweep(): State<Float> {
    // A shot draws one frame: the light caught mid-pass, where it shows.
    if (LocalInspectionMode.current) return midPass
    val phase = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        withContext(Motion.Driven) {
            while (true) {
                phase.snapTo(0f)
                phase.animateTo(1f, SWEEP.spec())
            }
        }
    }
    return phase.asState()
}

private val midPass: State<Float> = mutableStateOf(0.5f)

/** `content` while `shown`, FADE_IN as it comes and FADE_OUT as it leaves, held until it has gone. */
@Composable
fun Appear(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Present(shown, modifier, FADE_IN, FADE_OUT, content)

/** `content` at once while `shown`, handed over to what lies under it on ARRIVAL once it is not: a stand-in going. */
@Composable
fun GiveWay(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Present(shown, modifier, null, ARRIVAL, content)

/** `content` at once while `shown`, dissolving once it is not. */
@Composable
fun Dissolve(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Present(shown, modifier, null, FADE_OUT, content)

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
 * One content handed to the next: the newcomer in on ARRIVAL over the last leaving on FADE_OUT; with `rise`, the
 * newcomer comes from that share of its height below (above if negative) on CHROME as the last leaves the other way.
 */
@Composable
fun <T> Handover(
    target: T,
    modifier: Modifier = Modifier,
    align: Alignment = Alignment.TopStart,
    rise: ((from: T, to: T) -> Float)? = null,
    content: @Composable (T) -> Unit,
) = Exchange(target, modifier, align, ARRIVAL, CHROME, rise, null, content)

/**
 * A passing fact handed to the next: the newcomer comes down from `from` of its height above its place on CHROME as it
 * fades in, pressing the last down as it fades; once none follows (`null`), the last goes up the way it came.
 */
@Composable
fun <T : Any> Arrive(target: T?, modifier: Modifier = Modifier, align: Alignment = Alignment.TopCenter, from: Float, content: @Composable (T?) -> Unit) =
    Exchange(target, modifier, align, FADE_IN, CHROME, { _, to -> if (to == null) from else -from }, null, content, clip = false)

/**
 * The screens: a fade-through, each rising on FADE_IN once the last has faded out; nothing scales. `still` (a cover
 * flying over them), the newcomer lies whole at once and the last goes at once.
 */
@Composable
fun <T> Screens(target: T, modifier: Modifier = Modifier, still: Boolean = false, content: @Composable (T) -> Unit) =
    Exchange(target, modifier, Alignment.TopStart, FADE_IN, CHROME, null, null, content, lagMs = DS.Motion.fadeOutMs, still = still)

/**
 * The app's screens changing: as [Screens], out on SCREEN_OUT and in on SCREEN_IN once it has gone, the newcomer
 * growing from `sceneGrow` of its size on CHROME as it comes.
 */
@Composable
fun <T> Scenes(target: T, modifier: Modifier = Modifier, still: Boolean = false, content: @Composable (T) -> Unit) =
    Exchange(target, modifier, Alignment.TopStart, SCREEN_IN, CHROME, null, DS.Motion.sceneGrow, content, lagMs = DS.Motion.screenOutMs, still = still, fall = SCREEN_OUT)

/**
 * One effect's control passing to the next (the editor's zone): the last fades out sliding the other way as the
 * newcomer, `lagMs` later, fades in from `toward` of the box's width on that side, both on CHROME. With `vertical`
 * (on its side, under a standing column), of its height below (above if negative); reduced, a cross-fade in place.
 */
@Composable
fun <T> Pass(target: T, modifier: Modifier = Modifier, toward: (from: T, to: T) -> Float, vertical: Boolean = false, content: @Composable (T) -> Unit) =
    Exchange(target, modifier, Alignment.TopStart, FADE_IN, CHROME, toward, null, content, horizontal = !vertical, lagMs = ToolsStyle.zoneLag)

/**
 * A tile of a lazy row making room on CHROME and fading out as it goes. No fade in: a row brought far at once lays its
 * tiles as new ones, and they would show blank for a fade.
 */
fun LazyItemScope.passing(reduced: Boolean): Modifier =
    if (reduced) Modifier
    else Modifier.animateItem(fadeInSpec = null, placementSpec = CHROME.spec(IntOffset.VisibilityThreshold), fadeOutSpec = FADE_OUT.spec())

/** A share moved to `target` on CHROME, or laid there at once under reduced motion: a ring, an underline travelling. */
suspend fun Share.travelTo(target: Float, reduced: Boolean) {
    if (reduced) snapTo(target) else animateTo(target, CHROME.spec(FLOAT))
}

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
    horizontal: Boolean = false,
    lagMs: Int = 0,
    still: Boolean = false,
    fall: Run = FADE_OUT,
) {
    val reduced = LocalMotion.current.reduced
    // The contents held, the newest last; one leaves the list once it has faded.
    val held = remember { mutableStateListOf(Given(target, 1f, 0f, 0f)) }
    // The newcomer is derived here and joins the list once this composition is applied, never during it; one still
    // leaving comes back from where it is, and a new one lies in its place at once under reduced motion.
    val newest = remember(target) {
        held.firstOrNull { it.value == target }
            ?: Given(target, if (still) 1f else 0f, if (!reduced && (grow != null || slide != null)) 1f else 0f, slide?.invoke(held.last().value, target) ?: 0f)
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
                    if (still) h.alpha.snapTo(if (leaving) 0f else 1f)
                    if (!leaving) {
                        launch {
                            if (lagMs > 0 && !reduced && h.alpha.value == 0f) delay(lagMs.toLong())
                            h.alpha.fadeTo(1f, rise, reduced)
                        }
                        launch { h.shift.animateTo(0f, travel.spec(FLOAT)) }
                    } else {
                        launch { h.alpha.fadeTo(0f, fall, reduced) }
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
                    } else if (horizontal) {
                        translationX = h.shift.value * h.reach * size.width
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

/**
 * A layer over a screen kept under it: in on FADE_IN after `delayInMs` (a fade-through: held at 0 while the screen
 * under it fades out), out on FADE_OUT; its scale stays whole. Reduced, a crossfade with no wait.
 */
@Composable
fun layered(shown: Boolean, delayInMs: Int = 0): Layered {
    val reduced = LocalMotion.current.reduced
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(shown) {
        if (!shown) return@LaunchedEffect alpha.fadeTo(0f, FADE_OUT, reduced)
        if (delayInMs > 0 && !reduced) delay(delayInMs.toLong())
        alpha.fadeTo(1f, FADE_IN, reduced)
    }
    return remember { Layered(alpha.asState(), scale.asState()) }
}

/** A screen let go under the next: out on FADE_OUT once `gone`, whole again at once when back. */
@Composable
fun leaving(gone: Boolean): State<Float> {
    val reduced = LocalMotion.current.reduced
    val alpha = remember { Animatable(if (gone) 0f else 1f) }
    LaunchedEffect(gone) { if (gone) alpha.fadeTo(0f, FADE_OUT, reduced) else alpha.snapTo(1f) }
    return alpha.asState()
}

/** A list moved `px` along, critically on CHROME: the strip gliding its open frame into the gate; at once if `reduced`. */
suspend fun LazyListState.glideTo(px: Float, reduced: Boolean) {
    if (reduced) {
        scrollBy(px)
        return
    }
    withContext(Motion.Driven) { animateScrollBy(px, CHROME.spec(FLOAT)) }
}

/** A list's item `index` glided to its start on CHROME in real time: the strip one frame along; cut if `reduced`. */
suspend fun LazyListState.glideToItem(index: Int, reduced: Boolean) {
    val at = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (reduced || at == null) scrollToItem(index) else glideTo(at.offset.toFloat(), reduced = false)
}

/** A toggle's motion: how deep its well is pressed, and how far its glyph's parts have traded places, both 0 to 1. */
class Toggled internal constructor(val depth: State<Float>, val swap: State<Float>)

/**
 * A toggle `on`, one transition: its well presses in on FADE_IN and lifts on FADE_OUT (a depth is shading), its glyph
 * trades on CHROME. It starts at its target, so a toggle composed on (after a turn) is lit with nothing replayed.
 */
@Composable
fun toggled(on: Boolean): Toggled {
    val lit = updateTransition(on, label = "toggle")
    val depth = lit.animateFloat({ if (targetState) FADE_IN.spec() else FADE_OUT.spec() }, label = "depth") { if (it) 1f else 0f }
    val swap = lit.animateFloat({ CHROME.spec(FLOAT) }, label = "swap") { if (it) 1f else 0f }
    return remember(depth, swap) { Toggled(depth, swap) }
}

/**
 * A refused tap's answer over `shakeMs`, felt once on `felt` as a light reject: `each(dp, alpha)` along the shake; when
 * `reduced`, no travel, only an opacity dip to `refusedDip` and back, at its own pace.
 */
suspend fun refuse(reduced: Boolean, felt: Grammar? = null, each: (offset: Float, alpha: Float) -> Unit) {
    felt?.refuse()
    val run = tween<Float>(BarKeyStyle.shakeMs, easing = LinearEasing)
    if (reduced) {
        withContext(Motion.Driven) {
            animate(0f, 1f, animationSpec = run) { v, _ -> each(0f, 1f - (1f - BarKeyStyle.refusedDip) * sin(v * PI.toFloat())) }
        }
    } else {
        animate(0f, 1f, animationSpec = run) { v, _ -> each(shakeAt(v), 1f) }
    }
    each(0f, 1f)
}

/** A share opened from 0 to 1 over `ms`, quick then settling (decelerating): a compare's split coming in. */
suspend fun opening(ms: Int, each: (Float) -> Unit) {
    animate(0f, 1f, animationSpec = tween(ms, easing = LinearOutSlowInEasing)) { value, _ -> each(value) }
}

/** A share let go from 1 to 0 over `ms`, slow then quick (accelerating), as a layer leaves: a compare's split fading. */
suspend fun letGo(ms: Int, each: (Float) -> Unit) {
    animate(1f, 0f, animationSpec = tween(ms, easing = FastOutLinearInEasing)) { value, _ -> each(value) }
}

/** An opacity crossfaded from `from` to `to`, linear on CROSSFADE, at its own pace even when animations are off. */
suspend fun crossfade(from: Float, to: Float, each: (Float) -> Unit) = withContext(Motion.Driven) {
    animate(from, to, animationSpec = CROSSFADE.spec()) { value, _ -> each(value) }
}

/**
 * A resting sheet's state, made again for each `key` from `initial`: let go past `closeShare` of the way to its next
 * rest, or flung past `flingClose`, it goes on there, settling on RELEASE; `confirm` may hold it where it is.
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
            snapAnimationSpec = RELEASE.spec(FLOAT),
            decayAnimationSpec = decay,
            confirmValueChange = { confirmed(it) },
        )
    }
}

/** 0 at rest to 1 held, on PRESS: a handle widening under the thumb. */
@Composable
fun animatePress(held: Boolean): State<Float> = animateFloatAsState(if (held) 1f else 0f, PRESS.spec(FLOAT).unless(LocalMotion.current.reduced), label = "grab")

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

/** 0 to 1 once, from the first frame it is composed: on FADE_IN, or on ARRIVAL for what `follows` it in. */
@Composable
fun arrive(follows: Boolean = false): State<Float> {
    val reduced = LocalMotion.current.reduced
    val share = remember { Animatable(0f) }
    LaunchedEffect(Unit) { share.fadeTo(1f, if (follows) ARRIVAL else FADE_IN, reduced) }
    return share.asState()
}

/** A band behind what comes at once and lingers: in on FADE_IN, out on FADE_OUT. */
@Composable
fun band(shown: Boolean): State<Float> = runTo(if (shown) 1f else 0f, FADE_IN, FADE_OUT)

/** A stroke drawn in from 0 to 1 on CHROME once composed and again at each new `key`; whole at once if `whole` or motion is off. */
@Composable
fun trace(whole: Boolean, key: Any? = Unit): State<Float> {
    val still = whole || LocalMotion.current.reduced
    val share = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(share) { share.animateTo(1f, CHROME.spec(FLOAT)) }
    return share.asState()
}

/**
 * `content` floating in while `shown`: on FADE_IN, risen `from` pixels (negative from above) on CHROME; gone on
 * FADE_OUT, sunk `to` pixels on CHROME. `across`, it slides solid along x instead, in and out on CHROME alone.
 * Opacity alone when animations are off.
 */
@Composable
fun Rise(shown: Boolean, modifier: Modifier = Modifier, from: Int, to: Int = 0, across: Boolean = false, content: @Composable () -> Unit) {
    val reduced = LocalMotion.current.reduced
    val slides = across && !reduced
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    val shift = remember { Animatable(0f) }
    LaunchedEffect(shown) {
        coroutineScope {
            if (shown) {
                if (alpha.value == 0f && !reduced) shift.snapTo(from.toFloat())
                if (slides) alpha.snapTo(1f) else launch { alpha.fadeTo(1f, FADE_IN, reduced) }
                launch { shift.animateTo(0f, CHROME.spec(FLOAT)) }
            } else if (slides) {
                shift.animateTo(to.toFloat(), CHROME.spec(FLOAT))
                alpha.snapTo(0f)
            } else {
                launch { alpha.fadeTo(0f, FADE_OUT, reduced) }
                if (!reduced) launch { shift.animateTo(to.toFloat(), CHROME.spec(FLOAT)) }
            }
        }
    }
    val there by remember { derivedStateOf { alpha.value > 0f } }
    if (!shown && !there) return
    Box(
        modifier.graphicsLayer {
            this.alpha = alpha.value
            if (across) translationX = shift.value else translationY = shift.value
        },
        propagateMinConstraints = true,
    ) { content() }
}

/** Its size following its content's on CHROME: a capsule growing with its words. */
fun Modifier.settleSize(): Modifier = composed { animateContentSize(CHROME.spec(IntSize.VisibilityThreshold)) }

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

/** A share its owner keeps across frames and moves only through the verbs below. */
typealias Share = Animatable<Float, AnimationVector1D>

fun motionShare(initial: Float): Share = Animatable(initial)

/** On SETTLE to `target`: a gauge, a stroke, a sweep draining. */
suspend fun Share.settleOn(target: Float) {
    animateTo(target, CHROME.spec(FLOAT))
}

/** On POP to `target`: a landing let go, a check popping in. */
suspend fun Share.popTo(target: Float) {
    animateTo(target, CHROME.spec(FLOAT))
}

/** To `target` over `ms`, eased out, or at an even pace where `linear` (a hold's sweep, a count arriving). */
suspend fun Share.runTo(target: Float, ms: Int, linear: Boolean = false) {
    animateTo(target, Run(ms, if (linear) LinearEasing else LinearOutSlowInEasing).spec())
}

/** A scroll moved by `px` on CHROME; a hand taking it cancels the glide. */
suspend fun ScrollableState.settleBy(px: Float) {
    animateScrollBy(px, CHROME.spec(FLOAT))
}

/** A turn, 0 to 360 degrees each `ms`, looping: a wait on a key; at 0 when animations are off. */
@Composable
fun turn(ms: Int): State<Float> {
    val angle = rememberInfiniteTransition(label = "turn").animateFloat(0f, 360f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), label = "turn")
    return if (LocalMotion.current.reduced) still else angle
}

private val still: State<Float> = mutableStateOf(0f)

/** A breath, 1 down to `low` and back each `ms` twice over: a wait on a ground; at 1 when animations are off. */
@Composable
fun breath(low: Float, ms: Int): State<Float> {
    val share = rememberInfiniteTransition(label = "breath").animateFloat(1f, low, infiniteRepeatable(tween(ms), RepeatMode.Reverse), label = "breath")
    return if (LocalMotion.current.reduced) whole else share
}

private val whole: State<Float> = mutableStateOf(1f)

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

/** A grid item moved to its new place on CHROME as the grid around it changes. */
fun LazyGridItemScope.placed(): Modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = CHROME.spec(IntOffset.VisibilityThreshold), fadeOutSpec = null)

/** A grid brought to `index` on its own scroll. */
suspend fun LazyGridState.settleTo(index: Int) {
    animateScrollToItem(index)
}

/** A lifted sheet's settle on CHROME, and the fling that carries it, for an anchored drag built where the sheet is. */
fun sheetSpec(): FiniteAnimationSpec<Float> = RELEASE.spec(FLOAT)

fun sheetDecay(): androidx.compose.animation.core.DecayAnimationSpec<Float> = exponentialDecay()

/** A share grown on PRESS: a held thing's look coming in. */
suspend fun Share.grabTo(target: Float) {
    animateTo(target, PRESS.spec(FLOAT))
}

/** A share's opacity run to `target`: FADE_IN as it rises, FADE_OUT as it falls. */
suspend fun Share.fadeOn(target: Float) {
    animateTo(target, (if (target >= value) FADE_IN else FADE_OUT).spec())
}

/** A share caught on CHROME: a ring gliding to a pick, a tile sinking under the finger. */
suspend fun Share.revealTo(target: Float) {
    animateTo(target, CHROME.spec(FLOAT))
}

/** A scroll by `px` on CHROME. */
suspend fun ScrollableState.revealBy(px: Float) {
    animateScrollBy(px, CHROME.spec(FLOAT))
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

/** A glide from 0 to 1 on CHROME, `each` share handed on as it runs: a window carried to its place. */
suspend fun reveal(each: (Float) -> Unit) {
    Animatable(0f).animateTo(1f, CHROME.spec(FLOAT)) { each(value) }
}

/** A size caught on CHROME: a frame refitted to its room. */
@Composable
fun animateReveal(target: androidx.compose.ui.geometry.Size): State<androidx.compose.ui.geometry.Size> =
    androidx.compose.animation.core.animateSizeAsState(target, CHROME.spec(androidx.compose.ui.geometry.Size.VisibilityThreshold), label = "reveal")

/** A share handed over on ARRIVAL: the next picture fading in over the last; the crossfade alone when `reduced`. */
suspend fun Share.handTo(target: Float, reduced: Boolean = false) = fadeTo(target, ARRIVAL, reduced)

/** Whether the system's animations are off where this is composed: motion gives way to plain fades. */
@Composable
@ReadOnlyComposable
fun reducedMotion(): Boolean = LocalMotion.current.reduced

/** This spring, or the move made at once while animations are off. */
fun <T> SpringSpec<T>.unless(reduced: Boolean): FiniteAnimationSpec<T> = if (reduced) snap() else this

/** The curve a timed run follows: eased both ways, slowing in, speeding out, or at an even pace. */
enum class Curve(internal val easing: Easing) { STANDARD(FastOutSlowInEasing), DECELERATE(LinearOutSlowInEasing), ACCELERATE(FastOutLinearInEasing), LINEAR(LinearEasing) }

/** A share run to `target` over `ms` on `curve`; the crossfade alone, at its own pace, when animations are off. */
@Composable
fun paced(target: Float, ms: Int, curve: Curve = Curve.STANDARD): State<Float> = Run(ms, curve.easing).let { runTo(target, it, it) }

/** A share run to `target` over `ms` on `curve`; the crossfade alone, at its own pace, when `reduced`. */
suspend fun Share.easeTo(target: Float, ms: Int, reduced: Boolean, curve: Curve = Curve.STANDARD) = fadeTo(target, Run(ms, curve.easing), reduced)

/** A share sprung to `target` on CHROME, keeping its speed, `each` told every frame; set at once when `reduced`. */
suspend fun Share.settleOn(target: Float, reduced: Boolean, each: (Float) -> Unit = {}) {
    if (!reduced) return animateTo(target, CHROME.spec(FLOAT)) { each(value) }.let {}
    snapTo(target)
    each(target)
}

/** A share sprung to `target` on its own damping and stiffness (a style's turn, a menu's pop); at once when `reduced`. */
suspend fun Share.springTo(target: Float, damping: Float, stiffness: Float, reduced: Boolean) {
    if (reduced) snapTo(target) else animateTo(target, Physics(damping, stiffness).spec(FLOAT))
}

/** A light dropped to `target` at once and brought back up over `ms`, eased: a roll coming back in reach. */
@Composable
fun healing(target: Float, ms: Int): State<Float> {
    val reduced = LocalMotion.current.reduced
    val share = remember { Animatable(target) }
    LaunchedEffect(target) { if (target < share.value) share.snapTo(target) else share.fadeTo(target, Run(ms, FastOutSlowInEasing), reduced) }
    return share.asState()
}

/** A zoom's spring on its own damping and stiffness, resting within `threshold`: a view coming to rest. */
fun <T> Motion.zoom(damping: Float, stiffness: Float, threshold: T): SpringSpec<T> = Physics(damping, stiffness).spec(threshold)

/** A spring of a style's own damping and stiffness, for a slide built where it plays; its caller drops it when reduced. */
fun <T> Motion.styled(damping: Float, stiffness: Float, threshold: T? = null): SpringSpec<T> = Physics(damping, stiffness).spec(threshold)

/** A timed spec over `ms` on `curve`, for a transition built where it plays; the crossfade alone when `reduced`. */
fun <T> Motion.timed(ms: Int, reduced: Boolean, curve: Curve = Curve.STANDARD): TweenSpec<T> = (if (reduced) CROSSFADE else Run(ms, curve.easing)).spec()
