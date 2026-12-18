package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage

/** Nine photos of 23 written and the tenth being developed: the ring stands at two fifths. */
private fun twoFifths() = Progress(done = 9u, total = 23u, running = true, begun = true, stage = Stage.RENDERING, at = 9u)

/** The roll stopped by the hand after its ninth photo. */
private fun stoppedRoll() = exportedRoll().let { it.copy(files = it.files.take(9), photos = it.photos.take(9), stopped = true) }

/** The export key's ring while the roll's export runs behind the editor, at its end, and halted; the sheet over a running export. */
class ExportRingTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun ring() {
        exportShot(exportJob(m, progress = twoFifths()))
        paparazzi.snapshot("editor_export_ring") { Screen { EditorScreen(m) } }
    }

    @Test
    fun doneCheck() {
        exportShot(exportJob(m, ended = exportedRoll()))
        paparazzi.snapshot("editor_export_done_check") { Screen { EditorScreen(m) } }
    }

    @Test
    fun stopped() {
        exportShot(exportJob(m, ended = stoppedRoll()))
        paparazzi.snapshot("editor_export_stopped") { Screen { EditorScreen(m) } }
    }

    /** The sheet over a running export: a tap on the photo closes it, the export running on. */
    @Test
    fun runningSheet() {
        exportShot(exportJob(m, progress = twoFifths()))
        paparazzi.snapshot("export_running_sheet") { Screen { EditorScreen(m, export = true) } }
    }

    /** What the hand stopped, as its sheet sums it up. */
    @Test
    fun stoppedSheet() {
        exportShot(exportJob(m, ended = stoppedRoll()))
        paparazzi.snapshot("export_stopped_sheet") { Screen { EditorScreen(m, export = true) } }
    }
}

/** The same ring on the rail's key, the phone on its side. */
class ExportRingLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun ring() {
        exportShot(exportJob(m, progress = twoFifths()))
        paparazzi.snapshot("editor_export_ring_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun doneCheck() {
        exportShot(exportJob(m, ended = exportedRoll()))
        paparazzi.snapshot("editor_export_done_check_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun stopped() {
        exportShot(exportJob(m, ended = stoppedRoll()))
        paparazzi.snapshot("editor_export_stopped_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun runningSheet() {
        exportShot(exportJob(m, progress = twoFifths()))
        paparazzi.snapshot("export_running_sheet_landscape") { Screen { EditorScreen(m, export = true) } }
    }
}
