package fr.courtillon.onimobile.shots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.MotionPolicy
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.GridPin
import fr.courtillon.onimobile.ui.LocalGridPin
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Photo

/** The grid and the editor held `p` of the way between them, the open photo's tile in the air, inward or back. */
private fun Paparazzi.gridFlight(name: String, p: Float, inward: Boolean, reduced: Boolean = false, waiting: Boolean = false) {
    val m = model(context)
    if (waiting) m.grid = false
    val picture = if (inward) m.tiles[3] else placeholder(900, 600)
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalGridPin provides GridPin(p, 3, picture, inward, waiting), LocalInspectionMode provides waiting, LocalMotion provides MotionPolicy(reduced)) {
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
    @Test fun rest60() = paparazzi.gridFlight("grid_rest_60", 0.6f, true, waiting = true)
    @Test fun rest() = paparazzi.gridFlight("grid_rest", 1f, true, waiting = true)
    @Test fun reducedRest() = paparazzi.gridFlight("grid_reduced_rest", 1f, true, reduced = true, waiting = true)
    @Test fun back25() = paparazzi.gridFlight("grid_back_25", 0.25f, false)
    @Test fun back50() = paparazzi.gridFlight("grid_back_50", 0.5f, false)
    @Test fun back75() = paparazzi.gridFlight("grid_back_75", 0.75f, false)
    @Test fun reduced50() = paparazzi.gridFlight("grid_reduced_50", 0.5f, true, reduced = true)
}

/** Home's grid of single photos and the editor held `p` of the way between them, the fifth photo's tile in the air. */
private fun Paparazzi.homeFlight(name: String, p: Float, inward: Boolean, n: Int = 14, reduced: Boolean = false) {
    val m = model(context, step = Step.HOME)
    val at = minOf(4, n - 1)
    val path = m.singles(n)[at]
    m.openSingle(path)
    m.picture = m.singles.tiles[path]
    if (!inward) {
        // Left whole: its surface stays under Home while its photo shrinks home.
        m.live = true
        m.photo = Photo(at.toUInt(), path, awaitingBase = false, canUndo = false, canRedo = false, quarterTurns = 0u, mirrored = false, hasBase = true)
        m.waiting = null
        m.step = Step.HOME
    }
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalGridPin provides GridPin(p, at, m.singles.tiles[path], inward), LocalMotion provides MotionPolicy(reduced)) {
                RollScene(m, { if (inward) 0f else 1f }, { 1f }) { Home(m) }
            }
        }
    }
}

/** A single photo's tile grown from Home into the editor, and shrunk back: no roll's grid between them. */
class SingleTransitionShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test fun in10() = paparazzi.homeFlight("photo_in_10", 0.1f, true)
    @Test fun in50() = paparazzi.homeFlight("photo_in_50", 0.5f, true)
    @Test fun in95() = paparazzi.homeFlight("photo_in_95", 0.95f, true)
    @Test fun back25() = paparazzi.homeFlight("photo_back_25", 0.25f, false)
    @Test fun back75() = paparazzi.homeFlight("photo_back_75", 0.75f, false)
    @Test fun alone50() = paparazzi.homeFlight("photo_alone_50", 0.5f, true, n = 1)
    @Test fun reduced50() = paparazzi.homeFlight("photo_reduced_50", 0.5f, true, reduced = true)
}
