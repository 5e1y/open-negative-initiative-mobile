package fr.courtillon.onimobile.shots

import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.PreparingStep
import fr.courtillon.onimobile.ui.WindowStep
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FilmFormat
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

/** Step one on a short phone: the rows above Continue, never under it. */
class PrepareShortTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenHeight = SHORT))

    @After
    fun after() = done()

    @Test
    fun prepareShort() {
        val m = model(paparazzi.context, step = Step.FILM).allTiles()
        paparazzi.snapshot("prepare_1_short_640") { Screen { Inspected { FilmStep(m) } } }
    }
}

/** The frame's format under the canisters: left to the scans, then one chosen. */
class PrepareFormatTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun auto() = paparazzi.format("prepare_1_format_auto", null)

    @Test
    fun half() = paparazzi.format("prepare_1_format_half", FilmFormat.HALF)

    @Test
    fun widest() = paparazzi.format("prepare_1_format_panoramic", FilmFormat.PANORAMIC)
}

class PrepareFormatLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun auto() = paparazzi.format("prepare_1_format_auto_landscape", null, Film.MONOCHROME)

    @Test
    fun half() = paparazzi.format("prepare_1_format_half_landscape", FilmFormat.HALF)
}

private fun Paparazzi.format(name: String, format: FilmFormat?, film: Film = Film.COLOUR) {
    val m = model(context, step = Step.FILM).allTiles()
    m.prep.lay(m.prep.choice.copy(format = format, film = film))
    // Long enough for the row to have slid to the format chosen.
    settled(name, FORMAT_SLID) { Cutout { Inspected { FilmStep(m) } } }
}

/** The three steps with type at 200 %, upright: what does not fit scrolls above the pinned key, nothing is cut. */
class PrepareLargeTypeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 2f))

    @After
    fun after() = done()

    @Test
    fun film() = paparazzi.snapshot("prepare_1_large_type") { Screen { Inspected { FilmStep(model(paparazzi.context, step = Step.FILM).allTiles()) } } }

    @Test
    fun window() = paparazzi.snapshot("prepare_2_large_type") { Screen { WindowStep(model(paparazzi.context, step = Step.WINDOW)) } }

    @Test
    fun preparing() = paparazzi.snapshot("prepare_3_large_type") { Screen { PreparingStep(underWay(model(paparazzi.context))) } }
}

/** The same on a phone on its side, where the owner found Stop past the screen's foot. */
class PrepareLargeTypeLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(fontScale = 2f))

    @After
    fun after() = done()

    @Test
    fun film() = paparazzi.snapshot("prepare_1_large_type_landscape") { Screen { Cutout { Inspected { FilmStep(model(paparazzi.context, step = Step.FILM).allTiles()) } } } }

    @Test
    fun window() = paparazzi.snapshot("prepare_2_large_type_landscape") { Screen { WindowStep(model(paparazzi.context, step = Step.WINDOW)) } }

    @Test
    fun preparing() = paparazzi.snapshot("prepare_3_large_type_landscape") { Screen { PreparingStep(underWay(model(paparazzi.context))) } }
}

private const val FORMAT_SLID = 1500L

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
        val view = ComposeView(paparazzi.context).apply { setContent { Screen { Inspected { FilmStep(m) } } } }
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
