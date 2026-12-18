package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A choice's cells and its scroll, in whole pixels, and the neutral grey of a switch on. */
class ChoiceRowTest {
    @Test
    fun namesThatFitShareWhatIsLeftEquallyAndFillTheRoom() {
        val cells = choiceCells(listOf(100, 60, 140), 420)
        assertEquals(listOf(140, 100, 180), cells)
        // The odd pixels go to the first cells, so the row is the room's width to the pixel.
        val odd = choiceCells(listOf(100, 60, 140), 422)
        assertEquals(listOf(141, 101, 180), odd)
        assertEquals(422, odd.sum())
    }

    @Test
    fun namesThatDoNotFitKeepTheirWidthsAndScroll() {
        val natural = listOf(200, 180, 220)
        assertEquals(natural, choiceCells(natural, 420))
        assertEquals(natural, choiceCells(natural, 600))
        assertEquals(emptyList<Int>(), choiceCells(emptyList(), 420))
    }

    @Test
    fun theChosenCellIsBroughtWholeIntoViewWithItsAir() {
        // Cells of 200 in a room of 420, 1000 in all, 16 of air.
        // In view already: the row stays where it is.
        assertEquals(100, choiceScroll(200, 200, 420, 1000, 16, 100))
        // Past the right edge: scrolled just far enough to show its end and its air.
        assertEquals(396, choiceScroll(600, 200, 420, 1000, 16, 0))
        // Past the left edge: its start and its air.
        assertEquals(184, choiceScroll(200, 200, 420, 1000, 16, 500))
        // The ends hold: the first and last cells never scroll past the row.
        assertEquals(0, choiceScroll(0, 200, 420, 1000, 16, 300))
        assertEquals(580, choiceScroll(800, 200, 420, 1000, 16, 0))
        // A row that fits never scrolls, and a cell wider than the room shows from its start.
        assertEquals(0, choiceScroll(100, 100, 420, 300, 16, 0))
        assertEquals(184, choiceScroll(200, 500, 420, 1000, 16, 0))
    }

    @Test
    fun aSwitchOnIsANeutralGreyToldFromItsSlotAndItsThumb() {
        val on = DS.SwitchStyle.onTrack.toArgb()
        val (r, g, b) = Triple(on shr 16 and 0xFF, on shr 8 and 0xFF, on and 0xFF)
        assertTrue("a switch on holds a hue", r == g && g == b)
        val floor = DS.HollowStyle.slot.floor.toArgb() and 0xFF
        val thumb = DS.SwitchStyle.onThumb.toArgb() and 0xFF
        assertTrue("a switch on is told from its slot and from its thumb", r - floor >= 0x30 && kotlin.math.abs(r - thumb) >= 0x60)
    }
}
