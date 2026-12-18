package fr.courtillon.onimobile.shots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.roll.Develop
import fr.courtillon.onimobile.roll.Laid
import fr.courtillon.onimobile.roll.DevelopPhase
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.LocalSoftFocus
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed

/** A three by two photo as an engine given no stage lays it: its shape alone, fitted by the screen. */
private fun unstaged() = Displayed(Bounds(0.0, 0.0, 0.0, 0.0), Bounds(0.0, 0.0, 0.0, 0.0), 0.18, 0.18, true, 6000.0, 4000.0, 0u, false, 4.0)

/** The same photo kept at 100 %, far past a stage larger than any screen: the editor's own box cuts it. */
private fun loupe() = Displayed(Bounds(-2460.0, -1300.0, 3540.0, 2700.0), Bounds(0.0, 0.0, 4000.0, 4000.0), 1.0, 0.18, false, 6000.0, 4000.0, 0u, false, 4.0)

/** The editor as photo 5 is awaited, photo 3's picture still under what stands over the stage. */
private fun awaiting(m: RollModel, phase: DevelopPhase, at: Displayed, tile: Boolean = true) {
    m.tiles[5] = placeholder(256, 171, grey = 0x70)
    if (!tile) m.tiles.remove(5)
    m.develop = Develop(phase, 5)
    m.laid = Laid(5, at)
}

/** Drawn without the blur, as Android 11 draws it: layoutlib may lay no render effect. */
@Composable
private fun Editor(m: RollModel) = Screen { CompositionLocalProvider(LocalSoftFocus provides false) { EditorScreen(m) } }

/** The next photo developing in: its tile standing in where it will lie, its empty shape, and a kept loupe. */
class DevelopInTest {
    @get:Rule
    val paparazzi: Paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun standIn() {
        awaiting(m, DevelopPhase.STAND_IN, unstaged())
        paparazzi.snapshot("editor_develop_standin") { Editor(m) }
    }

    @Test
    fun placeholder() {
        awaiting(m, DevelopPhase.PLACEHOLDER, unstaged(), tile = false)
        paparazzi.snapshot("editor_develop_placeholder") { Editor(m) }
    }

    @Test
    fun kept() {
        awaiting(m, DevelopPhase.STAND_IN, loupe())
        paparazzi.snapshot("editor_develop_kept") { Editor(m) }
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
    fun standIn() {
        awaiting(m, DevelopPhase.STAND_IN, unstaged())
        paparazzi.snapshot("editor_develop_standin_landscape") { Editor(m) }
    }

    @Test
    fun placeholder() {
        awaiting(m, DevelopPhase.PLACEHOLDER, unstaged(), tile = false)
        paparazzi.snapshot("editor_develop_placeholder_landscape") { Editor(m) }
    }

    @Test
    fun kept() {
        awaiting(m, DevelopPhase.STAND_IN, loupe())
        paparazzi.snapshot("editor_develop_kept_landscape") { Editor(m) }
    }
}
