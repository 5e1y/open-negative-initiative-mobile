package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ds.LoupeProbe
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.WindowStep
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The measuring window with its bottom right corner in hand: the loupe above the thumb, leaning into the frame. */
class WindowLoupeTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun loupe() {
        val m = model(paparazzi.context, step = Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_loupe") { Screen { WindowStep(m, held = LoupeProbe(right = true, bottom = true)) } }
    }
}

/** On its side, the top left corner in hand under the screen's top: no room above, the loupe beside the thumb. */
class WindowLoupeLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun loupe() {
        val m = model(paparazzi.context, step = Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_loupe_landscape") { Screen { WindowStep(m, held = LoupeProbe(right = false, bottom = false)) } }
    }
}
