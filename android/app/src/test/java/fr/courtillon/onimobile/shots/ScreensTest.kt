package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.roll.Ended
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ds.Grip
import fr.courtillon.onimobile.ds.WindowLook
import fr.courtillon.onimobile.ds.WindowSpecimen
import uniffi.oni_mobile_ffi.Window
import fr.courtillon.onimobile.ui.AccessDialog
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.Hand
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.PreparingStep
import fr.courtillon.onimobile.ui.WindowStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.PrepareFault
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage
import uniffi.oni_mobile_ffi.Zoom
import java.awt.image.BufferedImage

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

    /**
     * All-files access asked for: Autoriser is the one blue. The dimmed "Rouleaux" lies under the card's foot: the card
     * keeps a margin past the gutter, so its corner shows that heading's R whole, never a sliver of its stem.
     */
    @Test
    fun homeAccess() {
        m.step = Step.HOME
        paparazzi.snapshot("home_access") {
            Screen {
                HomeScreen(m, {}, {}, asking = true)
                AccessDialog({}) {}
            }
        }
    }

    /** The flat-field found by its name, alone at its size with its words: the strip folded. */
    @Test
    fun prepareFound() {
        m.step = Step.FILM
        m.allTiles()
        paparazzi.snapshot("prepare_1_found") { Screen { FilmStep(m) } }
    }

    /** Halfway through the unfold: the found photo shrinking in place, its neighbours growing in from nothing. */
    @Test
    fun prepareUnfoldHalf() {
        m.step = Step.FILM
        m.allTiles()
        paparazzi.snapshot("prepare_1_unfold_half") { Screen { FilmStep(m, unfolded = 0.5f) } }
    }

    @Test
    fun prepareStrip() {
        m.step = Step.FILM
        m.allTiles()
        paparazzi.snapshot("prepare_1_strip") { Screen { FilmStep(m, unfolded = 1f) } }
    }

    /** No file named as a flat-field: the strip open on Sans, said under it. */
    @Test
    fun prepareNone() {
        m.step = Step.FILM
        m.allTiles()
        m.flat = null
        paparazzi.snapshot("prepare_1_none") { Screen { FilmStep(m) } }
    }

    @Test
    fun prepareSheet() {
        m.step = Step.FILM
        m.allTiles()
        paparazzi.snapshot("prepare_1_sheet") { Screen { FilmStep(m, stocksOpen = true) } }
    }

    /** The film type has no stock: Continue becomes the way to choose one. */
    @Test
    fun prepareNoStock() {
        m.step = Step.FILM
        m.allTiles()
        m.stock = null
        paparazzi.snapshot("prepare_1_no_stock") { Screen { FilmStep(m) } }
    }

    @Test
    fun prepareWindow() {
        m.step = Step.WINDOW
        paparazzi.snapshot("prepare_2_window") { Screen { WindowStep(m) } }
    }

    /** Before any frame is read: the raised ground at a frame's shape, the window already over it, the key not yet lit. */
    @Test
    fun prepareWindowSkeleton() {
        m.step = Step.WINDOW
        m.frame = null
        paparazzi.snapshot("prepare_2_window_skeleton") { Screen { WindowStep(m) } }
    }

    /** The next frame read past its wait: the last one stays under the window, the counter says it is reading. */
    @Test
    fun prepareWindowReloading() {
        m.step = Step.WINDOW
        m.shown = 4
        m.frameLoading = true
        paparazzi.settled("prepare_2_window_reloading", READING_SEEN) { WindowStep(m) }
    }

    /** The right side in hand: its bar grown, the others dimmed, the veil deeper. */
    @Test
    fun prepareWindowHeldSide() {
        m.step = Step.WINDOW
        m.window = Window(0.08, 0.08, 0.80, 0.84)
        paparazzi.snapshot("prepare_2_window_held_side") { Screen { WindowStep(m, look = WindowLook(Grip.R, 1f, 1f, 1f)) } }
    }

    /** A roll of one photo and its flat-field: the counter's keys gone, their room kept, the key in the singular. */
    @Test
    fun prepareWindowOnePhoto() {
        m.step = Step.WINDOW
        m.roll = roll().copy(photos = frames.takeLast(2), prepared = listOf(true, true))
        m.flat = 1
        m.shown = 0
        paparazzi.snapshot("prepare_2_window_one_photo") { Screen { WindowStep(m) } }
    }

    /** The window step's components alone: the counter in its states. */
    @Test
    fun dsSpecimenWindow() {
        paparazzi.snapshot("ds_specimen_window") { Screen { WindowSpecimen() } }
    }

    /** A failed Prepare back on the window, on the photo shown before: the notice, and Réessayer the one blue. */
    @Test
    fun prepareWindowFailed() {
        failed(m)
        paparazzi.snapshot("prepare_2_window_failed") { Screen { WindowStep(m) } }
    }

    /** The failure's Details: the engine's words and the log, over the window step. */
    @Test
    fun prepareWindowFailedDetails() {
        failed(m)
        paparazzi.snapshot("prepare_2_window_failed_details") { Screen { WindowStep(m, detailed = true) } }
    }

    /** The roll measured but not written: the notice says so and asks only for another try. */
    @Test
    fun prepareWindowUnwritten() {
        failed(m, PrepareFault.UNWRITTEN)
        paparazzi.snapshot("prepare_2_window_unwritten") { Screen { WindowStep(m) } }
    }

    @Test
    fun prepareWindowStopped() {
        stopped(m)
        paparazzi.snapshot("prepare_2_window_stopped") { Screen { WindowStep(m) } }
    }

    @Test
    fun preparing() {
        underWay(m)
        paparazzi.snapshot("prepare_3_preparing") { Screen { PreparingStep(m) } }
    }

    /** Prepare at its end: the film run out to the flat-field's frame, marked Flat. */
    @Test
    fun preparingEnd() {
        nearlyDone(m)
        paparazzi.snapshot("prepare_3_preparing_end") { Screen { PreparingStep(m) } }
    }

    /** The stop asked for: Continuer, the safe choice, is the dialog's one blue. */
    @Test
    fun preparingStop() {
        underWay(m)
        paparazzi.snapshot(AccentGuard.STOP) { Screen { PreparingStep(m, asked = true) } }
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
        val hand = Hand(m, recording()).apply {
            listing = true
            at = 7.2f
        }
        paparazzi.snapshot("editor_carousel") { Screen { EditorScreen(m, hand) } }
    }

    /** A sideways drag turning Temperature: its own rail over the photo, in its hues. */
    @Test
    fun editorTurningSlider() {
        m.pick("temperature")
        val hand = Hand(m, recording()).apply {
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
        val hand = Hand(m, recording()).apply {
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
        paparazzi.snapshot("export_1_idle") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportRunning() {
        m.exporting = true
        m.exportNames = frames.dropLast(1)
        m.progress = exportingProgress()
        m.elapsed = 47
        paparazzi.snapshot("export_2_running") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportDone() {
        m.exported = exportedRoll()
        paparazzi.snapshot("export_3_done") { Screen { EditorScreen(m, export = true) } }
    }

    /** The design system's colours: the stack nested, its inks on each, every ramp pair, the export key at rest and sunk. */
    @Test
    fun dsColours() {
        paparazzi.snapshot("ds_colours") { Screen { Colours() } }
    }
}

/** Prepare under way: nine frames measured, their negatives orange under the mask, the seventh left out of the vote. */
private fun underWay(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    step = Step.PREPARING
    prepareBegan = android.os.SystemClock.elapsedRealtime() - 7_000
    for (i in 0 until 9) measured.add(fr.courtillon.onimobile.roll.Shown(i, negative(480, 320, i), i != 6))
    progress = Progress(9u, 24u, true, true, Stage.WAITING, null)
}

/** Prepare as its last photo lands, the film run out to the flat-field's frame. */
private fun nearlyDone(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    step = Step.PREPARING
    prepareBegan = android.os.SystemClock.elapsedRealtime() - 41_000
    for (i in 0 until 23) measured.add(fr.courtillon.onimobile.roll.Shown(i, negative(480, 320, i), i != 6))
    progress = Progress(23u, 23u, true, true, Stage.WAITING, null)
}

/** Prepare failed, its measure or else its writing, the photo shown kept and the engine's words kept for Details. */
internal fun failed(m: fr.courtillon.onimobile.roll.RollModel, kind: PrepareFault = PrepareFault.UNMEASURED) = m.apply {
    step = Step.WINDOW
    ended = Ended.FAILED
    endedKind = kind
    endedWhy = "No frame of this roll could be measured: the files could not be read, or the measuring window holds nothing to balance."
    notice = true
}

/** Prepare stopped by the person, the frame shown kept. */
internal fun stopped(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    step = Step.WINDOW
    ended = Ended.STOPPED
    notice = true
}

/** The guard's failing twins: states it must refuse, rendered but kept from the report. */
class AccentTwinsTest {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    /** The open key left blue under the access dialog: two blues, which the guard refuses. */
    @Test
    fun homeAccessWithTheKeyStillBlue() {
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot("home_access") {
            Screen {
                HomeScreen(m, {}, {})
                AccessDialog({}) {}
            }
        }
        val density = phone("fr").density.dpiValue / 160f
        assertEquals(2, AccentGuard.regions(capture.image!!, density).size)
        assertNotNull(AccentGuard.overBudget("home_access", capture.image!!, density))
    }
}

/** A handler that keeps the last frame rendered and writes nothing. */
internal class Capture : SnapshotHandler {
    var image: BufferedImage? = null

    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int) = object : SnapshotHandler.FrameHandler {
        override fun handle(image: BufferedImage) {
            this@Capture.image = image
        }

        override fun close() {}
    }

    override fun close() {}
}

/** Long enough for the counter to say it is reading. */
private const val READING_SEEN = 1500L

/** The window step in French at twice the type on a phone 360 dp wide: the key's words fall back to the verb alone, never cut. */
class ScreensFontScaleTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(xdpi = 480, ydpi = 480, density = com.android.resources.Density.create(480), fontScale = 2f))

    @After
    fun after() = done()

    @Test
    fun window() {
        val m = model(paparazzi.context, step = Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_fr_fontscale") { Screen { WindowStep(m) } }
    }
}

/** The screens whose words carry the most, in English, to judge its sentence case and its figures. */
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

    @Test
    fun home() {
        val m = model(paparazzi.context, french = false, step = Step.HOME)
        paparazzi.snapshot("home_en") { Screen { HomeScreen(m, {}, {}) } }
    }

    @Test
    fun exportDone() {
        val m = model(paparazzi.context, french = false)
        m.exported = exportedRoll()
        paparazzi.snapshot("export_3_done_en") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun windowFailed() {
        val m = failed(model(paparazzi.context, french = false))
        paparazzi.snapshot("prepare_2_window_failed_en") { Screen { WindowStep(m) } }
    }

    @Test
    fun windowStopped() {
        val m = stopped(model(paparazzi.context, french = false))
        paparazzi.snapshot("prepare_2_window_stopped_en") { Screen { WindowStep(m) } }
    }
}

/** Prepare's ends in English on a phone on its side. */
class ScreensEnglishLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("en", phoneOnItsSide("en"))

    @After
    fun after() = done()

    @Test
    fun windowFailed() {
        val m = failed(model(paparazzi.context, french = false))
        paparazzi.snapshot("prepare_2_window_failed_en_landscape") { Screen { WindowStep(m) } }
    }

    @Test
    fun windowStopped() {
        val m = stopped(model(paparazzi.context, french = false))
        paparazzi.snapshot("prepare_2_window_stopped_en_landscape") { Screen { WindowStep(m) } }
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
    fun found() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles()
        paparazzi.snapshot("prepare_1_found_landscape") { Screen { Cutout { FilmStep(m) } } }
    }

    @Test
    fun unfoldHalf() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles()
        paparazzi.snapshot("prepare_1_unfold_half_landscape") { Screen { Cutout { FilmStep(m, unfolded = 0.5f) } } }
    }

    @Test
    fun strip() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles()
        paparazzi.snapshot("prepare_1_strip_landscape") { Screen { Cutout { FilmStep(m, unfolded = 1f) } } }
    }

    @Test
    fun none() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles().apply { flat = null }
        paparazzi.snapshot("prepare_1_none_landscape") { Screen { Cutout { FilmStep(m) } } }
    }

    @Test
    fun stocks() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles()
        paparazzi.snapshot("prepare_1_sheet_landscape") { Screen { Cutout { FilmStep(m, stocksOpen = true) } } }
    }

    @Test
    fun noStock() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles().apply { stock = null }
        paparazzi.snapshot("prepare_1_no_stock_landscape") { Screen { Cutout { FilmStep(m) } } }
    }

    /** Black and white chosen: the same photo, its colour gone, in the same place. */
    @Test
    fun filmBw() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles().apply { film = Film.MONOCHROME }
        paparazzi.snapshot("prepare_1_film_bw_landscape") { Screen { Cutout { FilmStep(m) } } }
    }

    @Test
    fun window() {
        val m = model(paparazzi.context, step = Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_landscape") { Screen { WindowStep(m) } }
    }

    @Test
    fun windowOnePhoto() {
        val m = model(paparazzi.context, step = Step.WINDOW)
        m.roll = roll().copy(photos = frames.takeLast(2), prepared = listOf(true, true))
        m.flat = 1
        m.shown = 0
        paparazzi.snapshot("prepare_2_window_one_photo_landscape") { Screen { WindowStep(m) } }
    }

    /** No frame read yet: the raised ground at the frame's place, never a bar. */
    @Test
    fun windowLoading() {
        val m = model(paparazzi.context, step = Step.WINDOW).apply { frame = null }
        paparazzi.snapshot("prepare_2_window_loading_landscape") { Screen { WindowStep(m) } }
    }

    @Test
    fun windowFailed() {
        val m = failed(model(paparazzi.context))
        paparazzi.snapshot("prepare_2_window_failed_landscape") { Screen { WindowStep(m) } }
    }

    @Test
    fun windowStopped() {
        val m = stopped(model(paparazzi.context))
        paparazzi.snapshot("prepare_2_window_stopped_landscape") { Screen { WindowStep(m) } }
    }

    @Test
    fun preparing() {
        val m = underWay(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_landscape") { Screen { PreparingStep(m) } }
    }

    /** The film base asked for on its side: the key's words beside the strip. */
    @Test
    fun editorBase() {
        val m = model(paparazzi.context)
        m.photo = m.photo?.copy(awaitingBase = true)
        paparazzi.snapshot("editor_base_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun preparingEnd() {
        val m = model(paparazzi.context)
        nearlyDone(m)
        paparazzi.snapshot("prepare_3_preparing_end_landscape") { Screen { PreparingStep(m) } }
    }

    @Test
    fun preparingStop() {
        val m = underWay(model(paparazzi.context))
        paparazzi.snapshot("${AccentGuard.STOP}_landscape") { Screen { PreparingStep(m, asked = true) } }
    }

    @Test
    fun homeAccess() {
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot("home_access_landscape") {
            Screen {
                HomeScreen(m, {}, {}, asking = true)
                AccessDialog({}) {}
            }
        }
    }

    @Test
    fun export() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("export_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun dsColours() {
        paparazzi.snapshot("ds_colours_landscape") { Screen { Colours() } }
    }

    @Test
    fun sheet() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_landscape_sheet") { Screen { EditorScreen(m, sheet = true) } }
    }
}

/** Prepare on its side at 1.3 times the type: the rows scroll under a fade, the key stays whole. */
class ScreensLandscapeFontScaleTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(fontScale = 1.3f))

    @After
    fun after() = done()

    @Test
    fun film() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles()
        paparazzi.snapshot("prepare_1_film_landscape_fontscale") { Screen { Cutout { FilmStep(m) } } }
    }

    @Test
    fun window() {
        val m = model(paparazzi.context, step = Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_landscape_fontscale") { Screen { WindowStep(m) } }
    }
}

