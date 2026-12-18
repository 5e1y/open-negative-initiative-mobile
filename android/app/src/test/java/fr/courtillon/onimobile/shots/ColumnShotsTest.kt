package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The editor's side layout on a phone on its side, in the states the screens' own shots leave out. */
class ColumnLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    /** The film base still asked for: its request leads the panel's list. */
    @Test
    fun base() {
        val m = model(paparazzi.context)
        m.photo = m.photo?.copy(awaitingBase = true)
        paparazzi.snapshot("editor_landscape_base") { Screen { EditorScreen(m) } }
    }

    /** An export under way on its side: its sheet in the side pane, Export's disc sunk. */
    @Test
    fun exportRunning() {
        val m = model(paparazzi.context)
        exportShot(exportJob(m, progress = exportingProgress()))
        paparazzi.snapshot("export_landscape_running") { Screen { EditorScreen(m, export = true) } }
    }
}

/** A small phone on its side, its window under 640 dp: the side layout in its compact form. */
class ColumnNarrowTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(screenWidth = 1600, screenHeight = 760))

    @After
    fun after() = done()

    @Test
    fun narrow() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_landscape_narrow") { Screen { EditorScreen(m) } }
    }
}
