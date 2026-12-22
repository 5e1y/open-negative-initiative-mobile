package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** A print out of the pocket ends exactly where the next screen draws its photo, so the change of one for the other is unseen. */
class PocketTripTest {
    private val unit = 2.5f
    private val cell = Rect(14f, 455f, 705f, 915f)
    private val from = Airborne(Offset(480f, 300f), Size(120f, 84f), 4f, 6f, -5f, 9f, 0f)

    private fun at(w: Float) = flown(from, 40f, cell, 0f, w, unit, 60f, 30f)

    private fun off(a: Airborne): Float {
        val size = a.size * unit
        return maxOf(
            abs(a.at.x - cell.center.x), abs(a.at.y - cell.center.y),
            maxOf(abs(size.width - cell.width), abs(size.height - cell.height), abs(a.roll)),
            maxOf(abs(a.pitch), abs(a.yaw), a.border),
        )
    }

    @Test
    fun itLandsOnThePhotosOwnPlaceFlatAndBare() {
        assertEquals(0f, off(at(1f)), 0.01f)
        // Twin: a little before it is still seen in the air.
        assertTrue(off(at(0.9f)) > 1f)
    }

    @Test
    fun itLeavesFromThePocketAsItStoodThere() {
        val a = at(0f)
        assertEquals(from.at, a.at)
        assertEquals(from.roll, a.roll, 0.01f)
        assertEquals(from.size.width, a.size.width, 0.01f)
    }
}
