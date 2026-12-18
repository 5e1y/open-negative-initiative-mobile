package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Mat

/** The engine's fit law as the phone mirrors it: the print in its mat, its bias, its melt, its hairline. */
class PrintTest {
    private val stage = Bounds(0.0, 0.0, 1000.0, 800.0)
    private val mat = Mat(20.0, 16.0, 20.0, 16.0, 1.3, 0.46, 3.0)

    private fun near(e: Bounds, a: Bounds) {
        assertEquals(e.left, a.left, 1e-6)
        assertEquals(e.top, a.top, 1e-6)
        assertEquals(e.right, a.right, 1e-6)
        assertEquals(e.bottom, a.bottom, 1e-6)
    }

    /** A landscape frame fitted by its width rests a little above the middle of the height it spares. */
    @Test
    fun aWideFrameRestsOnItsBias() {
        near(Bounds(20.0, 16.0 + 0.46 * 128.0, 980.0, 16.0 + 0.46 * 128.0 + 640.0), fitted(stage, 3000.0, 2000.0, mat))
    }

    /** A frame fitted by its height is centred across. */
    @Test
    fun aTallFrameIsCentred() {
        near(Bounds(244.0, 16.0, 756.0, 784.0), fitted(stage, 2000.0, 3000.0, mat))
    }

    /** A panorama past the mat's limit is centred, never biased. */
    @Test
    fun aPanoramaIsCentred() {
        val b = fitted(stage, 9000.0, 2000.0, mat)
        assertEquals(800.0 - b.bottom, b.top, 1e-6)
    }

    /** The mat melts as the print is zoomed: whole at Fit, half way at half its release, gone at it. */
    @Test
    fun theMatMelts() {
        val lay = Lay(3000.0, 2000.0, stage, mat)
        assertEquals(1.0, lay.melted(lay.fit), 1e-9)
        assertEquals(0.5, lay.melted(lay.fit * 1.15), 1e-9)
        assertEquals(0.0, lay.melted(lay.fit * 1.3), 1e-9)
    }

    @Test
    fun theHairlineFadesAsThePrintIsZoomed() {
        assertEquals(1f, hairlineAlpha(1.0), 1e-6f)
        assertEquals(0.5f, hairlineAlpha(1.075), 1e-4f)
        assertEquals(0f, hairlineAlpha(1.15), 1e-6f)
    }

    @Test
    fun meetIsTheOverlap() {
        near(Bounds(10.0, 0.0, 50.0, 30.0), meet(Bounds(-20.0, -5.0, 50.0, 30.0), Bounds(10.0, 0.0, 100.0, 100.0)))
        val apart = meet(Bounds(0.0, 0.0, 10.0, 10.0), Bounds(20.0, 20.0, 30.0, 30.0))
        assertEquals(apart.left, apart.right, 0.0)
    }
}
