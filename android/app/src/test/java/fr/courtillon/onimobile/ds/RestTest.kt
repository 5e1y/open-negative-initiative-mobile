package fr.courtillon.onimobile.ds

import androidx.compose.foundation.ExperimentalFoundationApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A resting sheet's tops in slots of every height, in pixels at one to the dp. */
@OptIn(ExperimentalFoundationApi::class)
class RestTest {
    private val least = 120f
    private val air = 16f
    private val float = 8f
    private val gone = 80f

    private fun of(room: Float, content: Float? = null) = rests(room, content, least, air, float, gone, 0.40f, 0.60f)

    @Test
    fun aTallRoomRestsAtItsShares() {
        val r = of(700f)
        assertEquals(700f, r.positionOf(Rest.CLOSED))
        assertEquals(700f - float - 0.40f * 700f, r.positionOf(Rest.PEEK), 0.01f)
        assertEquals(700f - float - 0.60f * 700f, r.positionOf(Rest.HALF), 0.01f)
        assertFalse(r.hasAnchorFor(Rest.OPEN))
    }

    @Test
    fun aMiddleRoomRestsAtItsShares() {
        val r = of(500f)
        assertEquals(292f, r.positionOf(Rest.PEEK), 0.01f)
        assertEquals(192f, r.positionOf(Rest.HALF), 0.01f)
    }

    /** The half capped so the photo keeps its least and its air; still above the peek. */
    @Test
    fun aShortRoomKeepsThePhoto() {
        val r = of(300f)
        assertEquals(172f, r.positionOf(Rest.PEEK), 0.01f)
        assertEquals(least + air, r.positionOf(Rest.HALF), 0.01f)
    }

    /** Both capped to the same top: the half is the peek, so there is one rest. */
    @Test
    fun aTinyRoomHasOneRest() {
        val r = of(200f)
        assertEquals(least + air, r.positionOf(Rest.PEEK), 0.01f)
        assertFalse(r.hasAnchorFor(Rest.HALF))
    }

    /** A card rests at its content's height, capped like the rest. */
    @Test
    fun aCardRestsAtItsContent() {
        assertEquals(700f - float - 300f, of(700f, 300f).positionOf(Rest.OPEN), 0.01f)
        assertEquals(least + air, of(500f, 900f).positionOf(Rest.OPEN), 0.01f)
        assertFalse(of(700f, 300f).hasAnchorFor(Rest.PEEK))
    }

    /** Under `gone` of room the photo gives way: the sheet takes all but its float. */
    @Test
    fun underGoneThePhotoGivesWay() {
        val r = of(60f, 400f)
        assertEquals(0f, r.positionOf(Rest.OPEN), 0.01f)
        assertTrue(r.hasAnchorFor(Rest.CLOSED))
    }
}
