package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.BlockHead
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.CloseDisc
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.ProvideHaptics
import fr.courtillon.onimobile.ds.RadioRow
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.ValueRow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Direction §8: every control of the design system takes at least a 48 dp target, whatever it draws. */
class TargetsTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone("fr"), theme = "android:Theme.Material.NoActionBar")

    @After
    fun after() = done()

    @Test
    fun everyControlTakesFortyEightDp() {
        val sizes = mutableMapOf<String, IntSize>()
        var least = 0
        val controls: List<Pair<String, @Composable (Modifier) -> Unit>> = listOf(
            "commit" to { m -> Button("Exporter", m, kind = ButtonKind.ACCENT) {} },
            "small" to { m -> Button("Exporter", m, size = ButtonSize.SMALL) {} },
            "compact" to { m -> Button("", m, icon = Icons.cross, help = "x", size = ButtonSize.COMPACT) {} },
            "chip" to { m -> Button("Voir", m, size = ButtonSize.CHIP) {} },
            "text" to { m -> TextKey("Fermer", m) {} },
            "glyph" to { m -> GlyphKey(Icons.undo, "Annuler", m) {} },
            "close" to { m -> CloseDisc(m) {} },
            "segmented" to { m -> Tabs(listOf("A", "B"), 0, m) {} },
            "value" to { m -> ValueRow("Pellicule", "Portra 400", m) {} },
            "radio" to { m -> RadioRow("Portra 400", true, m) {} },
            "disclosure" to { m -> BlockHead("Couleur", false, m, moved = 2) {} },
            "menu" to { m -> Column(m) { MenuRow("Partager") {} } },
            "switch" to { m -> Switch(false, m) {} },
        )
        paparazzi.snapshot("ds_targets") {
            least = with(LocalDensity.current) { DS.Touch.target.roundToPx() }
            ProvideHaptics {
                Surface(ground = Ground.GROUND, alignment = Alignment.TopCenter) {
                    Column(Modifier.fillMaxWidth()) {
                        for ((name, control) in controls) control(Modifier.onSizeChanged { sizes[name] = it })
                    }
                }
            }
        }
        assertEquals(controls.size, sizes.size)
        val small = sizes.filterValues { it.width < least || it.height < least }
        assertEquals("under 48 dp: $small", emptyMap<String, IntSize>(), small)
        assertTrue(least > 0)
    }

    /** An effect in the row: its whole item is its target, at least its least width by the row's height, both anatomies. */
    @Test
    fun everyEffectTakesFortyEightDp() {
        for (compact in listOf(false, true)) {
            val row = ToolsStyle.sized(compact, 1f).carousel
            val least = if (compact) ToolsStyle.itemLeastCompact else ToolsStyle.item
            assertTrue("row $row", row >= DS.Touch.target)
            assertTrue("item $least", least >= DS.Touch.target)
        }
    }
}
