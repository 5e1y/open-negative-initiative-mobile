package fr.courtillon.onimobile.shots

import androidx.compose.ui.geometry.Offset
import fr.courtillon.onimobile.roll.Engines
import fr.courtillon.onimobile.ui.GridScreen
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.CopiedSettings
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Watcher

/** An engine that keeps the photos each paste is laid on. */
private class Pasted(private val photo: Photo) : Core(NoHandle) {
    val steps = CopyOnWriteArrayList<List<Int>>()
    val shown = CopyOnWriteArrayList<Int>()

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun displayed(): uniffi.oni_mobile_ffi.Displayed? = null
    override fun panel(): List<Block> = emptyList()
    override fun rested() = false
    override fun photo() = photo
    override fun frames(): List<FrameMark> = emptyList()
    override fun thumbnail(index: UInt, side: UInt) = Picture(1u, 1u, ByteArray(4))
    override fun pastedTile(index: UInt, settings: CopiedSettings) = thumbnail(index, 1u).also { shown += index.toInt() }
    override fun pasteSettings(settings: CopiedSettings, indices: List<UInt>?): UInt {
        val on = indices.orEmpty().map { it.toInt() }
        steps += on
        return on.size.toUInt()
    }
}

/** The held look's disc over the grid: dragged over photos, tapped then photos tapped, and pulled down. */
class LookBrushTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { held(model(paparazzi.context), FROM).apply { grid = true; waiting = null } }
    private val opened = mutableListOf<Int>()
    private lateinit var core: Pasted

    @After
    fun after() {
        Engines.core = null
        done()
    }

    private fun touched(until: () -> Boolean = { true }, touches: suspend Finger.() -> Unit) {
        core = Pasted(m.photo!!)
        Engines.core = core
        paparazzi.fingered(m, 1800, until, touches) { GridScreen(m, back = {}) { opened += it } }
    }

    @Test
    fun draggedOverPhotosItLaysTheLookOnEachInOneStep() {
        touched({ core.steps.isNotEmpty() && m.notice != null }) { drag(DISC, listOf(Offset(-400f, -900f), Offset(700f, 0f)), steps = 16) }
        assertEquals("one step for the whole gesture", 1, core.steps.size)
        val on = core.steps.single()
        assertTrue("every photo on its way: $on", on.size > 3 && on.size == on.toSet().size)
        assertTrue("never the one it came from", FROM !in on)
        assertNotNull("its way back", m.notice?.action)
        assertTrue("no photo opened", opened.isEmpty())
        assertNotNull("the look stays held", m.copied)
    }

    @Test
    fun tappedEachPhotoTappedTakesItUntilItIsTappedAgain() {
        touched({ core.steps.isNotEmpty() }) {
            tap(DISC)
            tap(TILE)
            tap(DISC)
            tap(TILE)
        }
        assertEquals(1, core.steps.size)
        assertEquals("the second tap opens the photo", core.steps.single(), opened)
    }

    @Test
    fun pulledDownItIsLetGo() {
        touched { drag(DISC, listOf(Offset(0f, 120f)), steps = 8) }
        assertNull(m.copied)
        assertTrue(core.steps.isEmpty())
    }

    private companion object {
        const val FROM = 3
        /** The disc at the grid's foot, and a photo of its second row in sight. */
        val DISC = Offset(540f, 2274f)
        val TILE = Offset(540f, 1500f)
    }
}
