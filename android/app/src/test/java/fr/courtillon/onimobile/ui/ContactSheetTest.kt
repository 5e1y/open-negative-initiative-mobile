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

    /** The engine's own figures (`oni_engine::contact::sheet`), for a full row of 3:2 and an upright photo under it. */
    @Test
    fun thePrintedSheetIsLaidAsTheEngineWritesIt() {
        val wide = 2 * 60f + 5 * 1024f + 4 * 30f
        val low = 1024f * 2 / 3
        val tall = 60f + low + 120f + 1024f + 240f + 270f + 60f
        val s = printedSheet(List(5) { 1.5f } + (2f / 3), Rect(0f, 0f, wide, tall))
        assertEquals(wide, s.paper.width, SLACK * 10)
        assertEquals(tall, s.paper.height, SLACK * 10)
        assertEquals(60f, s.cells[0].left, SLACK * 10)
        assertEquals(60f + 1024f + 30f, s.cells[1].left, SLACK * 10)
        assertEquals(60f + low + 120f, s.cells[5].top, SLACK * 10)
        assertEquals(low, s.cells[5].width, SLACK * 10)
        // Twin: four photos fill no row, bring no signature and make a narrower paper.
        assertTrue(printedSheet(List(4) { 1.5f }, Rect(0f, 0f, wide, tall)).paper.run { width / height } > s.paper.width / s.paper.height * 2)
    }

    @Test
    fun aPrintedSheetOfAnyRollStandsWholeInTheRoom() {
        for (n in 1..80) for (aspect in listOf(1.5f, 1 / 1.5f, 3f)) {
            val s = printedSheet(List(n) { aspect }, room)
            assertTrue("$n", inside(s.paper) && s.cells.all { s.paper.inflate(SLACK).contains(it.topLeft) && s.paper.inflate(SLACK).contains(it.bottomRight) })
            assertFalse("$n", s.cells.indices.any { i -> s.cells.drop(i + 1).any { it.deflate(SLACK).overlaps(s.cells[i]) } })
        }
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
