package fr.courtillon.onimobile.shots

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.viewModelScope
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.setMain

/** One finger on a screen's own view, each move in a frame of its own. */
internal class Finger(val root: View) {
    private suspend fun frame() = withFrameMillis { }

    /** From `from` by each of `runs` in turn, `steps` moves each `gap` ms apart, lying still `rest` frames before it lifts. */
    suspend fun drag(from: Offset, runs: List<Offset>, steps: Int, gap: Long = 16, rest: Int = 0) {
        val t0 = SystemClock.uptimeMillis()
        var t = 0L
        var at = from
        send(t0, t, MotionEvent.ACTION_DOWN, at)
        frame()
        for (run in runs) {
            val start = at
            for (i in 1..steps) {
                t += gap
                at = start + run * (i / steps.toFloat())
                send(t0, t, MotionEvent.ACTION_MOVE, at)
                frame()
            }
        }
        repeat(rest) { frame() }
        // Lying still, it lifts long after its last move, so it has no pace left.
        t += if (rest > 0) 200 else gap
        send(t0, t, MotionEvent.ACTION_UP, at)
        repeat(2) { frame() }
    }

    suspend fun tap(at: Offset) = drag(at, emptyList(), steps = 0)

    private fun send(t0: Long, at: Long, action: Int, to: Offset) =
        MotionEvent.obtain(t0, t0 + at, action, to.x, to.y, 0).let { root.dispatchTouchEvent(it); it.recycle() }
}

/**
 * `screen` under the hand of `touches` for `ms`, then the jobs it asked of `m` run to `until`, with a real clock behind the engine's
 * threads; `live`, they run at each frame too, as the hand goes on; `timed`, their waits run as well.
 */
internal fun Paparazzi.fingered(m: RollModel, ms: Long, until: () -> Boolean = { true }, touches: suspend Finger.() -> Unit, live: Boolean = false, timed: Boolean = false, screen: @Composable () -> Unit) {
    val jobs = TestCoroutineScheduler()
    val view = ComposeView(context)
    view.setContent {
        Screen {
            screen()
            val root = LocalView.current
            if (live) LaunchedEffect(Unit) { while (true) withFrameMillis { if (timed) jobs.advanceTimeBy(FRAME_MS) else jobs.runCurrent() } }
            LaunchedEffect(Unit) {
                repeat(3) { withFrameMillis { } }
                Finger(root).touches()
            }
        }
    }
    val all = m.viewModelScope.coroutineContext.job
    val asleep = all.children.toSet()
    Dispatchers.setMain(StandardTestDispatcher(jobs))
    gif(view, "fingered", 0, ms, 50)
    val end = System.nanoTime() + 5_000_000_000
    fun turned(done: () -> Boolean) {
        while (!done()) {
            check(System.nanoTime() < end) { "still running: ${all.children.filter { it !in asleep }.toList()}" }
            if (timed) jobs.advanceTimeBy(FRAME_MS) else jobs.runCurrent()
            Thread.sleep(1)
        }
    }
    jobs.runCurrent()
    turned(until)
    // Each ends before the test does, or one coming back from the engine's thread would fall into the next test.
    val begun = all.children.filter { it !in asleep }.toList()
    all.cancel()
    turned { begun.all { it.isCompleted } }
}

/** Where what is said to begin with `name`, or to be it `whole`, lies on the screen, the first one shown; none if nothing is. */
internal fun Finger.named(name: String, whole: Boolean = false): Rect? = (root as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    .firstOrNull { n ->
        val said = n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        !n.boundsInWindow.isEmpty && said.any { if (whole) it == name else it.startsWith(name) }
    }?.boundsInWindow

internal suspend fun Finger.press(name: String, whole: Boolean = false) {
    tap(checkNotNull(named(name, whole)) { "$name is not on the screen" }.center)
    pause(FRAMES)
}

internal suspend fun pause(frames: Int) = repeat(frames) { withFrameMillis { } }

/** Long enough for what a tap opens to stand. */
private const val FRAMES = 25

/** A frame of the hand's film, in milliseconds. */
private const val FRAME_MS = 20L
