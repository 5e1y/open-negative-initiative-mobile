package fr.courtillon.onimobile.shots

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.FilmStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** A roll at Prepare's first step, over every film a phone has. */
private fun drawn(context: Context): RollModel = model(context, step = Step.FILM).allTiles().apply {
    brands = long
}

/** Prepare's films, one drawer a maker, the roll's spine over them. */
class DrawerShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr"))

    @After
    fun after() = done()

    @Test
    fun drawers() = paparazzi.snapshot("film_drawers") { Screen { Inspected { FilmStep(drawn(paparazzi.context), stocksOpen = true) } } }

    @Test
    fun stands() = paparazzi.snapshot("film_stands") { Screen { Inspected { FilmStep(drawn(paparazzi.context)) } } }
}

class DrawerLandscapeShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun drawers() = paparazzi.snapshot("film_drawers_landscape") { Screen { Cutout { Inspected { FilmStep(drawn(paparazzi.context), stocksOpen = true) } } } }
}

/** With type at 200 %: fewer canisters to a row, every name whole. */
class DrawerLargeTypeShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 2f))

    @After
    fun after() = done()

    @Test
    fun drawers() = paparazzi.snapshot("film_drawers_large_type") { Screen { Inspected { FilmStep(drawn(paparazzi.context), stocksOpen = true) } } }
}

/** The way from the pocket to its films and back with another, its frames laid side by side to look at. */
class DrawerTripTest {
    private val strip = Strip { true }

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone("fr"), theme = "android:Theme.Material.NoActionBar", snapshotHandler = strip, useDeviceResolution = true)

    @After
    fun after() = done()

    @Test
    fun another() {
        val m = drawn(paparazzi.context)
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                Screen {
                    FilmStep(m)
                    val root = LocalView.current
                    LaunchedEffect(Unit) {
                        repeat(4) { withFrameNanos {} }
                        root.tap(0.16f, 0.95f)
                        repeat(36) { withFrameNanos {} }
                        root.tap(0.4f, 0.47f)
                    }
                }
            }
        }
        paparazzi.gif(view, "trip", 0, 4000, 30)
        strip.save("film_trip", from = 3, most = 60)
        assertEquals("kodak-gold200", m.stock)
    }
}

/** A finger put down and up at `x` and `y` of the way across the screen. */
internal suspend fun View.tap(x: Float, y: Float) {
    val t = SystemClock.uptimeMillis()
    fun send(action: Int, at: Long) = MotionEvent.obtain(t, t + at, action, x * width, y * height, 0).let { dispatchTouchEvent(it); it.recycle() }
    send(MotionEvent.ACTION_DOWN, 0)
    repeat(2) { withFrameNanos {} }
    send(MotionEvent.ACTION_UP, 60)
}
