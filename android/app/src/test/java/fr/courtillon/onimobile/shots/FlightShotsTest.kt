package fr.courtillon.onimobile.shots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.FlightLayer
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.PhotoPlace
import fr.courtillon.onimobile.ui.coverCorners
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** How far along its way the flight is held for its stills. */
private const val MID = 0.5f

/** The home screen with its last roll's cover half way to the photo's place, which the editor would lay. */
private fun Paparazzi.homeFlightMid(name: String) {
    val m = model(context, step = Step.HOME)
    val cover = placeholder(900, 600)
    val path = m.folder!!
    m.lastCover = 3 to cover
    val flight = Flight { false }
    flight.arm(path, prepared = true, index = 3, bitmap = cover, corners = coverCorners(1))
    flight.frozen = MID
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalFlight provides flight) {
                HomeScreen(m, {}, { _, _ -> })
                PhotoPlace(null, cover.width.toFloat() / cover.height, flightKey(path))
                FlightLayer(frozen = MID)
            }
        }
    }
}

/** The editor with a cover half way in from `tile`, where the home screen laid it: its bar and strip not yet come. */
private fun Paparazzi.editorFlightMid(name: String, tile: Rect) {
    val m = model(context)
    val cover = placeholder(900, 600)
    val path = m.folder!!
    m.picture = null
    m.coverStandIn = 3 to cover
    val flight = Flight { false }
    flight.lies(flightKey(path), flight, tile, coverCorners(3), null)
    flight.arm(path, prepared = true, index = 3, bitmap = cover, corners = coverCorners(3))
    flight.frozen = MID
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalFlight provides flight) {
                EditorScreen(m)
                FlightLayer(frozen = MID)
            }
        }
    }
}

/** The editor on the cover it was opened from, before the photo itself: fitted to the pixel, no ring of ground round it. */
private fun Paparazzi.editorStandInFitted(name: String) {
    val m = model(context)
    m.picture = null
    m.coverStandIn = 3 to placeholder(900, 600)
    snapshot(name) { Screen { EditorScreen(m) } }
}

/** The cover's flight held still, upright. */
class FlightShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun homeFlightMid() = paparazzi.homeFlightMid("home_flight_mid")

    @Test
    fun editorFlightMid() = paparazzi.editorFlightMid("editor_flight_mid", Rect(48f, 760f, 716f, 1586f))

    @Test
    fun editorStandInFitted() = paparazzi.editorStandInFitted("editor_standin_fitted")
}

/** The cover's flight held still on a phone on its side. */
class FlightShotsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun homeFlightMid() = paparazzi.homeFlightMid("home_flight_mid_landscape")

    @Test
    fun editorFlightMid() = paparazzi.editorFlightMid("editor_flight_mid_landscape", Rect(864f, 96f, 1880f, 706f))

    @Test
    fun editorStandInFitted() = paparazzi.editorStandInFitted("editor_standin_fitted_landscape")
}
