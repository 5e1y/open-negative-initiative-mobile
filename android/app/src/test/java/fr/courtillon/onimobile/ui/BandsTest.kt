package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.oni_mobile_ffi.Bands

/** The bands the engine is told, from where the layout lays the stage on the surface. */
class BandsTest {
    @Test
    fun uprightTheBarAboveAndTheStripAndPanelBelowCoverTheSurface() {
        val box = Rect(0f, 84f, 1080f, 2232f)
        val stage = Rect(24f, 252f, 1056f, 1100f)
        assertEquals(Bands(24.0, 168.0, 24.0, 1132.0), bands(box, stage))
    }

    @Test
    fun onItsSideTheStripAndTheColumnLieRight() {
        val box = Rect(0f, 0f, 2400f, 1080f)
        assertEquals(Bands(24.0, 24.0, 1200.0, 24.0), bands(box, Rect(24f, 24f, 1200f, 1056f)))
    }

    @Test
    fun aStageAtTheSurfacesEdgeLeavesNoBandThere() {
        val box = Rect(0f, 0f, 2400f, 1080f)
        assertEquals(Bands(0.0, 0.0, 0.0, 0.0), bands(box, box))
        // A stage a pixel past the surface, as a rounding lays it, is never a band below nothing.
        assertEquals(Bands(0.0, 0.0, 0.0, 0.0), bands(box, Rect(-1f, -1f, 2401f, 1081f)))
    }
}
