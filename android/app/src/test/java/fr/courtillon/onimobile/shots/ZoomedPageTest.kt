package fr.courtillon.onimobile.shots

import androidx.compose.ui.geometry.Offset
import fr.courtillon.onimobile.roll.Engines
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Felt
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.View
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Zoom

/** An engine whose photo, zoomed, stands `left` pixels past the stage's right edge, and follows the pans it is told. */
private class Panned(var left: Double) : Core(NoHandle) {
    var fitted = false
    var panned = 0.0

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun settle() {}
    override fun inset(bands: Bands, settled: Boolean) {}
    override fun stage(width: UInt, height: UInt) {}
    override fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) { fitted = scale == null }
    override fun zoom() = Zoom(fitted, if (fitted) 0.2 else 1.0)
    override fun rubber(reach: Double) {}
    override fun compare(t: Double) {}
    override fun askPhoto(index: UInt) {}
    override fun view() = View(1.0, 0.5, 0.5)
    override fun rest() = View(1.0, 0.5, 0.5)
    override fun displayed() = Displayed(Bounds(-900.0, 0.0, 1036.0 + left, 1577.0), Bounds(0.0, 0.0, 1036.0, 1577.0), 1.0, 0.2, false, 6000.0, 4000.0, 0u, false, 4.0)
    override fun gesture(zoom: Double, x: Double, y: Double, dx: Double, dy: Double): Felt {
        left += dx
        panned += dx
        return Felt(false, 1.0, null, false, false)
    }
}

/** A zoomed photo under one finger: it pans to its own edge, and past it the next one comes. */
class ZoomedPageTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() {
        Engines.core = null
        done()
    }

    private fun pulled(left: Double, dx: Float, steps: Int, gap: Long = 16, rest: Int = 0): Panned {
        val core = Panned(left)
        Engines.core = core
        m.waiting = null
        m.zoom = Zoom(false, 1.0)
        m.displayed = core.displayed()
        paparazzi.fingered(m, 1500, touches = { drag(Offset(950f, 900f), listOf(Offset(dx, 0f)), steps = steps, gap = gap, rest = rest) }) { EditorScreen(m, tool = null, raised = false) }
        return core
    }

    @Test
    fun pulledPastItsEdgeTheNextPhotoOpensWhole() {
        val core = pulled(left = 200.0, dx = -640f, steps = 20, rest = 6)
        assertEquals("the photo goes to its edge and no further", -200.0, core.panned, 1.0)
        assertEquals(1, m.photoAsks)
        assertTrue("the next one opens whole", core.fitted)
    }

    @Test
    fun pulledALittlePastItsEdgeItComesBackZoomed() {
        val core = pulled(left = 200.0, dx = -340f, steps = 20, rest = 6)
        assertEquals(-200.0, core.panned, 1.0)
        assertEquals(0, m.photoAsks)
        assertFalse(core.fitted)
    }

    @Test
    fun aFlingThatOnlyMeetsTheEdgeTurnsNothing() {
        val core = pulled(left = 200.0, dx = -400f, steps = 6, gap = 10)
        assertEquals(-200.0, core.panned, 1.0)
        assertEquals(0, m.photoAsks)
    }

    @Test
    fun aFlingBegunAtTheEdgeTurns() {
        pulled(left = 0.0, dx = -200f, steps = 6, gap = 10)
        assertEquals(1, m.photoAsks)
    }
}
