package fr.courtillon.onimobile.ui

import androidx.core.graphics.ColorUtils
import fr.courtillon.onimobile.ds.HaloStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** A cover's light is held to a deep glow: under the ceiling on the ground whatever the cover, its cast kept but quiet. */
class HaloTest {
    private val ground = 0x0D
    private val ceiling = 0x2A.toDouble()

    private fun channels(p: Int) = listOf(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF)

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    /** A halo's pixel as it lies at the halo's full strength over the ground, before the screen rounds it. */
    private fun laid(p: Int) = channels(p).map { ground + HaloStyle.alpha.toDouble() * (it - ground) }

    private fun chroma(p: Int): Double {
        val (r, g, b) = channels(p)
        val lab = DoubleArray(3)
        ColorUtils.RGBToLAB(r, g, b, lab)
        return hypot(lab[1], lab[2])
    }

    private val white = rgb(255, 255, 255)
    private val red = rgb(255, 0, 0)
    private val blue = rgb(0, 0, 255)
    private val grey = rgb(128, 128, 128)

    @Test
    fun theTopIsDerivedFromTheCeiling() {
        assertEquals(174, haloTop)
        assertTrue(laid(rgb(haloTop, haloTop, haloTop)).all { it <= ceiling })
        // Twin: one level more would pass the ceiling.
        assertTrue(laid(rgb(haloTop + 1, haloTop + 1, haloTop + 1)).any { it > ceiling })
    }

    @Test
    fun noCoverOutshinesTheCeiling() {
        val held = haloPixels(intArrayOf(white, red, blue, grey))
        for (p in held) {
            assertTrue("${channels(p)} laid ${laid(p)}", laid(p).all { it <= ceiling })
            assertTrue("${channels(p)} chroma ${chroma(p)}", chroma(p) <= HaloStyle.chroma + 0.5)
            assertEquals(0xFF, p ushr 24)
        }
        // Twin: the cover's own white and red would break both rules.
        assertTrue(laid(white).any { it > ceiling })
        assertTrue(chroma(red) > HaloStyle.chroma + 0.5)
    }

    @Test
    fun aGreyStaysAGreyAndACastStaysItsOwn() {
        val (r, g, b) = channels(haloPixels(intArrayOf(grey))[0])
        assertTrue("$r $g $b", abs(r - g) <= 1 && abs(g - b) <= 1 && abs(r - b) <= 1)
        val warm = channels(haloPixels(intArrayOf(rgb(200, 150, 100)))[0])
        val cool = channels(haloPixels(intArrayOf(rgb(100, 150, 200)))[0])
        assertTrue("$warm", warm[0] > warm[2])
        assertTrue("$cool", cool[2] > cool[0])
    }

    @Test
    fun aBlackAndWhiteRollIsToldByItsSaturation() {
        assertTrue(monochrome(IntArray(16) { rgb(it * 16, it * 16, it * 16) }))
        // A scan's faint tint is still black and white.
        assertTrue(monochrome(IntArray(16) { rgb(102 + it, 100 + it, 98 + it) }))
        assertFalse(monochrome(IntArray(16) { rgb(200, 150, 100) }))
        // Told so, its light holds no colour at all.
        val (r, g, b) = channels(haloPixels(intArrayOf(rgb(110, 100, 96)), 0f)[0])
        assertTrue("$r $g $b", abs(r - g) <= 1 && abs(g - b) <= 1)
    }

    @Test
    fun areasAreAveragedNotPicked() {
        val (out, w) = averaged(intArrayOf(rgb(0, 0, 0), rgb(200, 100, 40), rgb(8, 8, 8), rgb(8, 8, 8), rgb(200, 100, 40), rgb(0, 0, 0), rgb(8, 8, 8), rgb(8, 8, 8)), 4, 2)
        assertEquals(2, w)
        assertEquals(listOf(listOf(100, 50, 20), listOf(8, 8, 8)), out.map(::channels))
        // Twin: left whole, the first pixel is the black one.
        assertEquals(listOf(0, 0, 0), channels(averaged(intArrayOf(rgb(0, 0, 0), rgb(200, 100, 40)), 2, 1).first[0]))
    }
}
