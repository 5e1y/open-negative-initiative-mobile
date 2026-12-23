package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.held
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** What the held look's key offers, and where what a touch did is said. */
class HeldLookTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun aLookIsLaidOnAnotherPhotoAndLetGoOnItsOwn() = alone {
        val m = model(paparazzi.context)
        assertNull("nothing held", m.lookOffer)
        assertEquals(LookOffer.PASTE, held(m, 5).lookOffer)
        assertEquals(LookOffer.DROP, held(m, 3).lookOffer)
        m.dropLook()
        assertNull(m.lookOffer)
    }

    @Test
    fun aTouchIsSaidAsideOverThePhotoAndInANoticeElsewhere() = alone {
        val m = model(paparazzi.context)
        m.did("Annulé", NoticeAction.Undo {})
        assertEquals("Annulé", m.aside?.words)
        assertNull("nothing takes the photo's swipe", m.notice)
        m.asideGone(m.aside!!)
        assertNull(m.aside)
        m.grid = true
        m.did("Annulé", NoticeAction.Undo {})
        assertNull(m.aside)
        assertNotNull(m.notice?.action)
    }
}
