package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.CATEGORY_GLYPHS
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.EFFECT_GLYPHS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.baseIcon
import fr.courtillon.onimobile.ds.dustIcon
import fr.courtillon.onimobile.ds.frameIcon
import fr.courtillon.onimobile.ds.categoryIcon
import fr.courtillon.onimobile.ds.effectIcon
import fr.courtillon.onimobile.ds.kindIcon
import fr.courtillon.onimobile.ds.lockIcon
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Glyph

/** The tools' glyphs: effects at 24 and 20 dp, bare and ringed; categories at rest and on a pill; kinds. */
class EffectGlyphsTest {
    // A phone tall enough for every row, so the ringed rows stand whole.
    @get:Rule
    val paparazzi = phone("fr").let { paparazzi("fr", it.copy(screenHeight = it.screenHeight * 9 / 4)) }

    @After
    fun after() = done()

    @Test
    fun everyConstantIsDrawn() {
        assertEquals(38, EFFECT_GLYPHS.mapNotNull { effectIcon(it) }.toSet().size)
        // Every constant the engine names is drawn, but its NONE.
        assertEquals(Glyph.entries.map { it.name } - "NONE", EFFECT_GLYPHS)
        // Jaune and vert take their own letter; cyan reads the same in both.
        listOf("YELLOW", "GREEN").forEach { assertNotEquals(it, effectIcon(it), effectIcon(it, french = true)) }
        assertEquals(effectIcon("CYAN"), effectIcon("CYAN", french = true))
        assertNull(effectIcon("NONE"))
        assertNull(effectIcon("SOMETHING_NEW"))
        val fallback = categoryIcon(null, DS.Touch.glyph)
        CATEGORY_GLYPHS.forEach { assertNotEquals(it, fallback, categoryIcon(it, DS.Touch.glyph)) }
        assertEquals(11, CATEGORY_GLYPHS.map { categoryIcon(it, DS.Touch.glyph) }.toSet().size)
        assertEquals(fallback, categoryIcon("NOPE", DS.Touch.glyph))
        assertEquals(fallback, categoryIcon("NONE", DS.Touch.glyph))
    }

    @Test
    fun effectGlyphs() {
        paparazzi.snapshot("effect_glyphs") {
            Screen {
                Column(Modifier.fillMaxWidth().padding(DS.Space.m), verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
                    EFFECT_GLYPHS.forEach { name ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                            Label(name, Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2)
                            listOf(24.dp, 20.dp).forEach { side ->
                                val glyph = effectIcon(name, side, french = true)!!
                                Bare(glyph, DS.Colour.ink2)
                                Bare(glyph, DS.Colour.ink)
                                Ringed(glyph, if (side == 24.dp) 44.dp else 36.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun categoryGlyphs() {
        paparazzi.snapshot("category_glyphs") {
            Screen {
                Column(Modifier.fillMaxWidth().padding(DS.Space.m), verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
                    (CATEGORY_GLYPHS + "NONE").forEach { name ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                            Label(name, Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2)
                            listOf(24.dp, 20.dp).forEach { side ->
                                val glyph = categoryIcon(name, side)
                                Bare(glyph, DS.Colour.ink2)
                                Box(Modifier.background(DS.Colour.control, CircleShape).padding(horizontal = DS.Space.sm, vertical = DS.Space.xs)) {
                                    Bare(glyph, DS.Colour.ink)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun kindGlyphs() {
        paparazzi.snapshot("kind_glyphs") {
            Screen {
                Column(Modifier.fillMaxWidth().padding(DS.Space.m), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                    listOf("SLIDER", "CHOICE", "KEYS").forEach { kind -> Specimen(kind, kindIcon(kind, 24.dp)) }
                    Specimen("Poser le noir", baseIcon(24.dp))
                    Specimen("Cadre de mesure", frameIcon(24.dp))
                    Specimen("Poussières et rayures", dustIcon(24.dp))
                    Specimen("lock 12", lockIcon(12.dp))
                }
            }
        }
    }

    @Composable
    private fun Specimen(name: String, glyph: ImageVector) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Label(name, Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2)
            Bare(glyph, DS.Colour.ink2)
            Bare(glyph, DS.Colour.ink)
            Bare(glyph, DS.Colour.inkOff)
        }
    }

    @Composable
    private fun Bare(glyph: ImageVector, ink: Color) = Icon(glyph, Modifier.size(glyph.defaultWidth), ink)

    @Composable
    private fun Ringed(glyph: ImageVector, ring: Dp) {
        Box(Modifier.size(ring).border(1.5.dp, DS.Colour.ink, CircleShape), contentAlignment = Alignment.Center) {
            Bare(glyph, DS.Colour.ink)
        }
    }
}
