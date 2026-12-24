package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Switch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The panel's parts in their states, for the eye: folded heads and their counts, choices, switches. */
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

/** The panel's parts hold no accent. */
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

    @Test
    fun thePanelsPartsHoldNoBlue() {
        paparazzi.snapshot { Screen { Parts() } }
        assertEquals(0, AccentGuard.regions(capture.image!!, phone("fr").density.dpiValue / 160f).size)
    }
}

@Composable
private fun Parts() {
    Column(Modifier.fillMaxWidth().padding(DS.Touch.edge), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Switch("Afficher les pellicules cachées", true) {}
        Switch("Afficher les pellicules cachées", false) {}
        Switch("Photos à part", null) {}
        Switch("Un réglage dont le nom court sur deux lignes, le commutateur à hauteur de la première", true) {}
    }
}
