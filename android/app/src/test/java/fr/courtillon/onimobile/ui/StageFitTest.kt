package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The readout and the carousel fitted to a stage on its side, in dp: a phone's 411 high, the docked panel's 470 wide. */
class StageFitTest {
    private val eps = 1e-4f

    @Test
    fun theCapsuleSlidesAwayFromTheHalfTheFingerTurnsIn() {
        assertEquals(-40f, readoutSlide(700f, 360f, 600f, 16f, 40f), eps)
        assertEquals(40f, readoutSlide(700f, 360f, 100f, 16f, 40f), eps)
        // A finger on the very middle is in neither half: the capsule stays.
        assertEquals(0f, readoutSlide(700f, 360f, 350f, 16f, 40f), eps)
        assertEquals(1, stageHalf(700f, 351f))
        assertEquals(-1, stageHalf(700f, 349f))
    }

    @Test
    fun theSlideStopsAGutterShortOfTheStagesEdge() {
        // Beside the docked panel the stage leaves 55 dp each side of the capsule: 39 once the gutter is kept.
        assertEquals(39f, readoutReach(470f, 360f, 16f, 40f), eps)
        assertEquals(-39f, readoutSlide(470f, 360f, 400f, 16f, 40f), eps)
        // A capsule already at its gutters does not slide, nor one wider than its stage the other way.
        assertEquals(0f, readoutReach(392f, 360f, 16f, 40f), eps)
        assertEquals(0f, readoutReach(300f, 276f, 16f, 40f), eps)
        // Twin: a roomy stage gives the whole slide.
        assertEquals(40f, readoutReach(700f, 360f, 16f, 40f), eps)
    }

    @Test
    fun theCapsuleIsAsWideAsTheStageLetsIt() {
        assertEquals(360f, readoutWidth(700f, 360f, 16f, 320f, 12f), eps)
        assertEquals(348f, readoutWidth(380f, 360f, 16f, 320f, 12f), eps)
        // Under the narrow mark the gutter thins, so the capsule keeps its room.
        assertEquals(276f, readoutWidth(300f, 360f, 16f, 320f, 12f), eps)
        assertEquals(288f, readoutWidth(320f, 360f, 16f, 320f, 12f), eps)
        assertEquals(0f, readoutWidth(10f, 360f, 16f, 320f, 12f), eps)
    }

    @Test
    fun theCapsuleStandsAboveTheFloorAndTheGestureZone() {
        assertEquals(24f, readoutLift(16f, gestureFloor(24f, 0f)), eps)
        assertEquals(32f, readoutLift(16f, gestureFloor(24f, 32f)), eps)
        // Twin: a lift already above the floor is kept.
        assertEquals(40f, readoutLift(40f, gestureFloor(24f, 32f)), eps)
    }

    @Test
    fun theWindowIsTheOddCountOfRowsTheStageHolds() {
        val rows = { stage: Float -> carouselRows(stage, 40f, 44f, 8f, 7, 3) }
        assertEquals(7, rows(411f))
        assertEquals(5, rows(300f))
        assertEquals(3, rows(220f))
        // Never more than the upright window, never fewer than a row either side of the lens.
        assertEquals(7, rows(900f))
        assertEquals(3, rows(100f))
        // Six rows would fit at 300: the count stays odd, the lens in its middle.
        assertEquals(7, rows(340f))
        assertEquals(5, rows(339f))
    }

    @Test
    fun aRowLeavesTheWindowOverItsLastHalfRow() {
        assertEquals(1f, windowInk(0f, 7), eps)
        assertEquals(1f, windowInk(3f, 7), eps)
        assertEquals(0.5f, windowInk(3.25f, 7), eps)
        assertEquals(0f, windowInk(3.5f, 7), eps)
        assertEquals(0f, windowInk(5f, 7), eps)
        // Twin: a window of three lets go of the row a window of seven still holds.
        assertEquals(0f, windowInk(2f, 3), eps)
        assertEquals(1f, windowInk(1f, 3), eps)
    }
}
