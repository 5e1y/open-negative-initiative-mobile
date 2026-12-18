package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Where a roll's exports go by whether its folder takes a write, and when its read-only card is laid. */
class ExportsForTest {
    private val pictures = File("/storage/emulated/0/Pictures")
    private val refusal = "Permission denied (os error 13)"

    @Test
    fun aWritableRollKeepsItsOwnExports() {
        // None is the engine's own choice, the roll's `exports`; the phone's pictures are not even asked for.
        assertNull(exportsFor(null, "2024-11 Portra 400") { error("no folder is asked for a writable roll") })
    }

    @Test
    fun aReadOnlyRollIsExportedUnderThePhonesPictures() {
        assertEquals("/storage/emulated/0/Pictures/ONI/2024-11 Portra 400", exportsFor(refusal, "2024-11 Portra 400") { pictures })
        // Twin: two rolls are two folders, so one's export never lands in the other's.
        assertEquals("/storage/emulated/0/Pictures/ONI/Tri-X", exportsFor(refusal, "Tri-X") { pictures })
    }

    @Test
    fun theCardIsLaidOnceARoll() {
        assertTrue(tellsReadOnly(refusal, told = false))
        assertFalse(tellsReadOnly(refusal, told = true))
        // A roll that takes writes is told nothing, whatever was told before it healed.
        assertFalse(tellsReadOnly(null, told = false))
        assertFalse(tellsReadOnly(null, told = true))
    }
}
