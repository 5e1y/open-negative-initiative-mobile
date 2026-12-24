package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ui.documentId
import fr.courtillon.onimobile.ui.leaf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.ExportFailure
import uniffi.oni_mobile_ffi.Exported

/** An export's end over every run that resumed it, as the sheet tells it. */
class EndingTest {
    private val folder = "/storage/emulated/0/DCIM/Roll/exports"
    private val roll = (0 until 23).toList()

    private fun run(photos: List<Int>, stopped: Boolean = false, failure: ExportFailure? = null, total: Double = 10.0) = Exported(
        folder = folder,
        files = photos.map { "$folder/$it.jpg" },
        photos = photos.map { it.toUInt() },
        stopped = stopped,
        failure = failure,
        seconds = listOf(1.0, 2.0, 3.0, 4.0),
        total = total,
    )

    @Test
    fun aStopThenAResumeEndsWholeWithItsTimeSummed() {
        val stopped = Ending.of(roll, true, run((0 until 12).toList(), stopped = true))
        assertEquals(How.STOPPED, stopped.how)
        assertEquals(11, stopped.left.size)
        assertFalse(stopped.whole)
        val done = stopped.then(run((12 until 23).toList(), total = 5.0))
        assertEquals(How.DONE, done.how)
        assertTrue(done.whole)
        assertEquals(23, done.written.size)
        assertEquals(listOf(2.0, 4.0, 6.0, 8.0), done.seconds)
        assertEquals(15.0, done.total, 1e-9)
        assertTrue(done.left.isEmpty())
    }

    @Test
    fun aContactSheetIsOneFileEveryPhotoIsOn() {
        val file = "$folder/sheet.jpg"
        val done = Ending.of(roll, true, run(roll).copy(files = listOf(file)), sheet = true)
        assertTrue(done.whole)
        assertEquals(listOf(file), done.files)
        // Stopped, nothing is written and the whole sheet is still to do.
        val stopped = Ending.of(roll, true, run(emptyList(), stopped = true), sheet = true)
        assertEquals(roll, stopped.left)
        assertEquals(listOf(file), stopped.then(run(roll).copy(files = listOf(file))).files)
        // Twin: read as a file a photo, the one file would be the first photo's alone.
        assertEquals(1, Ending.of(roll, true, run(roll).copy(files = listOf(file))).written.size)
    }

    @Test
    fun filesLandingOutOfOrderAreMappedByTheirPhotos() {
        val e = Ending.of(listOf(4, 7, 9), true, run(listOf(9, 4)).copy(files = listOf("$folder/9.jpg", "$folder/4.jpg"), stopped = true))
        assertEquals("$folder/4.jpg", e.written[4])
        assertEquals("$folder/9.jpg", e.written[9])
        assertEquals(listOf(7), e.left)
        // The photo number the person reads follows the order asked, not the roll's index.
        assertEquals(2, e.position(7))
    }

    @Test
    fun aPhotoFailingTwiceIsOfferedToBeSkipped() {
        val fault = ExportFailure(photo = 12u, writing = true, reason = "No space left on the device.")
        val first = Ending.of(roll, true, run((0 until 12).toList(), failure = fault))
        assertEquals(How.FAILED, first.how)
        assertEquals(12, first.failedAt)
        assertEquals(13, first.position(12))
        assertFalse(first.offersSkip)
        val second = first.then(run(emptyList(), failure = fault))
        assertTrue(second.offersSkip)
        val passed = second.copy(skipped = second.skipped + 12)
        assertEquals((13 until 23).toList(), passed.left)
        val done = passed.then(run((13 until 23).toList()))
        assertEquals(How.DONE, done.how)
        assertEquals(22, done.written.size)
        assertEquals(setOf(12), done.skipped)
        // Twin: a skip leaves the export finished, not whole.
        assertFalse(done.whole)
        assertFalse(done.offersSkip)
    }

    @Test
    fun aFolderThatRefusesWritesNothing() {
        val e = Ending.of(roll, true, run(emptyList(), failure = ExportFailure(photo = null, writing = true, reason = "Read-only file system")))
        assertEquals(How.FAILED, e.how)
        assertNull(e.failedAt)
        assertTrue(e.writing)
        assertEquals(0, e.written.size)
        assertEquals(23, e.left.size)
        assertFalse(e.offersSkip)
    }

    @Test
    fun elsewhereOnlyOutsideTheRollsFolder() {
        val e = Ending.of(roll, true, run(listOf(0)))
        assertFalse(e.elsewhere("/storage/emulated/0/DCIM/Roll"))
        assertTrue(e.copy(folder = "/storage/emulated/0/Pictures/ONI/Roll").elsewhere("/storage/emulated/0/DCIM/Roll"))
    }

    @Test
    fun leftRespectsSkipsAndPhotosEditedSince() {
        val e = Ending.of(roll, true, run((0 until 12).toList(), stopped = true)).copy(skipped = setOf(20))
        assertEquals((12 until 23).filter { it != 20 }, e.left)
        // A photo written and edited since is redone.
        assertEquals(listOf(3) + (12 until 23).filter { it != 20 }, e.left { it != 3 })
    }

    @Test
    fun theFolderChipNamesTheLastTwoFoldersAndFilesOpensThem() {
        assertEquals("Roll › exports", leaf(folder))
        assertEquals("ONI › Roll", leaf("/storage/emulated/0/Pictures/ONI/Roll/"))
        assertEquals("primary:DCIM/Roll/exports", documentId(folder))
        assertEquals("1A2B-3C4D:Scans/Roll", documentId("/storage/1A2B-3C4D/Scans/Roll"))
        assertNull(documentId("/data/user/0/app"))
    }
}
