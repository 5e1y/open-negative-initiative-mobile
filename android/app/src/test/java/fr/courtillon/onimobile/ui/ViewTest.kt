package fr.courtillon.onimobile.ui

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Mat

/** Where a double tap takes the view, and the point under the finger kept there. */
class ViewTest {
    private val stage = Bounds(0.0, 0.0, 500.0, 400.0)

    private fun at(scale: Double, fit: Double, fitted: Boolean) =
        Displayed(Bounds(0.0, 0.0, 1.0, 1.0), stage, scale, fit, fitted, 3000.0, 2000.0, 0.toUByte(), false)

    @Test
    fun fittedGoesToFullSize() = assertEquals(1.0, target(at(0.3, 0.3, true))!!, 1e-9)

    /** A scan no larger than the screen doubles its Fit. */
    @Test
    fun aSmallScanDoublesItsFit() = assertEquals(2.6, target(at(1.3, 1.3, true))!!, 1e-9)

    @Test
    fun fullSizeGoesBackToFit() = assertNull(target(at(1.0, 0.3, false)))

    @Test
    fun aDeepZoomGoesBackToFit() = assertNull(target(at(2.37, 0.3, false)))

    /** Within its detent of Fit, the view counts as fitted. */
    @Test
    fun nearFitCountsAsFit() = assertEquals(1.0, target(at(0.3 * 1.03, 0.3, false))!!, 1e-9)

    private fun framing() = Framing().apply {
        box = Size(500f, 400f)
        picture = Size(3000f, 2000f)
        mat = Mat(0.0, 0.0, 0.0, 0.0, 1.0, 0.5, 3.0)
    }

    /** Where the photo's point under the tap lies on the stage in `d`. */
    private fun under(d0: Displayed, d: Displayed, tap: Offset): Offset {
        val fx = (tap.x - d0.photo.left) / (d0.photo.right - d0.photo.left)
        val fy = (tap.y - d0.photo.top) / (d0.photo.bottom - d0.photo.top)
        val p = d.photo
        return Offset((p.left + fx * (p.right - p.left)).toFloat(), (p.top + fy * (p.bottom - p.top)).toFloat())
    }

    @Test
    fun theTappedPointStaysUnderTheFinger() {
        val f = framing()
        val d0 = f.displayed()!!
        val tap = Offset(300f, 180f)
        val (cx, cy) = Anchor(d0, tap.x.toDouble(), tap.y.toDouble()).centre(1.0)
        f.view(1.0, cx, cy)
        val stays = under(d0, f.displayed()!!, tap)
        assertEquals(tap.x, stays.x, 0.01f)
        assertEquals(tap.y, stays.y, 0.01f)
    }

    /** The pictures' double tap glides to 100 % and lands there, then back to Fit. */
    @Test
    fun theFramingsToggleEndsAtFullSize() = runTest(Frames()) {
        val f = framing()
        val glide = Glide().apply { scope = this@runTest }
        var zoomed: Boolean? = null
        glide.toggle(f.displayed()!!, Offset(250f, 200f), f::view) { zoomed = it }
        advanceUntilIdle()
        assertEquals(true, zoomed)
        assertEquals(1.0, f.scale!!, 2e-3)
        assertFalse(f.displayed()!!.fitted)
        glide.toggle(f.displayed()!!, Offset(250f, 200f), f::view) { zoomed = it }
        advanceUntilIdle()
        assertEquals(false, zoomed)
        assertTrue(f.displayed()!!.fitted)
    }
}

/** Frames a sixtieth of a second apart, on the test's own clock. */
private class Frames : MonotonicFrameClock {
    private var nanos = 0L

    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
        delay(16)
        nanos += 16_000_000
        return onFrame(nanos)
    }
}