/** The film beside both steps lies in the same place to the pixel: the step changes only the column. */
class PaneParityTest {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phoneOnItsSide("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    @Test
    fun theFilmHoldsItsPlace() {
        val first = model(paparazzi.context, step = Step.FILM)
        paparazzi.snapshot("parity_film") { Screen { FilmStep(first) } }
        val film = capture.image!!
        val second = model(paparazzi.context, step = Step.WINDOW)
        paparazzi.snapshot("parity_window") { Screen { WindowStep(second) } }
        val window = capture.image!!
        // Inside the measuring window the photo is bare in both steps: the same pixels say it did not move.
        val (x0, x1) = (film.width * 0.2).toInt() to (film.width * 0.4).toInt()
        val (y0, y1) = (film.height * 0.3).toInt() to (film.height * 0.55).toInt()
        for (y in y0 until y1) for (x in x0 until x1) assertEquals("($x, $y)", film.getRGB(x, y), window.getRGB(x, y))
    }
}

/** A phone of 360 dp: the longest French question breaks before its words, never before its mark. */
class ScreensNarrowTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = NARROW))

    @After
    fun after() = done()

    @Test
    fun preparingStop() {
        val m = underWay(model(paparazzi.context))
        paparazzi.snapshot("${AccentGuard.STOP}_narrow") { Screen { PreparingStep(m, asked = true) } }
    }
}

/** 360 dp at 2.625. */
private const val NARROW = 945
