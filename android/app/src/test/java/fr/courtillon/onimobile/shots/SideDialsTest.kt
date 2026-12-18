package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.Hand
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The carousel and the turned dial's readout on a phone on its side. */
class SideDialsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** The column beside the rail, the rows the short stage holds round the lens. */
    @Test
    fun carousel() {
        val hand = Hand(m, recording()).apply {
            listing = true
            at = 7.2f
        }
        paparazzi.snapshot("editor_carousel_landscape") { Screen { EditorScreen(m, hand) } }
    }

    /** A thumb turning Temperature from the right half: the capsule slid to the left, clear of the foot. */
    @Test
    fun turningSlider() {
        m.pick("temperature")
        val hand = Hand(m, recording()).apply {
            turning = true
            shown = true
            live = 0.31f
            turnSide = 1
        }
        paparazzi.snapshot("editor_turning_slider_landscape") { Screen { EditorScreen(m, hand) } }
    }

    /** A choice turned from the left half: the capsule slid to the right. */
    @Test
    fun turningChoice() {
        m.pick("profile")
        val hand = Hand(m, recording()).apply {
            turning = true
            shown = true
            aimed = 1
            turnSide = -1
        }
        paparazzi.snapshot("editor_turning_choice_landscape") { Screen { EditorScreen(m, hand) } }
    }

    /** Beside the docked panel the stage is narrow: the slide stops a gutter short of its edge. */
    @Test
    fun turningBesideThePanel() {
        m.pick("temperature")
        val hand = Hand(m, recording()).apply {
            turning = true
            shown = true
            live = 0.31f
            turnSide = 1
        }
        paparazzi.snapshot("editor_landscape_sheet_turning") { Screen { EditorScreen(m, hand, sheet = true) } }
    }
}
