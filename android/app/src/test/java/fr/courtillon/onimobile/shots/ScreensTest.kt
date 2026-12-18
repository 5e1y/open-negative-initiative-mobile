package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.ui.AccessDialog
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.Hand
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.OpeningScreen
import fr.courtillon.onimobile.ui.PreparingStep
import fr.courtillon.onimobile.ui.WindowStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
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

    /** Home over the open roll's editor, laid under it all along: the same pixels as Home alone. */
    @Test
    fun homeOverRoll() {
        m.step = Step.HOME
        paparazzi.snapshot("home_over_roll") { Screen { RollScene(m) { HomeScreen(m, {}, {}) } } }
    }

    /** Home half faded off the photo already in place under it, its strip and bar where they were. */
    @Test
    fun homeOverRollLeaving() {
        paparazzi.snapshot("home_over_roll_leaving") { Leaving(m) }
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

    /** A cold launch: the last photo where the engine will draw it, the strip on it, the bar dimmed until the roll opens. */
    @Test
    fun editorRestored() {
        restored(m)
        paparazzi.snapshot("editor_restored") { Screen { EditorScreen(m) } }
    }

    /** A cold launch on a roll still to prepare: its name over the ground, a sweep under it. */
    @Test
    fun openingUnprepared() {
        m.step = Step.OPENING
        m.live = false
        paparazzi.snapshot("opening_unprepared") { Screen { OpeningScreen(m, said = true) } }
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

    /** The panel opened from the carousel's lit row: its block unfolded, the row at the body's top, its cue held. */
    @Test
    fun panelLit() {
        litOn(m, "contrast")
        paparazzi.snapshot("panel_lit") { Screen { Cued { EditorScreen(m, sheet = true) } } }
    }

    /** The panel's end: the card with Prepare again and Reset all, the photo off its rest. */
    @Test
    fun panelFooter() {
        litOn(m, "profile")
        m.rested = false
        paparazzi.snapshot("panel_footer") { Screen { EditorScreen(m, sheet = true) } }
    }

    /** Nothing to reset: the row refused, its note saying why. */
    @Test
    fun panelFooterRested() {
        litOn(m, "profile")
        m.rested = true
        paparazzi.snapshot("panel_footer_rested") { Screen { EditorScreen(m, sheet = true) } }
    }

    /** Just reset: the notice offering to take it back. */
    @Test
    fun panelResetNotice() {
        reset(m)
        paparazzi.snapshot("panel_reset_notice") { Screen { EditorScreen(m, sheet = true) } }
    }

    /** An undo said over the photo: Temperature's name, the value it left giving way to the one restored. */
    @Test
    fun editorUndoneSlider() {
        val hand = undone(m, "temperature")
        paparazzi.snapshot("editor_undone_slider") { Screen { EditorScreen(m, hand) } }
    }

    /** A redo that moved three controls: the first in the panel's order said, the others counted. */
    @Test
    fun editorRedoneMore() {
        val hand = undone(m, "contrast", redo = true, more = 2)
        paparazzi.snapshot("editor_redone_more") { Screen { EditorScreen(m, hand) } }
    }

    /** An undo of a turn, which no panel control lays: the engine's name for it alone. */
    @Test
    fun editorUndoneNamed() {
        val hand = told(m, Told.Named("Rotation", redo = false, more = 0))
        paparazzi.snapshot("editor_undone_named") { Screen { EditorScreen(m, hand) } }
    }

    /** An undo from the panel: the sheet stays, the photo above it says the step. */
    @Test
    fun editorUndoneSheet() {
        val hand = undone(m, "temperature")
        paparazzi.snapshot("editor_undone_sheet") { Screen { EditorScreen(m, hand, sheet = true) } }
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
    fun editorRestored() {
        val m = restored(model(paparazzi.context, french = false))
        paparazzi.snapshot("editor_restored_en") { Screen { EditorScreen(m) } }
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
    fun editorRestored() {
        val m = restored(model(paparazzi.context))
        paparazzi.snapshot("editor_restored_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun openingUnprepared() {
        val m = model(paparazzi.context, step = Step.OPENING).apply { live = false }
        paparazzi.snapshot("opening_unprepared_landscape") { Screen { OpeningScreen(m, said = true) } }
    }

    @Test
    fun homeOverRoll() {
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot("home_over_roll_landscape") { Screen { RollScene(m) { HomeScreen(m, {}, {}) } } }
    }

    @Test
    fun homeOverRollLeaving() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("home_over_roll_leaving_landscape") { Leaving(m) }
    }

    @Test
    fun film() {
        val m = model(paparazzi.context, step = Step.FILM)
        paparazzi.snapshot("prepare_1_film_landscape") { Screen { Cutout { FilmStep(m) } } }
    }

    @Test
    fun window() {
        val m = model(paparazzi.context, step = Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_landscape") { Screen { WindowStep(m) } }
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

    @Test
    fun editorUndoneSlider() {
        val m = model(paparazzi.context)
        val hand = undone(m, "temperature")
        paparazzi.snapshot("editor_undone_slider_landscape") { Screen { EditorScreen(m, hand) } }
    }

    @Test
    fun editorUndoneNamed() {
        val m = model(paparazzi.context)
        val hand = told(m, Told.Named("Rotation", redo = false, more = 0))
        paparazzi.snapshot("editor_undone_named_landscape") { Screen { EditorScreen(m, hand) } }
    }

    @Test
    fun panelLit() {
        val m = litOn(model(paparazzi.context), "contrast")
        paparazzi.snapshot("panel_lit_landscape") { Screen { Cued { EditorScreen(m, sheet = true) } } }
    }

    @Test
    fun panelFooter() {
        val m = litOn(model(paparazzi.context), "profile").apply { rested = false }
        paparazzi.snapshot("panel_footer_landscape") { Screen { EditorScreen(m, sheet = true) } }
    }

    @Test
    fun panelFooterRested() {
        val m = litOn(model(paparazzi.context), "profile").apply { rested = true }
        paparazzi.snapshot("panel_footer_rested_landscape") { Screen { EditorScreen(m, sheet = true) } }
    }

    @Test
    fun panelResetNotice() {
        val m = reset(model(paparazzi.context))
        paparazzi.snapshot("panel_reset_notice_landscape") { Screen { EditorScreen(m, sheet = true) } }
    }
}

/** Prepare's first step on its side on a page tall enough to lay it whole: the flat-field's tiles run past the cutout. */
class ScreensLandscapePageTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(screenHeight = FILM_PAGE))

    @After
    fun after() = done()

    @Test
    fun film() {
        val m = model(paparazzi.context, step = Step.FILM)
        paparazzi.snapshot("prepare_1_film_landscape_page") { Screen { Cutout { FilmStep(m) } } }
    }
}

/** Prepare's whole first step on its side, in pixels. */
private const val FILM_PAGE = 1900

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
