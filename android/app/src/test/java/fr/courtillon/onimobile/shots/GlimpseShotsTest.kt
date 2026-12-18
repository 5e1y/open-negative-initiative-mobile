package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.WindowStep
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The frame shown still being read, its glimpse in its place under the window. */
private fun glimpsed(m: RollModel) = m.apply {
    step = Step.WINDOW
    frame = null
    glimpse = shown to negative(384, 256, 1)
}

/** The waits that show the film: the window step on a glimpse, on a skeleton, and a photo on its stand-in. */
class GlimpseShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun windowGlimpse() {
        glimpsed(m)
        paparazzi.snapshot("prepare_2_window_glimpse") { Screen { WindowStep(m) } }
    }

    /** No glimpse kept: a skeleton in the last frame's shape, no window on it and no bar. */
    @Test
    fun windowSkeleton() {
        m.step = Step.WINDOW
        m.frame = null
        m.glimpse = null
        paparazzi.snapshot("prepare_2_window_skeleton") { Screen { WindowStep(m) } }
    }

    /** A photo awaited on the surface: the cover its roll was left on stands in for it, no tile yet drawn. */
    @Test
    fun editorStandIn() {
        m.pictures = false
        m.picture = null
        m.tiles.remove(3)
        m.waiting = 3
        m.standIn = 3 to placeholder(900, 600)
        paparazzi.snapshot("editor_stand_in") { Screen { EditorScreen(m) } }
    }
}

/** The same glimpse on a phone on its side. */
class GlimpseShotsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun windowGlimpse() {
        glimpsed(m)
        paparazzi.snapshot("prepare_2_window_glimpse_landscape") { Screen { WindowStep(m) } }
    }
}
