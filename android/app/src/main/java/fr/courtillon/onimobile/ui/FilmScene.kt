package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FilmStepStyle
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.SpineStyle
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.sprung
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import uniffi.oni_mobile_ffi.Film

/** Where Home last laid each unprepared roll's pocket, in the root, and the roll whose pocket Prepare's first step has `taken`. */
@Stable
internal class Perches {
    val at = HashMap<String, Perch>()
    var taken by mutableStateOf<String?>(null)
}

/** A pocket's `place` in the root as Home holds it, and how it is turned there. */
@Immutable
internal class Perch(val place: Rect, val tilt: Tilt)

internal val LocalPerches = staticCompositionLocalOf { Perches() }

/** A film a roll can be laid on: its stock's key, its type, its short name and its whole one. */
@Immutable
internal data class FilmCan(val key: String, val film: Film, val name: String, val whole: String)

/** How far `t` has gone from `from` to `by` later, 0 to 1. */
internal fun span(t: Float, from: Float, by: Float): Float = ((t - from) / by).coerceIn(0f, 1f)

/**
 * A roll just chosen coming into Prepare: its pocket rises empty from under the screen, then each photo falls into it
 * once it is read, the one at the back first. Times are in seconds since it began.
 */
@Stable
internal class Landing(private val n: Int) {
    var t by mutableFloatStateOf(0f)
        private set
    var over by mutableStateOf(false)
        private set
    /** When each print began to fall; set once, read as `t` moves. */
    private val began = FloatArray(n) { Float.POSITIVE_INFINITY }
    private var next = n - 1
    private var last = FilmStepStyle.falls - FilmStepStyle.fallsApart

    /** One frame on, at `now`: the next print let go when it is `ready`, or has kept the others waiting too long. */
    fun step(now: Float, ready: (Int) -> Boolean) {
        val s = FilmStepStyle
        if (next >= 0 && now >= last + s.fallsApart && (ready(next) || now >= last + s.fallsWait)) {
            began[next] = now
            last = now
            next--
        }
        t = now
        if (next < 0 && now >= last + s.fallsFor + s.rests) over = true
    }

    suspend fun run(ready: (Int) -> Boolean, felt: () -> Unit) {
        val start = withFrameNanos { it }
        var landed = false
        while (!over) {
            step((withFrameNanos { it } - start) / 1e9f, ready)
            if (!landed && next < 0 && t >= last + FilmStepStyle.fallsFor) {
                landed = true
                felt()
            }
        }
    }

    /** How much of its way down print `k` has left, 1 while it waits. */
    fun left(k: Int): Float = if (over) 0f else (1f - span(t, began[k], FilmStepStyle.fallsFor)).pow(FilmStepStyle.fallEase)

    /** How far up the pocket has come, a spring's swing past its place included. */
    val risen: Float get() = if (over) 1f else sprung(t - FilmStepStyle.rises, FilmStepStyle.riseSwings, FilmStepStyle.riseDamping)

    /** How open its fan is, spreading as the prints come in. */
    val open: Float
        get() {
            if (over) return 1f
            val s = FilmStepStyle
            val whole = s.fallsApart * (n - 1) + s.fallsFor
            val x = span(t, began.getOrElse(n - 1) { t }, whole)
            return s.shut + (1f - s.shut) * x * x * (3f - 2f * x)
        }

    /** The give of the pocket under the prints that just landed, in units. */
    val knock: Float
        get() {
            if (over) return 0f
            val s = FilmStepStyle
            var sum = 0f
            for (b in began) {
                val since = t - b - s.fallsFor * s.knockFrom
                if (since > 0f) sum += s.knock * exp(-s.knockFades * since) * sin(min(PI.toFloat(), s.knockSwings * since))
            }
            return sum
        }
}

/**
 * The roll's pocket through Prepare's first step: the film it wears, none while its paper is bare, and the one `coming`,
 * whose canister flies to it before its colours spread over the paper. `landing` is how a roll just chosen comes in.
 */
