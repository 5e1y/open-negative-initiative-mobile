package fr.courtillon.onimobile.shots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.LocalSurfacingHeld
import fr.courtillon.onimobile.roll.Develop
import fr.courtillon.onimobile.roll.DevelopPhase
import fr.courtillon.onimobile.roll.Laid
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed

/** The photo kept at 100 %, far past a stage larger than any screen: the editor's own box cuts it. */
private fun loupe() = Displayed(Bounds(-2460.0, -1300.0, 3540.0, 2700.0), Bounds(0.0, 0.0, 4000.0, 4000.0), 1.0, 0.18, false, 6000.0, 4000.0, 0u, false, 4.0)

/**
 * The editor as photo 3 loads: its render, the picture under, lies where the engine lays it; over it the file's own
 * preview, a colour negative as the RAW holds it, laid on the same rect, in `phase`.
 */
private fun loading(m: RollModel, phase: DevelopPhase, at: Displayed? = null) {
    m.waiting = 3
    m.previews[3] = negative(900, 600, 3)
    m.develop = if (phase == DevelopPhase.SURFACING) Develop(phase, 3, DevelopPhase.PREVIEW) else Develop(phase, 3)
    m.laid = Laid(3, at)
}

/** The hand-over held at `share` of the preview left over the render. */
@Composable
private fun Editor(m: RollModel, share: Float? = null) = Screen { CompositionLocalProvider(LocalSurfacingHeld provides share) { EditorScreen(m) } }

/** A photo loading: its own preview where the render lands, the hand-over half way, and a kept loupe. */
class DevelopInTest {
    @get:Rule
    val paparazzi: Paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun preview() {
        loading(m, DevelopPhase.PREVIEW)
        paparazzi.snapshot("editor_loading") { Editor(m) }
    }

    @Test
    fun handover() {
        loading(m, DevelopPhase.SURFACING)
        paparazzi.snapshot("editor_loading_handover") { Editor(m, 0.5f) }
    }

    @Test
    fun kept() {
        loading(m, DevelopPhase.PREVIEW, loupe())
        paparazzi.snapshot("editor_loading_kept") { Editor(m) }
    }
}

/** The same on a phone on its side. */
class DevelopInLandscapeTest {
    @get:Rule
    val paparazzi: Paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun preview() {
        loading(m, DevelopPhase.PREVIEW)
        paparazzi.snapshot("editor_loading_landscape") { Editor(m) }
    }

    @Test
    fun handover() {
        loading(m, DevelopPhase.SURFACING)
        paparazzi.snapshot("editor_loading_handover_landscape") { Editor(m, 0.5f) }
    }

    @Test
    fun kept() {
        loading(m, DevelopPhase.PREVIEW, loupe())
        paparazzi.snapshot("editor_loading_kept_landscape") { Editor(m) }
    }
}
