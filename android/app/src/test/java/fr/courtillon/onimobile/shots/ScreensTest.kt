package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ui.AccessDialog
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.Hand
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.Empty
import fr.courtillon.onimobile.ui.Details
import fr.courtillon.onimobile.ui.TurningPrint
import fr.courtillon.onimobile.ui.fitted
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import fr.courtillon.onimobile.roll.Loupe
import uniffi.oni_mobile_ffi.BaseProbe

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

    /** The empty Home with its "no scans" answer unfolded under the note. */
    @Test
    fun homeEmptyTold() {
        m.step = Step.HOME
        paparazzi.snapshot("home_empty_told") { Screen { Told(wide = false) } }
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
        paparazzi.snapshot("prepare_3_preparing") { Screen { PreparingStep(m, still = MID_PASS) } }
    }

    /** Prepare at its end: the film run out to the flat-field's frame, marked Flat. */
    @Test
    fun preparingEnd() {
        nearlyDone(m)
        paparazzi.snapshot("prepare_3_preparing_end") { Screen { PreparingStep(m) } }
    }

    /** The stop asked for before a frame is measured: Continuer, the safe choice, is the dialog's one blue. */
    @Test
    fun preparingStop() {
        starting(m)
        paparazzi.snapshot(AccentGuard.STOP) { Screen { PreparingStep(m, asked = true) } }
    }

    /** The stop asked for once frames are measured: go on, prepare with them, or go back to the window. */
    @Test
    fun preparingStopCommit() {
        underWay(m)
        paparazzi.snapshot("${AccentGuard.STOP}_commit") { Screen { PreparingStep(m, asked = true) } }
    }

    /** Too few frames voted yet: Prepare with them is held, and says why. */
    @Test
    fun preparingStopTooFew() {
        underWay(m, measured = 2)
        paparazzi.snapshot("${AccentGuard.STOP}_too_few") { Screen { PreparingStep(m, asked = true) } }
    }

    /** The roll ready, mid-cascade: the marks fading, the big frame developing, the strip's frames wiping in turn. */
    @Test
    fun preparingFinale() {
        ready(m)
        paparazzi.snapshot("prepare_3_preparing_finale") { Screen { PreparingStep(m, at = MID_CASCADE) } }
    }

    /** The finale's end, as the editor takes over: Prêt, the check, the time it took. */
    @Test
    fun preparingFinaleEnd() {
        ready(m)
        paparazzi.snapshot("prepare_3_preparing_finale_end") { Screen { PreparingStep(m, at = DS.FinaleStyle.totalMs) } }
    }

    /** The finale reached while away: it waits on Ouvrir le rouleau, its one blue. */
    @Test
    fun preparingFinaleHeld() {
        ready(m, held = true)
        paparazzi.snapshot(AccentGuard.HELD) { Screen { PreparingStep(m, at = DS.FinaleStyle.totalMs) } }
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

    /** Temperature's name held still: the photo without it, its value struck, its knob on the rest, a ghost where it stood. */
    @Test
    fun editorPeekSlider() {
        paparazzi.snapshot("editor_peek_slider") { Screen { EditorScreen(m, held(m, "temperature")) } }
    }

    /** The output profile held still: the photo without it, the option chosen struck. */
    @Test
    fun editorPeekChoice() {
        paparazzi.snapshot("editor_peek_choice") { Screen { EditorScreen(m, held(m, "profile")) } }
    }

    /** A hold on Blue ↔ Yellow, already at rest: it says so over the capsule, the photo unchanged. */
    @Test
    fun editorPeekAtRest() {
        paparazzi.snapshot("editor_peek_at_rest") { Screen { EditorScreen(m, held(m, "filtration.blue", rested = true)) } }
    }

    /** The bar's Settings key: the whole panel in a sheet under the photo. */
    @Test
    fun editorSheet() {
        paparazzi.snapshot("editor_sheet") { Screen { EditorScreen(m, sheet = true) } }
    }

    /**
     * Idle controls in the sheet: the flat-field's said once under its title with Préparer à nouveau, an idle slider
     * beside a live one with its own reason, an idle switch whose reason no Prepare changes.
     */
    @Test
    fun editorSheetIdle() {
        m.blocks = idleBlocks(french = true)
        paparazzi.snapshot("editor_sheet_idle") { Screen { EditorScreen(m, sheet = true) } }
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
        m.zoomSaid = true
        paparazzi.snapshot("editor_before_badge") { Screen { EditorScreen(m) } }
    }

    @Test
    fun editorBase() {
        m.photo = m.photo?.copy(awaitingBase = true)
        paparazzi.snapshot("editor_base") { Screen { EditorScreen(m) } }
    }

    /** The base picked under a press mid-photo: the loupe lifted over the finger, the film even, its swatch orange. */
    @Test
    fun editorLoupe() {
        // The photo spans the box's 1080 pixels upright, 720 high, its top 496 down the box: the finger on the very point read.
        pressing(m, Offset(302f, 906f), Size(1080f, 720f), 0.28, 0.57, uneven = false)
        paparazzi.snapshot("editor_loupe") { Screen { EditorScreen(m) } }
    }

    /** Pressed near the photo's top on dust: the loupe over the finger, its rim dashed, the caption beyond it. */
    @Test
    fun editorLoupeUneven() {
        pressing(m, Offset(864f, 525f), Size(1080f, 720f), 0.8, 0.04, uneven = true)
        paparazzi.snapshot("editor_loupe_uneven") { Screen { EditorScreen(m) } }
    }

    /** Before held and slid sideways: split at 40 % of the photo, its tags at the foot either side of the seam. */
    @Test
    fun editorSplit() {
        // The photo spans the screen's 1080 pixels upright.
        split(m, 432f)
        paparazzi.snapshot("editor_split") { Screen { EditorScreen(m) } }
    }

    @Test
    fun exportIdle() {
        paparazzi.snapshot("export_1_idle") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportRunning() {
        exportShot(exportJob(m, progress = exportingProgress()))
        paparazzi.snapshot("export_2_running") { Screen { EditorScreen(m, export = true) } }
    }

    /** The whole roll developed: "Rouleau développé", its 23 counted, Partager the one blue. */
    @Test
    fun exportDone() {
        exportShot(exportJob(m, ended = exportedRoll(), seen = true))
        m.ending = doneRoll()
        paparazzi.snapshot("export_3_done") { Screen { EditorScreen(m, export = true) } }
    }

    /** The open photo alone developed: its format and size, no figure. */
    @Test
    fun exportDonePhoto() {
        m.ending = donePhoto()
        paparazzi.snapshot("export_3b_done_photo") { Screen { EditorScreen(m, export = true) } }
    }

    /** The 13th photo could not be written: 12 / 23 kept, the 11 left resumed in the one blue. */
    @Test
    fun exportFailed() {
        failed(m)
        paparazzi.snapshot(AccentGuard.FAILED) { Screen { EditorScreen(m, export = true) } }
    }

    /** A read-only roll's folder refused before any photo: nothing written, Close alone, no blue. */
    @Test
    fun exportFailedReadOnly() {
        readOnly(m)
        paparazzi.snapshot(AccentGuard.READ_ONLY) { Screen { EditorScreen(m, export = true) } }
    }

    /** The roll developed into Pictures/ONI, its own folder read-only, which a line under the chip says. */
    @Test
    fun exportElsewhere() {
        m.roll = m.roll?.copy(refusal = "Read-only file system")
        m.ending = elsewhereRoll()
        paparazzi.snapshot("export_3f_elsewhere") { Screen { EditorScreen(m, export = true) } }
    }

    /** The roll exported but the photo passed after failing twice: "Export terminé", 22 / 23, 1 passée. */
    @Test
    fun exportSkipped() {
        m.marks = exportedMarks(unwritten = setOf(12))
        m.ending = skippedRoll()
        paparazzi.snapshot("export_3g_skipped") { Screen { EditorScreen(m, export = true) } }
    }

    /** Details unfolded under a failure: the engine's words scrolling past six lines, the timings, the log to share. */
    @Test
    fun endingDetails() {
        paparazzi.snapshot("ending_details") {
            Screen { androidx.compose.foundation.layout.Box(Modifier.padding(DS.SectionStyle.inset)) { Details(failedRoll(12), open = true, readOnly = false) } }
        }
    }

    /** Three photos retouched since the roll was exported: only they are offered, the whole roll a quiet key aside. */
    @Test
    fun exportChanged() {
        m.marks = exportedMarks(stale = setOf(2, 5, 9))
        paparazzi.snapshot(AccentGuard.CHANGED) { Screen { EditorScreen(m, export = true) } }
    }

    /** An export stopped after 12 photos: no fault, its files lent, the 11 left resumed in its one blue. */
    @Test
    fun exportStopped() {
        stopped(m)
        paparazzi.snapshot(AccentGuard.STOPPED) { Screen { EditorScreen(m, export = true) } }
    }

    /** The strip's work marks under its tiles: a dot retouched, a check exported, a ring changed since. */
    @Test
    fun editorStripMarks() {
        m.marks = stripMarks()
        paparazzi.snapshot("editor_strip_marks") { Screen { EditorScreen(m) } }
    }

    /** The covers say each roll's export: the day it was written, or how many photos changed since. */
    @Test
    fun homeExported() {
        val m = model(paparazzi.context, step = Step.HOME, exported = listOf("$EXPORTED_AT;0", "$EXPORTED_AT;3"))
        paparazzi.snapshot("home_exported") { Screen { HomeScreen(m, {}, {}) } }
    }

    /** Rotate under way: the landscape print half a quarter turned, grown toward its upright fit, shaded a little. */
    @Test
    fun turningPrintTurn() {
        paparazzi.snapshot("turning_print_turn") { Screen { Specimen(angleZ = -45f, angleY = 0f) } }
    }

    /** Mirror under way: the print past a third of its flip, narrowed by the camera and darker as it goes edge-on. */
    @Test
    fun turningPrintFlip() {
        paparazzi.snapshot("turning_print_flip") { Screen { Specimen(angleZ = 0f, angleY = 60f) } }
    }

    /** The design system's colours: the stack nested, its inks on each, every ramp pair, the export key at rest and sunk. */
    @Test
    fun dsColours() {
        paparazzi.snapshot("ds_colours") { Screen { Colours() } }
    }
}

/** A 3:2 print fitted in the whole screen as the stage, caught at a pose of its turn. */
@androidx.compose.runtime.Composable
private fun Specimen(angleZ: Float, angleY: Float) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val stage = with(androidx.compose.ui.platform.LocalDensity.current) {
            androidx.compose.ui.geometry.Rect(0f, 0f, maxWidth.toPx(), maxHeight.toPx())
        }
        TurningPrint(placeholder(900, 600), fitted(1.5f, stage), stage, { angleZ }, { angleY })
    }
}

