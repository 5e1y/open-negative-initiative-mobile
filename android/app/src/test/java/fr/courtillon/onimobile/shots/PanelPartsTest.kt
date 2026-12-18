package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.BlockHead
import fr.courtillon.onimobile.ds.ChoiceRow
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Divider
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.Tone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** The panel's parts in their states, for the eye: folded heads and their teasers, choices, switches. */
class PanelPartsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun panelParts() = paparazzi.snapshot("panel_parts") { Screen { Parts() } }
}

/** The same on a phone on its side, where more names fit a choice's row. */
class PanelPartsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun panelParts() = paparazzi.snapshot("panel_parts_landscape") { Screen { Parts() } }
}

/** A choice's row lies in the tabs' own well, and the panel's parts hold no blue. */
class PanelPartsGuardTest {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    // 336 px, a whole number of the gradients' dither tiles, so the two bands dither alike.
    private val band = 128.dp

    @Test
    fun aChoicesHollowIsTheTabsWell() {
        paparazzi.snapshot {
            Screen {
                Column {
                    Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { ChoiceRow(listOf(""), -1) {} }
                    Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { Tabs(listOf(""), -1) {} }
                }
            }
        }
        val image = capture.image!!
        val tall = (band.value * phone("fr").density.dpiValue / 160f).toInt()
        var most = 0
        for (y in 0 until tall) for (x in 0 until image.width) {
            val (a, b) = image.getRGB(x, y) to image.getRGB(x, y + tall)
            for (shift in listOf(0, 8, 16)) most = maxOf(most, abs((a shr shift and 0xFF) - (b shr shift and 0xFF)))
        }
        assertTrue("a choice's hollow is $most off the tabs' well", most <= 1)
    }

    @Test
    fun thePanelsPartsHoldNoBlue() {
        paparazzi.snapshot { Screen { Parts() } }
        assertEquals(0, AccentGuard.regions(capture.image!!, phone("fr").density.dpiValue / 160f).size)
    }
}

@Composable
private fun Parts() {
    Column(Modifier.fillMaxWidth().padding(DS.SectionStyle.inset), verticalArrangement = Arrangement.spacedBy(DS.SectionStyle.gap)) {
        Divider()
        BlockHead("COULEUR", open = false, teaser = "Froid −0,48 · +0,06 · Neutre\u00A0+", folded = {})
        Divider()
        BlockHead("LUMIÈRE", open = false, teaser = "au repos", faint = true, folded = {})
        Divider()
        BlockHead("BALANCE DES BLANCS", open = false, teaser = "Prise de vue · Froid −0,48 · Magenta +0,06 · +12\u202F%", folded = {})
        Divider()
        BlockHead("CONVERSION", open = true, teaser = "Désactivé", folded = {})
        Label("Profil de sortie", tone = Tone.SECONDARY)
        ChoiceRow(listOf("Standard", "Doux", "Contrasté"), 0) {}
        Label("Balance", tone = Tone.SECONDARY)
        ChoiceRow(listOf("Original", "Neutre", "Doux", "Chaud", "Froid"), 1, departed = true) {}
        Label("Pellicule", tone = Tone.SECONDARY)
        ChoiceRow(listOf("Portra 160", "Portra 400", "Ektar 100", "Gold 200", "Superia X-TRA 400", "Pro 400H"), 3) {}
        ChoiceRow(listOf("Portra 160", "Portra 400", "Ektar 100", "Gold 200", "Superia X-TRA 400", "Pro 400H"), 0) {}
        ChoiceRow(listOf("Standard", "Doux", "Contrasté"), 2, enabled = false) {}
        ChoiceRow(listOf("Standard", "Doux", "Contrasté"), -1) {}
        Switch("Matrice couleur de l’appareil", true) {}
        Switch("Matrice couleur de l’appareil", false) {}
        Switch("Photos à part", null) {}
        Switch("Un réglage dont le nom court sur deux lignes, le commutateur à hauteur de la première", true) {}
        Switch("Correction du voile", false, enabled = false, reason = "Sans effet tant que la base du film n’est pas mesurée") {}
    }
}
