package fr.courtillon.onimobile.shots

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.MotionSpecimen
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ds.SPECIMEN_ACCENTS
import fr.courtillon.onimobile.ds.Specimen
import fr.courtillon.onimobile.ds.Surface
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage

/** The design system's specimen, every component in every state, a page as long as its shelves. */
class SpecimenTest {
    private val camera = Camera(page(phone("fr"), UPRIGHT))

    @get:Rule
    val paparazzi = camera.paparazzi

    @After
    fun after() = done()

    @Test
    fun dsSpecimen() = camera.shoot("ds_specimen")
}

/** The specimen on a phone on its side, its shelves in two columns of near one height. */
class SpecimenLandscapeTest {
    private val camera = Camera(page(phone("fr").copy(screenWidth = phoneOnItsSide("fr").screenWidth), ON_ITS_SIDE))

    @get:Rule
    val paparazzi = camera.paparazzi

    @After
    fun after() = done()

    @Test
    fun dsSpecimen() = camera.shoot("ds_specimen_landscape")
}

/** The specimen's motion shelf alone, upright and on its side, each curve drawn from its own spec. */
class MotionSpecimenTest {
    private val camera = Camera(page(phone("fr"), MOTION), content = { MotionSpecimen(it) })

    @get:Rule
    val paparazzi = camera.paparazzi

    @After
    fun after() = done()

    @Test
    fun dsMotion() = camera.shoot("ds_motion")
}

class MotionSpecimenLandscapeTest {
    private val camera = Camera(page(phone("fr").copy(screenWidth = phoneOnItsSide("fr").screenWidth), MOTION), content = { MotionSpecimen(it) })

    @get:Rule
    val paparazzi = camera.paparazzi

    @After
    fun after() = done()

    @Test
    fun dsMotion() = camera.shoot("ds_motion_landscape")
}

/** The specimen's budget is its count: the accent key's lit states and the accent keycap, no fewer, so no stray accent hides. */
class SpecimenAccentsTest {
    private val capture = Capture()
    private val camera = Camera(page(phone("fr"), UPRIGHT), capture)

    @get:Rule
    val paparazzi = camera.paparazzi

    @After
    fun after() = done()

    @Test
    fun theSpecimenShowsItsAccentsExactly() {
        camera.shoot("specimen_accents")
        val density = phone("fr").density.dpiValue / 160f
        assertEquals(SPECIMEN_ACCENTS, AccentGuard.regions(capture.image!!, density).size)
        assertEquals(SPECIMEN_ACCENTS, AccentGuard.budget("ds_specimen_landscape"))
    }
}

/**
 * The specimen's camera on `device`: it runs the specimen until a held finger has sunk every key it holds and keeps the
 * last frame alone, cut to the specimen's own height, for `inner` (the accent guard's writer unless told).
 */
private class Camera(
    device: DeviceConfig,
    inner: SnapshotHandler? = null,
    private val content: @Composable (Modifier) -> Unit = { Specimen(it) },
) : SnapshotHandler {
    private val inner = inner ?: AccentGuard.around(device.density.dpiValue / 160f)
    private var tall = 0

    val paparazzi = Paparazzi(
        deviceConfig = device,
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 0.0,
        snapshotHandler = this,
        useDeviceResolution = true,
    )

    fun shoot(name: String) {
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                CompositionLocalProvider(LocalHaptics provides remember { recording() }) {
                    Surface(ground = Ground.GROUND, alignment = Alignment.TopCenter) { content(Modifier.onSizeChanged { tall = it.height }) }
                }
            }
        }
        paparazzi.gif(view, name, 0, SETTLED, FPS)
    }

    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
        val frame = inner.newFrameHandler(snapshot, 1, -1)
        var left = frameCount
        return object : SnapshotHandler.FrameHandler {
            override fun handle(image: BufferedImage) {
                if (--left > 0) return
                check(tall in 1..image.height) { "the specimen, $tall px, does not fit its page of ${image.height}" }
                frame.handle(image.getSubimage(0, 0, image.width, tall))
            }

            override fun close() = frame.close()
        }
    }

    override fun close() = inner.close()
}

/** A page on `device` `tall` px, upright, past its specimen's foot (the camera checks it): the shot keeps the specimen's height. */
private fun page(device: DeviceConfig, tall: Int) = device.copy(screenHeight = tall)

/** How long the specimen runs before its frame is kept, past every press's sinking, and how often it is drawn. */
private const val SETTLED = 1000L
private const val FPS = 10

/** The pages, upright and on its side: each about a third past its specimen, so a shelf more still fits. */
private const val UPRIGHT = 44000
private const val ON_ITS_SIDE = 24000
private const val MOTION = 3000
