package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import androidx.compose.runtime.Composable
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Sheet
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage

/** The rule guard's twins: a sheet parted by the old rule, which it must find, and the same sheet on air, which passes. */
class RuleTwinsTest {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    private val density = phone("fr").density.dpiValue / 160f

    @After
    fun after() = done()

    /**
     * A sheet risen from the foot, two notes in its body, a hairline rule `thick` clear of their letters between them if
     * any; a neutral keycap the sheet's width at its foot if `keyed`.
     */
    private fun sheet(thick: Dp?, keyed: Boolean = false): BufferedImage {
        val key: (@Composable () -> Unit)? = if (keyed) ({ Button("Arrêter", Modifier.fillMaxWidth(), kind = ButtonKind.NEUTRAL) {} }) else null
        paparazzi.snapshot("rule_twin") {
            Screen {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    Sheet("Exporter", Modifier.fillMaxWidth(), foot = key) {
                        Note("Une note au-dessus de la règle.")
                        if (thick != null) Box(Modifier.padding(vertical = DS.Space.s).fillMaxWidth().height(thick).background(DS.Colour.hairline))
                        Note("Une note au-dessous.")
                    }
                }
            }
        }
        return capture.image!!
    }

    @Test
    fun theOldRuleAcrossASheetIsFound() {
        assertTrue(RuleGuard.rules(sheet(DS.Stroke.hairline), density).isNotEmpty())
    }

    @Test
    fun aRuleHalfADpThickIsFoundToo() {
        assertTrue(RuleGuard.rules(sheet(0.5.dp), density).isNotEmpty())
    }

    /** A keycap's socket under its dished face is a line too, but the face above it is no flat surface. */
    @Test
    fun aKeycapAtTheFootIsNoRule() {
        assertEquals(emptyList<Int>(), RuleGuard.rules(sheet(null, keyed = true), density))
    }

    @Test
    fun aSheetOnAirPasses() {
        val image = sheet(null)
        assertTrue(RuleGuard.sheet(image, density) != null)
        assertEquals(emptyList<Int>(), RuleGuard.rules(image, density))
    }
}
