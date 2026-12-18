package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.fitted
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.HandoffStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed

/** The still's glide from one surface to the next, and when the live frame takes its place, on a clock moved by hand. */
@OptIn(ExperimentalCoroutinesApi::class)
class HandoffTest {
    private val upright = Size(1080f, 2148f)
    private val sideways = Size(2400f, 1080f)
    // A 3:2 photo fitted in each: across the upright stage, the whole height on its side.
    private val fittedUpright = Rect(0f, 500f, 1080f, 1220f)
    private val fittedSideways = Rect(390f, 0f, 2010f, 1080f)

    private fun near(want: Float, got: Float) = assertEquals(want, got, 0.01f)

    @Test
    fun turnedOnItsSideTheStillSetsOffAsFarAlongEachSideAndGrowsToItsPlace() {
        val start = glide(fittedUpright, upright, sideways, fittedSideways)
        // Its own 1080 by 720 pixels about the same share of the surface, against the 1620 by 1080 it comes to.
        near(1080f / 1620f, start.scaleX)
        near(720f / 1080f, start.scaleY)
        near(0f, start.dx)
        near(860f / 2148f * 1080f - 540f, start.dy)
        val half = start.at(0.5f)
        near((1080f / 1620f + 1f) / 2, half.scaleX)
        near(start.dy / 2, half.dy)
        // At its end it lies where the photo does, to the pixel.
        val rest = start.at(1f)
        near(1f, rest.scaleX)
        near(1f, rest.scaleY)
        near(0f, rest.dx)
        near(0f, rest.dy)
    }

    @Test
    fun turnedUprightAStillWiderThanTheSurfaceSetsOffWholeInsideIt() {
        val start = glide(fittedSideways, sideways, upright, fittedUpright)
        // 1620 wide would spill past 1080: it sets off at the surface's width, already the size it comes to.
        near(1f, start.scaleX)
        near(1f, start.scaleY)
        near(0f, start.dx)
        near(1074f - 860f, start.dy)
    }

    @Test
    fun aStillNearAnEdgeIsKeptInsideTheSurface() {
        // Against the old surface's foot, its centre would lie past the new one's: it is held whole inside.
        val start = glide(Rect(0f, 1428f, 1080f, 2148f), upright, sideways, fittedSideways)
        near(1080f - 360f - 540f, start.dy)
        // Twin: a surface or a place of no size moves nothing.
        assertEquals(Pose.REST, glide(Rect.Zero, upright, sideways, fittedSideways))
        assertEquals(Pose.REST, glide(fittedUpright, upright, Size.Zero, fittedSideways))
    }

    @Test
    fun aPhotoIsFittedWholeInTheMiddleOfItsStage() {
        assertEquals(Rect(330f, 0f, 1950f, 1080f), fitted(Rect(150f, 0f, 2130f, 1080f), 1.5f))
        val tall = fitted(Rect(0f, 200f, 1080f, 1700f), 2f / 3f)
        near(40f, tall.left)
        near(200f, tall.top)
        near(1040f, tall.right)
        near(1700f, tall.bottom)
        assertEquals(Rect(0f, 590f, 1080f, 1310f), fitted(Rect(0f, 200f, 1080f, 1700f), 1.5f))
    }

    private fun displayed(photo: Rect, stage: Rect, fitted: Boolean) = Displayed(
        Bounds(photo.left.toDouble(), photo.top.toDouble(), photo.right.toDouble(), photo.bottom.toDouble()),
        Bounds(stage.left.toDouble(), stage.top.toDouble(), stage.right.toDouble(), stage.bottom.toDouble()),
        0.4, 0.4, fitted, 4000.0, 2667.0, 0u, false, 4.0,
    )

    @Test
    fun theEnginesPlaceIsTakenOnlyOnceItTellsOfTheStageAsItStands() {
        val stage = Rect(150f, 0f, 2130f, 1080f)
        val photo = Rect(330.5f, 0f, 1950.5f, 1080f)
        assertEquals(photo, told(displayed(photo, stage, true), stage))
        // Still telling of the stage before the turn, or zoomed, or of nothing: the place is worked out instead.
        assertNull(told(displayed(fittedUpright, Rect(0f, 168f, 1080f, 1800f), true), stage))
        assertNull(told(displayed(photo, stage, false), stage))
        assertNull(told(null, stage))
    }

    @Test
    fun theLiveFrameIsAwaitedOnTheSurfaceTheStillWaitsFor() {
        val wanted = IntSize(2400, 1080)
        assertTrue(ready(true, wanted, wanted))
        assertFalse(ready(false, wanted, wanted))
        // The surface before the turn showed its frame long ago: it is not the one awaited.
        assertFalse(ready(true, wanted, IntSize(1080, 2148)))
        assertFalse(ready(true, wanted, null))
        assertFalse(ready(true, null, wanted))
    }

    /** `handBack` run from now on the test's clock, a still taken at 0: when it returned, or -1. */
    private class Run(scope: TestScope, since: Long = 0L) {
        val glided = MutableStateFlow(false)
        val presented = MutableStateFlow<IntSize?>(null)
        val wanted = IntSize(2400, 1080)
        var back = -1L

        init {
            scope.launch {
                handBack(combine(glided, presented) { g, p -> ready(g, wanted, p) }, since) { scope.currentTime }
                back = scope.currentTime
            }
        }
    }

    @Test
    fun theStillIsHandedBackOnceItsGlideEndedAndItsSurfaceShowedAFrame() = runTest {
        val run = Run(this)
        advanceTimeBy(120)
        run.presented.value = run.wanted
        runCurrent()
        // The frame is there, the glide still runs: the still is kept.
        assertEquals(-1L, run.back)
        advanceTimeBy(300)
        run.glided.value = true
        runCurrent()
        assertEquals(420L, run.back)
    }

    @Test
    fun aFrameThatComesAfterTheGlideHandsItBackThen() = runTest {
        val run = Run(this)
        run.glided.value = true
        advanceTimeBy(500)
        assertEquals(-1L, run.back)
        run.presented.value = run.wanted
        runCurrent()
        assertEquals(500L, run.back)
    }

    @Test
    fun aSurfaceThatNeverDrawsLeavesNoStillBehind() = runTest {
        val run = Run(this)
        run.glided.value = true
        // The old surface's frame is no news.
        run.presented.value = IntSize(1080, 2148)
        advanceUntilIdle()
        assertEquals(HandoffStyle.timeoutMs, run.back)
    }

    @Test
    fun theWaitIsCountedFromWhenTheStillWasTaken() = runTest {
        delay(700)
        val run = Run(this, since = 0L)
        advanceUntilIdle()
        // Taken 700 ms ago, it has 100 ms left, not 800 more.
        assertEquals(HandoffStyle.timeoutMs, run.back)
    }
}
