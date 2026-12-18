package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.roll.Step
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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

    /** The roll's first frame open: it rests in the strip's gate, nothing faded before it. */
    @Test
    fun editorFirst() {
        m.opened(0)
        paparazzi.snapshot("editor_first") { Screen { EditorScreen(m) } }
    }

    /** The roll's last frame open: in the gate too, nothing faded past it. */
    @Test
    fun editorLast() {
        m.opened(frames.lastIndex)
        paparazzi.snapshot("editor_last") { Screen { EditorScreen(m) } }
    }

    /** A roll of one photo: one tile in the middle, no fade. */
    @Test
    fun editorSingle() {
        m.single()
        paparazzi.snapshot("editor_single") { Screen { EditorScreen(m) } }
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

    /** Work under way: the photo left clean, the work signal along the bar's foot. */
    @Test
    fun editorBusy() {
        m.busy = true
        m.signalling = true
        paparazzi.snapshot("editor_busy") { Screen { EditorScreen(m) } }
    }

    /** The photo on the engine's surface, its first frame landed: the Before badge and the zoom readout over it. */
    @Test
    fun editorBefore() {
        m.pictures = false
        m.waiting = null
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

/** The pictures' stage keeps the canvas round a picture narrower than it, After and Before alike. */
class StageGroundTest {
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

    @Test
    fun theGroundRoundThePictureIsTheCanvasInAfterAndBefore() {
        val m = model(paparazzi.context)
        m.before = placeholder(900, 600, grey = 0x50)
        val centres = mutableListOf<Int>()
        for (comparing in listOf(false, true)) {
            m.comparing = comparing
            paparazzi.snapshot(if (comparing) "stage_before" else "stage_after") { Screen { EditorScreen(m) } }
            val image = capture.image!!
            val rows = pictureRows(image, image.width / 4)
            // The run found is the picture, not a key or a tile, letterboxed with the stage's ground round it.
            assertTrue(rows.count() > image.height / 5 && rows.first > image.height / 10)
            val (left, right) = 2 to image.width - 3
            val reach = image.height / 40
            for ((x, y) in listOf(left to rows.first - reach, right to rows.first - reach, left to rows.last + reach, right to rows.last + reach)) {
                assertTrue("${if (comparing) "Before" else "After"} at $x,$y: #%06x".format(image.getRGB(x, y) and 0xFFFFFF), isGround(image.getRGB(x, y)))
            }
            centres += image.getRGB(image.width / 2, (rows.first + rows.last) / 2)
        }
        // Twin: Before is a picture of its own, so the corners held while it was shown.
        assertNotEquals(centres[0], centres[1])
        assertFalse(isGround(centres[0]))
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
    fun editorFirst() {
        val m = model(paparazzi.context).opened(0)
        paparazzi.snapshot("editor_landscape_first") { Screen { EditorScreen(m) } }
    }

    @Test
    fun editorLast() {
        val m = model(paparazzi.context).opened(frames.lastIndex)
        paparazzi.snapshot("editor_landscape_last") { Screen { EditorScreen(m) } }
    }

    @Test
    fun editorSingle() {
        val m = model(paparazzi.context).single()
        paparazzi.snapshot("editor_landscape_single") { Screen { EditorScreen(m) } }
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

    /** Work under way on its side: the work signal down the rail's right edge. */
    @Test
    fun editorBusy() {
        val m = model(paparazzi.context)
        m.busy = true
        m.signalling = true
        paparazzi.snapshot("editor_busy_landscape") { Screen { EditorScreen(m) } }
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

/**
 * A phone of 360 dp: the longest French question breaks before its words, never before its mark; the bar's keys in
 * 44 dp boxes, its groups still apart.
 */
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

    @Test
    fun editor() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_narrow") { Screen { EditorScreen(m) } }
    }
}

/** The editor on a wide screen, 600 dp: Export shows its word. */
class ScreensWideTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = WIDE))

    @After
    fun after() = done()

    @Test
    fun editor() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_wide") { Screen { EditorScreen(m) } }
    }
}

/** 360 and 600 dp at the phone's 2.625. */
private const val NARROW = 945
private const val WIDE = 1575
