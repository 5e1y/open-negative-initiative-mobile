package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** An unfolded book upright, 673 by 841 dp: the tools, Prepare's form and Export's sheet at a phone's measure. */
class WideCapShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = 1767, screenHeight = 2208))

    @After
    fun after() = done()

    @Test
    fun foldable() {
        paparazzi.snapshot("foldable_editor") { Screen { EditorScreen(model(paparazzi.context)) } }
        paparazzi.snapshot("foldable_export") { Screen { EditorScreen(model(paparazzi.context), export = true) } }
        paparazzi.snapshot("foldable_prepare") { Screen { FilmStep(model(paparazzi.context, step = Step.FILM)) } }
    }
}
