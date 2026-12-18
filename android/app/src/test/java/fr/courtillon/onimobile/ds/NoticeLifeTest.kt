package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Test

/** How long a notice stays: a short line, a long one, one with an action. */
class NoticeLifeTest {
    @Test
    fun aShortLineStays2400() = assertEquals(2400L, noticeLife("Base film pointée", action = false))

    @Test
    fun aLineOver40CharactersStays3200() {
        assertEquals(3200L, noticeLife("x".repeat(41), action = false))
        // Twin: forty characters are still a short line.
        assertEquals(2400L, noticeLife("x".repeat(40), action = false))
    }

    @Test
    fun aNoticeWithAnActionStays4000() = assertEquals(4000L, noticeLife("Retiré de l’accueil", action = true))
}
