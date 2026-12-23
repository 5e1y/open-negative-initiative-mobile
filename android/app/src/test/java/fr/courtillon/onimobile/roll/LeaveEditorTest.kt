package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Zoom

/** An engine that keeps the view it is given and counts the views set. */
private class Views : Core(NoHandle) {
    var scale: Double? = 1.0
    var set = 0

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun settle() {}
    override fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) {
        this.scale = scale
        set++
    }
    override fun zoom() = Zoom(scale == null, scale ?: 0.2)
}

/** The editor left for the grid: the next tile tapped lands on a photo shown whole. */
class LeaveEditorTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() {
        Engines.core = null
        done()
    }

    @Test
    fun aZoomEndsWithTheEditor() = alone {
        val core = Views()
        Engines.core = core
        val m = model(paparazzi.context, step = Step.EDITOR)
        m.zoom = Zoom(false, 1.0)
        m.leaveEditor()
        assertTrue(m.grid)
        assertEquals(null, core.scale)
        assertEquals(true, m.zoom?.fitted)
        // Twin: a photo left whole asks nothing of the engine.
        m.grid = false
        m.leaveEditor()
        assertEquals(1, core.set)
    }
}
