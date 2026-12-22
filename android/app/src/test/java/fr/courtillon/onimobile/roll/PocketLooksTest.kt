package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPaper
import fr.courtillon.onimobile.ds.PocketShape
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pocket each roll wears: drawn once at random, then kept until a hand changes it. */
class PocketLooksTest {
    private val prefs = Prefs()

    @Test
    fun aRollKeepsThePocketItWasDrawn() {
        val first = PocketLooks(prefs, Random(1)).of("/a")
        // The app opened again, its dice elsewhere: the same pocket.
        assertEquals(first, PocketLooks(prefs, Random(99)).of("/a"))
        // Twin: a roll never kept is drawn by those dice.
        assertNotEquals(first, PocketLooks(Prefs(), Random(99)).of("/a"))
    }

    @Test
    fun newRollsAreDrawnFromEveryShapeAndPaper() {
        val looks = PocketLooks(prefs, Random(4))
        val drawn = List(400) { looks.of("/$it") }
        assertEquals(PocketShape.entries.toSet(), drawn.map { it.shape }.toSet())
        assertEquals(PocketPaper.entries.toSet(), drawn.map { it.paper }.toSet())
    }

    @Test
    fun aPocketDressedByHandIsItsRollsAlone() {
        val looks = PocketLooks(prefs, Random(2))
        val other = looks.of("/b")
        val mine = PocketLook(PocketShape.STRING, PocketPaper.KRAFT)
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
        for (shape in PocketShape.entries) for (paper in PocketPaper.entries) PocketLook(shape, paper).let { assertEquals(it, PocketLook.parse(it.text())) }
        for (odd in listOf(null, "", "STRING", "STRING;FELT", "SACK;KRAFT")) assertNull(PocketLook.parse(odd))
        // One kept with a colour of its own takes its film's: only its shape and paper are read.
        for (tint in listOf("FILM", "BARE", "BLACK")) assertEquals(PocketLook(PocketShape.STRING, PocketPaper.KRAFT), PocketLook.parse("STRING;KRAFT;$tint"))
    }

    @Test
    fun aDrawInTheWorkshopIsNeverOfTheShapeItLeaves() {
        val dice = Random(4)
        val drawn = List(200) { PocketLook.drawn(dice, but = PocketShape.STRING).shape }.toSet()
        assertEquals(PocketShape.entries.toSet() - PocketShape.STRING, drawn)
        // Twin: with none to leave, it is drawn like the others.
        assertEquals(PocketShape.entries.toSet(), List(200) { PocketLook.drawn(dice).shape }.toSet())
    }
}