@Stable
internal class FilmScene(worn: FilmCan?, val landing: Landing? = null, val perch: Perch? = null, drawn: Boolean = false) {
    var worn by mutableStateOf(worn)
        private set
    var coming by mutableStateOf<FilmCan?>(null)
        private set
    /** Whether its pocket is made: nothing of it moves before, or it would be missed. */
    var stands by mutableStateOf(false)
    /** Whether the pocket in the coming film's colours is made. */
    var made by mutableStateOf(false)
    /** The canister's way to the pocket, then its colours' over the paper, each 0 to 1. */
    val flies = motionShare(0f)
    val spreads = motionShare(0f)
    /** How far the pocket has come from `perch`, its place on Home. */
    val comes = motionShare(if (perch == null) 1f else 0f)
    /** The pocket's place in the root, each canister's in its drawer, and what the pocket is as it stands. */
    var place by mutableStateOf(Rect.Zero)
    var window = 0f
    var wide by mutableStateOf(DS.Space.none)
    val cans = HashMap<String, Rect>()
    var face: (() -> PocketFace)? = null
    /** How many units its top print climbs to be clear of it. */
    var climb: () -> Float = { 0f }
    private var first = true

    /** How far the pocket lies down over the films' drawers, 0 standing. */
    val lies = motionShare(if (drawn) 1f else 0f)
    /** Where in the root the foot of the pocket lies then: the top of its spine. */
    var bar by mutableFloatStateOf(0f)
    /** Where the canister in the air left from. */
    var from: Rect? = null
        private set

    /** Where in the root its foot stands, `unit` pixels to one of its own. */
    fun foot(unit: Float, shape: PocketShape): Float = place.top + (shape.room + shape.front) * unit

    /** How the pocket is turned, `unit` pixels to one of its own. */
    fun tilt(density: Density, unit: Float): Tilt {
        val s = FilmStepStyle
        val lying = Tilt(SpineStyle.lies, 0f, with(density) { s.eye.toPx() } / unit, SpineStyle.deep)
        val stood = perch?.takeIf { comes.value != 1f }?.let { it.tilt.toward(Tilt(), comes.value.coerceIn(0f, 1f)) } ?: Tilt()
        val k = eased(lies.value, 0f, s.lies)
        return if (k == 0f) stood else stood.toward(lying, k)
    }

    /** Whatever is on its way there at once. */
    fun settle() {
        coming?.let { worn = it }
        coming = null
        made = false
    }

    /** `can` worn at once. */
    fun dress(can: FilmCan?) {
        settle()
        worn = can
        first = false
    }

    /** `can` put on, its canister flying from its drawer, or from under the screen; the film offered first waits for the pocket to be in place. */
    suspend fun wear(can: FilmCan?, still: Boolean, felt: () -> Unit) {
        settle()
        val offered = first
        first = false
        if (can == worn) return
        if (still || can == null) return dress(can)
        snapshotFlow { stands }.first { it }
        if (offered) landing?.let { l -> snapshotFlow { l.over || l.t >= FilmStepStyle.filmComes }.first { it } }
            ?: delay((FilmStepStyle.offered * 1000).toLong())
        // Dressed at once meanwhile, as the key was pressed: nothing is left to fly.
        if (can == worn) return
        from = cans[can.key]
        flies.snapTo(0f)
        spreads.snapTo(0f)
        coming = can
        flies.easeTo(1f, FilmStepStyle.fliesMs, reduced = false)
        if (!offered) felt()
        snapshotFlow { made }.first { it }
        spreads.easeTo(1f, if (lies.value > 0.5f) FilmStepStyle.dyesMs else FilmStepStyle.spreadsMs, reduced = false, Curve.DECELERATE)
        settle()
    }

    /** The pocket's place with all of it under the screen's foot. */
    val under: Rect get() = place.translate(0f, max(0f, window - place.top))
}
