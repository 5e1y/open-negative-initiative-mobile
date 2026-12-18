package fr.courtillon.onimobile.shots

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Box
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.FlightLayer
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.PrintLook
import fr.courtillon.onimobile.ds.fitted
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.PhotoPlace
import fr.courtillon.onimobile.ui.coverCorners
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** How far along its way the editor's flight is held for its still. */
private const val MID = 0.5f

/** A pile's top print as Home's piles lay it: leaning, its border white. */
internal val pileLook = PrintLook(coverCorners(1), -1.5f, DS.Stroke.emphasis, DS.Colour.print)

/** The photo fitted in the screen's stage, as it shows when Back is pressed. */
internal fun Paparazzi.stageRect(picture: ImageBitmap): Rect {
    val d = context.resources.displayMetrics
    return fitted(Rect(0f, 0f, d.widthPixels.toFloat(), d.heightPixels.toFloat()), picture.width.toFloat() / picture.height)
}

/** The pile's print told to the flight as Home's piles will tell it, over the older cover's bare look. */
@androidx.compose.runtime.Composable
internal fun Dressed(flight: Flight, key: String) {
    Box(Modifier.onGloballyPositioned { flight.sources[key]?.let { r -> flight.lies(key, flight, r, pileLook, null) } })
}

/** Home with its last roll's photo flown back `share` of the way onto its pile, its print's look worn near the pile. */
private fun Paparazzi.homeFlightBack(name: String, share: Float, reduced: Boolean = false) {
    val m = model(context, step = Step.HOME)
    val photo = placeholder(900, 600)
    val key = flightKey(m.folder!!)
    val flight = Flight { reduced }
    // A clock that never ticks: the flight waits in the air for its print, held still by `frozen`.
    val scope = CoroutineScope(Dispatchers.Unconfined + BroadcastFrameClock())
    flight.scope = scope
    flight.back(key, photo, stageRect(photo))
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalFlight provides flight) {
                Home(m)
                Dressed(flight, key)
                FlightLayer(frozen = if (reduced) null else share)
            }
        }
    }
    scope.cancel()
}

/** Home with its last roll's print lifted off its pile `share` of the way to the photo's place, which the editor would lay. */
private fun Paparazzi.homeFlightOut(name: String, share: Float) {
    val m = model(context, step = Step.HOME)
    val cover = placeholder(900, 600)
    val path = m.folder!!
    m.lastCover = 3 to cover
    val flight = Flight { false }
    flight.arm(path, prepared = true, index = 3, bitmap = cover, look = pileLook)
    flight.frozen = share
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalFlight provides flight) {
                Home(m)
                PhotoPlace(null, cover.width.toFloat() / cover.height, flightKey(path))
                FlightLayer(frozen = share)
            }
        }
    }
}

/** The editor with a print half way in from `tile`, turned into the photo's preview: its bar and strip not yet come. */
private fun Paparazzi.editorFlightMid(name: String, tile: Rect) {
    val m = model(context)
    val cover = placeholder(900, 600)
    val path = m.folder!!
    m.picture = null
    val flight = Flight { false }
    flight.lies(flightKey(path), flight, tile, pileLook, null)
    flight.arm(path, prepared = true, index = 3, bitmap = cover, look = pileLook)
    // The photo's own preview read: the print has turned into it by half way, and lands where it will lie.
    val preview = negative(900, 600, 3)
    m.waiting = 3
    m.previews[3] = preview
    flight.develop(flightKey(path), 3, preview)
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

/** The print's flight held still, upright. */
class FlightShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun homeFlightBack30() = paparazzi.homeFlightBack("home_flight_back_30", 0.3f)

    @Test
    fun homeFlightBack70() = paparazzi.homeFlightBack("home_flight_back_70", 0.7f)

    @Test
    fun homeFlightOut30() = paparazzi.homeFlightOut("home_flight_out_30", 0.3f)

    @Test
    fun homeFlightBackReduced() = paparazzi.homeFlightBack("home_flight_back_reduced", 0.7f, reduced = true)

    @Test
    fun editorFlightMid() = paparazzi.editorFlightMid("editor_flight_mid", Rect(48f, 760f, 716f, 1586f))
}

/** The print's flight held still on a phone on its side. */
class FlightShotsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun homeFlightBack30() = paparazzi.homeFlightBack("home_flight_back_30_landscape", 0.3f)

    @Test
    fun homeFlightBack70() = paparazzi.homeFlightBack("home_flight_back_70_landscape", 0.7f)

    @Test
    fun homeFlightOut30() = paparazzi.homeFlightOut("home_flight_out_30_landscape", 0.3f)

    @Test
    fun editorFlightMid() = paparazzi.editorFlightMid("editor_flight_mid_landscape", Rect(864f, 96f, 1880f, 706f))
}
