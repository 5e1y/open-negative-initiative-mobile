package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The row opens the item under its fixed ring: scrolling to item n opens n. */
class ToolsCentreTest {
    /** Ten items 80 wide, a section's 28 of air before the fifth, the ends padded to the middle of a 400 row. */
    private val sizes = List(10) { if (it == 4) 108 else 80 }
    private val gaps = List(10) { if (it == 4) 28f else 0f }
    private val viewport = 400
    private val lead = (viewport - 80) / 2

    /** The items laid with the row scrolled by `scroll` px. */
    private fun laid(scroll: Int): List<Triple<Int, Int, Int>> {
        var x = lead - scroll
        return sizes.mapIndexed { i, w -> Triple(i, x, w).also { x += w } }
    }

    /** The scroll that rests item `n`'s body under the ring. */
    private fun scrollTo(n: Int): Int {
        val start = lead + sizes.take(n).sum()
        return (start + gaps[n] + (sizes[n] - gaps[n]) / 2f - viewport / 2f).toInt()
    }

    @Test
    fun scrollingToItemNOpensN() {
        for (n in sizes.indices) assertEquals(n, centredOf(laid(scrollTo(n)), gaps::get, viewport))
    }

    @Test
    fun theSectionsGapBelongsToNeither() {
        // Just short of the fifth item's body, past half of the gap: still the fourth.
        val between = scrollTo(3) + 40 + 10
        assertEquals(3, centredOf(laid(between), gaps::get, viewport))
        assertEquals(4, centredOf(laid(scrollTo(4) - 30), gaps::get, viewport))
    }

    @Test
    fun nothingLaidOpensNothing() {
        assertNull(centredOf(emptyList(), gaps::get, viewport))
    }
}
