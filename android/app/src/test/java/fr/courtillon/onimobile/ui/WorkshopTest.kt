package fr.courtillon.onimobile.ui

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketRecipe
import fr.courtillon.onimobile.ds.PocketReel
import fr.courtillon.onimobile.ds.Tilt
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pocket taken from Home to its workshop and back, whichever of its screen and its asking comes first. */
class WorkshopTest {
    private val place = Rect(30f, 100f, 380f, 380f)
    private val stage = Rect(20f, 200f, 390f, 500f)
    private val stands = PocketFace(PocketRecipe(PocketLook.PLAIN, null, "a", null, 350, 1f), emptyList(), null, 1f, Tilt())
    private fun shop() = Workshop().apply { home("a") { stands to place } }

    /** Frames until nothing moves, a minute of them at most. */
    private fun Workshop.play() = runBlocking {
        val clock = BroadcastFrameClock()
        val reel = PocketReel(PocketLook.PLAIN) { true }
        val run = launch(clock) { run(reel, { 0f }) {} }
        var frame = 0L
        while (run.isActive && frame < 120 * 60) {
            yield()
            clock.sendFrame(frame++ * 1_000_000_000L / 120)
        }
        run.cancel()
    }

    private fun Workshop.assertOpen() {
        assertTrue(holds("a"))
        assertEquals(1f, covers(), 0f)
        assertEquals(1f, tool(0), 0f)
        assertFalse(moving)
    }

    @Test
    fun itOpensWhenItsScreenIsLaidFirst() {
        val shop = shop()
        shop.laid(stage)
        shop.open("a", reduced = false)
        shop.play()
        shop.assertOpen()
    }

    @Test
    fun itOpensWhenItsScreenIsLaidAfter() {
        val shop = shop()
        shop.open("a", reduced = false)
        assertFalse(shop.holds("a"))
        shop.laid(stage)
        shop.play()
        shop.assertOpen()
    }

    @Test
    fun itGoesHomeAndOpensAgain() {
        val shop = shop()
        repeat(2) {
            shop.laid(stage)
            shop.open("a", reduced = false)
            shop.play()
            shop.assertOpen()
            shop.close()
            shop.play()
            assertNull(shop.path)
            shop.left()
        }
    }

    @Test
    fun withoutMotionItIsThereAtOnce() {
        val shop = shop()
        shop.laid(stage)
        shop.open("a", reduced = true)
        assertEquals("a", shop.path)
        assertNull(shop.face)
        assertEquals(1f, shop.covers(), 0f)
        assertEquals(1f, shop.tool(7), 0f)
        shop.close()
        assertNull(shop.path)
    }
}
