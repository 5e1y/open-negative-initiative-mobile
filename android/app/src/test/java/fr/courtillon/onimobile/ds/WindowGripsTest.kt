package fr.courtillon.onimobile.ds

import fr.courtillon.onimobile.shots.alone
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.oni_mobile_ffi.Window

/** The hand on the window: a grab ticks, a limit is felt once a side until that side comes a hundredth back. */
@OptIn(ExperimentalCoroutinesApi::class)
class WindowGripsTest {
    private val felt = mutableListOf<Word>()
    // The springs' scope is never run: only the words are read. Made in its test's own snapshot, as its springs are states.
    private val grips by lazy { WindowGrips({ felt += it }, TestScope(StandardTestDispatcher())) }
    private val start = Window(0.2, 0.2, 0.6, 0.6)

    private fun drag(dx: Double) = grips.moved(WindowGeometry.dragged(start, Grip.R, dx, 0.0))

    @Test
    fun anEdgeIsFeltOnceUntilItsSideComesBack() = alone {
        grips.take(Grip.R, start, Offset.Zero)
        assertEquals(listOf(Word.TICK), felt)
        drag(0.25)
        drag(0.3)
        drag(0.2 - 0.005)
        drag(0.3)
        assertEquals("pressed and eased off under a hundredth: one edge", listOf(Word.TICK, Word.EDGE), felt)
        drag(0.2 - 0.02)
        drag(0.3)
        assertEquals("back two hundredths, then pressed again: a second", listOf(Word.TICK, Word.EDGE, Word.EDGE), felt)
        // Twin: a new gesture arms every side again.
        grips.release()
        grips.take(Grip.R, start, Offset.Zero)
        drag(0.3)
        assertEquals(listOf(Word.TICK, Word.EDGE, Word.EDGE, Word.TICK, Word.EDGE), felt)
    }
}
