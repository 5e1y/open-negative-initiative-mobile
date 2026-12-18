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
    fun fadeOnlyAsFarAsContentReaches() {
        assertEquals(0f, fadeOf(-10f, 32f))
        assertEquals(0.5f, fadeOf(16f, 32f))
        assertEquals(1f, fadeOf(100f, 32f))
    }
}
