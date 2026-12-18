package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Whisper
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
import uniffi.oni_mobile_ffi.Control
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

    /** The first lesson over the photo's foot, the first time it opens: a vertical slide picks a setting. */
    @Test
    fun editorLessonWalk() {
        val m = model(paparazzi.context, learnt = 0).apply { waiting = null }
        paparazzi.snapshot("editor_lesson_walk") { Screen { EditorScreen(m, telling(m)) } }
    }

    /** The second lesson, once the carousel was walked: a sideways slide turns the dial it took, named. */
    @Test
    fun editorLessonTurn() {
        val m = model(paparazzi.context, learnt = 1).apply { waiting = null }
        m.pick("temperature")
        paparazzi.snapshot("editor_lesson_turn") { Screen { EditorScreen(m, telling(m)) } }
    }

    /** A whisper under the bar after a few edits on a photo never held: hold it to see before. */
    @Test
    fun editorWhisper() {
        whispering(m)
        paparazzi.snapshot("editor_whisper") { Screen { EditorScreen(m) } }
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

    /** The column at the roll's first row: the window's upper slots simply empty, the mask still on. */
    @Test
    fun editorCarouselEnd() {
        val hand = Hand(m, recording()).apply {
            listing = true
            at = 0f
        }
        paparazzi.snapshot("editor_carousel_end") { Screen { EditorScreen(m, hand) } }
    }

    /** The column at the roll's last row: its lower slots empty. */
    @Test
    fun editorCarouselLast() {
        val hand = Hand(m, recording()).apply {
            listing = true
            at = all().lastIndex.toFloat()
        }
        paparazzi.snapshot("editor_carousel_last") { Screen { EditorScreen(m, hand) } }
    }

    /** An upright photo: past the band round the lens, its top and bottom seen through the floor alone. */
    @Test
    fun editorCarouselUpright() {
        m.picture = placeholder(600, 900)
        val hand = Hand(m, recording()).apply {
            listing = true
            at = 7.2f
        }
        paparazzi.snapshot("editor_carousel_upright") { Screen { EditorScreen(m, hand) } }
    }

    /** Temperature in the lens, read bare with its lean as the engine writes it in French, never in EV. */
    @Test
    fun editorCarouselColour() {
        val hand = Hand(m, recording()).apply {
            listing = true
            at = all().indexOfFirst { it.id == "temperature" }.toFloat()
        }
        paparazzi.snapshot("editor_carousel_colour") { Screen { EditorScreen(m, hand) } }
    }

    /** The column caught mid-glide, a row split cleanly at the lens's edge: lit inside it, quiet outside. */
    @Test
    fun editorCarouselGlide() {
        val hand = Hand(m, recording()).apply {
            listing = true
            at = 7.4f
        }
        paparazzi.snapshot("editor_carousel_glide") { Screen { EditorScreen(m, hand) } }
    }

    /** A long label ellipsized before the value's column, the spine kept straight. */
    @Test
    fun editorCarouselLong() {
        m.blocks = m.blocks.map { b ->
            b.copy(controls = b.controls.map { c -> if (c is Control.Slider && c.id == "highlights") c.copy(label = "Récupération des hautes lumières du négatif") else c })
        }
        val hand = Hand(m, recording()).apply {
            listing = true
            at = all().indexOfFirst { it.id == "highlights" }.toFloat()
        }
        paparazzi.snapshot("editor_carousel_long") { Screen { EditorScreen(m, hand) } }
    }

    /** A sideways drag turning Temperature: its rail in a capsule over the photo, its hues whole only round the knob. */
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

    /** A sideways drag on the camera matrix: a bare switch in the capsule, of the slider's height. */
    @Test
    fun editorTurningSwitch() {
        m.pick("camera_matrix")
        val hand = Hand(m, recording()).apply {
            turning = true
            shown = true
            aimed = 1
        }
        paparazzi.snapshot("editor_turning_switch") { Screen { EditorScreen(m, hand) } }
    }

    /** A sideways drag along the balance's keys, Soft lit by a detent. */
    @Test
    fun editorTurningKeys() {
        m.pick("balance")
        val hand = Hand(m, recording()).apply {
            turning = true
            shown = true
            aimed = 2
        }
        paparazzi.snapshot("editor_turning_keys") { Screen { EditorScreen(m, hand) } }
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

    /** Temperature in the lens as the engine writes it in English: its lean and a point for the decimal mark. */
    @Test
    fun carouselColour() {
        val m = model(paparazzi.context, french = false)
        val hand = Hand(m, recording()).apply {
            listing = true
            at = all().indexOfFirst { it.id == "temperature" }.toFloat()
        }
        paparazzi.snapshot("editor_carousel_colour_en") { Screen { EditorScreen(m, hand) } }
    }

    @Test
    fun exportDone() {
        val m = model(paparazzi.context, french = false)
        m.exported = exportedRoll()
        paparazzi.snapshot("export_3_done_en") { Screen { EditorScreen(m, export = true) } }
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

    /** The column on its side: led from the rail, the band held to it, the photo's right nearly bare. */
    @Test
    fun carousel() {
        val m = model(paparazzi.context)
        val hand = Hand(m, recording()).apply {
            listing = true
            at = 7.2f
        }
        paparazzi.snapshot("editor_carousel_landscape") { Screen { EditorScreen(m, hand) } }
    }

    /** Each kind of dial turned on a phone on its side: the capsule centred over the photo area, one height. */
    @Test
    fun editorTurning() {
        for ((id, name, aim) in listOf(Triple("temperature", "slider", -1), Triple("profile", "choice", 1), Triple("camera_matrix", "switch", 1), Triple("balance", "keys", 2))) {
            val m = model(paparazzi.context)
            m.pick(id)
            val hand = Hand(m, recording()).apply {
                turning = true
                shown = true
                if (aim >= 0) aimed = aim else live = 0.31f
            }
            paparazzi.snapshot("editor_turning_${name}_landscape") { Screen { EditorScreen(m, hand) } }
        }
    }

    @Test
    fun editorLessonWalk() {
        val m = model(paparazzi.context, learnt = 0).apply { waiting = null }
        paparazzi.snapshot("editor_lesson_walk_landscape") { Screen { EditorScreen(m, telling(m)) } }
    }

    @Test
    fun editorLessonTurn() {
        // A dial whose own name holds an arrow: only the lesson's is drawn.
        val m = model(paparazzi.context, learnt = 1).apply { waiting = null }
        m.pick("filtration.red")
        paparazzi.snapshot("editor_lesson_turn_landscape") { Screen { EditorScreen(m, telling(m)) } }
    }

    @Test
    fun editorWhisper() {
        val m = whispering(model(paparazzi.context), Whisper.FULL)
        paparazzi.snapshot("editor_whisper_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun home() {
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot("home_landscape") { Screen { HomeScreen(m, {}, {}) } }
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
