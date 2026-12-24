package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.FlightLayer
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPaper
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.Arrival
import fr.courtillon.onimobile.ui.ArrivalLayer
import fr.courtillon.onimobile.ui.GridScreen
import fr.courtillon.onimobile.ui.HomewardLayer
import fr.courtillon.onimobile.ui.LocalArrival
import fr.courtillon.onimobile.ui.LocalWorkshop
import fr.courtillon.onimobile.ui.ProvidePockets
import fr.courtillon.onimobile.ui.RollActs
import fr.courtillon.onimobile.ui.gridBack
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Every tile of the roll drawn, as a roll read whole shows them. */
private fun RollModel.whole() = apply {
    grid = true
    failed.clear()
    for (i in aspects.indices) if (tiles[i] == null) tiles[i] = placeholder((192 * aspects[i]).toInt(), 192, grey = tileSeed(i))
}

/** What the head can do on a phone: dress the pocket and show the folder in Files. */
private val everyAct = RollActs(files = { {} }, look = {})

@Composable
private fun Grid(m: RollModel, held: Float?, menu: Boolean = false) = Inspected { GridScreen(m, back = {}, acts = everyAct, held = held, menu = menu) {} }

/** The open roll's head held on its way from the top of the grid into the bar, then with photos gone up in its pocket. */
class HeadShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    private fun head(name: String, held: Float, shape: PocketShape = PocketShape.NOTCH, paper: PocketPaper = PocketPaper.WOVE) {
        val m = model(paparazzi.context).whole()
        m.looks.set(m.folder!!, PocketLook(shape, paper))
        paparazzi.settled("head_$name", SETTLES) { Grid(m, held) }
    }

    @Test fun menu() = paparazzi.settled("head_menu", SETTLES) { Grid(model(paparazzi.context).whole(), 0f, menu = true) }
    @Test fun menuInBar() = paparazzi.settled("head_menu_bar", SETTLES) { Grid(model(paparazzi.context).whole(), 2f, menu = true) }
    @Test fun rest() = head("1_rest", 0f)
    @Test fun leaving() = head("2_leaving", 0.12f)
    @Test fun half() = head("3_half", 0.5f)
    @Test fun late() = head("4_late", 0.85f)
    @Test fun bar() = head("5_bar", 1f)
    @Test fun filling() = head("6_filling", 1.9f)
    @Test fun full() = head("7_full", 3f)
    @Test fun envelope() = head("8_envelope", 0f, PocketShape.ENVELOPE, PocketPaper.KRAFT)
    @Test fun envelopeFull() = head("8_envelope_full", 3f, PocketShape.ENVELOPE, PocketPaper.KRAFT)
    /** The held look's disc at the foot, five photos passed with it. */
    @Test fun brush() = paparazzi.settled("head_brush", SETTLES) { Grid(held(model(paparazzi.context).whole(), 3).apply { passed.addAll(listOf(5, 6, 7, 8, 11)) }, 1f) }
    @Test fun clear() = head("9_clear", 2.2f, PocketShape.CLEAR, PocketPaper.GLASSINE)
}

/** On a phone 360 dp wide at twice the type: the four keys and the name still hold, whole. */
class HeadSmallShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(xdpi = 480, ydpi = 480, density = com.android.resources.Density.create(480), fontScale = 2f))

    @After
    fun after() = done()

    @Test fun rest() = paparazzi.settled("head_small_rest", SETTLES) { Grid(model(paparazzi.context).whole(), 0f) }
    @Test fun bar() = paparazzi.settled("head_small_bar", SETTLES) { Grid(model(paparazzi.context).whole(), 2f) }
}

class HeadSideShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test fun side() = paparazzi.settled("head_side", SETTLES) { Grid(model(paparazzi.context).whole().apply { looks.set(folder!!, PocketLook.PLAIN) }, null) }
}