/**
 * The empty Home's leader and words with "no scans" unfolded, laid where the Home lays them, upright or on its side,
 * its pane scrolled to the answer as the unfolding brings it into view.
 */
@androidx.compose.runtime.Composable
private fun Told(wide: Boolean) {
    val safe = androidx.compose.foundation.layout.WindowInsets.safeDrawing.asPaddingValues()
    val edge = DS.Touch.edge
    val end = androidx.compose.foundation.rememberScrollState(Int.MAX_VALUE)
    androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().padding(top = DS.HomeStyle.top + safe.calculateTopPadding())) {
        if (wide) androidx.compose.foundation.layout.Spacer(Modifier.fillMaxWidth(DS.HomeStyle.sideShare))
        androidx.compose.foundation.layout.Box(Modifier.weight(1f).verticalScroll(end).padding(horizontal = edge).padding(bottom = DS.Space.l + safe.calculateBottomPadding())) {
            Empty(if (wide) fr.courtillon.onimobile.ds.OnItsSide.heroWideMax else DS.HomeStyle.heroRatio, {}, enabled = true, told = true)
        }
    }
}

/**
 * The film base picked under a press at `finger`, in the pictures' box, over the photo's point `fx`, `fy` shown `shown`
 * large: the loupe's picture at 252 pixels (96 dp), the bare film read orange, its disc even or `uneven`.
 */
