package fr.courtillon.onimobile.shots

import androidx.compose.runtime.CompositionLocalProvider
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.MotionPolicy
import fr.courtillon.onimobile.ui.GridPin
import fr.courtillon.onimobile.ui.LocalGridPin
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The grid and the editor held `p` of the way between them, the open photo's tile in the air, inward or back. */
private fun Paparazzi.gridFlight(name: String, p: Float, inward: Boolean, reduced: Boolean = false) {
    val m = model(context)
    val picture = if (inward) m.tiles[3] else placeholder(900, 600)
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalGridPin provides GridPin(p, 3, picture, inward), LocalMotion provides MotionPolicy(reduced)) {
                RollScene(m, { 0f }, { 1f }) {}
            }
        }
    }
}

/** A grid tile grown into the editor's photo, and shrunk back, held at a quarter, half and three quarters. */
class PhotoTransitionShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test fun in25() = paparazzi.gridFlight("grid_in_25", 0.25f, true)
    @Test fun in50() = paparazzi.gridFlight("grid_in_50", 0.5f, true)
    @Test fun in75() = paparazzi.gridFlight("grid_in_75", 0.75f, true)
    @Test fun in95() = paparazzi.gridFlight("grid_in_95", 0.95f, true)
    @Test fun back25() = paparazzi.gridFlight("grid_back_25", 0.25f, false)
    @Test fun back50() = paparazzi.gridFlight("grid_back_50", 0.5f, false)
    @Test fun back75() = paparazzi.gridFlight("grid_back_75", 0.75f, false)
    @Test fun reduced50() = paparazzi.gridFlight("grid_reduced_50", 0.5f, true, reduced = true)
}
