package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.FlightLayer
import fr.courtillon.onimobile.ds.FlightStyle
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.flightKey
import org.junit.After
import org.junit.Rule
import org.junit.Test
import kotlin.math.min

/** A back swipe held half way: Home at `p / peekChrome` over the editor, the photo scrubbed `peekReach · p` to its pile. */
private fun Paparazzi.backPeek(name: String, p: Float = 0.5f) {
    val m = model(context)
    val photo = placeholder(900, 600)
    m.picture = photo
    val key = flightKey(m.folder!!)
    val flight = Flight { false }
    snapshot(name) {
        Screen {
            CompositionLocalProvider(LocalFlight provides flight) {
                RollScene(m, { min(1f, p / FlightStyle.peekChrome) }, { 1f }) { Home(m) }
                Dressed(flight, key)
                // The swipe's first progress, once the editor has told where its photo lies.
                Box(Modifier.onGloballyPositioned { if (!flight.peeking) flight.target(key)?.let { flight.peek(key, photo, it); flight.scrub(p) } })
                FlightLayer()
            }
        }
    }
}

/** The editor's back swipe held, upright. */
class BackPeekShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun backPeek50() = paparazzi.backPeek("back_peek_50")
}

/** The editor's back swipe held, on its side. */
class BackPeekShotsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun backPeek50() = paparazzi.backPeek("back_peek_50_landscape")
}
