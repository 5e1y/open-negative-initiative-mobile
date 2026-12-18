package fr.courtillon.onimobile.ds

import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs

/**
 * The haptic words (direction §5.3): a frame crossing the strip's centre, a choice starting (TICK); a slider at rest (REST);
 * a strip end, a bound, a clamp (EDGE); a commit key let go (COMMIT); a refused tap, light (REFUSE). Nothing on sheets or menus.
 */
enum class Word { TICK, REST, EDGE, COMMIT, REFUSE }

/** What makes a word felt: `scale` is its strength, 1 its recipe as written, a tick's the TICK primitive's amplitude. */
fun interface Actuator {
    fun pulse(word: Word, scale: Float)
}

/**
 * The one entry point, alike on every screen: two words at least `gapMs` apart, the newest winning (a word inside the
 * gap waits for its end and replaces any word already waiting). `clock` reads milliseconds; `post` runs a block later.
 */
class Grammar(private val actuator: Actuator, private val clock: () -> Long, private val post: (Long, () -> Unit) -> Unit) {
    private var last = Long.MIN_VALUE / 2
    private var waiting = 0

    fun now(): Long = clock()

    /** `word` at `scale`, now or at the gap's end; whether it was felt at once. */
    fun play(word: Word, scale: Float = if (word == Word.TICK) DS.HapticStyle.tick else 1f): Boolean {
        val t = clock()
        val wait = last + DS.HapticStyle.gapMs - t
        val mine = ++waiting
        if (wait <= 0) {
            last = t
            actuator.pulse(word, scale)
            return true
        }
        post(wait) {
            if (mine != waiting) return@post
            last = clock()
            actuator.pulse(word, scale)
        }
        return false
    }

    fun tick(scale: Float = DS.HapticStyle.tick) = play(Word.TICK, scale)
    fun rest() = play(Word.REST)
    fun edge() = play(Word.EDGE)
    fun commit() = play(Word.COMMIT)
    fun refuse() = play(Word.REFUSE)

    /** A job done (a roll ready, an export written): a commit, then a tick `doneLagMs` on. */
    fun done() {
        commit()
        post(DS.HapticStyle.doneLagMs) { tick() }
    }
}

/**
 * The carousel's rows: each crossing ticks, loud while slow and softer as the column runs, every other row past `skip`
 * rows a second; a crossing onto either end an edge.
 */
class Detent(private val grammar: Grammar) {
    private var end = false
    private var idle = false


    /** Whether the next crossing arrives on the column's first or last row. */
    fun end(arrives: Boolean) {
        end = arrives
    }

    /** Whether the next crossing lands on a row the photo does not use: its tick is soft, no word of its own. */
    fun idle(lands: Boolean) {
        idle = lands
    }

    /** Row `index` crossed at `ratePerS` rows a second; whether it was the end's edge, and spoken. */
    fun cross(index: Int, ratePerS: Float): Boolean {
        val st = DS.HapticStyle
        val atEnd = end
        val soft = idle
        end = false
        idle = false
        if (atEnd) return grammar.edge()
        if (ratePerS > st.skip && index % 2 != 0) return false
        if (soft) {
            grammar.tick(IdleStyle.tick)
            return false
        }
        val swift = ((ratePerS - st.slow) / (st.fast - st.slow)).coerceIn(0f, 1f)
        grammar.tick(st.loud + (st.soft - st.loud) * swift)
        return false
    }
}

/**
 * A hard limit: the edge spoken as the hand arrives at it, once, however long it presses there; it is felt again only
 * once the hand has gone `rearm` of the span back.
 */
class Bound(private val grammar: Grammar) {
    private var armed = true

    /** `value` against `limit` on a span `span` wide; whether it stands at the limit. */
    fun at(value: Float, limit: Float, span: Float = 1f): Boolean {
        val off = abs(value - limit)
        if (off <= abs(span) * DS.HapticStyle.on) {
            if (armed && grammar.edge()) armed = false
            return true
        }
        if (off >= abs(span) * DS.HapticStyle.rearm) armed = true
        return false
    }

    /** `value` between two limits, against the nearer. */
    fun within(value: Float, lo: Float, hi: Float): Boolean = at(value, if (value - lo <= hi - value) lo else hi, hi - lo)
}

/** A value's rest magnet: the rest spoken as it catches, never while it holds, so a tremor at its edge stays silent. */
class Magnet(private val grammar: Grammar) {
    var caught = false
        private set