private fun pressing(m: fr.courtillon.onimobile.roll.RollModel, finger: Offset, shown: Size, fx: Double, fy: Double, uneven: Boolean) = m.apply {
    photo = photo?.copy(awaitingBase = true)
    picking = true
    val probe = BaseProbe(byteArrayOf(0xD9.toByte(), 0x8A.toByte(), 0x5B), uneven, 0.0014)
    loupe = Loupe(1, finger, fx, fy, shown, magnified(252, uneven), Offset(fx.toFloat(), fy.toFloat()), probe, leaving = false)
}

/**
 * The readout's control `id` held still on its first line: the photo without it, a lighter picture, or, `rested`,
 * already at rest and saying so.
 */
private fun held(m: fr.courtillon.onimobile.roll.RollModel, id: String, rested: Boolean = false): Hand {
    m.pick(id)
    if (rested) m.atRest = id
    else {
        m.peeking = id
        m.before = placeholder(900, 600, grey = 0xB4)
        m.blend = 1f
    }
    return Hand(m, recording()).apply {
        turning = true
        shown = true
    }
}

/** Before held over the photo and split at `seam`, in the screen's pixels, the photo back whole right of it. */
private fun split(m: fr.courtillon.onimobile.roll.RollModel, seam: Float) = m.apply {
    comparing = true
    before = placeholder(900, 600, grey = 0xB4)
    blend = 1f
    splitAt = seam
    splitAfter = 1f
}

