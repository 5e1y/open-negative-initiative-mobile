package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

/** The print's look worn over the `shed` share nearest its pile, and the photo scrubbed by a held back swipe. */
class FlightShedTest {
    private fun near(want: Float, got: Float) = assertEquals(want, got, 1e-4f)

    private fun px(want: Float, got: Float) = assertEquals(want, got, 1e-2f)

    private fun near(want: Rect, got: Rect) {
        px(want.left, got.left)
        px(want.top, got.top)
        px(want.right, got.right)
        px(want.bottom, got.bottom)
    }

    @Test
    fun goingOutThePrintShedsOverTheFirstShare() {
        near(1f, worn(0f, out = true))
        near(0.25f, worn(0.3f, out = true))
        near(0f, worn(0.6f, out = true))
        near(0f, worn(1f, out = true))
    }

    @Test
    fun comingBackThePrintIsWornOverTheLastShare() {
        near(0f, worn(0f, out = false))
        near(0f, worn(0.3f, out = false))
        near(0f, worn(0.6f, out = false))
        near(0.5f, worn(0.8f, out = false))
        near(1f, worn(1f, out = false))
        // The spring runs a hair past its end: the look does not.
        near(1f, worn(1.02f, out = false))
    }

    @Test
    fun theSwipeScrubsThePhotoPartWayToItsLiftedPrint() {
        val stage = Rect(0f, 600f, 1080f, 1320f)
        val print = Rect(100f, 200f, 400f, 400f)
        val up = lifted(print)
        near(Rect(95.5f, 197f, 404.5f, 403f), up)
        near(stage, scrubbed(stage, print, 0f))
        val half = FlightStyle.peekReach * 0.5f
        near(Rect(up.left * half, 600f + (up.top - 600f) * half, 1080f + (up.right - 1080f) * half, 1320f + (up.bottom - 1320f) * half), scrubbed(stage, print, 0.5f))
        val whole = FlightStyle.peekReach
        near(Rect(up.left * whole, 600f + (up.top - 600f) * whole, 1080f + (up.right - 1080f) * whole, 1320f + (up.bottom - 1320f) * whole), scrubbed(stage, print, 1f))
        // Its print not laid yet, the photo stays on the stage.
        near(stage, scrubbed(stage, null, 0.5f))
    }
}
