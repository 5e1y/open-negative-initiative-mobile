package fr.courtillon.onimobile.ds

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
 * The hand's closed vocabulary, the only haptics ONI speaks: a detent crossed, a block entered, a hard limit, a value
 * caught at rest, a settling, something raised by a long press, a commit, an impossible act.
 */
enum class Word { TICK, CHAPTER, EDGE, REST, LAND, HOLD, COMMIT, REFUSE }

/** What makes a word felt: `scale` is its strength, 1 its recipe as written, a tick's the TICK primitive's amplitude. */
fun interface Actuator {
    fun pulse(word: Word, scale: Float)
}

/**
 * When words are spoken, alike on every screen: `gapMs` between two, a later one dropped, a chapter passing through.
 * Pure Kotlin: `clock` reads milliseconds, `post` runs a block that many milliseconds on.
 */
class Grammar(private val actuator: Actuator, private val clock: () -> Long, private val post: (Long, () -> Unit) -> Unit) {
    private var last = Long.MIN_VALUE / 2
    private var wrote = Long.MIN_VALUE / 2

    fun now(): Long = clock()

    /** `word` at `scale`, unless the gap since the last one drops it; whether it was spoken. */
    fun play(word: Word, scale: Float = if (word == Word.TICK) DS.HapticStyle.tick else 1f): Boolean {
        val t = clock()
        if (word != Word.CHAPTER && t - last < DS.HapticStyle.gapMs) return false
        last = t
        actuator.pulse(word, scale)
        return true
    }

    fun tick(scale: Float = DS.HapticStyle.tick) = play(Word.TICK, scale)
    fun chapter() = play(Word.CHAPTER)
    fun edge() = play(Word.EDGE)
    fun rest() = play(Word.REST)
    fun hold() = play(Word.HOLD)
    fun commit() = play(Word.COMMIT)
    fun refuse() = play(Word.REFUSE)

    /** A settling: the carousel's lens catching its row. */
    fun land() = play(Word.LAND)

    /** A sheet a hand let go come to rest: a settling as light as a tick. */
    fun settled() = play(Word.LAND, DS.HapticStyle.tick)

    /** A file written: one tick for every file a burst writes within `mergeMs`. */
    fun written() {
        val t = clock()
        if (t - wrote < DS.HapticStyle.mergeMs) return
        wrote = t
        tick()
    }

    /** A long work done (a roll ready, an export written): a commit, then a tick `signatureLagMs` on. */
    fun signature() {
        commit()
        post(DS.HapticStyle.signatureLagMs) { tick() }
    }
}

/**
 * The carousel's rows: each crossing ticks, loud while slow and softer as the column runs, every other row past `skip`
 * rows a second; a crossing into a new block is a chapter in its tick's place, one onto either end an edge.
 */
class Detent(private val grammar: Grammar) {
    private var chapter = false
    private var end = false
    private var idle = false

    /** Whether the next crossing enters another block. */
    fun block(changed: Boolean) {
        chapter = changed
    }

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
        val (atEnd, entered) = end to chapter
        val soft = idle
        end = false
        chapter = false
        idle = false
        if (atEnd) return grammar.edge()
        if (entered) {
            grammar.chapter()
            return false
        }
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
        if (Settings.System.getInt(view.context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return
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
        val low = VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        return when (word) {
            Word.TICK -> listOf(Step(tick, scale))
            Word.CHAPTER -> listOf(Step(tick, st.chapter * scale), Step(tick, st.chapterEcho * scale, st.chapterLagMs))
            Word.EDGE -> when {
                late && supports(motor, thud) -> listOf(Step(thud, st.edge * scale))
                supports(motor, click) -> listOf(Step(click, st.edgeClick * scale))
                else -> null
            }
            Word.REST -> listOf(Step(click, st.rest * scale))
            Word.LAND -> if (late) listOf(Step(click, st.land * scale), Step(low, st.landEcho * scale, st.landLagMs)) else null
            Word.HOLD -> null
            Word.COMMIT -> listOf(Step(click, st.commit * scale))
            Word.REFUSE -> listOf(Step(tick, st.refuse * scale), Step(tick, st.refuse * scale, st.refuseLagMs))
        }
    }

    private fun fallback(word: Word): Int = when (word) {
        Word.TICK -> HapticFeedbackConstants.CLOCK_TICK
        Word.CHAPTER, Word.REST -> HapticFeedbackConstants.CONTEXT_CLICK
        Word.EDGE -> HapticFeedbackConstants.VIRTUAL_KEY
        Word.LAND, Word.COMMIT -> HapticFeedbackConstants.CONFIRM
        Word.HOLD -> HapticFeedbackConstants.LONG_PRESS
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
