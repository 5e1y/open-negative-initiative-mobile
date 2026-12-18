package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.ToolsStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The open control follows the row at rest or under a slow finger; a fling or a fast drag waits for it to rest. */
class RowSettleTest {
    @Test
    fun atRestFollows() = assertTrue(followsNow(moving = false, finger = false, crossed = 0))

    @Test
    fun flingWaits() = assertFalse(followsNow(moving = true, finger = false, crossed = Long.MAX_VALUE))

    @Test
    fun slowDragFollowsAtOnce() = assertTrue(followsNow(moving = true, finger = true, crossed = ToolsStyle.crossSlow))

    @Test
    fun fastDragWaits() = assertFalse(followsNow(moving = true, finger = true, crossed = ToolsStyle.crossSlow - 1))

    @Test
    fun everyItemWhollyInTheRowIsWhole() {
        assertEquals(1f, shownIn(0f, 80f, 0f, 400f))
        assertEquals(1f, shownIn(320f, 400f, 0f, 400f))
    }

    @Test
    fun anItemAtAnEndFadesWholeGoneAtItsShare() {
        val wide = 80f
        val gone = wide * ToolsStyle.edgeShare
        assertEquals(0.5f, shownIn(-gone / 2, wide - gone / 2, 0f, 400f), 1e-4f)
        assertEquals(0.5f, shownIn(400f - wide + gone / 2, 400f + gone / 2, 0f, 400f), 1e-4f)
        assertEquals(0f, shownIn(-gone, wide - gone, 0f, 400f))
        // Under the side column's head: its solid ground is the row's top.
        assertEquals(0f, shownIn(40f, 40f + wide, 40f + gone, 800f))
    }
}