/** Prepare under way: `measured` frames read, their negatives orange under the mask, the seventh left out of the vote. */
private fun underWay(m: fr.courtillon.onimobile.roll.RollModel, measured: Int = 9) = m.apply {
    step = Step.PREPARING
    prepareBegan = android.os.SystemClock.elapsedRealtime() - 7_000
    for (i in 0 until measured) this.measured.add(fr.courtillon.onimobile.roll.Shown(i, negative(480, 320, i), i != 6))
    progress = Progress(measured.toUInt(), 24u, true, true, Stage.WAITING, null)
}

/** Prepare begun, its first frame still being read. */
private fun starting(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    step = Step.PREPARING
    prepareBegan = android.os.SystemClock.elapsedRealtime() - 2_000
    progress = Progress(0u, 24u, true, true, Stage.WAITING, null)
}

/** The roll's export stopped after its first 12 photos, in JPEG. */
private fun stopped(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    marks = exportedMarks(unwritten = (12 until frames.lastIndex).toSet())
    ending = stoppedRoll(12)
}

/** The roll's export failed on its 13th photo, the 12 before it kept. */
private fun failed(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    marks = exportedMarks(unwritten = (12 until frames.lastIndex).toSet())
    ending = failedRoll(12)
}

/** A read-only roll whose export was refused before any photo. */
private fun readOnly(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    roll = roll?.copy(refusal = "Read-only file system")
    readOnly = "Read-only file system"
    marks = exportedMarks(unwritten = frames.indices.toSet())
    ending = readOnlyRoll()
}

/** The strip's first photos marked each way: retouched, exported, changed since, untouched. */
private fun stripMarks() = exportedMarks(stale = setOf(2), unwritten = setOf(0, 4, 5)).mapIndexed { i, mark ->
    if (i == 0 || i == 5) mark.copy(edited = true) else mark
}

/** Prepare as its last photo lands, the film run out to the flat-field's frame. */
private fun nearlyDone(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    step = Step.PREPARING
    prepareBegan = android.os.SystemClock.elapsedRealtime() - 41_000
    for (i in 0 until 23) measured.add(fr.courtillon.onimobile.roll.Shown(i, negative(480, 320, i), i != 6))
    progress = Progress(23u, 23u, true, true, Stage.WAITING, null)
}

/** The finale's clock frozen mid-cascade: three frames in view at the strip's end, each a step behind the last. */
private const val MID_CASCADE = 150f

/**
 * The roll ready after 52 min: every photo measured, the positives of the first photo and of the strip's frames in
 * view developed (`frames`, the ones the strip lays at its end).
 */
