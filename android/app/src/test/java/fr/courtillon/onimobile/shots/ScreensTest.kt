package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.ExportSheet
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.Hand
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.PreparingStep
import fr.courtillon.onimobile.ui.WindowStep
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage
import uniffi.oni_mobile_ffi.Zoom

/** Every screen of the app in French, rendered by layoutlib on the JVM: `gradle :app:recordPaparazziDebug`. */
class ScreensTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun home() {
        m.step = Step.HOME
        paparazzi.snapshot("home") { Screen { HomeScreen(m, {}, {}) } }
    }

    @Test
    fun homeEmpty() {
        m.step = Step.HOME
        m.rolls = emptyList()
        paparazzi.snapshot("home_empty") { Screen { HomeScreen(m, {}, {}) } }
    }

    @Test
    fun homeBusy() {
        m.step = Step.HOME
        m.busy = true
        paparazzi.snapshot("home_busy") { Screen { HomeScreen(m, {}, {}) } }
    }

    @Test
    fun prepareFilm() {
        m.step = Step.FILM
        paparazzi.snapshot("prepare_1_film") { Screen { FilmStep(m) } }
    }

    @Test
    fun prepareFilmStocksOpen() {
        m.step = Step.FILM
        paparazzi.snapshot("prepare_1_film_stocks_open") { Screen { FilmStep(m, stocksOpen = true) } }
    }

    @Test
    fun prepareFilmNoFlat() {
        m.step = Step.FILM
        m.flat = null
        paparazzi.snapshot("prepare_1_film_no_flat") { Screen { FilmStep(m) } }
    }

    @Test
    fun prepareWindow() {
        m.step = Step.WINDOW
        paparazzi.snapshot("prepare_2_window") { Screen { WindowStep(m) } }
    }

    @Test
    fun prepareWindowLoading() {
        m.step = Step.WINDOW
        m.frame = null
        paparazzi.snapshot("prepare_2_window_loading") { Screen { WindowStep(m) } }
    }

    @Test
    fun preparing() {
        m.step = Step.PREPARING
        m.prepareBegan = android.os.SystemClock.elapsedRealtime() - 7_000
        // Nine frames measured, their negatives orange under the mask, the seventh left out of the roll's vote.
        for (i in 0 until 9) m.measured.add(fr.courtillon.onimobile.roll.Shown(i, negative(480, 320, i), i != 6))
        m.progress = Progress(9u, 24u, true, Stage.WAITING)
        paparazzi.snapshot("prepare_3_preparing") { Screen { PreparingStep(m) } }
    }

    @Test
    fun editor() {
        paparazzi.snapshot("editor") { Screen { EditorScreen(m) } }
    }

    /** The gestures said over the photo, the first time it opens. */
    @Test
    fun editorHint() {
        m.taught = false
        m.waiting = null
        paparazzi.snapshot("editor_hint") { Screen { EditorScreen(m) } }
    }

    /** A vertical drag held between two rows: every parameter over the dimmed photo, Contrast lit. */
    @Test
    fun editorCarousel() {
        val hand = Hand(m).apply {
            listing = true
            at = 7.2f
        }
        paparazzi.snapshot("editor_carousel") { Screen { EditorScreen(m, hand) } }
    }

    /** A sideways drag turning Temperature: its own rail over the photo, in its hues. */
    @Test
    fun editorTurningSlider() {
        m.pick("temperature")
        val hand = Hand(m).apply {
            turning = true
            shown = true
            live = 0.31f
        }
        paparazzi.snapshot("editor_turning_slider") { Screen { EditorScreen(m, hand) } }
    }

    /** A sideways drag through a choice's options, the next one lit by a detent. */
    @Test
    fun editorTurningChoice() {
        m.pick("profile")
        val hand = Hand(m).apply {
            turning = true
            shown = true
            aimed = 1
        }
        paparazzi.snapshot("editor_turning_choice") { Screen { EditorScreen(m, hand) } }
    }

    /** The bar's Settings key: the whole panel in a sheet under the photo. */
    @Test
    fun editorSheet() {
        paparazzi.snapshot("editor_sheet") { Screen { EditorScreen(m, sheet = true) } }
    }

    /** The sheet with the colour's blocks folded, so the roll's (Filtration, the camera matrix switch, a choice) come up. */
    @Test
    fun editorSheetFilmBlocks() {
        m.folded = setOf("Couleur", "Lumière")
        paparazzi.snapshot("editor_sheet_film_blocks") { Screen { EditorScreen(m, sheet = true) } }
    }

    /** The photo on the engine's surface, its tile standing in: the Before badge and the zoom readout over it. */
    @Test
    fun editorBefore() {
        m.pictures = false
        m.waiting = 3
        m.tiles[3] = placeholder(900, 600)
        m.comparing = true
        m.zoom = Zoom(fitted = false, scale = 0.5)
        m.zoomTold = 1
        paparazzi.snapshot("editor_before_badge") { Screen { EditorScreen(m) } }
    }

    @Test
    fun editorBase() {
        m.photo = m.photo?.copy(awaitingBase = true)
        paparazzi.snapshot("editor_base") { Screen { EditorScreen(m) } }
    }

    @Test
    fun exportIdle() {
        paparazzi.snapshot("export_1_idle") { Screen { Sheet() } }
    }

    @Test
    fun exportRunning() {
        m.exporting = true
        m.exportNames = frames.dropLast(1)
        m.progress = exportingProgress()
        m.elapsed = 47
        paparazzi.snapshot("export_2_running") { Screen { Sheet() } }
    }

    @Test
    fun exportDone() {
        m.exported = exportedRoll()
        paparazzi.snapshot("export_3_done") { Screen { Sheet() } }
    }

    /** The sheet over the editor, as the editor lays it once Export is pressed. */
    @Composable
    private fun Sheet() = Box(Modifier.fillMaxSize()) {
        EditorScreen(m)
        ExportSheet(m) {}
    }
}

/** The editor in English, once. */
class ScreensEnglishTest {
    @get:Rule
    val paparazzi = paparazzi("en")

    @After
    fun after() = done()

    @Test
    fun editor() {
        val m = model(paparazzi.context, french = false)
        paparazzi.snapshot("editor_en") { Screen { EditorScreen(m) } }
    }
}

/** The editor on a phone on its side, the strip down the photo's right edge. */
class ScreensLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun editor() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun home() {
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot("home_landscape") { Screen { HomeScreen(m, {}, {}) } }
    }

    @Test
    fun film() {
        val m = model(paparazzi.context, step = Step.FILM)
        paparazzi.snapshot("prepare_1_film_landscape") { Screen { FilmStep(m) } }
    }

    @Test
    fun window() {
        val m = model(paparazzi.context, step = Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_landscape") { Screen { WindowStep(m) } }
    }

    @Test
    fun preparing() {
        val m = model(paparazzi.context, step = Step.PREPARING)
        m.prepareBegan = android.os.SystemClock.elapsedRealtime() - 7_000
        for (i in 0 until 9) m.measured.add(fr.courtillon.onimobile.roll.Shown(i, negative(480, 320, i), i != 6))
        m.progress = Progress(9u, 24u, true, Stage.WAITING)
        paparazzi.snapshot("prepare_3_preparing_landscape") { Screen { PreparingStep(m) } }
    }

    @Test
    fun export() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("export_landscape") { Screen { Box(Modifier.fillMaxSize()) { EditorScreen(m); ExportSheet(m) {} } } }
    }

    @Test
    fun sheet() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_landscape_sheet") { Screen { EditorScreen(m, sheet = true) } }
    }
}
