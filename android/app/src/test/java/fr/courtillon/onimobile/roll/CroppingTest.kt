package fr.courtillon.onimobile.roll

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import fr.courtillon.onimobile.ds.Grip
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.CropFormat
import uniffi.oni_mobile_ffi.Framed
import uniffi.oni_mobile_ffi.Window
import uniffi.oni_mobile_ffi.Cropping as Opened

internal val cropFormats = listOf(CropFormat("original", 3u, 2u), CropFormat("1:1", 1u, 1u), CropFormat("5:4", 5u, 4u), CropFormat("3:2", 3u, 2u))

/** What the engine opens the tool on: a 6000 by 4000 photo, whole and straight unless told. */
internal fun croppingOf(frame: Window = Window(0.0, 0.0, 1.0, 1.0), angle: Float = 0f, w: Double = 6000.0, h: Double = 4000.0) =
    Opened(w, h, Framed(false, 0, angle, frame, null, h > w), cropFormats, 45f)

/** A picture no one looks at: a real one needs Android's own colour spaces. */
private object Blank : ImageBitmap {
    override val width = 3
    override val height = 2
    override val colorSpace get() = ColorSpaces.Srgb
    override val config get() = ImageBitmapConfig.Argb8888
    override val hasAlpha = false
    override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
    override fun prepareToDraw() = Unit
}

/** The crop's tool against an engine that only keeps what it is told. */
class CroppingTest {
    private class Engine(var opens: Opened? = croppingOf(), var photo: Int = 4) : CropWork {
        val laid = mutableListOf<Framed>()
        val asked = mutableListOf<Int>()
        override fun open() = photo
        override suspend fun opened() = opens
        override suspend fun picture(index: Int, side: Int) = Blank.also { asked += side }
        override fun lay(to: Framed): Job {
            laid += to
            return Job().apply { complete() }
        }
    }

    private fun tool(engine: Engine, test: suspend TestScope.(Cropping) -> Unit) = runTest(StandardTestDispatcher()) {
        val c = Cropping(this, engine)
        c.start()
        testScheduler.advanceUntilIdle()
        test(c)
    }

    @Test
    fun whatIsFramedIsLaidOnceAsItIsLeft() = Engine().let { e ->
        tool(e) { c ->
            assertTrue(c.up)
            assertFalse(c.changed)
            c.draw(c.cut, Grip.R, -1500.0, 0.0)
            c.quarter()
            assertTrue(c.changed)
            assertTrue("nothing said to the engine under the hand", e.laid.isEmpty())
            c.done()
            c.done()
            val to = e.laid.single()
            assertEquals(1, to.quarters)
            assertEquals(Window(0.0, 0.0, 1.0, 0.75), to.frame)
            assertFalse(c.up)
        }
    }

    @Test
    fun leftAsItWasOrCancelledItLaysNothing() = Engine(croppingOf(Window(0.1, 0.2, 0.5, 0.5), 3f)).let { e ->
        tool(e) { c ->
            c.done()
            assertNull(c.left!!.laying)
            c.gone()
            c.start()
            testScheduler.advanceUntilIdle()
            val was = c.cut
            c.lean(10.0)
            c.quarter()
            c.cancel()
            assertEquals("the photo it goes back to", 3.0, c.angle, 0.0)
            assertEquals(0, c.quarters)
            assertTrue(CropGeometry.same(was, c.cut))
            assertTrue(e.laid.isEmpty())
        }
    }

    @Test
    fun aPhotoStraightenedAndBackIsWholeAgain() = tool(Engine()) { c ->
        c.lean(12.34)
        assertEquals(12.3, c.angle, 1e-9)
        val leant = c.cut
        assertTrue(leant.w < 6000)
        c.lean(20.0)
        c.lean(0.0)
        assertTrue(CropGeometry.same(c.leaning.whole, c.cut))
        c.lean(80.0)
        assertEquals("no further than the engine goes", 45.0, c.angle, 0.0)
        // Twin: a frame drawn by hand meanwhile is the hand's, and is not grown back.
        c.lean(12.3)
        c.draw(c.cut, Grip.R, -1000.0, 0.0)
        c.lean(0.0)
        assertFalse(CropGeometry.same(c.leaning.whole, c.cut))
    }

    @Test
    fun aFormatTappedAgainStandsTheOtherWayUp() = tool(Engine()) { c ->
        val five = cropFormats[2]
        c.choose(five)
        assertEquals(1.25, c.cut.w / c.cut.h, 1e-9)
        c.choose(five)
        assertTrue(c.upright)
        assertEquals(0.8, c.cut.w / c.cut.h, 1e-9)
        // One format after another, the frame never shrinks on what the last one cut.
        val once = c.cut
        repeat(6) { c.choose(cropFormats[1]); c.choose(five) }
        assertTrue(CropGeometry.same(once, c.cut))
        c.choose(null)
        assertNull(c.ratio)
        assertTrue("free, it stays where it was", CropGeometry.same(once, c.cut))
        c.reset()
        assertFalse(c.changed)
    }

    @Test
    fun onlyWhatNoFingerMovesIsGlidedTo() = tool(Engine()) { c ->
        val glided = mutableListOf<Pair<Boolean, Int>>()
        c.glided = { over, turns -> glided += Pair(over, turns) }
        c.draw(c.cut, Grip.R, -1000.0, 0.0)
        c.slide(100.0, 0.0)
        c.pinch(1.2, Pair(0.0, 0.0), Pair(0.0, 0.0))
        c.lean(4.0)
        assertTrue(glided.isEmpty())
        repeat(3) { c.quarter() }
        c.choose(cropFormats[1])
        c.reset()
        assertEquals("three quarters go back by the fourth", listOf(1, 1, 1, 0, 1).map { Pair(false, it) }, glided)
        glided.clear()
        c.quarter()
        c.mirror()
        c.reset()
        assertEquals("turned over again first, then back", listOf(Pair(false, 1), Pair(true, 0), Pair(true, -1)), glided)
    }

    /** Turned over, the photo keeps what stands under its frame, its turns and its angle read the other way round. */
    @Test
    fun aMirrorTurnsTheFrameOverWithThePhoto() = Engine(croppingOf(Window(0.1, 0.2, 0.5, 0.5), 3f)).let { e ->
        tool(e) { c ->
            c.quarter()
            val was = c.cut
            c.mirror()
            assertTrue(c.changed)
            assertEquals(was.copy(x = -was.x), c.cut)
            c.done()
            val to = e.laid.single()
            assertTrue(to.mirrored)
            assertEquals("the quarter clockwise is now the other way", 3, to.quarters)
            assertEquals(-3f, to.angle, 1e-4f)
            // Twin: turned over twice, nothing is laid.
            c.start()
            testScheduler.advanceUntilIdle()
            repeat(2) { c.mirror() }
            assertFalse(c.mirrored)
            c.done()
            assertEquals(1, e.laid.size)
        }
    }

    @Test
    fun aPhotoTheEngineCannotFrameLetsTheToolGo() = tool(Engine(opens = null)) { c ->
        assertFalse(c.up)
        assertNull(c.left!!.laying)
    }

    @Test
    fun aSharperPictureIsAskedOnceMagnified() = Engine().let { e ->
        tool(e) { c ->
            c.sharper(1200)
            c.sharper(2400)
            c.sharper(2500)
            testScheduler.advanceUntilIdle()
            assertEquals(listOf(1600, 3072), e.asked)
        }
    }
}
