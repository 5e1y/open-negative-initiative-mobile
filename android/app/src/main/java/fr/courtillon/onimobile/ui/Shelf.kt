package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.ShelfStyle
import fr.courtillon.onimobile.ds.SpineStyle
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.revealBy
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Home's rolls on their shelf (owner, 2026-12-24): each pocket lies with its spine to the eye, `step` under the one before,
 * and the one at the middle stands up on its foot and opens. Only the finger moves it: every place is read off how far
 * `grid` has gone. A window `high` pixels, its first `top` the status bar's, pockets `wide` across, `leads` items before them.
 */
@Stable
internal class Shelf(private val grid: LazyGridState, private val leads: Int, private val count: Int, high: Float, top: Float, wide: Float, density: Density) {
    private val s = ShelfStyle
    private val unit = wide / PocketStyle.wide
    val step = with(density) { s.step.roundToPx() }.toFloat()
    /** A pocket's own room: its tallest over its foot, its spine under it. */
    val above = (PocketShape.tallest - PocketStyle.foot) * unit
    val below = SpineStyle.deep * unit + with(density) { s.touchUnder.toPx() }
    /** The first roll's foot, where every one lies before anything is scrolled. */
    val first = (top + above).roundToInt()
    /** What the list keeps under its last roll, so that one too comes to the middle. */
    val foot = (high - first - step).coerceAtLeast(0f)

    private val eyeFirst = first + with(density) { s.eyeFirst.toPx() }
    private val eye = high * s.eye
    private val rest = eye + with(density) { s.foot.toPx() }
    private val under = with(density) { s.under.toPx() }
    private val over = above - step + SpineStyle.deep * unit + with(density) { s.over.toPx() }
    private val touchOver = with(density) { s.touchOver.toPx() }

    /** How many rolls have gone by, before the first one while what leads them is in sight. */
    private fun gone(): Float {
        val roll = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.index >= leads } ?: return (grid.firstVisibleItemIndex - leads).toFloat()
        return roll.index - leads - roll.offset.y / step
    }

    /** The place in the rolls that is at the middle, between two of them as the finger goes from one to the next. */
    fun at(): Float = gone().coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())

    /** How far roll `i` is from the middle, in rolls. */
    private fun off(i: Int) = i - at()

    /** How far it stands, 0 lying to 1 upright, its fan as open. */
    fun open(i: Int): Float = 1f - eased(abs(off(i)) * s.rises)
    fun stands(i: Int) = at().roundToInt() == i
    fun near(i: Int) = abs(off(i)) < s.near

    /** Where its foot is down the window with `p` rolls gone by. */
    fun foot(i: Int, p: Float): Float {
        val d = i - p
        return lerp(first.toFloat(), rest, p.coerceIn(0f, 1f)) + d * step + if (d > 0) under * eased(d) else -over * eased(-d)
    }

    /** What the list has not moved it by itself. */
    private fun shift(i: Int): Float = foot(i, at()) - first - i * step + at() * step

    fun tilt(i: Int): Tilt {
        val p = at()
        val eye = lerp(eyeFirst, eye, p.coerceIn(0f, 1f))
        return Tilt(lerp(SpineStyle.lies, SpineStyle.stands, open(i)), 0f, (foot(i, p) - eye) / unit, SpineStyle.deep)
    }

    /** What of it a finger touches, over its foot and under it. */
    private fun reach(i: Int): Pair<Float, Float> = open(i).let { lerp(touchOver, above, it) to lerp(below, PocketStyle.foot * unit, it) }

    /** Roll `i` brought to the middle. */
    suspend fun bring(i: Int, reduced: Boolean) = grid.revealBy((i - gone()) * step, reduced)

    /** Roll `i`'s own room, drawn about its foot where the shelf has it. */
    fun Modifier.stood(i: Int) = layout { measurable, c ->
        val p = measurable.measure(Constraints.fixed(c.maxWidth, (above + below).roundToInt()))
        // Each lies over those further from the middle: what goes back from a spine goes behind the next one toward the eye.
        layout(c.maxWidth, step.roundToInt()) { p.place(0, (shift(i) - above).roundToInt(), -abs(off(i))) }
    }

    /** What a finger touches of it, in that room. */
    fun Modifier.touched(i: Int) = layout { measurable, c ->
        val (up, down) = reach(i)
        val p = measurable.measure(Constraints.fixed(c.maxWidth, (up + down).roundToInt()))
        layout(c.maxWidth, c.maxHeight) { p.place(0, (above - up).roundToInt()) }
    }

    /** Its pocket's own box, its foot on the shelf, in what is touched. */
    fun Modifier.footed(i: Int) = layout { measurable, c ->
        val p = measurable.measure(Constraints.fixedWidth(c.maxWidth))
        layout(c.maxWidth, c.maxHeight) { p.place(0, (reach(i).first + PocketStyle.foot * unit - p.height).roundToInt()) }
    }

    /** Let go, it ends with a roll at the middle, the one the finger was going to. */
    val snaps = object : SnapLayoutInfoProvider {
        override fun calculateApproachOffset(velocity: Float, decayOffset: Float): Float = (abs(decayOffset) - step).coerceAtLeast(0f) * decayOffset.sign

        override fun calculateSnapOffset(velocity: Float): Float {
            val p = gone()
            // What leads the rolls is read at rest wherever it lies.
            if (p <= 0f) return 0f
            val to = if (velocity > 0f) ceil(p) else if (velocity < 0f) floor(p) else p.roundToInt().toFloat()
            return (to.coerceIn(0f, (count - 1).toFloat()) - p) * step
        }
    }
}

@Composable
internal fun rememberSettling(shelf: Shelf): TargetedFlingBehavior = rememberSnapFlingBehavior(remember(shelf) { shelf.snaps })
