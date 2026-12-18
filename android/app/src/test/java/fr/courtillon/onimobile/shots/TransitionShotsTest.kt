package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.FlightLayer
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.GridScreen
import fr.courtillon.onimobile.ui.gridCollapsing
import fr.courtillon.onimobile.ui.homeDepth
import fr.courtillon.onimobile.ui.homeOverGrid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Home → grid held at `p`: the cover on its way to its tile, Home sinking, the tiles coming ring by ring. */
private fun Paparazzi.homeToGrid(name: String, p: Float) {
    val m = model(context, step = Step.EDITOR)
    m.grid = true
    val path = m.folder!!
    val cover = placeholder(900, 600, grey = tileSeed(3))
    val flight = Flight { false }
    flight.arm(path, prepared = true, index = 3, bitmap = cover, look = pileLook)
    flight.frozen = p
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalFlight provides flight) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().homeDepth()) { Home(m) }
                    // The scene's own fade-through, pinned here as the progress has it.
                    Surface(Modifier.fillMaxSize().graphicsLayer { alpha = ((p - FADE_THROUGH) / FADE_THROUGH).coerceIn(0f, 1f) }, ground = Ground.GROUND) {
                        GridScreen(m, back = {}) {}
                    }
                    FlightLayer(frozen = p)
                }
            }
        }
    }
}

/** Grid → Home held at `p`: the open tile on its way back onto its pile, the grid collapsing toward it, Home coming. */
private fun Paparazzi.gridToHome(name: String, p: Float) {
    val m = model(context, step = Step.EDITOR)
    m.grid = true
    val key = flightKey(m.folder)
    val flight = Flight { false }
    val scope = CoroutineScope(Dispatchers.Unconfined + BroadcastFrameClock())
    flight.scope = scope
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalFlight provides flight) {
                Box(Modifier.fillMaxSize()) {
                    Surface(Modifier.fillMaxSize(), ground = Ground.GROUND) {
                        Box(Modifier.fillMaxSize().gridCollapsing(m)) { GridScreen(m, back = {}) {} }
                    }
                    Surface(Modifier.fillMaxSize().graphicsLayer { alpha = flight.homeOverGrid(m) }, ground = Ground.GROUND) {
                        Home(m)
                        Dressed(flight, key)
                    }
                    // Once the tile is laid it leaves for its pile, held at `p` by `frozen`.
                    Box(Modifier.onGloballyPositioned {
                        val at = flight.target(key)
                        if (at != null && flight.aloft() == null) flight.back(key, m.tiles[3]!!, at)
                    })
                    FlightLayer(frozen = p)
                }
            }
        }
    }
    scope.cancel()
}

/** The scene's fade-through: Home gone by this share of Home → grid, the grid whole by twice it. */
private const val FADE_THROUGH = 0.25f

/** Home ↔ grid held part way, upright. */
class TransitionShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test fun homeToGrid25() = paparazzi.homeToGrid("home_grid_25", 0.25f)
    @Test fun homeToGrid50() = paparazzi.homeToGrid("home_grid_50", 0.5f)
    @Test fun homeToGrid75() = paparazzi.homeToGrid("home_grid_75", 0.75f)
    @Test fun gridToHome25() = paparazzi.gridToHome("grid_home_25", 0.25f)
    @Test fun gridToHome50() = paparazzi.gridToHome("grid_home_50", 0.5f)
    @Test fun gridToHome75() = paparazzi.gridToHome("grid_home_75", 0.75f)
}
