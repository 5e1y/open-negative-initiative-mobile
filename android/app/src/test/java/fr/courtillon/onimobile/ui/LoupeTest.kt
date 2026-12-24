package fr.courtillon.onimobile.ui

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import fr.courtillon.onimobile.ds.ZoomStyle
import fr.courtillon.onimobile.ds.recording
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Felt
import uniffi.oni_mobile_ffi.View

/** The loupe's time over a view that keeps the engine's rules: a pan lawful from `LOW` to `HIGH`, loose past them. */
class LoupeTest {
    /** A photo zoomed at 100 %, `SIDE` pixels across on screen, its centre free between two edges. */
    private class Fake : Viewed {
        override var opening = 0
        var at = View(1.0, 0.5, 0.5)
        val gestures = mutableListOf<Double>()
        val sets = mutableListOf<Pair<View, Boolean>>()
        var settled = 0

        override fun gesture(zoom: Float, x: Float, y: Float, dx: Float, dy: Float): Felt {
            at = at.copy(cx = at.cx - dx / SIDE)
            gestures += at.cx
            return Felt(fitted = false, scale = 1.0, caught = null, bound = false, loose = at != rest())
        }

        override fun view() = at
        override fun rest() = at.copy(cx = at.cx.coerceIn(LOW, HIGH))
        override fun laid() = Displayed(
            Bounds(0.0, 0.0, SIDE.toDouble(), SIDE.toDouble()), Bounds(0.0, 0.0, SIDE.toDouble(), SIDE.toDouble()),
            scale = 1.0, fit = 0.25, fitted = false, fullWidth = SIDE.toDouble(), fullHeight = SIDE.toDouble(), quarters = 0u, mirrored = false, most = 2.0,
        )

        override fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) {
            at = View(scale, cx, cy).let { if (held) it else it.copy(cx = cx.coerceIn(LOW, HIGH)) }
            sets += at to held
        }

        override fun settle() {
            settled++
        }

        override fun toggleZoom(x: Float, y: Float) {
            at = View(null, 0.5, 0.5)
        }

        override fun toggled(x: Float, y: Float) = View(null, 0.5, 0.5)

        /** The view a way was made ready for, how many views were set by then, and the frames before it stands. */
        var ready: Pair<View, Int>? = null
        var frames = 0
        override fun glide(to: View): Long {
            ready = to to sets.size
            return 1L
        }

