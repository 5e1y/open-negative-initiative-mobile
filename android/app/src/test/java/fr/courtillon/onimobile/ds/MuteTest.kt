package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** A rail's hues muted: their lightness kept, their chroma scaled, a grey left the same grey. */
class MuteTest {
    private val k = DS.ReadoutStyle.chroma
    private val hues = listOf(DS.Ramp.blue, DS.Ramp.yellow, DS.Ramp.green, DS.Ramp.magenta, DS.Ramp.red, DS.Ramp.cyan)

    private fun chroma(c: Color) = okLab(c).let { hypot(it[1], it[2]) }

    @Test
    fun aMutedHueKeepsItsLightnessAndScalesItsChroma() {
        for (c in hues) {
            val muted = mute(c, k)
            assertEquals("$c", okLab(c)[0], okLab(muted)[0], 1e-3f)
            assertEquals("$c", k, chroma(muted) / chroma(c), 5e-3f)
            assertEquals(c.alpha, muted.alpha)
        }
        // Twin: a hue muted to nothing is a grey, far from the hue itself.
        assertNotEquals(DS.Ramp.blue, mute(DS.Ramp.blue, 0f))
        assertTrue(chroma(mute(DS.Ramp.blue, 0f)) < 1e-3f)
    }

    @Test
    fun aGreyStaysTheSameGrey() {
        for (grey in listOf(DS.Colour.black, DS.Colour.white, DS.Colour.control, DS.SliderStyle.metalLight, Color(0.5f, 0.5f, 0.5f))) {
            val muted = mute(grey, k)
            assertEquals("$grey", muted.red, muted.green, 0f)
            assertEquals("$grey", muted.green, muted.blue, 0f)
            assertEquals("$grey", grey.red, muted.red, 1f / 255)
        }
    }

    @Test
    fun oklabGoesThereAndBack() {
        for (c in hues) {
            val back = fromOkLab(okLab(c))
            assertTrue("$c → $back", abs(c.red - back.red) < 1f / 255 && abs(c.green - back.green) < 1f / 255 && abs(c.blue - back.blue) < 1f / 255)
        }
    }
}
