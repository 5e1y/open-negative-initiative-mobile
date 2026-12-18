package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.DockStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The island on a phone on its side: its width by the window's, what of the stage it covers, and what it holds. */
class DockTest {
    @Test
    fun aSmallWindowGetsTheNarrowIsland() {
        assertEquals(DockStyle.width, dockWidth(914.dp))
        assertEquals(DockStyle.width, dockWidth(DockStyle.narrowBelow))
        assertEquals(DockStyle.narrowWidth, dockWidth(DockStyle.narrowBelow - 1.dp))
        // Twin: the two widths are two tokens, so the check tells them apart.
        assertNotEquals(DockStyle.width, DockStyle.narrowWidth)
    }

    @Test
    fun thePhotoKeepsItsGapFromTheIsland() {
        // A stage ending at 2000 px, the island's leading edge at 1400: the photo ends a gap of 40 before it.
        assertEquals(640f, dockInset(stageRight = 2000f, islandLeft = 1400f, gap = 40f), 0f)
        // The island slid in by half covers half as much, and follows pixel for pixel.
        assertEquals(140f, dockInset(2000f, 1900f, 40f), 0f)
        assertEquals(141f, dockInset(2000f, 1899f, 40f), 0f)
    }

    @Test
    fun anIslandOverTheStripAloneCoversNoneOfTheStage() {
        // Closed, or still past the stage's end by its gap: nothing is taken from the photo, never a negative band.
        assertEquals(0f, dockInset(2000f, 2400f, 40f), 0f)
        assertEquals(0f, dockInset(2000f, 2040f, 40f), 0f)
        // Twin: a pixel further in, the photo gives it up.
        assertEquals(1f, dockInset(2000f, 2039f, 40f), 0f)
    }

    @Test
    fun exportLiesOverSettingsOverTheBasesRequest() {
        assertEquals(Dock.EXPORT, dockMode(exporting = true, listing = true, awaitingBase = true))
        assertEquals(Dock.SETTINGS, dockMode(exporting = false, listing = true, awaitingBase = true))
        assertEquals(Dock.BASE, dockMode(exporting = false, listing = false, awaitingBase = true))
        assertNull(dockMode(exporting = false, listing = false, awaitingBase = false))
    }
}
