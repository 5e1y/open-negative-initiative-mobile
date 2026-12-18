package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.OnItsSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home's right pane on a phone on its side, at one pixel a dp: the band and the columns the room leaves. */
class HomeFitTest {
    /** Two thirds of a 914 dp screen less its margins; the heading, the grid's gap, the least card. */
    private val width = 571f
    private val header = 28f
    private val gap = 16f
    private val cardMin = 128f

    /** A card's height in a pane `wide`: its 3:2 cover over two lines of words. */
    private fun row(wide: Float = width) = { columns: Int -> (wide - (columns - 1) * gap) / columns / 1.5f + 44f }

    /** The room a window `high` leaves between the pane's margins. */
    private fun room(high: Float) = high - 48f

    private fun fit(high: Float, others: Int = 2, wide: Float = width) = homeFit(wide, room(high), header, gap, cardMin, others, row(wide))

    @Test
    fun aPhoneOnItsSideShowsTheFirstRowWhole() {
        val fit = fit(411f)
        assertEquals(4, fit.columns)
        assertTrue(fit.whole)
        assertTrue(fit.ratio in OnItsSide.heroWideMin..OnItsSide.heroWideMax)
        // The band, the heading and the row with their two gaps fill the room to its foot.
        assertEquals(room(411f), width / fit.ratio + header + row()(4) + 2 * gap, 0.01f)
        // Twin: three columns' taller cards would leave a band past the shallowest, so the fourth column is what fits.
        assertTrue(width / (room(411f) - header - row()(3) - 2 * gap) > OnItsSide.heroWideMax)
    }

    @Test
    fun aLowWindowKeepsTheShallowestBandAndCutsTheRow() {
        val fit = fit(360f)
        assertEquals(4, fit.columns)
        assertEquals(OnItsSide.heroWideMax, fit.ratio, 0f)
        assertFalse(fit.whole)
        // Twin: the same pane a little higher holds the row again.
        assertTrue(fit(411f).whole)
    }

    @Test
    fun aHighWindowKeepsThreeColumnsUnderADeepBand() {
        val fit = fit(560f)
        assertEquals(3, fit.columns)
        assertEquals(OnItsSide.heroWideMin, fit.ratio, 0f)
        assertTrue(fit.whole)
    }

    @Test
    fun aNarrowPaneNeverTakesAColumnOfUnreadableCovers() {
        // Four columns of a 500 px pane are 113 px cards, under the least: the pane stays at three.
        val fit = fit(360f, wide = 500f)
        assertEquals(3, fit.columns)
        assertFalse(fit.whole)
        // Twin: the wider pane's fourth column is taken at the same height.
        assertNotEquals(3, fit(360f).columns)
    }

    @Test
    fun oneRollAloneIsADeepBand() {
        val fit = fit(411f, others = 0)
        assertEquals(OnItsSide.heroWideMin, fit.ratio, 0f)
        assertTrue(fit.whole)
        // In a window too low for it the band shallows to stay in the room.
        assertEquals(width / room(240f), fit(240f, others = 0).ratio, 0.01f)
    }
}