    /** Where a hand takes the value, caught or not, unspoken. */
    fun start(caught: Boolean) {
        this.caught = caught
    }

    /** Whether the value lies in the magnet now; whether its rest was spoken. */
    fun near(near: Boolean): Boolean {
        val catches = near && !caught
        caught = near
        return catches && grammar.rest()
    }
}

/** The system's touch feedback setting, read once and kept fresh by an observer off the main thread, never per pulse. */
private object SystemTouch {
    @Volatile private var enabled: Boolean? = null

    fun on(context: Context): Boolean = enabled ?: synchronized(this) {
        enabled ?: run {
            val resolver = context.applicationContext.contentResolver
            val read = { Settings.System.getInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0 }
            // A null handler delivers changes on a binder thread, so the re-read never lands on the UI.
            resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.HAPTIC_FEEDBACK_ENABLED), false, object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) { enabled = read() }
            })
            read().also { enabled = it }
        }
    }
}

/**
 * The words on the phone's motor: each a composition of primitives where the motor has them all, else the View's own
 * constant; silent where the system's touch feedback is off.
 */
class ViewActuator(private val view: View) : Actuator {
    /** The phone's motor, none where it has no vibrator: asked at the first word, never in a preview, its primitives cached. */
    private val motor: Vibrator? by lazy {
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) view.context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") view.context.getSystemService(Vibrator::class.java))?.takeIf { it.hasVibrator() }
    }
    private val supported = HashMap<Int, Boolean>()

    private class Step(val primitive: Int, val scale: Float, val lagMs: Int = 0)

    override fun pulse(word: Word, scale: Float) {
        if (view.isInEditMode || !view.isHapticFeedbackEnabled) return
        if (!SystemTouch.on(view.context)) return
        if (word == Word.REFUSE) {
            // The system's own reject, light; nothing before API 30, which has none.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            return
        }
        val motor = motor
        val steps = motor?.let { recipe(it, word, scale) }
        if (steps == null || motor == null || !steps.all { supports(motor, it.primitive) }) {
            view.performHapticFeedback(fallback(word))
            return
        }
        val composed = VibrationEffect.startComposition()
        for (s in steps) composed.addPrimitive(s.primitive, s.scale.coerceIn(0f, 1f), s.lagMs)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            motor.vibrate(composed.compose(), VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else motor.vibrate(composed.compose())
    }

    private fun supports(motor: Vibrator, primitive: Int): Boolean =
        supported.getOrPut(primitive) { motor.areAllPrimitivesSupported(primitive) }

    /**
     * The word's primitives at `scale` on `motor`; none where the phone's system lacks one, or for a hold, the system's
     * own. An edge falls back from a thud to a click, as the motor has them.
     */
    private fun recipe(motor: Vibrator, word: Word, scale: Float): List<Step>? {
        val st = DS.HapticStyle
        val late = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        val thud = VibrationEffect.Composition.PRIMITIVE_THUD
        return when (word) {
            Word.TICK -> listOf(Step(tick, scale))
            Word.EDGE -> when {
                late && supports(motor, thud) -> listOf(Step(thud, st.edge * scale))
                supports(motor, click) -> listOf(Step(click, st.edgeClick * scale))
                else -> null
            }
            Word.REST -> listOf(Step(click, st.rest * scale))
            Word.COMMIT -> listOf(Step(click, st.commit * scale))
            Word.REFUSE -> null
        }
    }

    private fun fallback(word: Word): Int = when (word) {
        Word.TICK -> HapticFeedbackConstants.CLOCK_TICK
        Word.REST -> HapticFeedbackConstants.CONTEXT_CLICK
        Word.EDGE -> HapticFeedbackConstants.VIRTUAL_KEY
        Word.COMMIT -> HapticFeedbackConstants.CONFIRM
        Word.REFUSE -> HapticFeedbackConstants.REJECT
    }
}

/** The app's one grammar, so one gap holds across every screen; tests and shots provide one that records. */
val LocalHaptics = staticCompositionLocalOf<Grammar> { error("no haptics provided: wrap the root in ProvideHaptics") }

/** The grammar on the root's own View, for everything under it. */
@Composable
fun ProvideHaptics(content: @Composable () -> Unit) {
    val view = LocalView.current
    val grammar = remember(view) { Grammar(ViewActuator(view), SystemClock::uptimeMillis) { ms, block -> view.postDelayed(block, ms) } }
    CompositionLocalProvider(LocalHaptics provides grammar, content = content)
}
