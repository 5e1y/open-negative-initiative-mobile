package fr.courtillon.onimobile.shots

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.roundToInt

/** The guard counts what the eye counts: two accent keys are two blues, a pale sky track is none. */
class AccentGuardTest {
    private val density = 2.625f
    private val side = (12 * density).roundToInt()

    /** A phone's ground with a 12 dp square of `argb` at each of `at`, in dp. */
    private fun screen(argb: Int, vararg at: Pair<Int, Int>): BufferedImage {
        val image = BufferedImage(412 * 3, 200 * 3, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until image.height) for (x in 0 until image.width) image.setRGB(x, y, 0xFF0D0D0D.toInt())
        for ((dx, dy) in at) {
            val (x0, y0) = (dx * density).roundToInt() to (dy * density).roundToInt()
            for (y in y0 until y0 + side) for (x in x0 until x0 + side) image.setRGB(x, y, argb)
        }
        return image
    }

    private val accent = 0xFF0A84FF.toInt()
    private val sky = 0xFF9DBBFF.toInt()

    @Test
    fun twoAccentSquaresBreakTheBudget() {
        val two = screen(accent, 20 to 20, 200 to 20)
        assertEquals(2, AccentGuard.regions(two, density).size)
        assertNotNull(AccentGuard.overBudget("editor", two, density))
    }

    @Test
    fun oneAccentSquareKeepsIt() {
        val one = screen(accent, 20 to 20)
        assertEquals(1, AccentGuard.regions(one, density).size)
        assertNull(AccentGuard.overBudget("editor", one, density))
        // Preparing's budget is none.
        assertNotNull(AccentGuard.overBudget("prepare_3_preparing", one, density))
    }

    @Test
    fun theStopDialogIsToldFromPreparingRunning() {
        assertEquals(0, AccentGuard.budget("prepare_3_preparing"))
        assertEquals(0, AccentGuard.budget("prepare_3_preparing_landscape"))
        assertEquals(1, AccentGuard.budget(AccentGuard.STOP))
        assertEquals(1, AccentGuard.budget("${AccentGuard.STOP}_landscape"))
        // Continuer's one blue passes over the dialog; the same blue on Preparing running does not.
        val one = screen(accent, 20 to 20)
        assertNull(AccentGuard.overBudget(AccentGuard.STOP, one, density))
        assertNotNull(AccentGuard.overBudget("prepare_3_preparing", one, density))
    }

    @Test
    fun theHeldFinaleShowsExactlyItsOpenKey() {
        val none = screen(0xFF0D0D0D.toInt())
        val one = screen(accent, 20 to 20)
        val two = screen(accent, 20 to 20, 200 to 20)
        assertNull(AccentGuard.overBudget(AccentGuard.HELD, one, density))
        assertNotNull(AccentGuard.overBudget(AccentGuard.HELD, none, density))
        assertNotNull(AccentGuard.overBudget("${AccentGuard.HELD}_landscape", two, density))
        // The finale playing: its Stop has turned into its open key, the one blue (round 3).
        assertNull(AccentGuard.overBudget("prepare_3_preparing_finale", one, density))
        assertNotNull(AccentGuard.overBudget("prepare_3_preparing_finale", two, density))
    }

    @Test
    fun anExportsNextStepIsItsOneBlue() {
        val none = screen(0xFF0D0D0D.toInt())
        val one = screen(accent, 20 to 20)
        for (name in listOf(AccentGuard.CHANGED, "${AccentGuard.STOPPED}_landscape", "${AccentGuard.STOP}_commit")) {
            assertNull(AccentGuard.overBudget(name, one, density))
            assertNotNull(AccentGuard.overBudget(name, none, density))
        }
    }

    @Test
    fun theTemperaturesColdEndIsNoAccent() {
        assertEquals(0, AccentGuard.regions(screen(sky, 20 to 20, 200 to 20), density).size)
    }

    @Test
    fun aSpeckUnderTheAreaIsNoRegion() {
        val image = screen(0xFF0D0D0D.toInt())
        for (y in 0 until 20) for (x in 0 until 20) image.setRGB(x, y, accent)
        assertEquals(0, AccentGuard.regions(image, density).size)
    }

    @Test
    fun aRingDrawnOnAKeysFaceIsStillOneBlue() {
        // A 40 dp accent face, a white line round it 4 px in parting its rim from its middle, each part a region.
        val key = screen(0xFF0D0D0D.toInt())
        val face = (40 * density).roundToInt()
        for (y in 0 until face) for (x in 0 until face) {
            val line = (x == 4 || x == face - 5 || y == 4 || y == face - 5) && x in 4..face - 5 && y in 4..face - 5
            key.setRGB(x + 50, y + 50, if (line) 0xFFFFFFFF.toInt() else accent)
        }
        assertEquals(1, AccentGuard.regions(key, density).size)
        assertNull(AccentGuard.overBudget("editor", key, density))
    }
}
