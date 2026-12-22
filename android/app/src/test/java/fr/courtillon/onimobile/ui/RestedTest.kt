package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Where a photo not yet sharp rests in the editor: as large as the grid drew it, in the middle of its place. */
class RestedTest {
    private val place = Rect(Offset(0f, 300f), Size(1080f, 720f))

    @Test
    fun itIsNoLargerThanTheGridDrewIt() {
        val r = rested(Size(540f, 360f), place)
        assertEquals(Size(540f, 360f), r.size)
        assertEquals(place.center, r.center)
        // Twin: its place is larger, where the same picture would blur.
        assertNotEquals(place.size, r.size)
    }

    @Test
    fun aLongOneNeverPassesItsPlace() {
        val r = rested(Size(2160f, 720f), place)
        assertEquals(1080f, r.width, 0.01f)
        assertEquals(360f, r.height, 0.01f)
    }
}
