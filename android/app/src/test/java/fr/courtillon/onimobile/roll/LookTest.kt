package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** What a look finds in folders laid as a person picks them by mistake. */
class LookTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun File.with(vararg names: String) = apply {
        mkdirs()
        for (n in names) File(this, n).writeText("")
    }

    private fun scans(dir: File, n: Int = 3) = dir.with(*Array(n) { "IMG_00$it.CR3" })

    private fun look(dir: File) = runBlocking { look(dir.path) }

    @Test
    fun aRollsExportsNameTheRollBesideThem() = alone {
        val roll = scans(temp.newFolder("Portra"))
        val exports = File(roll, "exports").with("IMG_000.jpg", "IMG_001.jpg")
        val seen = look(exports)
        assertTrue(seen.exportsParent)
        // Twin: a folder named so with no scans beside it is not a roll's exports, and the roll itself is none.
        assertFalse(look(File(temp.newFolder("Lone"), "Exports").with("a.jpg")).exportsParent)
        assertFalse(look(roll).exportsParent)
    }

    @Test
    fun subfoldersHoldingScansAreCountedInNaturalOrder() = alone {
        val none = temp.newFolder("None").with("notes.txt")
        File(none, "empty").mkdirs()
        assertEquals(emptyList<String>(), look(none).inner)
        val one = temp.newFolder("One")
        scans(File(one, "Roll 1"))
        File(one, "Notes").with("a.txt")
        assertEquals(listOf("Roll 1"), look(one).inner)
        val three = temp.newFolder("Three")
        for (n in listOf("Roll 10", "Roll 2", "roll 1")) scans(File(three, n))
        assertEquals(listOf("roll 1", "Roll 2", "Roll 10"), look(three).inner)
    }

    @Test
    fun aMacsTwinsOfScansAreNoScans() = alone {
        val card = temp.newFolder("Card")
        File(card, "Roll").with("._IMG_000.CR3", "IMG_000.CR3.json")
        assertEquals(emptyList<String>(), look(card).inner)
        // Twin: beside a scan of its own, the folder is a roll.
        File(card, "Roll").with("IMG_000.CR3")
        assertEquals(listOf("Roll"), look(card).inner)
    }

    @Test
    fun theCommonestKindsAreCountedWhenNothingReads() = alone {
        val docs = temp.newFolder("Docs").with(*Array(12) { "f$it.pdf" }, *Array(3) { "f$it.XMP" }, "a.txt", "b.doc", ".hidden.pdf")
        val seen = look(docs)
        assertTrue(seen.read)
        assertEquals(3, seen.found.size)
        assertEquals(listOf("PDF" to 12, "XMP" to 3), seen.found.entries.take(2).map { it.key to it.value })
        val empty = look(temp.newFolder("Empty"))
        assertTrue(empty.read && empty.found.isEmpty() && empty.inner.isEmpty())
    }

    @Test
    fun aHugeFolderIsReadNoFurtherThanTheCap() = alone {
        val huge = temp.newFolder("Huge").with(*Array(500) { "page$it.pdf" })
        val seen = look(huge)
        assertEquals(400, seen.found.values.sum())
        // Twin: a folder under the cap is counted whole.
        assertEquals(12, look(temp.newFolder("Small").with(*Array(12) { "p$it.pdf" })).found.values.sum())
    }

    @Test
    fun readableMirrorsTheEnginesImages() = alone {
        for (ext in listOf("cr3", "nef", "dng", "tif", "tiff", "jpg", "jpeg", "raf", "arw")) assertTrue(ext, ext in READABLE)
        assertFalse("pdf" in READABLE)
        assertFalse("xmp" in READABLE)
    }
}
