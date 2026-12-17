package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier
import kotlin.math.cbrt
import kotlin.math.pow

/** The neutral stack holds no hue and steps up in lightness; the inks read on their grounds and tell their ranks apart. */
class ColourTest {
    /** Every colour `of` declares, by name: a Compose colour is a value class, kept as a static long. */
    private fun colours(of: Any): Map<String, Color> = of.javaClass.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == java.lang.Long.TYPE }
        .associate { field ->
            field.isAccessible = true
            field.name to Color(field.getLong(null).toULong())
        }

    private fun grey(c: Color): Boolean {
        val argb = c.toArgb()
        val (r, g, b) = Triple(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
        return r == g && g == b
    }

    @Test
    fun everyNeutralIsAGrey() {
        val all = colours(DS.Colour)
        assertTrue("found ${all.keys}", all.keys.containsAll(listOf("hollow", "ground", "raised", "lifted", "rail", "scrim")))
        assertEquals(emptyList<String>(), all.filterValues { !grey(it) }.keys.toList())
        // Twin: the accent is no grey, so the predicate tells a hue.
        assertFalse(grey(DS.Signal.accent))
    }

    private fun lin(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

    private fun luminance(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)

    /** CIELAB's L* under D65: a grey's or a hue's lightness as the eye steps it. */
    private fun lightness(c: Color): Double {
        val y = luminance(c)
        return 116 * (if (y > 216.0 / 24389) cbrt(y) else (24389.0 / 27 * y + 16) / 116) - 16
    }

    /** `c` laid over the opaque `under`, as the screen composites it. */
    private fun over(c: Color, under: Color) =
        Color(c.red * c.alpha + under.red * (1 - c.alpha), c.green * c.alpha + under.green * (1 - c.alpha), c.blue * c.alpha + under.blue * (1 - c.alpha))

    /** WCAG's contrast ratio of two opaque colours. */
    private fun contrast(a: Color, b: Color): Double {
        val (la, lb) = luminance(a) to luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun theStackStepsUpFromTheHollow() {
        val stack = listOf(DS.Colour.hollow, DS.Colour.ground, DS.Colour.raised, DS.Colour.lifted)
        val l = stack.map(::lightness)
        assertEquals(l.sorted(), l)
        assertEquals(stack.size, l.distinct().size)
        assertEquals(1f, stack.minOf { it.alpha }, 0f)
        // A surface is its parent's step, seen: ground to raised to lifted at least 4 L* apart.
        val step = { a: Color, b: Color -> lightness(b) - lightness(a) >= 4.0 }
        assertTrue(step(DS.Colour.ground, DS.Colour.raised) && step(DS.Colour.raised, DS.Colour.lifted))
        // Twins: a lifted face a hair over raised is no step, and the stack swapped is no order.
        assertFalse(step(DS.Colour.raised, Color(0xFF1E1E1E)))
        assertNotEquals(l.sorted(), l.reversed())
        // The canvas the owner set, and the decided keycap's face, unchanged.
        assertEquals(Color(0xFF0D0D0D), DS.Colour.ground)
        assertEquals(Studio.Palette.keycap, DS.Colour.lifted)
    }

    @Test
    fun theInksStepApart() {
        val step = 0x20 / 255f
        assertTrue(DS.Ink.primary.alpha - DS.Ink.secondary.alpha >= step)
        assertTrue(DS.Ink.secondary.alpha - DS.Ink.tertiary.alpha >= step)
        assertEquals(DS.Ink.primary.alpha * DS.State.disabled, DS.Ink.disabled(DS.Ink.primary).alpha, 1f / 255)
        listOf(DS.Ink.primary, DS.Ink.secondary, DS.Ink.tertiary, DS.Ink.full).forEach { assertTrue(grey(it)) }
        // Twin: the studio's tertiary, 0x87, sits too near secondary's 0x8C to pass.
        assertFalse(DS.Ink.secondary.alpha - Studio.Palette.textTertiary.alpha >= step)
    }

    @Test
    fun theInksReadOnTheirGrounds() {
        val on = { ink: Color, ground: Color -> contrast(over(ink, ground), ground) }
        assertTrue(on(DS.Ink.primary, DS.Colour.raised) >= 7.0)
        assertTrue(on(DS.Ink.secondary, DS.Colour.raised) >= 4.5)
        assertTrue(on(DS.Ink.tertiary, DS.Colour.ground) >= 3.0)
        val apart = { a: Color, b: Color -> contrast(over(a, DS.Colour.raised), over(b, DS.Colour.raised)) >= 1.6 }
        assertTrue("secondary and tertiary are two ranks", apart(DS.Ink.secondary, DS.Ink.tertiary))
        // Twins: the studio's tertiary cannot be told from secondary, and a disabled tertiary does not read.
        assertFalse(apart(DS.Ink.secondary, Studio.Palette.textTertiary))
        assertFalse(on(DS.Ink.disabled(DS.Ink.tertiary), DS.Colour.ground) >= 3.0)
    }

    @Test
    fun everyRampIsOneFamilyOfLightness() {
        val ramps = colours(DS.Ramp)
        assertEquals(setOf("blue", "yellow", "green", "magenta", "red", "cyan"), ramps.keys)
        assertEquals(emptyList<String>(), ramps.filterValues { lightness(it) !in 65.0..80.0 }.keys.toList())
        // The cold end the owner kept.
        assertEquals(Color(0xFF9DBBFF), DS.Ramp.blue)
        // Twin: the desktop's channel blue, the accent's, is far darker than the family.
        assertFalse(lightness(Studio.Sliders.channelBlue) in 65.0..80.0)
    }

    @Test
    fun aGroupLiesOneStepAboveItsParentInAGrey() {
        assertEquals(Ground.RAISED, above(Ground.GROUND))
        assertEquals(Ground.LIFTED, above(Ground.RAISED))
        assertEquals(emptyList<Ground>(), Ground.entries.filterNot { grey(ground(it)) })
        // The hollows' floors and the pressed floor are greys of the stack's kind.
        val floors = listOf(DS.HollowStyle.control, DS.HollowStyle.tabs, DS.HollowStyle.slot, DS.HollowStyle.tray).map { it.floor }
        assertTrue((floors + DS.HollowStyle.pressedFloor).all(::grey))
        // Twin: a group on a sheet is not the sheet's own grey.
        assertNotEquals(ground(Ground.RAISED), ground(above(Ground.RAISED)))
        // Nothing is above the lifted grey: asking fails, never lays a second lifted surface.
        assertThrows(IllegalArgumentException::class.java) { above(Ground.LIFTED) }
        // The tray strokes no edge, so it draws no line round its well.
        assertEquals(0f, DS.HollowStyle.tray.edge.alpha)
    }
}
