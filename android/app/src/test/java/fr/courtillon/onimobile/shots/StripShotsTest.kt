package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.Hand
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The strip stepped back while a dial turns: dimmed and a step away from the photo, its pad and print with it. */
class StripShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun editorStripBack() {
        val m = model(paparazzi.context)
        val hand = Hand(m, recording()).apply { turning = true }
        paparazzi.snapshot("editor_strip_back") { Screen { EditorScreen(m, hand) } }
    }
}

/** The same on a phone on its side, the column a step toward the glass's edge. */
class StripShotsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun editorStripBack() {
        val m = model(paparazzi.context)
        val hand = Hand(m, recording()).apply { turning = true }
        paparazzi.snapshot("editor_landscape_strip_back") { Screen { EditorScreen(m, hand) } }
    }
}
