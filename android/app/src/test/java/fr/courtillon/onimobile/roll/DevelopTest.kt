package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.DevelopStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The next photo developing in, on a virtual clock: what stands over the stage from its open to its first frame. */
@OptIn(ExperimentalCoroutinesApi::class)
class DevelopTest {
    private val hold = DevelopStyle.holdMs
    private val surface = DevelopStyle.surfaceMs.toLong()

    private val wait = MutableStateFlow<Awaited?>(null)

    /** Every phase told from now on. */
    private fun TestScope.told(): List<Develop> {
        val told = mutableListOf<Develop>()
        backgroundScope.launch { develop(wait, { currentTime }) { told += it } }
        runCurrent()
        return told
    }

    private fun TestScope.open(photo: Int, preview: Boolean, held: Boolean = true) {
        wait.value = Awaited(photo, preview, held)
        runCurrent()
    }

    private fun TestScope.land() {
        wait.value = null
        runCurrent()
    }

    /** The clock moved on, what falls at that very instant run. */
    private fun TestScope.pass(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun aFrameLandingWhileTheLastIsHeldMovesNothing() = runTest {
        val told = told()
        open(4, preview = false)
        pass(hold - 1)
        land()
        pass(hold + surface)
        assertEquals(listOf(Develop(DevelopPhase.HOLD, 4), Develop()), told)
        assertTrue(told.none { it.phase.covers || it.phase == DevelopPhase.SURFACING })
        // Twin: the same open landing once the hold is over has laid the canvas, and surfaces through it.
        open(5, preview = false)
        pass(hold)
        land()
        assertEquals(Develop(DevelopPhase.SURFACING, 5, DevelopPhase.PLATE), told.last())
    }

    @Test
    fun thePhotosOwnPreviewIsLaidAtOnceAndStays() = runTest {
        val told = told()
        open(4, preview = true)
        assertEquals(listOf(Develop(DevelopPhase.PREVIEW, 4)), told)
        // Nothing else comes by time alone: no hold shows the photo left over the one picked.
        pass(hold * 10)
        assertEquals(listOf(Develop(DevelopPhase.PREVIEW, 4)), told)
    }

    @Test
    fun withNoPreviewYetTheCanvasOnceTheHoldIsOver() = runTest {
        val told = told()
        open(4, preview = false)
        pass(hold - 1)
        assertEquals(Develop(DevelopPhase.HOLD, 4), told.last())
        pass(1)
        assertEquals(Develop(DevelopPhase.PLATE, 4), told.last())
        // No grey shape ever comes by time alone: the canvas waits for the preview or the frame.
        pass(hold * 10)
        assertEquals(listOf(DevelopPhase.HOLD, DevelopPhase.PLATE), told.map { it.phase })
    }

    @Test
    fun aPreviewReadOverTheCanvasTakesItsPlace() = runTest {
        val told = told()
        open(4, preview = false)
        pass(hold)
        open(4, preview = true)
        assertEquals(Develop(DevelopPhase.PREVIEW, 4), told.last())
        assertEquals(listOf(DevelopPhase.HOLD, DevelopPhase.PLATE, DevelopPhase.PREVIEW), told.map { it.phase })
    }

    @Test
    fun aLandingDissolvesThePreviewThenRests() = runTest {
        val told = told()
        open(4, preview = true)
        land()
        assertEquals(Develop(DevelopPhase.SURFACING, 4, DevelopPhase.PREVIEW), told.last())
        pass(surface - 1)
        assertEquals(DevelopPhase.SURFACING, told.last().phase)
        pass(1)
        assertEquals(Develop(), told.last())
    }

    @Test
    fun aStageWithNoFrameOnItHoldsNothing() = runTest {
        val told = told()
        open(4, preview = false, held = false)
        assertEquals(listOf(Develop(DevelopPhase.PLATE, 4)), told)
        // Twin: a frame on the stage is held a moment first.
        land()
        pass(surface)
        open(5, preview = false)
        assertEquals(Develop(DevelopPhase.HOLD, 5), told.last())
    }

    @Test
    fun anotherPhotoOpenedOverACoveredStageTakesItOverAtOnce() = runTest {
        val told = told()
        open(4, preview = true)
        open(5, preview = false)
        // The photo left never landed: holding it would show the one before it again, never 4's preview for 5.
        assertEquals(listOf(Develop(DevelopPhase.PREVIEW, 4), Develop(DevelopPhase.PLATE, 5)), told)
        open(5, preview = true)
        assertEquals(Develop(DevelopPhase.PREVIEW, 5), told.last())
        // Twin: opened while the last one surfaces, a landed frame lies there and is held.
        land()
        open(6, preview = false)
        assertEquals(Develop(DevelopPhase.HOLD, 6), told.last())
    }

    @Test
    fun thePhasesByTheClockAlone() {
        assertEquals(DevelopPhase.PREVIEW, awaiting(0, hold, preview = true))
        assertEquals(DevelopPhase.HOLD, awaiting(hold - 1, hold, preview = false))
        assertEquals(DevelopPhase.PLATE, awaiting(hold, hold, preview = false))
        assertEquals(DevelopPhase.PLATE, awaiting(0, 0, preview = false))
    }
}