        override fun painted(): Long = if (frames-- > 0) 0L else 1L
    }

    private fun TestScope.loupe(view: Fake, from: Float = 1000f) = Loupe(view, this, recording(), flingFrom = from, flingRest = 40f)

    /** A double tap springs the view frame by frame to where the engine says it leads, then lays it lawful and sharp. */
    @Test
    fun aDoubleTapSpringsToItsView() = runTest(Frames()) {
        val view = Fake()
        loupe(view).toggle(Offset(SIDE / 2f, SIDE / 2f))
        advanceUntilIdle()
        val held = view.sets.dropLast(1)
        assertTrue(held.size > 3)
        assertTrue(held.all { it.second })
        // From 100 % down to the fit, never past it, the tapped point (the centre here) kept.
        assertTrue(held.zipWithNext().all { (a, b) -> b.first.scale!! <= a.first.scale!! + 1e-9 })
        assertTrue(held.all { it.first.scale!! >= 0.25 - 1e-6 && kotlin.math.abs(it.first.cx - 0.5) < 1e-9 })
        assertEquals(View(null, 0.5, 0.5) to false, view.sets.last())
        assertEquals(1, view.settled)
        // Twin: with animations off the view lands at once, no frame set.
        val still = Fake()
        Loupe(still, this, recording(), flingFrom = 1000f, flingRest = 40f, reduced = true).toggle(Offset(SIDE / 2f, SIDE / 2f))
        advanceUntilIdle()
        assertEquals(emptyList<Pair<View, Boolean>>(), still.sets)
        assertEquals(View(null, 0.5, 0.5), still.at)
    }

    /** A double tap sets off once the picture it ends on stands, and no later than its lead when that is slow to come. */
    @Test
    fun aDoubleTapSetsOffOnceItsPictureStands() = runTest(Frames()) {
        fun begins(frames: Int): Long {
            val view = Fake().apply { this.frames = frames }
            val from = testScheduler.currentTime
            loupe(view).toggle(Offset(SIDE / 2f, SIDE / 2f))
            while (view.sets.isEmpty()) advanceTimeBy(1)
            assertEquals(View(null, 0.5, 0.5) to 0, view.ready)
            return (testScheduler.currentTime - from).also { advanceUntilIdle() }
        }
        val (ready, soon, never) = Triple(begins(0), begins(2), begins(Int.MAX_VALUE))
        assertEquals(2 * FRAME_MS, soon - ready)
        // Twin: a picture that never comes holds the hand no longer than the lead.
        assertTrue(never - ready in FRAME_MS..ZoomStyle.leadMs)
    }

    /** Two fingers lifted from a lawful view, at no speed: nothing moves it, it is only rendered sharp. */
    @Test
    fun aReleaseOnALawfulViewOnlySettles() = runTest(Frames()) {
        val view = Fake()
        loupe(view).release(Offset.Zero)
        advanceUntilIdle()
        assertEquals(emptyList<Pair<View, Boolean>>(), view.sets)
        assertEquals(emptyList<Double>(), view.gestures)
        assertEquals(1, view.settled)
    }

    /** A view left loose past an edge is brought back frame by frame to the one it rests at, then rendered sharp. */
    @Test
    fun aLooseViewSpringsBackToItsRest() = runTest(Frames()) {
        val view = Fake().apply { at = View(1.0, HIGH + 0.1, 0.5) }
        loupe(view).release(Offset.Zero)
        advanceUntilIdle()
        val held = view.sets.dropLast(1)
        assertTrue(held.size > 3)
        assertTrue(held.all { it.second })
        // Critically damped, it comes in without passing its rest.
        assertTrue(held.zipWithNext().all { (a, b) -> b.first.cx <= a.first.cx + 1e-6 })
        assertTrue(held.all { it.first.cx >= HIGH - 1e-4 })
        assertEquals(View(1.0, HIGH, 0.5) to false, view.sets.last())
        assertEquals(View(1.0, HIGH, 0.5), view.at)
        assertEquals(1, view.settled)
    }

    /** A flick glides on by pans until the view goes loose, then the spring takes it, at the speed the glide had left. */
    @Test
    fun aFlingHandsOverToTheSpringOnceLoose() = runTest(Frames()) {
        val view = Fake()
        val loupe = loupe(view)
        loupe.pinch(1.1f, Offset.Zero, Offset.Zero)
        view.gestures.clear()
        // The photo flung to the left: the point at the stage's centre runs toward its high edge.
        loupe.release(Offset(-3000f, 0f))
        advanceUntilIdle()
        assertTrue(view.gestures.size > 2)
        assertTrue(view.gestures.dropLast(1).all { it <= HIGH })
        val crossed = view.gestures.last()
        assertTrue(crossed > HIGH)
        // The spring begins where the glide stopped and, still moving, carries on past it before it comes back.
        assertTrue(view.sets.maxOf { it.first.cx } > crossed)
        assertEquals(View(1.0, HIGH, 0.5), view.at)
        assertEquals(1, view.settled)
        // Twin: the same flick on a fitted photo glides nowhere.
        val fitted = Fake()
        loupe(fitted).release(Offset(-3000f, 0f))
        advanceUntilIdle()
        assertEquals(emptyList<Double>(), fitted.gestures)
        assertEquals(1, fitted.settled)
    }

    /** A flick that never meets an edge comes to rest by itself and is rendered sharp, no spring run. */
    @Test
    fun aFlingThatMeetsNoEdgeRestsByItself() = runTest(Frames()) {
        val view = Fake()
        val loupe = loupe(view, from = 300f)
        loupe.pinch(1.1f, Offset.Zero, Offset.Zero)
        loupe.release(Offset(-400f, 0f))
        advanceUntilIdle()
        assertTrue(view.at.cx > 0.5 && view.at.cx < HIGH)
        assertEquals(emptyList<Pair<View, Boolean>>(), view.sets)
        assertEquals(1, view.settled)
    }

    /** A pinch landing while the view springs back takes it from where it is: the spring sets nothing more. */
    @Test
    fun aPinchLandingMidSpringTakesOver() = runTest(Frames()) {
        val view = Fake().apply { at = View(1.0, HIGH + 0.1, 0.5) }
        val loupe = loupe(view)
        loupe.release(Offset.Zero)
        advanceTimeBy(3 * FRAME_MS + 1)
        val before = view.sets.size
        assertTrue(before > 0)
        val from = view.at
        loupe.pinch(1f, Offset.Zero, Offset(10f, 0f))
        assertEquals(from.cx - 10.0 / SIDE, view.at.cx, 1e-9)
        advanceUntilIdle()
        assertEquals(before, view.sets.size)
        assertEquals(0, view.settled)
    }

    /** The stage leaving mid-spring lays the view on its rest at once, and a view at rest is left alone. */
    @Test
    fun droppedMidSpringTheViewLiesOnItsRest() = runTest(Frames()) {
        val view = Fake().apply { at = View(1.0, HIGH + 0.1, 0.5) }
        val loupe = loupe(view)
        loupe.pinch(1f, Offset.Zero, Offset.Zero)
        loupe.release(Offset.Zero)
        advanceTimeBy(3 * FRAME_MS + 1)
        loupe.drop()
        advanceUntilIdle()
        assertEquals(View(1.0, HIGH, 0.5), view.at)
        assertEquals(1, view.settled)
        // Twin: dropped again, at rest, nothing is set or rendered anew.
        val sets = view.sets.size
        loupe.drop()
        assertEquals(sets, view.sets.size)
        assertEquals(1, view.settled)
    }

    /** Another photo asked for stops what moved the view of the one left, which the engine lays itself. */
    @Test
    fun anotherPhotoEndsTheSpring() = runTest(Frames()) {
        val view = Fake().apply { at = View(1.0, HIGH + 0.1, 0.5) }
        loupe(view).release(Offset.Zero)
        advanceTimeBy(3 * FRAME_MS + 1)
        val before = view.sets.size
        view.opening++
        advanceUntilIdle()
        assertEquals(before, view.sets.size)
        assertFalse(view.sets.any { !it.second })
        assertEquals(0, view.settled)
    }

    private companion object {
        const val SIDE = 1000f
        const val LOW = 0.4
        const val HIGH = 0.6
        const val FRAME_MS = 16L
    }

    /** Frames a sixtieth of a second apart, on the test's own clock. */
    private class Frames : MonotonicFrameClock {
        private var nanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(FRAME_MS)
            nanos += FRAME_MS * 1_000_000L
            return onFrame(nanos)
        }
    }
}
