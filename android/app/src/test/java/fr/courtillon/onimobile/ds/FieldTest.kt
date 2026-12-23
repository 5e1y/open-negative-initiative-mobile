package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The square's places: a point let go beside one is laid on it, the nearest where two are at hand. */
class FieldTest {
    private val places = listOf(FieldPlace("a", 0.5f, 0.5f, null), FieldPlace("b", 0.56f, 0.5f, "a"))

    @Test
    fun aPointIsTakenByTheNearestPlaceInReach() {
        assertEquals("a", nearestPlace(places, Offset(0.51f, 0.52f), 0.06f))
        assertEquals("b", nearestPlace(places, Offset(0.54f, 0.5f), 0.06f))
        // Twin: a little further than the reach, both across and up, none takes it.
        assertNull(nearestPlace(places, Offset(0.5f, 0.57f), 0.06f))
        assertNull(nearestPlace(emptyList(), Offset(0.5f, 0.5f), 0.06f))
    }
}
