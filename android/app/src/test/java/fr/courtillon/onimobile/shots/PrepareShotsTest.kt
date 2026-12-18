package fr.courtillon.onimobile.shots

import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.PageFit
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage

/** Continue at work, upright: run past the key's wait so its turning mark shows where its chevron was. */
class PrepareBusyTest {
    private val camera = Last(phone("fr"))

    @get:Rule
    val paparazzi = camera.paparazzi

    @After
    fun after() = done()

    @Test
    fun prepareBusy() = camera.shoot("prepare_1_busy")
}

class PrepareBusyLandscapeTest {
    private val camera = Last(phoneOnItsSide("fr"))

    @get:Rule
    val paparazzi = camera.paparazzi

    @After
    fun after() = done()

    @Test
    fun prepareBusy() = camera.shoot("prepare_1_busy_landscape")
}

/** The page on a short phone: it gives room back and still does not scroll. */
class PrepareShortTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenHeight = SHORT))

    @After
    fun after() = done()

    @Test
    fun prepareFitShort() = fits(paparazzi, "prepare_1_fit_640")
}

/** The page with type at 130 %: it gives room back and still does not scroll. */
class PrepareLargeTypeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 1.3f))

    @After
    fun after() = done()

    @Test
    fun prepareFitLargeType() = fits(paparazzi, "prepare_1_fit_large_type")
}

/** The page on its side, 412 dp high, in two columns: nothing scrolls. */
class PrepareWideFitTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun prepareFitWide() = fits(paparazzi, "prepare_1_fit_landscape")
}

private fun fits(paparazzi: Paparazzi, name: String) {
    val m = model(paparazzi.context, step = Step.FILM).allTiles()
    val fit = PageFit()
    paparazzi.snapshot(name) { Screen { FilmStep(m, fit = fit) } }
    assertFalse("$name scrolls at level ${fit.level}", fit.scrolls)
}

/** 640 dp high at 2.625. */
private const val SHORT = 1680

/** A camera that runs the screen `SETTLED` ms and keeps its last frame alone, for the accent guard. */
private class Last(device: DeviceConfig) : SnapshotHandler {
    private val inner = AccentGuard.around(device.density.dpiValue / 160f)

    val paparazzi = Paparazzi(
        deviceConfig = device,
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 0.0,
        snapshotHandler = this,
        useDeviceResolution = true,
    )

    fun shoot(name: String) {
        val m = model(paparazzi.context, step = Step.FILM).allTiles().apply { busy = true }
        val view = ComposeView(paparazzi.context).apply { setContent { Screen { FilmStep(m) } } }
        paparazzi.gif(view, name, 0, SETTLED, FPS)
    }

    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
        val frame = inner.newFrameHandler(snapshot, 1, -1)
        var left = frameCount
        return object : SnapshotHandler.FrameHandler {
            override fun handle(image: BufferedImage) {
                if (--left == 0) frame.handle(image)
            }

            override fun close() = frame.close()
        }
    }

    override fun close() = inner.close()
}

private const val SETTLED = 700L
private const val FPS = 10
