package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPaper
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketTint
import fr.courtillon.onimobile.shots.Memory
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pocket each roll wears: drawn once at random, then kept until a hand changes it. */
class PocketLooksTest {
    private val prefs = Memory()

    @Test
    fun aRollKeepsThePocketItWasDrawn() {
        val first = PocketLooks(prefs, Random(1)).of("/a")
        // The app opened again, its dice elsewhere: the same pocket.
        assertEquals(first, PocketLooks(prefs, Random(99)).of("/a"))
        // Twin: a roll never kept is drawn by those dice.
        assertNotEquals(first, PocketLooks(Memory(), Random(99)).of("/a"))
    }

    @Test
    fun newRollsAreDrawnFromEveryShapePaperAndColour() {
        val looks = PocketLooks(prefs, Random(4))
        val drawn = List(400) { looks.of("/$it") }
        assertEquals(PocketShape.entries.toSet(), drawn.map { it.shape }.toSet())
        assertEquals(PocketPaper.entries.toSet(), drawn.map { it.paper }.toSet())
        assertEquals(PocketTint.entries.toSet(), drawn.map { it.tint }.toSet())
    }

    @Test
    fun aPocketDressedByHandIsItsRollsAlone() {
        val looks = PocketLooks(prefs, Random(2))
        val other = looks.of("/b")
        val mine = PocketLook(PocketShape.STRING, PocketPaper.KRAFT, PocketTint.BARE)
        looks.set("/a", mine)
        assertEquals(mine, looks.of("/a"))
        assertEquals(mine, PocketLooks(prefs).of("/a"))
        assertEquals(other, looks.of("/b"))
    }

    @Test
    fun aRollFoundElsewhereKeepsItsPocketAndAForgottenOneLeavesNone() {
        val looks = PocketLooks(prefs, Random(3))
        val mine = looks.of("/old")
        rehome(prefs, "/old", "/new", listOf("/new"))
        assertEquals(mine, looks.of("/new"))
        forget(prefs, "/new", emptyList())
        assertNull(prefs.getString("pocket:/new", null))
    }

    @Test
    fun aLookIsReadBackWholeOrNotAtAll() {
        for (shape in PocketShape.entries) for (paper in PocketPaper.entries) PocketLook(shape, paper, PocketTint.BLACK).let { assertEquals(it, PocketLook.parse(it.text())) }
        for (odd in listOf(null, "", "STRING", "STRING;KRAFT", "STRING;KRAFT;PINK", "SACK;KRAFT;BARE")) assertNull(PocketLook.parse(odd))
        assertTrue(PocketLook.parse("STRING;KRAFT;BARE") != null)
    }
}
