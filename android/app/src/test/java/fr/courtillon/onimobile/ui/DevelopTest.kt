package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.CoverDevelopStyle
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.math.roundToInt

/** A cover develops from its negative, the film's orange under a colour roll, to the print itself, once and in step. */
class DevelopTest {
    /** `rgb` through the matrix `values`, as a colour filter lays it. */
    private fun through(values: FloatArray, rgb: List<Int>): List<Int> =
        (0..2).map { c -> ((0..2).sumOf { (values[c * 5 + it] * rgb[it]).toDouble() } + values[c * 5 + 3] * 255 + values[c * 5 + 4]).roundToInt() }

    private val white = listOf(255, 255, 255)
    private val black = listOf(0, 0, 0)

    @Test
    fun thePrintIsThePhotoItself() {
        val identity = FloatArray(20).also { for (c in 0..3) it[c * 5 + c] = 1f }
        assertArrayEquals(identity, developMatrix(1f, CoverDevelopStyle.mask), 0f)
        assertArrayEquals(identity, developMatrix(1f, null), 0f)
    }

    @Test
    fun aColourNegativeIsInvertedUnderItsOrangeMask() {
        val negative = developMatrix(0f, CoverDevelopStyle.mask)
        assertEquals(black, through(negative, white))
        assertEquals(listOf(255, 187, 144), through(negative, black))
        // Twin: half way it is neither.
        assertNotEquals(black, through(developMatrix(0.5f, CoverDevelopStyle.mask), white))
    }

    @Test
    fun aBlackAndWhiteNegativeIsAPlainInvert() {
        val negative = developMatrix(0f, null)
        assertEquals(white, through(negative, black))
        assertEquals(black, through(negative, white))
        assertEquals(listOf(55, 155, 205), through(negative, listOf(200, 100, 50)))
    }

    @Test
    fun tilesFollowOneAnother() {
        assertEquals(0f, shareAt(0f, 0), 0f)
        assertEquals(1f, shareAt(CoverDevelopStyle.ms.toFloat(), 0), 0f)
        // The second tile begins a step later and ends a step later.
        assertEquals(0f, shareAt(CoverDevelopStyle.tileStagger.toFloat(), 1), 0f)
        assertEquals(1f, shareAt((CoverDevelopStyle.ms + CoverDevelopStyle.tileStagger).toFloat(), 1), 0f)
        assertEquals(true, shareAt(CoverDevelopStyle.ms.toFloat(), 1) < 1f)
    }

    @Test
    fun coversShownTogetherBeginInStepUpToTheCap() {
        val tray = Tray()
        val waits = (0 until 9).map { tray.wait(1_000L) }
        assertEquals(listOf(0, 40, 80, 120, 160, 200, 240, 240, 240), waits)
        // Twin: a cover shown alone, later, does not wait.
        assertEquals(0, tray.wait(5_000L))
    }

    @Test
    fun theHaloGivesNoLightRoundACoverNotYetDeveloped() {
        val tray = Tray()
        assertEquals(0f, tray.lit("/a", emptySet()), 0f)
        assertEquals(1f, tray.lit("/a", setOf("/a")), 0f)
    }
}
