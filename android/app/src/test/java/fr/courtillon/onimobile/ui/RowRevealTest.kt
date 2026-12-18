package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The open swatch kept in view: the list moves just enough, never to centre it (owner's list, 2026-12-18). */
class RowRevealTest {
    @Test
    fun aSwatchInViewStays() = assertEquals(0, revealBy(100, 172, 8, 400))

    @Test
    fun aSwatchCutAtTheEndComesJustIn() = assertEquals(20, revealBy(348, 420, 8, 400))

    @Test
    fun aSwatchCutAtTheStartComesJustIn() = assertEquals(-30, revealBy(-22, 50, 8, 400))

    @Test
    fun aSwatchWiderThanTheListShowsItsStart() = assertEquals(10, revealBy(18, 500, 8, 400))
}
