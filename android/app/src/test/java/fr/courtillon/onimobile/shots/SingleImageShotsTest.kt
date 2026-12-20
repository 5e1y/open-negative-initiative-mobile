package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A colour roll prepared as single images: Prepare's one key, the offer to measure the roll, the colour profile. */
class SingleImageShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** A colour roll's film step ends on Prepare, no window after it. */
    @Test
    fun prepareSingle() {
        m.step = Step.FILM
        m.allTiles()
        paparazzi.snapshot("prepare_single") { Screen { FilmStep(m) } }
    }

    /** A roll on the generic film, its base answered: the offer at the photo's foot, the profile beside the base. */
    @Test
    fun editorAccuracy() {
        m.photo = m.photo!!.copy(profiled = true, generic = true, measured = false)
        assertTrue(m.accuracyOffered)
        paparazzi.snapshot("editor_accuracy") { Screen { EditorScreen(m) } }
    }

    /** Twin: measured, dismissed or still asking its base, the roll is offered nothing. */
    @Test
    fun theOfferGoesOnceMeasuredDismissedOrAsked() {
        m.photo = m.photo!!.copy(profiled = true, generic = false, measured = true)
        assertFalse(m.accuracyOffered)
        m.photo = m.photo!!.copy(generic = true, measured = false, awaitingBase = true)
        assertFalse(m.accuracyOffered)
        m.photo = m.photo!!.copy(awaitingBase = false)
        assertTrue(m.accuracyOffered)
        m.dismissAccuracy()
        assertFalse(m.accuracyOffered)
    }
}
