package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animate
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

/** The named springs as the direction's table gives them, and what still moves when the system's animations are off. */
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

    private fun stiffness(response: Float): Float = ((2 * PI / response) * (2 * PI / response)).toFloat()

    @Test
    fun theSpringsAreTheDesktopsPairsAsTheTableSaysThem() {
        val t = Tokens.Motion
        val made = listOf(
            "PRESS" to (t.riseDamping to stiffness(t.riseResponse)),
            "POP" to (t.liftDamping to stiffness(t.liftResponse)),
            "GRAB" to (t.grabDamping to stiffness(t.grabResponse)),
            "REVEAL" to (t.revealDamping to stiffness(t.revealResponse)),
            "SETTLE" to (t.settleDamping to stiffness(t.settleResponse)),
            "SHEET" to (DS.Motion.sheetDamping to DS.Motion.sheetStiffness),
            "TRAVEL" to (t.travelDamping to stiffness(t.travelResponse)),
        )
        val table = listOf(3263f, 1542f, 816f, 987f, 273f, 380f, 146f)
        val damping = listOf(0.62f, 0.55f, 0.62f, 1f, 0.72f, 0.88f, 1f)
        assertEquals(made.map { it.first }, Motion.springs.map { it.name })
        made.forEachIndexed { i, (name, pair) ->
            assertTrue("$name: ${pair.second} against ${table[i]}", abs(pair.second - table[i]) <= 1f)
            assertEquals(name, damping[i], pair.first, 1e-6f)
            assertEquals(name, pair.second, Motion.springs[i].stiffness, 1e-3f)
            assertEquals(name, pair.first, Motion.springs[i].damping, 1e-6f)
        }
        // Twin: a response a hair off is more than one off the table.
        assertTrue(abs(stiffness(t.riseResponse * 1.01f) - table[0]) > 1f)
    }

    @Test
    fun theRunsAreTheNineDurations() {
        assertEquals(listOf(120, 90, 220, 160, 220, 600, 160, 1200, 1600), Motion.runs.map { it.ms })
        // A run is sampled from its own spec: there at its end, not before.
        val fadeIn = Motion.runs.first()
        assertEquals(1f, fadeIn.at(120), 1e-6f)
        assertTrue(fadeIn.at(60) in 0.01f..0.99f)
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
            val pop = Motion.springs.first { it.name == "POP" }
            animate(0f, 1f, animationSpec = pop.spec) { value, _ -> seen += value }
            // The frame it starts on is its end: no frame shows it on its way.
            assertEquals(1, frames.count)
            assertEquals(listOf(1f), seen)
        }
        // Twin: on the system's own clock at 1, the same pop takes its frames.
        val clock = Frames()
        withContext(clock + Motion.Driven) {
            animate(0f, 1f, animationSpec = Motion.springs.first { it.name == "POP" }.spec) { _, _ -> }
        }
        assertTrue(clock.count > 5)
    }
}
