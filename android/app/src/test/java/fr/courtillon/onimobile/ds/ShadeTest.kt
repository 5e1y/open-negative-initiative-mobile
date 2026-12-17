package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** `darker` and `brighter` scale the HSV value, as the studio's shades do; a key's relief is lit, never shaded. */
class ShadeTest {
    private fun bytes(c: Color) = listOf(c.red, c.green, c.blue).map { Math.round(it * 255) }

    @Test
    fun aShadeKeepsItsHueAndAKeyKeepsItsFace() {
        // #313131 is 49 grey: its value times 1.25 is 61, divided by 1.25 is 39.
        assertEquals(listOf(61, 61, 61), bytes(brighter(Color(0xFF313131), 0.25f)))
        assertEquals(listOf(39, 39, 39), bytes(darker(Color(0xFF313131), 0.25f)))
        // A hue keeps its hue: the accent's darker shade stays blue, its channels in proportion.
        val accent = darker(DS.Colour.accent, 0.2f)
        assertEquals(DS.Colour.accent.blue / 1.2f, accent.blue, 1f / 255)
        assertEquals(DS.Colour.accent.red / 1.2f, accent.red, 1f / 255)
        // The keycap's face holds under the hand: its relief and veil say the press.
        assertEquals(DS.Colour.raised, DS.Colour.raisedHover)
        // Twin: a lighter grey by another factor is another grey, so the check reads the factor.
        assertNotEquals(listOf(61, 61, 61), bytes(brighter(Color(0xFF313131), 0.15f)))
    }
}
