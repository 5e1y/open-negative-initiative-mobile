package fr.courtillon.onimobile.shots

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import fr.courtillon.onimobile.roll.Handoff
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Taken
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The editor as the engine would draw it, with no tile left to load: the still alone stands for the photo. */
private fun turning(m: RollModel, still: Handoff) = m.apply {
    pictures = false
    waiting = null
    for (i in frames.indices) if (tiles[i] == null) tiles[i] = placeholder(96, 64, grey = 0x50 + (i * 13) % 0x50, sky = false)
    handoff = still
}

/** The phone turned upright, half-way through the hand-off: the still on its plate, come from where it lay on its side. */
class HandoffShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun handoff() {
        val from = Taken(Rect(390f, 0f, 2010f, 1080f), Rect(150f, 0f, 2250f, 1080f), Size(2400f, 1080f), zoomed = false)
        val m = turning(model(paparazzi.context), Handoff(placeholder(900, 600), from, 0L, null))
        paparazzi.snapshot("editor_handoff") { Screen { EditorScreen(m, held = 0.5f) } }
    }
}

/** The phone turned on its side, half-way through the hand-off. */
class HandoffShotsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun handoff() {
        val from = Taken(Rect(0f, 700f, 1080f, 1420f), Rect(0f, 250f, 1080f, 1900f), Size(1080f, 2232f), zoomed = false)
        val m = turning(model(paparazzi.context), Handoff(placeholder(900, 600), from, 0L, null))
        paparazzi.snapshot("editor_handoff_landscape") { Screen { EditorScreen(m, held = 0.5f) } }
    }
}
