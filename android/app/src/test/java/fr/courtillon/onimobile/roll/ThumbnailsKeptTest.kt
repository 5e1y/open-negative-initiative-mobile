package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ThumbnailsKeptTest {
    @get:Rule
    val made = TemporaryFolder()

    @Test
    fun theOldestTilesGoUntilTheRestFit() {
        for (i in 1..5) made.newFile("$i.jpg").run {
            writeBytes(ByteArray(100))
            setLastModified(i * 1_000_000L)
        }
        trimmed(made.root, 1000)
        assertEquals(5, made.root.list()!!.size)
        trimmed(made.root, 250)
        assertEquals(setOf("4.jpg", "5.jpg"), made.root.list()!!.toSet())
        // A phone that never drew a tile has no folder of them.
        trimmed(File(made.root, "none"), 0)
    }
}
