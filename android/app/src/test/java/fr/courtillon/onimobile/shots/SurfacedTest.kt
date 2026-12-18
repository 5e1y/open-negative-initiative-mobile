package fr.courtillon.onimobile.shots

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.roll.Handoff
import fr.courtillon.onimobile.roll.Taken
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** The two waits apart: a surface made again awaits its own first frame, never the photo's. */
class SurfacedTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    /**
     * `body` in a snapshot of its own, dropped once it ends: written in the global one, its states would post their
     * news to the UI dispatcher of a session that renders no frame.
     */
    private fun alone(body: () -> Unit) {
        val own = Snapshot.takeMutableSnapshot()
        try {
            own.enter(body)
        } finally {
            own.dispose()
        }
    }

    @Test
    fun aNewSurfaceLeavesThePhotosWaitAlone() = alone {
        val m = model(paparazzi.context)
        m.pictures = false
        // A photo already shown: the surface made again awaits its own frame under the photo's tile, not the photo.
        m.waiting = null
        m.surfaced(1080, 2148)
        assertNull(m.waiting)
        assertEquals(IntSize(1080, 2148), m.handoff?.size)
        assertNull(m.handoff?.from)
        // A still taken as the phone turned learns the surface it waits for, and keeps where it came from.
        val from = Taken(Rect(0f, 500f, 1080f, 1220f), Rect(0f, 168f, 1080f, 1800f), Size(1080f, 2148f), zoomed = false)
        m.handoff = Handoff(placeholder(90, 60), from, 5L, null)
        m.surfaced(2400, 1080)
        assertNull(m.waiting)
        assertEquals(Handoff(m.handoff!!.bitmap, from, 5L, IntSize(2400, 1080)), m.handoff)
        // A photo's first frame still awaited keeps its own path: the wait is the photo's, and no still is laid.
        m.handoff = null
        m.waiting = 3
        m.surfaced(2400, 1080)
        assertEquals(3, m.waiting)
        assertNull(m.handoff)
        assertNotNull(m.tiles[3])
    }
}
