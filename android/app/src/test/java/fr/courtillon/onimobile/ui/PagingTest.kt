package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PagingTest {
    private val room = 1000f
    private val fling = 1500f

    @Test
    fun pastAThirdGoesShortOfItSpringsBack() {
        val third = room * DS.EditorStyle.pageCommit
        assertTrue(commits(-(third + 1f), 0f, room, fling, true))
        assertTrue(commits(third + 1f, 0f, room, fling, true))
        assertFalse(commits(-(third - 1f), 0f, room, fling, true))
    }

    @Test
    fun aFlingAlongGoesAFlingBackDoesNot() {
        assertTrue(commits(-20f, -(fling + 1f), room, fling, true))
        assertFalse(commits(-20f, fling + 1f, room, fling, true))
        assertFalse(commits(-20f, -(fling - 1f), room, fling, true))
    }

    @Test
    fun noNeighbourNeverGoes() {
        assertFalse(commits(-room, -fling * 2, room, fling, false))
        assertFalse(commits(0f, -fling * 2, room, fling, true))
    }

    @Test
    fun aViewJustOffFitStillPages() {
        assertTrue(atFit(true, null))
        assertTrue(atFit(null, null))
        assertTrue(atFit(false, 1.0 + DS.EditorStyle.pageFitSlack / 2))
        assertFalse(atFit(false, 1.5))
        assertFalse(atFit(false, null))
    }

    @Test
    fun aDragMostlyAlongPagesOneMostlyDownDoesNot() {
        assertTrue(pages(30f, 10f))
        assertTrue(pages(-30f, 30f))
        assertFalse(pages(5f, 30f))
    }
}
