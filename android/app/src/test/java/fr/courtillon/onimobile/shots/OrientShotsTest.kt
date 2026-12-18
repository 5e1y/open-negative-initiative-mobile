package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.Offer
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.Over
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The roll's `others` photos offered the open one's orientation, a quarter turn. */
private fun RollModel.offering(others: Int, turned: Boolean) = apply {
    photo = photo?.copy(quarterTurns = 1u)
    offer = Offer(apart = others, turns = 1, mirrored = false, turned = if (turned) others else null)
}

/** The roll's orientation offered at the editor's foot, then taken, its Undo at the capsule's end. */
class OrientShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun offer() {
        val m = model(paparazzi.context).offering(frames.size - 2, turned = false)
        paparazzi.snapshot("editor_orient_offer") { Screen { Over(m) { EditorScreen(m) } } }
    }

    @Test
    fun taken() {
        val m = model(paparazzi.context).offering(frames.size - 2, turned = true)
        paparazzi.snapshot("editor_orient_done") { Screen { Over(m) { EditorScreen(m) } } }
    }
}

/** The same on a phone on its side, the capsule at the photo's top. */
class OrientShotsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun offer() {
        val m = model(paparazzi.context).offering(frames.size - 2, turned = false)
        paparazzi.snapshot("editor_orient_offer_landscape") { Screen { Over(m) { EditorScreen(m) } } }
    }

    @Test
    fun taken() {
        val m = model(paparazzi.context).offering(frames.size - 2, turned = true)
        paparazzi.snapshot("editor_orient_done_landscape") { Screen { Over(m) { EditorScreen(m) } } }
    }
}
