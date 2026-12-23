package fr.courtillon.onimobile.shots

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.viewModelScope
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.ui.EditorScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Window

private val LAID = Displayed(Bounds(0.0, 443.0, 1036.0, 1134.0), Bounds(0.0, 0.0, 1036.0, 1577.0), 0.17, 0.17, true, 6000.0, 4000.0, 0u, false, 4.0)

/** A finger on the editor's own stage while the black's point or the measuring window stands: what it lays, and what it leaves alone. */
class BaseGestureTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** Each drag from `x` by `dx` pixels in `steps` moves `gap` ms apart, one after the other once the stage is up. */
    private fun dragged(vararg drags: Drag, ms: Long = 1500, tool: Effect? = Effect.Base) {
        m.displayed = LAID
        m.waiting = null
        val view = ComposeView(paparazzi.context)
        view.setContent {
            Screen {
                EditorScreen(m, tool = tool, raised = tool != null)
                val root = LocalView.current
                LaunchedEffect(Unit) {
                    repeat(3) { withFrameMillis { } }
                    for (d in drags) {
                        if (d.rest) rested(root, d) else drag(root, d)
                        repeat(2) { withFrameMillis { } }
                    }
                }
            }
        }
        // The photo's opens are the model's own jobs, run here once the hand is done.
        val jobs = TestCoroutineScheduler()
        val all = m.viewModelScope.coroutineContext.job
        val asleep = all.children.toSet()
        Dispatchers.setMain(StandardTestDispatcher(jobs))
        paparazzi.gif(view, "base_gesture", 0, ms, 50)
        jobs.runCurrent()
        // Each ends before the test does, or one coming back from the engine's thread would fall into the next test.
        val until = System.nanoTime() + 5_000_000_000
        val begun = all.children.filter { it !in asleep }.toList()
        all.cancel()
        while (begun.any { !it.isCompleted }) {
            check(System.nanoTime() < until) { "still running: $begun" }
            jobs.runCurrent()
            Thread.sleep(1)
        }
    }

    private class Drag(val x: Float, val dx: Float, val steps: Int, val gap: Long, val rest: Boolean = false)

    private fun drag(root: View, d: Drag) {
        val t0 = SystemClock.uptimeMillis()
        fun send(action: Int, at: Long, x: Float) = MotionEvent.obtain(t0, t0 + at, action, x, 900f, 0).let { root.dispatchTouchEvent(it); it.recycle() }
        send(MotionEvent.ACTION_DOWN, 0, d.x)
        for (i in 1..d.steps) send(MotionEvent.ACTION_MOVE, i * d.gap, d.x + d.dx * i / d.steps)
        // The lift comes a frame after the last move, where the finger still is.
        send(MotionEvent.ACTION_UP, (d.steps + 1) * d.gap, d.x + d.dx)
    }

    /** The same finger, lying still a few frames before it goes, each move in a frame of its own. */
    private suspend fun rested(root: View, d: Drag) {
        val t0 = SystemClock.uptimeMillis()
        fun send(action: Int, at: Long, x: Float) = MotionEvent.obtain(t0, t0 + at, action, x, 900f, 0).let { root.dispatchTouchEvent(it); it.recycle() }
        send(MotionEvent.ACTION_DOWN, 0, d.x)
        repeat(12) { withFrameMillis { } }
        for (i in 1..d.steps) {
            send(MotionEvent.ACTION_MOVE, 200 + i * d.gap, d.x + d.dx * i / d.steps)
            withFrameMillis { }
            taken = taken || m.windowHeld
        }
        send(MotionEvent.ACTION_UP, 200 + (d.steps + 1) * d.gap, d.x + d.dx)
    }
    private var taken = false

    /** The measuring window shown, its left side under x = 52. */
    private fun measured() {
        m.photo = m.photo?.copy(awaitingBase = false, window = Window(0.05, 0.07, 0.9, 0.86))
        m.windowShown = true
    }

    @Test
    fun aSwipeFromTheWindowsSideTurnsThePhoto() {
        measured()
        dragged(Drag(990f, -500f, steps = 8, gap = 10), tool = null)
        assertFalse(m.windowHeld)
        assertEquals(1, m.photoAsks)
    }

    @Test
    fun aFingerRestedOnTheWindowsSideTakesIt() {
        measured()
        dragged(Drag(990f, -500f, steps = 8, gap = 10, rest = true), tool = null)
        assertTrue(taken)
        assertFalse("let go as it lifts", m.windowHeld)
        assertEquals("the photo stays", 0, m.photoAsks)
    }

    @Test
    fun aSlowDragLaysTheBlackAndTheToolGoes() {
        dragged(Drag(500f, 200f, steps = 40, gap = 16))
        assertEquals(1, m.basePicked)
        assertNull(m.basePoint)
        assertEquals(0, m.photoAsks)
    }

    @Test
    fun aSwipeAfterItLaysNothingMore() {
        dragged(Drag(500f, 200f, steps = 40, gap = 16), Drag(800f, -500f, steps = 8, gap = 10))
        assertEquals(1, m.basePicked)
        assertNull(m.basePoint)
        assertEquals(1, m.photoAsks)
    }

    @Test
    fun aFlickWhileThePointStandsLaysNothing() {
        dragged(Drag(800f, -500f, steps = 8, gap = 10))
        assertEquals(0, m.basePicked)
        assertNull(m.basePoint)
        assertEquals(1, m.photoAsks)
    }
}
