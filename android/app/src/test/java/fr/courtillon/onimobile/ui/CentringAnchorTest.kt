package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.CentrePosition
import fr.courtillon.onimobile.ds.bodyMiddle
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where the effects rest: the row's items by their middle as before, the column's by their ring's centre. */
class CentringAnchorTest {
    /** The position the row rested an item at before anchors (round 14), bit for bit. */
    private fun before(layout: Int, item: Int, padding: Int, lead: Int): Int = layout / 2 - padding - lead - (item - lead) / 2

    @Test
    fun theDefaultAnchorRestsAsBefore() {
        for (layout in listOf(411, 1080, 1081)) for (item in listOf(1, 75, 128, 263)) for (lead in listOf(0, 7, 84)) for (pad in listOf(0, 33)) {
            val at = CentrePosition({ { lead } }).position(layout, item + lead, pad, pad, 3, 9)
            assertEquals(before(layout, item + lead, pad, lead), at)
            assertEquals(item / 2, bodyMiddle(3, item))
        }
    }

    @Test
    fun aStandingItemRestsItsRingCentreOnTheMiddle() {
        // 380 tall, density 2: a 92 tall item after a 28 gap, its ring centre 4 + 44 / 2 below its body's top.
        val density = 2
        val viewport = 380 * density
        val lead = 28 * density
        val ring = (4 + 44 / 2) * density
        val item = 92 * density + lead
        val pad = viewport / 2 - ring
        val offset = CentrePosition({ { lead } }, { { _, _ -> ring } }).position(viewport, item, pad, pad, 2, 9)
        assertEquals(viewport / 2, pad + offset + lead + ring)
        assertEquals(0f, pastMiddle(pad + offset, item, lead.toFloat(), viewport, ring.toFloat()), 0f)
    }
}
