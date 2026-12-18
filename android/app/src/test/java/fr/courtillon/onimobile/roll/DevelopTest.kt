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
    private val void = DevelopStyle.voidMs
    private val surface = DevelopStyle.surfaceMs.toLong()

    private val wait = MutableStateFlow<Awaited?>(null)

    /** Every phase told from now on. */
    private fun TestScope.told(): List<Develop> {
        val told = mutableListOf<Develop>()
        backgroundScope.launch { develop(wait, { currentTime }) { told += it } }
        runCurrent()
        return told
    }

    private fun TestScope.open(photo: Int, tile: Boolean, held: Boolean = true) {
        wait.value = Awaited(photo, tile, held)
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
        open(4, tile = true)
        pass(hold - 1)
        land()
        pass(void + surface)
        assertEquals(listOf(Develop(Phase.HOLD, 4), Develop()), told)
        assertTrue(told.none { it.phase.covers || it.phase == Phase.SURFACING })
        // Twin: the same open landing one millisecond later has laid its stand-in, and surfaces.
        open(5, tile = true)
        pass(hold)
        land()
        assertEquals(Develop(Phase.SURFACING, 5, Phase.STAND_IN), told.last())
    }

    @Test
    fun aTileStandsInOnceTheHoldIsOver() = runTest {
        val told = told()
        open(4, tile = true)
        pass(hold - 1)
        assertEquals(Develop(Phase.HOLD, 4), told.last())
        pass(1)
        assertEquals(Develop(Phase.STAND_IN, 4), told.last())
        // Nothing else comes by time alone: a tile never gives way to the empty shape.
        pass(void * 4)
        assertEquals(listOf(Develop(Phase.HOLD, 4), Develop(Phase.STAND_IN, 4)), told)
    }

    @Test
    fun withNoTileTheCanvasThenThePhotosEmptyShape() = runTest {
        val told = told()
        open(4, tile = false)
        pass(hold)
        assertEquals(Develop(Phase.PLATE, 4), told.last())
        pass(void - hold - 1)
        assertEquals(Develop(Phase.PLATE, 4), told.last())
        pass(1)
        assertEquals(Develop(Phase.PLACEHOLDER, 4), told.last())
        assertEquals(listOf(Phase.HOLD, Phase.PLATE, Phase.PLACEHOLDER), told.map { it.phase })
    }

    @Test
    fun aLandingSurfacesThroughWhatStoodThereThenRests() = runTest {
        val told = told()
        open(4, tile = true)
        pass(hold)
        land()
        assertEquals(Develop(Phase.SURFACING, 4, Phase.STAND_IN), told.last())
        pass(surface - 1)
        assertEquals(Phase.SURFACING, told.last().phase)
        pass(1)
        assertEquals(Develop(), told.last())
        // Twin: a landing on the canvas alone surfaces through the plate.
        open(5, tile = false)
        pass(hold)
        land()
        assertEquals(Develop(Phase.SURFACING, 5, Phase.PLATE), told.last())
    }

    @Test
    fun aTileArrivingOverTheEmptyShapeTakesItsPlace() = runTest {
        val told = told()
        open(4, tile = false)
        pass(void)
        assertEquals(Develop(Phase.PLACEHOLDER, 4), told.last())
        open(4, tile = true)
        assertEquals(Develop(Phase.STAND_IN, 4), told.last())
        // The wait's clock ran on: the tile did not open the photo again, so nothing is held anew.
        assertEquals(listOf(Phase.HOLD, Phase.PLATE, Phase.PLACEHOLDER, Phase.STAND_IN), told.map { it.phase })
    }

    @Test
    fun aStageWithNoFrameOnItHoldsNothing() = runTest {
        val told = told()
        open(4, tile = true, held = false)
        assertEquals(listOf(Develop(Phase.STAND_IN, 4)), told)
        land()
        pass(surface)
        // Twin: with no tile either, the canvas at once, its grace still counted from the open.
        open(5, tile = false, held = false)
        assertEquals(Develop(Phase.PLATE, 5), told.last())
        pass(void)
        assertEquals(Develop(Phase.PLACEHOLDER, 5), told.last())
    }

    @Test
    fun anotherPhotoOpenedOverACoveredStageTakesItOverAtOnce() = runTest {
        val told = told()
        open(4, tile = true)
        pass(hold)
        open(5, tile = true)
        // The photo left never landed: holding it would show the one before it again.
        assertEquals(listOf(Develop(Phase.HOLD, 4), Develop(Phase.STAND_IN, 4), Develop(Phase.STAND_IN, 5)), told)
        // Twin: opened while the last one surfaces, a landed frame lies there and is held.
        land()
        open(6, tile = true)
        assertEquals(Develop(Phase.HOLD, 6), told.last())
    }

    @Test
    fun thePhasesByTheClockAlone() {
        assertEquals(Phase.HOLD, awaiting(hold - 1, hold, tile = true))
        assertEquals(Phase.STAND_IN, awaiting(hold, hold, tile = true))
        assertEquals(Phase.PLATE, awaiting(void - 1, hold, tile = false))
        assertEquals(Phase.PLACEHOLDER, awaiting(void, hold, tile = false))
        assertEquals(Phase.PLATE, awaiting(0, 0, tile = false))
        assertTrue(hold < void)
    }
}
