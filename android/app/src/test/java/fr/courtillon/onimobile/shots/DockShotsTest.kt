package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The island on a phone on its side, in the states the screens' own shots leave out. */
class DockLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    /** Settings while the film base is still asked for: its card leads the panel's list. */
    @Test
    fun sheetBase() {
        val m = model(paparazzi.context)
        m.photo = m.photo?.copy(awaitingBase = true)
        paparazzi.snapshot("editor_landscape_sheet_base") { Screen { EditorScreen(m, sheet = true) } }
    }

    /** An export under way in the island: Stop in the keys' place, the roll's row held, the rail's key sunk. */
    @Test
    fun exportRunning() {
        val m = model(paparazzi.context)
        m.exporting = true
        m.exportNames = frames.dropLast(1)
        m.progress = exportingProgress()
        m.elapsed = 47
        paparazzi.snapshot("export_landscape_running") { Screen { EditorScreen(m, export = true) } }
    }
}

/** A small phone on its side, its window under 640 dp: the narrow island leaves the photo its room. */
class DockNarrowTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(screenWidth = 1600, screenHeight = 760))

    @After
    fun after() = done()

    @Test
    fun sheet() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_landscape_sheet_narrow") { Screen { EditorScreen(m, sheet = true) } }
    }
}
