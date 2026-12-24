package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun singlePhotosAreExportedWhereTheGalleryFindsThem() {
        // Their folder is the app's own and takes every write, which is no reason to leave a file there.
        assertEquals("/storage/emulated/0/Pictures/ONI", exportsFor(null, "", loose = true) { pictures })
        assertEquals("/storage/emulated/0/Pictures/ONI", exportsFor(null, "Photos", loose = true) { pictures })
    }

    @Test
    fun theRoomIsReadOnTheDiskTheExportFills() {
        val here = java.nio.file.Files.createTempDirectory("oni").toFile()
        // Pictures/ONI and the roll's folder are made by the first export alone.
        assertEquals(here, standing("$here/ONI/2024-11 Portra 400"))
        assertEquals(here, standing(here.path))
        here.delete()
    }
}
