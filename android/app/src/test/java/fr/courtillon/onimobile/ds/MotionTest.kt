package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animate
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The three springs and the runs as direction §5 gives them, and what still moves when the system's animations are off. */
class MotionTest {
    /** A frame every 16 ms, counted. */
    private class Frames : MonotonicFrameClock {
        var count = 0
        private var now = 0L
        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            count++
            now += 16_000_000L
            return onFrame(now)
        }
    }

    /** The system's animations off, as Remove animations sets them. */
    private object Off : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @Test
    fun theSpringsAreThreeAsDirectionFiveSaysThem() {
        assertEquals(listOf("PRESS", "CHROME", "RELEASE"), Motion.springs.map { it.name })
        val table = listOf(0.8f to 1500f, 1f to 400f, 0.85f to 300f)
        Motion.springs.forEachIndexed { i, spring ->
            assertEquals(spring.name, table[i].first, spring.damping, 1e-6f)
            assertEquals(spring.name, table[i].second, spring.stiffness, 1e-3f)
        }
        // Twin: CHROME never overshoots, PRESS barely; neither bounces past a tenth.
        assertEquals(1f, Motion.springs[1].at(Motion.springs[1].ms.toLong()), 0.01f)
    }

    @Test
    fun theRunsAreTheThreeFadesAndTheOneLoop() {
        assertEquals(listOf("FADE_IN", "FADE_OUT", "ARRIVAL", "SWEEP"), Motion.runs.map { it.name })
        assertEquals(listOf(150, 100, 160, 1200), Motion.runs.map { it.ms })
        // A run is sampled from its own spec: there at its end, not before.
        val fadeIn = Motion.runs.first()
        assertEquals(1f, fadeIn.at(150), 1e-6f)
        assertTrue(fadeIn.at(75) in 0.01f..0.99f)
    }

    @Test
    fun aGlideRunsOnWithAnimationsOffWhileAPopCutsAtOnce() = runTest {
        val frames = Frames()
        withContext(frames + Off) {
            var last = 0f
            glide(0f, 20f, 1f) {
                last = it
                true
            }
            assertTrue("a glide of ${frames.count} frames", frames.count > 1)
            assertTrue(last > 1f)

            frames.count = 0
            val seen = mutableListOf<Float>()
            val pop = Motion.springs.first { it.name == "CHROME" }
            animate(0f, 1f, animationSpec = pop.spec) { value, _ -> seen += value }
            // The frame it starts on is its end: no frame shows it on its way.
            assertEquals(1, frames.count)
            assertEquals(listOf(1f), seen)
        }
        // Twin: on the system's own clock at 1, the same pop takes its frames.
        val clock = Frames()
        withContext(clock + Motion.Driven) {
            animate(0f, 1f, animationSpec = Motion.springs.first { it.name == "CHROME" }.spec) { _, _ -> }
        }
        assertTrue(clock.count > 5)
    }
}
