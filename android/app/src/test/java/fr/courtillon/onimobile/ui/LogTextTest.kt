package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The body a log share carries: five lines, no path of the person's, the reason kept short. */
class LogTextTest {
    private fun text(reason: String) = logText("Retouche", "Négatif couleur", "Portra 400", reason, "0.6.2", "Android 15 · Pixel 8")

    @Test
    fun itHoldsFiveLines() {
        val lines = text("The disk is full.").lines()
        assertEquals(listOf("ONI mobile 0.6.2", "Android 15 · Pixel 8", "Retouche", "Négatif couleur · Portra 400", "The disk is full."), lines)
    }

    @Test
    fun aPathIsHidden() {
        val said = text("Cannot read /storage/emulated/0/DCIM/2024-11 Portra/IMG_0412.CR3: denied").lines().last()
        assertEquals("Cannot read … … denied", said)
        assertFalse('/' in said)
        // Twin: a reason without a path is left as it is.
        assertEquals("Cannot read the file: denied", text("Cannot read the file: denied").lines().last())
    }

    @Test
    fun theReasonIsCutAt200() {
        val long = "word ".repeat(100)
        val said = text(long).lines().last()
        assertEquals(200, said.length)
        assertTrue(long.startsWith(said))
        assertEquals(5, text("one\ntwo\nthree").lines().size)
    }
}
