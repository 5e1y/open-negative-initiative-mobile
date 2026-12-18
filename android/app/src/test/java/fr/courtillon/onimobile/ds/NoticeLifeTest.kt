package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Test

/** How long a snackbar stays (direction §4.14): four seconds, six with an action, whatever its length. */
class NoticeLifeTest {
    @Test
    fun aLineStaysFourSeconds() {
        assertEquals(4000L, noticeLife("Base film pointée", action = false))
        assertEquals(4000L, noticeLife("x".repeat(41), action = false))
    }

    @Test
    fun aSnackbarWithAnActionStaysSixSeconds() = assertEquals(6000L, noticeLife("Retiré de l’accueil", action = true))
}
