package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import uniffi.oni_mobile_ffi.Bands

/** The bands the engine is told, from where the layout lays the stage on the surface. */
class BandsTest {
    @Test
    fun uprightTheBarTheStripAndTheSheetCoverTheSurface() {
        // The surface under the status bar, the stage between the bar and the strip, the sheet over its foot.
        val box = Rect(0f, 84f, 1080f, 2232f)
        val stage = Rect(0f, 252f, 1080f, 1884f)
        assertEquals(Bands(0.0, 168.0, 0.0, 348.0), bands(box, stage, 0f))
        assertEquals(Bands(0.0, 168.0, 0.0, 1248.0), bands(box, stage, 900f))
        // Twin: the sheet's cover is counted, so a sheet risen moves the foot's band.
        assertNotEquals(bands(box, stage, 0f), bands(box, stage, 900f))
    }

    @Test
    fun onItsSideTheRailAndTheDockedColumnDo() {
        val box = Rect(0f, 0f, 2400f, 1080f)
        assertEquals(Bands(160.0, 0.0, 998.0, 0.0), bands(box, Rect(160f, 0f, 1402f, 1080f), 0f))
        // The column half docked: the right band follows its edge.
        assertEquals(Bands(160.0, 0.0, 650.0, 0.0), bands(box, Rect(160f, 0f, 1750f, 1080f), 0f))
    }

    @Test
    fun aStageAtTheSurfacesEdgeLeavesNoBandThere() {
        val box = Rect(0f, 0f, 2400f, 1080f)
        assertEquals(Bands(0.0, 0.0, 0.0, 0.0), bands(box, box, 0f))
        // A stage a pixel past the surface, as a rounding lays it, is never a band below nothing.
        assertEquals(Bands(0.0, 0.0, 0.0, 0.0), bands(box, Rect(-1f, -1f, 2401f, 1081f), 0f))
        assertEquals(Bands(0.0, 0.0, 300.0, 0.0), bands(box, Rect(0f, 0f, 2100f, 1080f), 0f))
    }
}