private fun ready(m: fr.courtillon.onimobile.roll.RollModel, held: Boolean = false, frames: List<Int> = listOf(20, 21, 22)) = nearlyDone(m).apply {
    progress = null
    tiles.clear()
    tiles[0] = placeholder(900, 600)
    for (i in frames) tiles[i] = placeholder(96, 64, grey = 0x70 + (i * 13) % 0x40)
    finale = fr.courtillon.onimobile.roll.Finale(0, 23, 23, 52 * 60 + 10, partial = false, held = held, cascade = true, frames = frames)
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
        exportShot(exportJob(m, ended = exportedRoll(), seen = true))
        m.ending = doneRoll()
        paparazzi.snapshot("export_3_done_en") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportFailed() {
        val m = failed(model(paparazzi.context, french = false))
        paparazzi.snapshot("${AccentGuard.FAILED}_en") { Screen { EditorScreen(m, export = true) } }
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
    fun homeEmpty() {
        val m = model(paparazzi.context, step = Step.HOME)
        m.rolls = emptyList()
        paparazzi.snapshot("home_empty_landscape") { Screen { HomeScreen(m, {}, {}) } }
    }

    @Test
    fun homeEmptyTold() {
        paparazzi.snapshot("home_empty_told_landscape") { Screen { Told(wide = true) } }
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
        val m = underWay(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_landscape") { Screen { PreparingStep(m, still = MID_PASS) } }
    }

    /** The split on its side: the photo 1620 pixels wide from 128 into its stage, between the rail and the strip. */
    @Test
    fun editorSplit() {
        val m = split(model(paparazzi.context), 776f)
        paparazzi.snapshot("editor_split_landscape") { Screen { EditorScreen(m) } }
    }

    /** The film base asked for on its side: its card alone in the island over the stage's end. */
    @Test
    fun editorBase() {
        val m = model(paparazzi.context)
        m.photo = m.photo?.copy(awaitingBase = true)
        paparazzi.snapshot("editor_base_landscape") { Screen { EditorScreen(m) } }
    }

    /** A slider held still on its side: the photo without it, its value struck, the knob on the rest. */
    @Test
    fun editorPeekSlider() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_peek_slider_landscape") { Screen { EditorScreen(m, held(m, "temperature")) } }
    }

    @Test
    fun editorPeekChoice() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_peek_choice_landscape") { Screen { EditorScreen(m, held(m, "profile")) } }
    }

    @Test
    fun editorPeekAtRest() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("editor_peek_at_rest_landscape") { Screen { EditorScreen(m, held(m, "filtration.blue", rested = true)) } }
    }

    /** The base picked on its side, mid-photo: the loupe lifted over the finger. */
    @Test
    fun editorLoupe() {
        val m = pressing(model(paparazzi.context), Offset(736f, 560f), Size(1200f, 800f), 0.33, 0.7, uneven = false)
        paparazzi.snapshot("editor_loupe_landscape") { Screen { EditorScreen(m) } }
    }

    /** On its side near the photo's top, on dust: the loupe flipped under the finger, the rim dashed, the caption. */
    @Test
    fun editorLoupeUneven() {
        val m = pressing(model(paparazzi.context), Offset(1444f, 40f), Size(1200f, 800f), 0.92, 0.05, uneven = true)
        paparazzi.snapshot("editor_loupe_uneven_landscape") { Screen { EditorScreen(m) } }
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
    fun preparingFinale() {
        val m = ready(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_finale_landscape") { Screen { PreparingStep(m, at = MID_CASCADE) } }
    }

    @Test
    fun preparingFinaleEnd() {
        val m = ready(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_finale_end_landscape") { Screen { PreparingStep(m, at = DS.FinaleStyle.totalMs) } }
    }

    @Test
    fun preparingFinaleHeld() {
        val m = ready(model(paparazzi.context), held = true)
        paparazzi.snapshot("${AccentGuard.HELD}_landscape") { Screen { PreparingStep(m, at = DS.FinaleStyle.totalMs) } }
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
    fun exportChanged() {
        val m = model(paparazzi.context)
        m.marks = exportedMarks(stale = setOf(2, 5, 9))
        paparazzi.snapshot("${AccentGuard.CHANGED}_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportStopped() {
        val m = stopped(model(paparazzi.context))
        paparazzi.snapshot("${AccentGuard.STOPPED}_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportDone() {
        val m = model(paparazzi.context)
        m.ending = doneRoll()
        paparazzi.snapshot("export_3_done_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportDonePhoto() {
        val m = model(paparazzi.context)
        m.ending = donePhoto()
        paparazzi.snapshot("export_3b_done_photo_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportFailed() {
        val m = failed(model(paparazzi.context))
        paparazzi.snapshot("${AccentGuard.FAILED}_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportFailedReadOnly() {
        val m = readOnly(model(paparazzi.context))
        paparazzi.snapshot("${AccentGuard.READ_ONLY}_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportElsewhere() {
        val m = model(paparazzi.context)
        m.roll = m.roll?.copy(refusal = "Read-only file system")
        m.ending = elsewhereRoll()
        paparazzi.snapshot("export_3f_elsewhere_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportSkipped() {
        val m = model(paparazzi.context)
        m.marks = exportedMarks(unwritten = setOf(12))
        m.ending = skippedRoll()
        paparazzi.snapshot("export_3g_skipped_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun editorStripMarks() {
        val m = model(paparazzi.context)
        m.marks = stripMarks()
        paparazzi.snapshot("editor_strip_marks_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun homeExported() {
        val m = model(paparazzi.context, step = Step.HOME, exported = listOf("$EXPORTED_AT;0", "$EXPORTED_AT;3"))
        paparazzi.snapshot("home_exported_landscape") { Screen { HomeScreen(m, {}, {}) } }
    }

    @Test
    fun preparingStopCommit() {
        val m = underWay(model(paparazzi.context))
        paparazzi.snapshot("${AccentGuard.STOP}_commit_landscape") { Screen { PreparingStep(m, asked = true) } }
    }

    @Test
    fun preparingStopTooFew() {
        val m = underWay(model(paparazzi.context), measured = 2)
        paparazzi.snapshot("${AccentGuard.STOP}_too_few_landscape") { Screen { PreparingStep(m, asked = true) } }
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

    /** The docked panel's idle controls on its side, each block's reasons where they are said. */
    @Test
    fun sheetIdle() {
        val m = model(paparazzi.context).apply { blocks = idleBlocks(french = true) }
        paparazzi.snapshot("editor_landscape_sheet_idle") { Screen { EditorScreen(m, sheet = true) } }
    }
}
