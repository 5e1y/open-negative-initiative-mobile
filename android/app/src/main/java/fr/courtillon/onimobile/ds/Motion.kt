package fr.courtillon.onimobile.ds

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.withContext
import kotlin.math.PI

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

// A release, a chosen pill, a switch's knob; the view and what is caught on a place, critically.
private val POP = Physics.of(Tokens.Motion.liftResponse, Tokens.Motion.liftDamping)
private val REVEAL = Physics.of(Tokens.Motion.revealResponse, Tokens.Motion.revealDamping)

private val FADE_IN = Run(DS.Motion.fadeInMs, LinearOutSlowInEasing)
private val FADE_OUT = Run(DS.Motion.fadeOutMs, FastOutLinearInEasing)
private val SWEEP = Run(DS.Motion.sweepMs.toInt(), LinearEasing)
// Every opacity's run while the system's animations are off.
private val CROSSFADE = Run(DS.Motion.fadeOutMs, LinearEasing)

/** Where a spring of a share may stop. */
private const val FLOAT = 0.001f

/**
 * The app's motion clock. Springs ride the system's animator scale, so they cut at once when animations are off; only
 * what the finger drives and the opacity crossfade run on [Driven], at their own pace.
 */
object Motion {
    /** A clock at its own pace whatever the system's scale. */
    val Driven: MotionDurationScale = object : MotionDurationScale {
        override val scaleFactor = 1f
    }

    private val off = mutableStateOf(false)
    private var watched = false

    /** Whether the system's animations are off (Remove animations sets the animator scale to 0), read as state. */
    fun reduced(): Boolean = off.value

    /** Follows the animator scale the platform's springs follow, for the life of the process. */
    fun watch(context: Context) {
        if (watched) return
        watched = true
        val resolver = context.applicationContext.contentResolver
        val scale = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val read = { off.value = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        resolver.registerContentObserver(scale, false, object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = read()
        })
        read()
    }
}

/** An opacity run to `target`, at the system's pace; the crossfade alone, at its own pace, when animations are off. */
private suspend fun Animatable<Float, AnimationVector1D>.fadeTo(target: Float, run: Run) {
    if (value == target && !isRunning) return
    if (Motion.reduced()) withContext(Motion.Driven) { animateTo(target, CROSSFADE.spec()) } else animateTo(target, run.spec())
}

/** A share run to `target` on `rise` going up and `fall` going down. */
@Composable
private fun runTo(target: Float, rise: Run, fall: Run): State<Float> {
    val share = remember { Animatable(target) }
    LaunchedEffect(target) { share.fadeTo(target, if (target >= share.value) rise else fall) }
    return share.asState()
}

/** An opacity shown or not: FADE_IN as it comes, FADE_OUT as it goes. */
@Composable
fun fade(shown: Boolean): State<Float> = runTo(if (shown) 1f else 0f, FADE_IN, FADE_OUT)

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

/** A list moved `px` along, critically on REVEAL: the strip gliding its open frame into the gate; at once if stilled. */
suspend fun LazyListState.glideTo(px: Float) {
    if (Motion.reduced()) {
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
