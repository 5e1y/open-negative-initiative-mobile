package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import fr.courtillon.onimobile.ds.GatherStyle
import fr.courtillon.onimobile.ds.Pace
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.Shown
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.TripStyle
import fr.courtillon.onimobile.ds.airborne
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.flown
import fr.courtillon.onimobile.ds.knocked
import fr.courtillon.onimobile.ds.sprung
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/** A photo on its way in since `at`, from `cell` in the window. */
private class Going(val photo: Int, val picture: Picture, val cell: Rect, val at: Float)

/**
 * Photos put away in their pocket, a frame at a time and free of the screen around it: each leaves its place when `take`
 * says, flies over the pocket's edge and drops straight in; `shut` then brings the pocket to the middle and closes it.
 * `behind` is the photo a windowed pocket shows.
 */
internal class Gathering(
    private val cast: PocketCast,
    private val window: Size,
    val density: Float,
    /** Where the open pocket's foot stands while it waits: moved at will by the screen that holds it. */
    var foot: Offset,
    private val behind: Shown?,
    private val reduced: Boolean,
    /** Where its foot stands once shut: the middle of the screen when none is given. */
    private val rest: Offset? = null,
) {
    private val s = GatherStyle
    private val flight = TripStyle.fly + TripStyle.slide
    private val scale = minOf(s.scale, s.tall * window.height / cast.tall)
    private val shutScale = minOf(s.shutScale, s.shutTall * window.height / cast.tall)
    private val flapped = cast.art.look.shape.flap > 0f
    private var t = 0f
    private val going = ArrayList<Going>()
    private val gone = LinkedHashSet<Int>()
    /** The last prints in, still dropping or lying at the front of the pocket. */
    private val inside = ArrayDeque<Going>()
    private var last = Float.NEGATIVE_INFINITY
    private var shutAt: Float? = null

    /** How many photos are in the pocket, those in the air left out. */
    val stowed: Int get() = gone.size
    /** Whether photo `i` has left its place. */
    fun taken(i: Int): Boolean = i in gone || going.any { it.photo == i }
    /** How high over its foot the open pocket stands, in pixels. */
    val stands: Float get() = cast.tall * scale
    /** How far it has shut, 0 to 1: what is left around it goes as it does. */
    val closing: Float get() = shutAt?.let { if (reduced) 1f else eased(t - it, 0f, s.shutsFrom) } ?: 0f
    /** Whether the last print in still drops, or its knock dies out. */
    val settling: Boolean get() = inside.firstOrNull()?.let { t - it.at - TripStyle.fly < 1f } == true
    /** Whether photos are in the air. */
    val flying: Boolean get() = going.isNotEmpty()
    /** The pocket shut and at rest. */
    var done = false
        private set

    /** Whether the next of `n` photos may leave now, for a run whose work is already done to last `Pace.exporting`. */
    fun turn(n: Int): Boolean = t >= last + Pace.turn(n, Pace.exporting - flight - s.shuts(flapped), s.turnMost)

    /** Photo `i` leaves `cell` (window) for the pocket now, as `picture`; `bare`, a sheet kept whole, with no print's border. */
    fun take(i: Int, picture: ImageBitmap, cell: Rect, bare: Boolean = false) {
        if (taken(i)) return
        last = t
        if (reduced) gone += i else going += Going(i, Picture(picture, bare), cell, t)
    }

    /** Every photo asked is in or on its way: once the last is in, the pocket shuts. */
    fun shut() {
        if (shutAt == null) shutAt = max(t, last + if (reduced) 0f else flight)
    }

    /** Open again and empty, for another run. */
    fun open() {
        shutAt = null
        done = false
        gone.clear()
        going.clear()
        inside.clear()
    }

    fun step(dt: Float) {
        t += dt.coerceAtMost(LATE)
        going.removeAll { g ->
            (t - g.at >= TripStyle.fly).also {
                if (it) {
                    gone += g.photo
                    inside.addFirst(g)
                    while (inside.size > KEPT) inside.removeLast()
                }
            }
        }
        shutAt?.let { if (t - it >= s.shuts(flapped)) done = true }
    }

    /** Where the pocket stands now. */
    fun pose(): PocketPose {
        val waits = PocketPose(foot, scale, Tilt())
        val x = shutAt?.let { t - it } ?: 0f
        val middle = PocketPose(rest ?: Offset(window.width / 2, window.height * s.atHeight + cast.front * shutScale / 2), shutScale, Tilt())
        if (reduced) return if (shutAt != null) middle else waits
        val led = waits.toward(middle, sprung(x - s.comesFrom, s.comesSwings, s.comesDamping))
        val dips = (going + inside).sumOf { knocked(t - it.at - TripStyle.fly).toDouble() }.toFloat() + s.shutKnock * knocked(x - closedAt())
        val turn = s.turns * sin(PI * ((x - s.comesFrom) / s.turnsBy).coerceIn(0f, 1f)).toFloat()
        return led.copy(foot = led.foot + Offset(0f, dips * TripStyle.knock.value * density), tilt = led.tilt.copy(turn = turn))
    }

    private fun closedAt() = s.shuts(flapped) - s.rests

    /** The pocket and the photos in the air, in the window's own pixels. */
    fun DrawScope.draw() = cast.run {
        val pose = pose()
        val x = shutAt?.let { t - it } ?: 0f
        val closed = if (reduced) if (x > 0f) 1f else 0f else ((x - s.shutsFrom) / (closedAt() - s.shutsFrom)).coerceIn(0f, 1f)
        val stand = stand(pose.tilt, s.mouth, closed)
        standing(pose) {
            stand.run { behind(behind.takeIf { gone.isNotEmpty() }) }
            for (k in inside.indices.reversed()) print(inside[k].picture, stand, slot(k), PocketStyle.prints, s.fan, dropped(t - inside[k].at - TripStyle.fly, climb(stand, slot(k), PocketStyle.prints, s.fan)))
            stand.run { front() }
        }
        for (g in going) {
            val (from, climb) = clear(stand, pose, slot(0), PocketStyle.prints, s.fan, g.picture)
            val side = (g.cell.center.x / window.width * 2 - 1f).coerceIn(-1f, 1f)
            val w = 1f - (t - g.at) / TripStyle.fly
            airborne(g.picture, flown(from, climb, g.cell, side, w, unit, TripStyle.leaves.value * density, TripStyle.lands.value * density), unit)
        }
    }

    private fun slot(k: Int) = (k + 1f).coerceAtMost(PocketStyle.prints - 1f)

    /** A print `since` seconds over the edge, `climb` over its slot: down at the speed it came in at, slowing until it lies out of sight. */
    private fun dropped(since: Float, climb: Float): Float {
        val way = 1f + s.falls / climb
        val x = (since / (TripStyle.slide * way)).coerceIn(0f, 1f)
        return 1f - way * (1f - (1f - x) * (1f - x))
    }

    private companion object {
        const val LATE = 0.05f
        /** The prints drawn in the pocket: those under them never show. */
        const val KEPT = 5
    }
}
