package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.LIKE
import fr.courtillon.onimobile.roll.likeness
import fr.courtillon.onimobile.roll.namesOf
import fr.courtillon.onimobile.roll.recover
import fr.courtillon.onimobile.roll.rehome
import fr.courtillon.onimobile.roll.rehomed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** A roll found again in another folder: told from another roll's, then all that was kept of it follows it. */
class RelinkTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val prefs by lazy { FakeApp(paparazzi.context).getSharedPreferences("roll", 0) }

    @Test
    fun aFolderHoldingFewOfTheRollsPhotosIsAsked() {
        val names = listOf("a.CR3", "b.CR3", "c.CR3", "d.CR3")
        assertTrue(likeness(names, arrayOf("a.CR3", "x.CR3")) < LIKE)
        assertTrue(likeness(names, null) < LIKE)
        // Half of them is enough: a roll culled since is still the roll.
        assertFalse(likeness(names, arrayOf("a.CR3", "b.CR3", "x.CR3")) < LIKE)
        // A roll whose names were never kept cannot be told: nothing is asked.
        assertFalse(likeness(emptyList(), arrayOf("x.CR3")) < LIKE)
    }

    @Test
    fun theRollKeepsItsPlace() {
        assertEquals(listOf("x", "new", "y"), rehomed(listOf("x", "old", "y"), "old", "new"))
        // A folder already listed is listed once, where the roll stood.
        assertEquals(listOf("x", "new"), rehomed(listOf("new", "x", "old"), "old", "new"))
        assertEquals(listOf("x", "old"), rehomed(listOf("x", "old"), "old", "old"))
    }

    @Test
    fun whatWasKeptFollowsTheRoll() {
        prefs.edit()
            .putString("folder", "old").putString("meta:old", "24;24").putInt("photo:old", 7).putString("names:old", "a\nb")
            .putString("meta:y", "36;0").putInt("photo:y", 2)
            .apply()
        val rolls = rehomed(listOf("x", "old", "y"), "old", "new")
        rehome(prefs, "old", "new", rolls)
        assertEquals("x\nnew\ny", prefs.getString("rolls", null))
        assertEquals("new", prefs.getString("folder", null))
        assertEquals("24;24", prefs.getString("meta:new", null))
        assertEquals(7, prefs.getInt("photo:new", -1))
        assertEquals(listOf("a", "b"), namesOf(prefs, "new"))
        for (key in listOf("meta:old", "photo:old", "names:old")) assertFalse(key, prefs.contains(key))
        // Twin: another roll's keys stay under its own path.
        assertEquals("36;0", prefs.getString("meta:y", null))
        assertEquals(2, prefs.getInt("photo:y", -1))
    }

    @Test
    fun theLastRollStaysTheLastWhenAnotherIsFound() {
        prefs.edit().putString("folder", "x").putString("meta:old", "24;24").apply()
        rehome(prefs, "old", "new", listOf("x", "new"))
        assertEquals("x", prefs.getString("folder", null))
        assertNull(prefs.getString("meta:old", null))
    }

    @Test
    fun itsCoverFollowsIt() {
        val root = File("build/relink-test").apply { deleteRecursively() }
        val (from, to) = File(root, "old").apply { mkdirs() } to File(root, "new").apply { mkdirs() }
        File(from, "0.jpg").writeText("cover")
        File(to, "1.jpg").writeText("stale")
        recover(from, to)
        assertEquals("cover", File(to, "0.jpg").readText())
        assertFalse(File(to, "1.jpg").exists())
        assertFalse(from.exists())
        // A roll never left has no cover: nothing is made for it.
        recover(File(root, "none"), File(root, "other"))
        assertFalse(File(root, "other").exists())
        root.deleteRecursively()
    }
}
