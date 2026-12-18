package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.roll.NoticeAction
import fr.courtillon.onimobile.roll.NoticeKind
import fr.courtillon.onimobile.ds.FilmScroll
import fr.courtillon.onimobile.roll.Estimate
import fr.courtillon.onimobile.roll.FrameRun
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Shown
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.Trouble
import fr.courtillon.onimobile.ui.Over
import fr.courtillon.onimobile.roll.Whisper
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.ds.Rest
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.ui.AccessCard
import fr.courtillon.onimobile.ui.AccessForm
import fr.courtillon.onimobile.roll.PrepEnd
import fr.courtillon.onimobile.ds.Grip
import fr.courtillon.onimobile.ds.WindowLook
import fr.courtillon.onimobile.ds.WindowSpecimen
import uniffi.oni_mobile_ffi.Window
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.Hand
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.EndingBlock
import fr.courtillon.onimobile.ui.TurningPrint
import fr.courtillon.onimobile.ui.fitted
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import fr.courtillon.onimobile.ui.OpeningScreen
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
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.PrepareFault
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
    fun homeOverRoll() {
        m.step = Step.HOME
        paparazzi.snapshot("home_over_roll") { Screen { RollScene(m) { Home(m) } } }
    }

    /** Home half faded off the photo already in place under it, its strip and bar where they were. */
    @Test
    fun homeOverRollLeaving() {
        paparazzi.snapshot("home_over_roll_leaving") { Leaving(m) }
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
        paparazzi.snapshot("prepare_2_window_failed") { Screen { Over(m) { WindowStep(m) } } }
    }

    /** The failure's Details: the engine's words and the log, over the window step. */
    @Test
    fun prepareWindowFailedDetails() {
        failed(m)
        paparazzi.snapshot("prepare_2_window_failed_details") { Screen { Over(m) { WindowStep(m, detailed = true) } } }
    }

    /** The roll measured but not written: the notice says so and asks only for another try. */
    @Test
    fun prepareWindowUnwritten() {
        failed(m, PrepareFault.UNWRITTEN)
        paparazzi.snapshot("prepare_2_window_unwritten") { Screen { Over(m) { WindowStep(m) } } }
    }

    @Test
    fun prepareWindowStopped() {
        stopped(m)
        paparazzi.snapshot("prepare_2_window_stopped") { Screen { Over(m) { WindowStep(m) } } }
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

    /** Before the engine has begun: the window's brackets dimmed, no beam, every frame pending. */
    @Test
    fun preparingBefore() {
        waiting(m)
        paparazzi.snapshot("prepare_3_preparing_before") { Screen { PreparingStep(m) } }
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
        paparazzi.snapshot("editor_whisper") { Screen { Over(m) { EditorScreen(m) } } }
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
        paparazzi.snapshot("panel_reset_notice") { Screen { Over(m) { EditorScreen(m, sheet = true) } } }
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

    /** Work under way: the photo left clean, the work signal along the bar's foot. */
    @Test
    fun editorBusy() {
        m.busy = true
        m.signalling = true
        paparazzi.snapshot("editor_busy") { Screen { EditorScreen(m) } }
    }

    /** The photo on the engine's surface awaited, the canvas until its own preview is read, the zoom readout over it. */
    @Test
    fun editorStandIn() {
        m.pictures = false
        m.waiting = 3
        m.tiles[3] = placeholder(900, 600)
        m.zoom = Zoom(fitted = false, scale = 0.5)
        m.zoomSaid = true
        paparazzi.snapshot("editor_before_badge") { Screen { EditorScreen(m) } }
        m.zoomTold = 1
        paparazzi.snapshot("editor_standin") { Screen { EditorScreen(m) } }
    }

    /** Before held: the original whole over the print, its tag inside the print's corner, the chrome stepped back. */
    @Test
    fun editorBefore() {
        before(m)
        paparazzi.snapshot("editor_before") { Screen { EditorScreen(m, compared(m)) } }
    }

    /** A dial turning: the bar, the strip and the band step back so the photo is judged alone. */
    @Test
    fun editorTurningDimmed() {
        m.pick("temperature")
        val hand = Hand(m, recording()).apply {
            turning = true
            shown = true
            live = 0.62f
        }
        paparazzi.snapshot("editor_turning_dimmed") { Screen { EditorScreen(m, hand) } }
    }


    /** A night frame on the canvas: the hairline keeps its edge. */
    @Test
    fun editorDark() {
        m.picture = placeholder(900, 600, grey = 0x0c, sky = false)
        paparazzi.snapshot("editor_dark") { Screen { EditorScreen(m) } }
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

    /** The roll chosen, in TIFF, as this roll was last exported: the sheet floats above the strip, the key says what it does. */
    @Test
    fun exportIdle() {
        exports(m, "roll;tiff")
        paparazzi.snapshot("export_1_idle") { Screen { EditorScreen(m, export = true) } }
    }

    /** Photos still awaiting their film base: told before the export, with the way to them. */
    @Test
    fun exportPreflight() {
        exports(m, "roll;jpeg").awaiting = listOf(2, 5, 6)
        paparazzi.snapshot("export_1b_preflight") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportSingle() {
        exports(m, "photo;jpeg")
        paparazzi.snapshot("export_1c_single") { Screen { EditorScreen(m, export = true) } }
    }

    /** The roll being written: four tiles checked, the fifth traced, the hold-to-stop key quiet. */
    @Test
    fun exportRunning() {
        exportRunning(m)
        paparazzi.snapshot("export_2_running") { Screen { EditorScreen(m, export = true) } }
    }

    /** The whole roll developed: "Rouleau développé", its 23 counted, Partager the one blue. */
    /** The whole roll written: "Rouleau développé", its count, the folder, its details. */
    @Test
    fun exportDone() {
        exportDoneRoll(m)
        paparazzi.snapshot("export_3_done") { Screen { EditorScreen(m, export = true) } }
    }

    /** The open photo alone developed: no sheet, the notice "Photo exportée" with Voir at the foot. */
    @Test
    fun exportDonePhoto() = exportDonePhoto(paparazzi, m, "export_3b_done_photo")

    /** The 13th photo could not be written: 12 / 23 kept, the 11 left resumed in the one blue. */
    @Test
    fun exportFailed() {
        failedEnding(m)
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
            Screen { androidx.compose.foundation.layout.Box(Modifier.padding(DS.SectionStyle.inset)) { EndingBlock(m, failedRoll(12), side = false, open = true) } }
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
        stoppedEnding(m)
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
        paparazzi.snapshot("home_exported") { Screen { HomeScreen(m, {}, { _, _ -> }) } }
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

    @Test
    fun exportDoneSingle() {
        exportDoneSingle(m)
        paparazzi.snapshot("export_3b_done_single") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportStoppedSheet() {
        exportStopped(m)
        paparazzi.snapshot("export_3c_stopped") { Screen { EditorScreen(m, export = true) } }
    }

    /** Back to the choices after the roll: the key offers to do it again. */
    @Test
    fun exportAgain() {
        exportDoneRoll(m).reconsider()
        paparazzi.snapshot("export_4_again") { Screen { EditorScreen(m, export = true) } }
    }

    /** The design system's colours: the stack nested, its inks on each, every ramp pair, the export key at rest and sunk. */
    @Test
    fun dsColours() {
        paparazzi.snapshot("ds_colours") { Screen { Colours() } }
    }

    @Test
    fun troubleOpenRoll() = troubleOpenRoll(paparazzi, m, "trouble_open_roll")

    @Test
    fun troubleExportDetails() = troubleExportDetails(paparazzi, m, "trouble_export_details")

    @Test
    fun troubleReadOnly() = troubleReadOnly(paparazzi, m, "trouble_read_only")

    @Test
    fun noticeEditor() = noticeEditor(paparazzi, m, "notice_editor")

    @Test
    fun noticeEditorClosed() = noticeEditorClosed(paparazzi, m, "notice_editor_closed")

    @Test
    fun noticeHomeClosed() = noticeHomeClosed(paparazzi, m, "notice_home_closed")
}

/** A roll that could not open, over Home: Choose another folder is the one blue, the open key gone neutral under it. */
private fun troubleOpenRoll(paparazzi: Paparazzi, m: RollModel, name: String) {
    m.step = Step.HOME
    m.raise(Trouble(Trouble.Kind.OPEN_ROLL, "Cannot list the folder: Permission denied (os error 13)", fault = true, recover = {}))
    paparazzi.snapshot(name) { Screen { Over(m) { HomeScreen(m, {}, { _, _ -> }) } } }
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

/** Prepare begun, its first frame still being read. */
private fun starting(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    step = Step.PREPARING
    prepareBegan = android.os.SystemClock.elapsedRealtime() - 2_000
    progress = Progress(0u, 24u, true, true, Stage.WAITING, null)
}

/** The roll's export stopped after its first 12 photos, in JPEG. */
private fun stoppedEnding(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    marks = exportedMarks(unwritten = (12 until frames.lastIndex).toSet())
    ending = stoppedRoll(12)
}

/** The roll's export failed on its 13th photo, the 12 before it kept. */
private fun failedEnding(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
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

/** An export stopped at its 13th photo of 23, Details open on the engine's words, Resume at 13 of 23 the one blue. */
private fun troubleExportDetails(paparazzi: Paparazzi, m: RollModel, name: String) {
    val reason = "IMG_0424.CR3 could not be written to /storage/emulated/0/DCIM/2024-11 Portra 400/exports/IMG_0424.jpg: " +
        "No space left on device (os error 28). The encoder had written 18874368 of 24117248 bytes when the write failed."
    m.raise(Trouble(Trouble.Kind.EXPORT, reason, fault = true, n = 12, total = 23, recover = {}))
    paparazzi.snapshot(name) { Screen { Over(m, details = true) { EditorScreen(m) } } }
}

/** A roll its folder will not let ONI write, on its first open: no fault, so no log to share, Got it neutral. */
private fun troubleReadOnly(paparazzi: Paparazzi, m: RollModel, name: String) {
    m.raise(Trouble(Trouble.Kind.READ_ONLY, "Read-only file system (os error 30)", fault = false))
    paparazzi.snapshot(name) { Screen { Over(m) { EditorScreen(m) } } }
}

/** The surface's fall back to pictures, said just under the bar. */
private fun exportDonePhoto(paparazzi: Paparazzi, m: RollModel, name: String) {
    m.ending = donePhoto()
    m.notify(NoticeKind.PHOTO_EXPORTED, NoticeAction.View(donePhoto().written.values.first()), on = null)
    paparazzi.snapshot(name) { Screen { Over(m) { EditorScreen(m) } } }
}

private fun noticeEditor(paparazzi: Paparazzi, m: RollModel, name: String) {
    m.notify(NoticeKind.FALLBACK)
    paparazzi.snapshot(name) { Screen { Over(m) { EditorScreen(m) } } }
}

/** A cold launch that lands back in the editor after the phone closed ONI for memory: said there, under the bar. */
private fun noticeEditorClosed(paparazzi: Paparazzi, m: RollModel, name: String) {
    m.notify(NoticeKind.CLOSED_MEMORY, on = null)
    paparazzi.snapshot(name) { Screen { Over(m) { EditorScreen(m) } } }
}

/** ONI closed unexpectedly last run, said on Home between the mark and the open key, its Details at its end. */
private fun noticeHomeClosed(paparazzi: Paparazzi, m: RollModel, name: String) {
    m.step = Step.HOME
    m.notify(NoticeKind.CLOSED_CRASH, NoticeAction.Details("signal 11"), on = null)
    paparazzi.snapshot(name) { Screen { Over(m) { HomeScreen(m, {}, { _, _ -> }) } } }
}

/** Before held whole on the pictures: its picture a cooler frame, so the shot tells it from After. */
private fun before(m: fr.courtillon.onimobile.roll.RollModel) = m.apply {
    comparing = true
    blend = 1f
    this.before = placeholder(900, 600, grey = 0x60, sky = false)
}

/** The hand holding Before, its tag shown. */
private fun compared(m: fr.courtillon.onimobile.roll.RollModel) = Hand(m, recording()).apply { before = true }


/**
 * Prepare under way: nine frames measured, their negatives orange under the mask, the seventh left out of the vote,
 * a frame every forty seconds, the finish `left` ms away.
 */
fun underWay(m: RollModel, measured: Int = 9, left: Long = 70 * 60_000L) = m.apply {
    step = Step.PREPARING
    val now = android.os.SystemClock.elapsedRealtime()
    prepareBegan = now - 7_000
    for (i in 0 until measured) this.measured.add(Shown(i, negative(480, 320, i), i != 6))
    progress = Progress(measured.toUInt(), 23u, true, true, Stage.WAITING, null)
    runs.value = FrameRun(23, measured, List(measured) { now - (measured - it) * 40_000L }, begunAt = now - 400_000L)
    readies.value = Estimate.Ready(now + left, left)
}

/** Prepare as its last photo lands, the film run out to the flat-field's frame. */
private fun nearlyDone(m: RollModel) = m.apply {
    step = Step.PREPARING
    val now = android.os.SystemClock.elapsedRealtime()
    for (i in 0 until 23) measured.add(Shown(i, negative(480, 320, i), i != 6))
    progress = Progress(23u, 23u, true, true, Stage.WAITING, null)
    runs.value = FrameRun(23, 23, List(23) { now - (23 - it) * 1_700L }, begunAt = now - 41_000L)
}

/** Prepare asked, the engine not yet begun: the frame the window was laid on, nothing measured. */
fun waiting(m: RollModel) = m.apply {
    step = Step.PREPARING
    runs.value = FrameRun(23)
}

/** The film a hand has just moved to its start: following waits for it. */
fun handled() = FilmScroll(0f, android.os.SystemClock.uptimeMillis())

/** Prepare failed, its measure or else its writing, the photo shown kept and the engine's words kept for Details. */
internal fun failed(m: RollModel, kind: PrepareFault = PrepareFault.UNMEASURED) = m.apply {
    prepEnded(PrepEnd.FAILED, kind, "No frame of this roll could be measured: the files could not be read, or the measuring window holds nothing to balance.")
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

/** Prepare stopped by the person, the frame shown kept. */
internal fun stopped(m: RollModel) = m.apply { prepEnded(PrepEnd.STOPPED, null, "") }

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

    /** The access card's blue laid over a home whose key kept its own: two blues, which the guard refuses. */
    @Test
    fun homeRefusedWithTheKeyStillBlue() {
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot("home_refused_rolls") {
            Screen {
                Home(m)
                AccessCard(AccessState(Phase.REFUSED), AccessForm.COMPACT, {})
            }
        }
        val density = phone("fr").density.dpiValue / 160f
        assertEquals(2, AccentGuard.regions(capture.image!!, density).size)
        assertNotNull(AccentGuard.overBudget("home_refused_rolls", capture.image!!, density))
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
            // Before is drawn at the share the hand holds: whole while held.
            m.blend = if (comparing) 1f else 0f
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

/** Preparing at a large font scale: the time no longer fits beside the count and goes under it. */
class ScreensLargeTextTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 1.5f))

    @After
    fun after() = done()

    @Test
    fun preparing() {
        val m = underWay(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_large_text") { Screen { PreparingStep(m) } }
    }
}

/** Preparing on its side at a large font scale. */
class ScreensLargeTextLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(fontScale = 1.5f))

    @After
    fun after() = done()

    @Test
    fun preparing() {
        val m = underWay(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_large_text_landscape") { Screen { PreparingStep(m) } }
    }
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
        exportDoneRoll(m)
        paparazzi.snapshot("export_3_done_en") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportFailed() {
        val m = failedEnding(model(paparazzi.context, french = false))
        paparazzi.snapshot("${AccentGuard.FAILED}_en") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun editorRestored() {
        val m = restored(model(paparazzi.context, french = false))
        paparazzi.snapshot("editor_restored_en") { Screen { EditorScreen(m) } }
    }

    @Test
    fun windowFailed() {
        val m = failed(model(paparazzi.context, french = false))
        paparazzi.snapshot("prepare_2_window_failed_en") { Screen { Over(m) { WindowStep(m) } } }
    }

    @Test
    fun windowStopped() {
        val m = stopped(model(paparazzi.context, french = false))
        paparazzi.snapshot("prepare_2_window_stopped_en") { Screen { Over(m) { WindowStep(m) } } }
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
        paparazzi.snapshot("prepare_2_window_failed_en_landscape") { Screen { Over(m) { WindowStep(m) } } }
    }

    @Test
    fun windowStopped() {
        val m = stopped(model(paparazzi.context, french = false))
        paparazzi.snapshot("prepare_2_window_stopped_en_landscape") { Screen { Over(m) { WindowStep(m) } } }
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
        paparazzi.snapshot("home_landscape") { Screen { HomeScreen(m, {}, { _, _ -> }) } }
    }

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
        paparazzi.snapshot("editor_whisper_landscape") { Screen { Over(m) { EditorScreen(m) } } }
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
        paparazzi.snapshot("home_over_roll_landscape") { Screen { RollScene(m) { Home(m) } } }
    }

    @Test
    fun homeEmpty() {
        val m = model(paparazzi.context, step = Step.HOME)
        m.rolls = emptyList()
        paparazzi.snapshot("home_empty_landscape") { Screen { HomeScreen(m, {}, { _, _ -> }) } }
    }


    @Test
    fun film() {
        val m = model(paparazzi.context, step = Step.FILM)
        paparazzi.snapshot("prepare_1_film_landscape") { Screen { FilmStep(m) } }
    }

    @Test
    fun homeOverRollLeaving() {
        val m = model(paparazzi.context)
        paparazzi.snapshot("home_over_roll_leaving_landscape") { Leaving(m) }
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
        paparazzi.snapshot("prepare_2_window_failed_landscape") { Screen { Over(m) { WindowStep(m) } } }
    }

    @Test
    fun windowStopped() {
        val m = stopped(model(paparazzi.context))
        paparazzi.snapshot("prepare_2_window_stopped_landscape") { Screen { Over(m) { WindowStep(m) } } }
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
    fun preparingBefore() {
        val m = waiting(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_before_landscape") { Screen { PreparingStep(m) } }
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
        exports(m, "roll;tiff")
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
        val m = stoppedEnding(model(paparazzi.context))
        paparazzi.snapshot("${AccentGuard.STOPPED}_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportDone() {
        val m = model(paparazzi.context)
        m.ending = doneRoll()
        paparazzi.snapshot("export_3_done_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun exportDonePhoto() = exportDonePhoto(paparazzi, model(paparazzi.context), "export_3b_done_photo_landscape")

    @Test
    fun exportFailed() {
        val m = failedEnding(model(paparazzi.context))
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
        paparazzi.snapshot("home_exported_landscape") { Screen { HomeScreen(m, {}, { _, _ -> }) } }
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
    fun exportRunning() {
        val m = model(paparazzi.context)
        exportRunning(m)
        paparazzi.snapshot("export_2_running_landscape") { Screen { EditorScreen(m, export = true) } }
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

    @Test
    fun troubleOpenRoll() = troubleOpenRoll(paparazzi, model(paparazzi.context), "trouble_open_roll_landscape")

    @Test
    fun troubleExportDetails() = troubleExportDetails(paparazzi, model(paparazzi.context), "trouble_export_details_landscape")

    @Test
    fun troubleReadOnly() = troubleReadOnly(paparazzi, model(paparazzi.context), "trouble_read_only_landscape")

    @Test
    fun noticeEditor() = noticeEditor(paparazzi, model(paparazzi.context), "notice_editor_landscape")

    @Test
    fun noticeEditorClosed() = noticeEditorClosed(paparazzi, model(paparazzi.context), "notice_editor_closed_landscape")

    @Test
    fun noticeHomeClosed() = noticeHomeClosed(paparazzi, model(paparazzi.context), "notice_home_closed_landscape")

    @Test
        fun editorBefore() {
        val m = model(paparazzi.context)
        before(m)
        paparazzi.snapshot("editor_before_landscape") { Screen { EditorScreen(m, compared(m)) } }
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
        paparazzi.snapshot("panel_reset_notice_landscape") { Screen { Over(m) { EditorScreen(m, sheet = true) } } }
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
