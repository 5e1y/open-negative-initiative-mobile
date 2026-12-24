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

/** Direction §8: the neutrals hold no hue, and every ink and fill clears its contrast floor on every surface it is used on. */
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

    /** The colours that may hold a hue: the one accent, the two signals, the film, and the ramps' family. */
    private val hued = setOf("accent", "onAccent", "warning", "destructive", "filmBase", "filmInk")

    @Test
    fun everyNeutralIsAGrey() {
        val all = colours(DS.Colour)
        assertTrue("found ${all.keys}", all.keys.containsAll(listOf("ground", "surface", "control", "chosen", "switchOn", "ink", "ink2", "inkOff", "scrim")))
        assertEquals(emptyList<String>(), all.filterKeys { it !in hued }.filterValues { !grey(it) }.keys.toList())
        // Twin: the accent is no grey, so the predicate tells a hue.
        assertFalse(grey(DS.Colour.accent))
    }

    @Test
    fun theSurfacesStepUp() {
        val stack = listOf(DS.Colour.ground, DS.Colour.surface, DS.Colour.control, DS.Colour.chosen, DS.Colour.switchOn)
        assertEquals(stack, stack.sortedBy { luminance(it) })
    }

    /** The pairs the screens lay, ink over surface: text holds 4.5, a state 3, a lit part against its unlit 3. */
    private val text = listOf(DS.Colour.ink, DS.Colour.ink2).flatMap { ink -> listOf(DS.Colour.ground, DS.Colour.surface, DS.Colour.control).map { ink to it } } +
        listOf(
            DS.Colour.onAccent to DS.Colour.accent, DS.Colour.ink to DS.Colour.chosen, DS.Colour.ground to DS.Colour.ink,
            DS.Colour.warning to DS.Colour.ground, DS.Colour.destructive to DS.Colour.ground, DS.Colour.ground to DS.Colour.destructive,
            DS.Colour.filmInk to DS.Colour.filmBase, DS.Colour.ink to over(DS.TagStyle.fill, DS.Colour.white),
        )
    private val states = listOf(
        // A dash of the mark lit against one whose turn has not come.
        DS.Colour.ink to over(DS.Colour.ink.copy(alpha = DS.SpinnerStyle.unlit), DS.Colour.ground), DS.SliderStyle.knob to DS.SliderStyle.trackFill, DS.Colour.ink to DS.Colour.chosen,
        DS.SwitchStyle.onTrack to DS.Colour.surface, DS.SwitchStyle.onThumb to DS.SwitchStyle.onTrack, DS.Colour.accent to DS.Colour.ground,
    )

    @Test
    fun everyInkClearsItsFloorOnEverySurface() {
        val low = text.filter { (ink, under) -> contrast(over(ink, under), under) < 4.5 }.map { (ink, under) -> "${ink.toArgb().toUInt().toString(16)} on ${under.toArgb().toUInt().toString(16)}" }
        assertEquals(emptyList<String>(), low)
        val faint = states.filter { (a, b) -> contrast(a, b) < 3.0 }.map { (a, b) -> "${a.toArgb().toUInt().toString(16)} on ${b.toArgb().toUInt().toString(16)}" }
        assertEquals(emptyList<String>(), faint)
        // Twin: white words on the accent never clear the text floor.
        assertFalse(contrast(DS.Colour.white, DS.Colour.accent) >= 4.5)
    }

    /** A press shows on every key's face: its veil moves the face's lightness by 3 points at least. */
    @Test
    fun aPressShowsOnEveryFace() {
        fun moved(face: Color, veil: Color) = kotlin.math.abs(lightness(over(veil, face)) - lightness(face))
        for (face in listOf(DS.ButtonStyle.accent, DS.ButtonStyle.neutral, DS.Colour.destructive)) assertTrue(moved(face, DS.CapStyle.press(face)) >= 3.0)
        // Twin: the dark faces' white veil is lost on the accent.
        assertFalse(moved(DS.ButtonStyle.accent, DS.CapStyle.press) >= 3.0)
    }

    @Test
    fun anIdleInkStaysBelowTheTextFloorSoItReadsAsIdle() {
        assertFalse(contrast(DS.Colour.inkOff, DS.Colour.ground) >= 4.5)
        assertTrue(contrast(DS.Colour.inkOff, DS.Colour.ground) >= 2.0)
    }

    @Test
    fun everyRampIsOneFamilyOfLightness() {
        val ramps = colours(DS.Ramp)
        assertEquals(setOf("blue", "yellow", "green", "magenta", "red", "cyan"), ramps.keys)
        assertEquals(emptyList<String>(), ramps.filterValues { lightness(it) !in 65.0..80.0 }.keys.toList())
        // Twin: the desktop's channel blue is far darker than the family.
        assertFalse(lightness(Studio.Sliders.channelBlue) in 65.0..80.0)
    }

    @Test
    fun aGroupLiesOneStepAboveItsParentInAGrey() {
        assertEquals(Ground.RAISED, above(Ground.GROUND))
        assertEquals(Ground.LIFTED, above(Ground.RAISED))
        assertEquals(emptyList<Ground>(), Ground.entries.filterNot { grey(ground(it)) })
        // The hollows' floors are greys of the stack's kind.
        assertTrue(listOf(DS.HollowStyle.floor, DS.Colour.hollow).all(::grey))
        // Twin: a group on a sheet is not the sheet's own grey.
        assertNotEquals(ground(Ground.RAISED), ground(above(Ground.RAISED)))
        // Nothing is above the lifted grey: asking fails, never lays a second lifted surface.
        assertThrows(IllegalArgumentException::class.java) { above(Ground.LIFTED) }
    }
}
