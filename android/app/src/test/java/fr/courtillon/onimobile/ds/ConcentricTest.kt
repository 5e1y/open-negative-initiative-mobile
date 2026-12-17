package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** A shape inside another rounds at the outer's corner less the padding between them, never under a tile's. */
class ConcentricTest {
    @Test
    fun aGroupsRowsAndAWellsContentRoundAtATile() {
        // A group of 22 padded 16, a well of 12 padded 8: both hold a tile's 6.
        assertEquals(6.dp, DS.Corner.inner(22.dp, 16.dp))
        assertEquals(6.dp, DS.Corner.inner(12.dp, 8.dp))
        // A sheet of 28 at the narrowest gutter, 16, holds a well's 12.
        assertEquals(12.dp, DS.Corner.inner(28.dp, 16.dp))
        // Twin: a pad as deep as the corner leaves the floor, never a square.
        assertEquals(6.dp, DS.Corner.inner(12.dp, 12.dp))
        assertNotEquals(0.dp, DS.Corner.inner(12.dp, 12.dp))
    }
}
