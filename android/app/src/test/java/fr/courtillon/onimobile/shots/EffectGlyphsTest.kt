package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.EFFECT_GLYPHS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.effectIcon
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** The effects' glyphs, each at 24 and 20 dp in `ink2` and `ink`, on the ground and on a control's fill. */
class EffectGlyphsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun everyConstantButNoneIsDrawn() {
        assertEquals(27, EFFECT_GLYPHS.mapNotNull(::effectIcon).toSet().size)
        assertNull(effectIcon("NONE"))
        assertNull(effectIcon("SOMETHING_NEW"))
    }

    @Test
    fun effectGlyphs() {
        paparazzi.snapshot("effect_glyphs") {
            Screen {
                Column(Modifier.fillMaxWidth().padding(DS.Space.m), verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
                    EFFECT_GLYPHS.forEach { name ->
                        val glyph = effectIcon(name)!!
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                            Label(name, Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2)
                            Four(glyph, Color.Transparent)
                            Four(glyph, DS.Colour.control)
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Four(glyph: androidx.compose.ui.graphics.vector.ImageVector, fill: Color) {
        Row(Modifier.background(fill).padding(horizontal = DS.Space.xs), horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(glyph, Modifier.size(DS.Space.l), DS.Colour.ink2)
            Icon(glyph, Modifier.size(DS.Space.l), DS.Colour.ink)
            Icon(glyph, Modifier.size(DS.Space.ml), DS.Colour.ink2)
            Icon(glyph, Modifier.size(DS.Space.ml), DS.Colour.ink)
        }
    }
}
