package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two panes' sizes: the column's width held between its least and its most, the film's place the same in each step. */
class TwoPaneTest {
    @Test
    fun theColumnTakesItsShareBetweenItsBounds() {
        assertEquals(366.dp, paneColumn(914.dp))
        assertEquals(320.dp, paneColumn(731.dp))
        assertEquals(320.dp, paneColumn(640.dp))
        assertEquals(380.dp, paneColumn(950.dp))
        assertEquals(380.dp, paneColumn(1280.dp))
        assertEquals(457.dp, paneColumn(914.dp, 1.3f))
    }

    @Test
    fun theFilmLiesInTheSamePlaceForTheSameInputs() {
        val pane = Size(1400f, 1080f)
        val a = filmRect(pane, 900f, 600f, 42f, 210f)
        val b = filmRect(pane, 900f, 600f, 42f, 210f)
        assertEquals(a, b)
    }

    @Test
    fun theFilmFitsItsRoomAtItsShapeAboveTheBand() {
        val pane = Size(1400f, 1080f)
        val r = filmRect(pane, 900f, 600f, 40f, 200f)
        // The height binds: the room is 1080 - 80 - 200 tall.
        assertEquals(800f, r.height)
        assertEquals(1200f, r.width)
        assertEquals(100f, r.left)
        assertEquals(40f, r.top)
        assertTrue(r.bottom + 200f <= pane.height)
    }

    @Test
    fun aFrameNotReadStandsAtAFilmFramesShape() {
        val r = filmRect(Size(1400f, 1080f), 0f, 0f, 40f, 200f)
        assertEquals(DS.PaneStyle.blankAspect, r.width / r.height, 0.01f)
    }
}
