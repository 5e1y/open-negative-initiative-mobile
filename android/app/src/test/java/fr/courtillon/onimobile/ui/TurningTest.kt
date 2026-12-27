package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.ds.DS
import org.junit.Assert.assertEquals
import org.junit.Test

/** The turn's geometry against what the engine lays: the fit, the shade and the pose. */
class TurningTest {
    private fun same(want: Rect, got: Rect) {
        assertEquals(want.left, got.left, 0.5f)
        assertEquals(want.top, got.top, 0.5f)
        assertEquals(want.right, got.right, 0.5f)
        assertEquals(want.bottom, got.bottom, 0.5f)
    }

    @Test
    fun fitsAsTheEngineLays() {
        same(Rect(0f, 140f, 1080f, 860f), fitted(6000f / 4000f, Rect(0f, 0f, 1080f, 1000f)))
        same(Rect(1240f, 0f, 1960f, 1080f), fitted(2f / 3f, Rect(800f, 0f, 2400f, 1080f)))
    }

    @Test
    fun shadesOnlyEdgeOn() {
        assertEquals(0f, shade(0f), 1e-5f)
        assertEquals(0f, shade(180f), 1e-5f)
        assertEquals(DS.TurnStyle.shade, shade(90f), 1e-5f)
        assertEquals(DS.TurnStyle.shade, shade(270f), 1e-5f)
    }

    @Test
    fun posesCountAsTheEngine() {
        assertEquals(TurnPose(1, true), TurnPose(1, false).flipped())
        assertEquals(-1, TurnPose(0, false).clockwise)
        assertEquals(1, TurnPose(0, true).clockwise)
    }
}
