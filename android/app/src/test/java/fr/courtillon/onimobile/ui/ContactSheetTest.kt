package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.ContactStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactSheetTest {
    private val room = Rect(24f, 80f, 336f, 330f)
    private fun sheet(n: Int, aspect: Float = ContactStyle.aspect) = Density(1f).contactSheet(n, room, aspect)

    private fun inside(r: Rect) = r.left >= room.left - SLACK && r.right <= room.right + SLACK && r.top >= room.top - SLACK && r.bottom <= room.bottom + SLACK

    @Test
    fun everyPhotoOfAnyRollStandsWholeInTheRoom() {
        for (n in 1..80) for (aspect in listOf(ContactStyle.aspect, ContactStyle.upright)) {
            val s = sheet(n, aspect)
            assertEquals(n, s.cells.size)
            assertTrue("$n", s.cells.all(::inside) && inside(s.alone))
            assertFalse("$n", s.cells.indices.any { i -> s.cells.drop(i + 1).any { it.deflate(SLACK).overlaps(s.cells[i]) } })
        }
        // Twin: the cells of a sheet laid for a taller room pass this one.
        assertFalse(Density(1f).contactSheet(36, room.copy(bottom = 900f), ContactStyle.aspect).cells.all(::inside))
    }

    @Test
    fun aHalfFrameRollKeepsPhotosTheEyeCanRead() {
        val sheet = sheet(72)
        assertTrue("${sheet.cells[0].width}", sheet.cells[0].width > 30f)
        // Twin: all in one row, they would be slivers.
        assertTrue(room.width / 72 < 30f)
    }

    @Test
    fun theLastRowLiesNearestThePocket() {
        val s = sheet(36)
        assertEquals(0f, s.down(0))
        assertEquals(1f, s.down(35))
        assertEquals(0f, s.apart(7, 7))
        assertTrue(s.apart(0, 35) > s.apart(0, 1))
    }

    @Test
    fun thePocketStandsHigherOnATallerScreen() {
        assertEquals(ContactStyle.airLeast, ContactStyle.foot(360.dp))
        assertEquals(ContactStyle.airMost, ContactStyle.foot(1200.dp))
        assertTrue(ContactStyle.foot(800.dp) > ContactStyle.foot(640.dp))
    }

    private companion object {
        const val SLACK = 0.01f
    }
}
