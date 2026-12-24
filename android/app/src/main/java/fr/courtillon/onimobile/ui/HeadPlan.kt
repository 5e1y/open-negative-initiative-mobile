package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.HeadStyle
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.SpineStyle
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.WindowClass
import fr.courtillon.onimobile.ds.eased
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * Where an open roll's grid and the pocket at its head stand, in pixels, for a grid scrolled up by `s`: `s` is the one
 * thing that moves either, so nothing of it plays by itself. `shut`, the pocket is in the bar whatever the room.
 */
@Immutable
internal class HeadPlan(
    val window: Size,
    /** What the system's bars take over it and under it. */
    val top: Float,
    foot: Float,
    private val density: Density,
    /** Home's own pocket's width. */
    home: Float,
    private val shape: PocketShape,
    val count: Int,
    shut: Boolean = false,
) {
    private val h = HeadStyle
    val columns = gridColumns(window.width, density)
    private val gap = with(density) { DS.GridStyle.gap.roundToPx() }
    /** A tile's side and the way from one row to the next, as the grid lays them. */
    val cell = ceil((window.width - gap * (columns - 1)) / columns)
    val pitch = cell + gap
    private val rows = (count + columns - 1) / columns

    /** The pocket's width as Home has it, which is its spine's in the bar. */
    val wide = home.roundToInt()
    private val unit = wide / PocketStyle.wide
    private val line = with(density) { h.line.toPx() }
    /** Whether the bar is one line, Back's, the spine lying on it: on the phone's side. */
    val side = window.width > window.height && window.width >= with(density) { WindowClass.medium.toPx() }
    private val lying = if (side) min(1f, with(density) { h.sideMost.toPx() } / wide) else 1f
    private val spine = SpineStyle.deep * unit * lying
    val bar = round(top + line + if (side) 0f else spine + with(density) { h.barAir.toPx() })

    private val lip = top + line + with(density) { max(h.air.toPx(), shape.flap * unit * h.rest + h.flapAir.toPx()) }
    private val rest = Offset(round(window.width / 2), round(lip + shape.front * unit * h.rest))
    private val corner = if (side) Offset(round(window.width - with(density) { h.keysRoom.toPx() } - wide * lying / 2), round(top + (line - spine) / 2)) else Offset(rest.x, round(top + line))
    private val eye = with(density) { h.eye.toPx() to h.eyeLying.toPx() }
    private val open = round(rest.y + with(density) { h.foot.toPx() })
    /** Whether the pocket never leaves the bar: too little would be left of the photos under it. */
    val flat = shut || window.width > window.height || window.height - open < cell * h.rowsLeast
    /** Where the grid's first row lies at rest, and how far it goes up before it meets the bar. */
    val tall = if (flat) bar else open
    val travel = tall - bar
    /** The air under the last row: at least so much that the pocket can always go up into the bar. */
    val under = max(foot, window.height - bar - (rows * pitch - gap)).coerceAtLeast(0f)
    private val most = (tall + rows * pitch - gap + under - window.height).coerceAtLeast(0f)

    /** How far the pocket has gone into the bar, 0 to 1. */
    fun share(s: Float): Float = if (flat) 1f else (s / travel).coerceIn(0f, 1f)

    /** The pocket for one made `wide` across: its foot goes up with the photos under it, never over them, as it lies down, first of all: standing, it would go up behind the keys. */
    fun pose(s: Float): PocketPose {
        val p = share(s)
        val k = eased(p)
        val scale = lerp(h.rest, lying, k)
        return PocketPose(
            Offset(lerp(rest.x, corner.x, k), lerp(rest.y, corner.y, p)), scale,
            Tilt(lerp(SpineStyle.stands, SpineStyle.lies, eased(p, 0f, h.lies)), 0f, lerp(eye.first, eye.second, k) / (unit * scale), SpineStyle.deep),
        )
    }

    /** What of it a finger touches: its front and its raised flap, its spine once it lies. */
    fun touched(s: Float): Rect {
        val pose = pose(s)
        val u = unit * pose.scale
        val k = pose.tilt.lies
        val half = PocketStyle.across * u / 2
        val deep = SpineStyle.deep * u
        val slack = (with(density) { DS.Touch.target.toPx() } - deep).coerceAtLeast(0f) / 2
        return Rect(pose.foot.x - half, pose.foot.y - lerp((shape.front + shape.flap) * u, slack, k), pose.foot.x + half, pose.foot.y + (deep + slack) * k)
    }

    fun top(k: Int, s: Float): Float = tall + k / columns * pitch - s

    /** Whether tile `k` is seen whole, clear of the head. */
    fun sees(k: Int, s: Float): Boolean = top(k, s).let { it >= tall - min(s, travel) - 0.5f && it + cell <= window.height }

    /** How far the grid is scrolled to show tile `k`: not at all if it is in sight at rest, else at the middle under the bar. */
    fun start(k: Int): Float = when {
        k < 0 || sees(k, 0f) -> 0f
        else -> (top(k, 0f) - (bar + (window.height - bar - cell) / 2)).coerceIn(min(travel, most), most)
    }

    /** The grid's own words for `s`: its first tile, and how far that one has gone up. */
    fun first(s: Float): Pair<Int, Int> = (s / pitch).toInt().let { row -> row * columns to (s - row * pitch).roundToInt() }
}

/** How many tiles lie across a grid `wide` pixels. */
internal fun gridColumns(wide: Float, density: Density): Int = max(DS.GridStyle.columnsLeast, (wide / with(density) { DS.GridStyle.cellMost.toPx() }).toInt())