/**
 * The whole way from Home to the grid and back, its frames laid side by side to look at: the pocket gives its photos, comes
 * up in the head, then goes home. It is seen once and once only on every frame.
 */
class HeadTripTest {
    private var arrival: Arrival? = null
    private var flight: Flight? = null
    private var root: android.view.View? = null
    private val strip = Strip { arrival?.active == true || flight?.aloft() != null }

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone("fr"), theme = "android:Theme.Material.NoActionBar", snapshotHandler = strip, useDeviceResolution = true)

    @After
    fun after() = done()

    private fun play(ms: Long, photos: Int = Int.MAX_VALUE, from: Int? = null, then: suspend (RollModel, Arrival, Flight) -> Unit): RollModel {
        val m = model(paparazzi.context, step = Step.HOME).whole().apply {
            looks.set(folder!!, PocketLook(PocketShape.NOTCH, PocketPaper.WOVE))
            grid = false
            if (photos < 20) roll = roll!!.let { it.copy(photos = it.photos.take(photos), prepared = it.prepared.take(photos)) }.also { flat = null }
        }
        val view = ComposeView(paparazzi.context).apply {
            root = this
            setContent {
                Screen {
                    val f = androidx.compose.runtime.remember { Flight { false } }.also { flight = it }
                    f.scope = androidx.compose.runtime.rememberCoroutineScope()
                    CompositionLocalProvider(LocalFlight provides f) {
                        ProvidePockets(m) {
                            val a = LocalArrival.current!!.also { arrival = it }
                            val shop = LocalWorkshop.current!!
                            Box(Modifier.fillMaxSize()) {
                                RollScene(m, everyAct) { Home(m) }
                                HomewardLayer()
                                ArrivalLayer(m)
                                FlightLayer()
                            }
                            LaunchedEffect(Unit) {
                                repeat(HELD) { withFrameNanos {} }
                                val (face, box) = shop.atHome(m.folder!!)!!
                                // From a photo far down, its grid opens there, the pocket already in the bar.
                                if (from == null) a.begin(m.folder!!, face, box) else m.waiting = from
                                m.grid = true
                                m.step = Step.EDITOR
                                then(m, a, f)
                            }
                        }
                    }
                }
            }
        }
        paparazzi.gif(view, "trip", 0, ms, FPS)
        return m
    }

    @Test
    fun opened() {
        play(4200) { _, _, _ -> }
        strip.save("head_trip_open", from = HELD, most = 60)
        assertTrue(strip.playing.any { it })
        assertEquals("the grid is left alone", false, strip.playing.last())
    }

    @Test
    fun aFewPhotos() {
        play(3600, photos = 5) { _, _, _ -> }
        strip.save("head_trip_few", from = HELD, most = 50)
        assertEquals(false, strip.playing.last())
    }

    @Test fun home() = goneHome("head_trip_home")

    @Test fun homeFilled() = goneHome("head_trip_home_filled", at = 20)

    private fun goneHome(name: String, at: Int? = null) {
        var from = 0
        play(if (at == null) 5000 else 2400, from = at) { m, a, f ->
            while (a.active) withFrameNanos {}
            repeat(if (at == null) 4 else 24) { withFrameNanos {} }
            from = strip.frames.size - 1
            f.gridBack(m)
        }
        strip.save(name, from = from, most = 20, every = 1)
        assertEquals(false, strip.playing.last())
    }

    /** An export done with, closed from the grid: its pocket goes back to its place on Home. */
    @Test
    fun putAway() {
        var from = 0
        val m = play(9000) { m, a, _ ->
            while (a.active) withFrameNanos {}
            m.ending = doneRoll()
            m.exportShown = true
            repeat(70) { withFrameNanos {} }
            from = strip.frames.size - 4
            root?.tap(0.08f, 0.055f)
        }
        strip.save("head_trip_put_away", from = from, most = 50, every = 1)
        assertEquals(Step.HOME, m.step)
    }

    private companion object {
        const val HELD = 12
        const val FPS = 30
    }
}
