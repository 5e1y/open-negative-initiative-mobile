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
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.eased
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

/** A photo gone up into the pocket: its place `k` in the grid, its slot in the fan from the front, how far it has come up. */
@Immutable
internal data class Risen(val k: Int, val slot: Float, val share: Float)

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

    val bar = top + round(with(density) { h.bar.toPx() })
    val line = with(density) { h.line.toPx() }
    /** The pocket's width at rest and in the bar. */
    val wide = (home * h.rest).roundToInt()
    private val over = max(shape.flap, PocketStyle.out - shape.sunk)
    val small = with(density) { min(h.small.toPx(), h.smallTall.toPx() * PocketStyle.wide / (shape.front + over)) }.roundToInt()

    private val unit = wide / PocketStyle.wide
    private val lip = top + line + with(density) { max(h.air.toPx(), shape.flap * unit + h.flapAir.toPx()) }
    private val rest = PocketPose(Offset(round(window.width / 2), round(lip + shape.front * unit)), 1f, Tilt())
    private val corner = PocketPose(
        with(density) { Offset(round(window.width - h.smallEnd.toPx() - small / 2f), round(bar - h.smallFoot.toPx())) }, small / wide.toFloat(), Tilt(),
    )
    private val open = round(rest.foot.y + with(density) { h.foot.toPx() })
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

    /** The pocket for one made `wide` across: its foot goes up with the photos under it, never over them. */
    fun pose(s: Float): PocketPose {
        val p = share(s)
        val k = eased(p)
        return PocketPose(Offset(lerp(rest.foot.x, corner.foot.x, k), lerp(rest.foot.y, corner.foot.y, p)), lerp(1f, corner.scale, k), rest.tilt)
    }

    /** What of it a finger touches, its raised flap with it. */
    fun touched(s: Float): Rect {
        val pose = pose(s)
        val u = unit * pose.scale
        val half = max(PocketStyle.across * u, with(density) { DS.Touch.target.toPx() }) / 2
        return Rect(pose.foot.x - half, pose.foot.y - (shape.front + shape.flap) * u, pose.foot.x + half, pose.foot.y)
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

    /**
     * The photos up in the pocket, back to front, five at most: one goes in as its tile has gone under the bar, a row's one
     * after the other, and what is seen in it moves with the finger alone.
     */
    fun risen(s: Float): List<Risen> {
        fun share(k: Int) = eased(((bar - top(k, s)) / cell - h.hides - (k % columns) / columns.toFloat()) / h.rises)
        var k = min(count, ((s / pitch).toInt() + 1) * columns) - 1
        var age = 0f
        val up = ArrayList<Risen>()
        // Newest first: each lies behind those come after it.
        while (k >= 0 && age < PocketStyle.prints) {
            val e = share(k)
            if (e > 0f) up += Risen(k, age, e)
            age += e
            k--
        }
        val all = min(PocketStyle.prints.toFloat(), max(1f, age))
        val aside = (PocketStyle.prints - all) / 2
        return up.asReversed().map { it.copy(slot = it.slot + aside) }
    }
}

/** How many tiles lie across a grid `wide` pixels. */
internal fun gridColumns(wide: Float, density: Density): Int = max(DS.GridStyle.columnsLeast, (wide / with(density) { DS.GridStyle.cellMost.toPx() }).toInt())
