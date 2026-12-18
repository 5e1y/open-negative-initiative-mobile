package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The strip pulled: the Settings sheet half up under the finger, the photo fitted above it. */
class PullTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun editorPull() {
        paparazzi.snapshot("editor_pull") { Screen { EditorScreen(m, pull = 0.5f) } }
    }
}
