package fr.courtillon.onimobile.shots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot as Shot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.LocalOverture
import fr.courtillon.onimobile.ui.Overture
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The opening played whole on Home, its frames laid side by side on one picture to look at; what it leaves is Home itself. */
abstract class OvertureShots(private val name: String, private val device: DeviceConfig) {
    private var watched: Overture? = null
    private val strip = Strip { watched?.active == true }

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = device,
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = strip,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    /** Home with the opening played on it from its `HELD`th frame, for `ms`; `touched`, a finger comes down as it begins. */
    internal fun play(m: RollModel, overture: Overture, ms: Long = WHOLE, touched: Boolean = false) {
        watched = overture
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                Screen {
                    CompositionLocalProvider(LocalOverture provides remember { overture }) {
                        Home(m)
                    }
                    LaunchedEffect(Unit) {
                        repeat(HELD) { withFrameNanos {} }
                        overture.hold(Offset(device.screenWidth / 2f, device.screenHeight / 2f), device.density.dpiValue / 160f)
                        repeat(2) { withFrameNanos {} }
                        overture.begin()
                        if (touched) overture.hurry()
                    }
                }
            }
        }
        paparazzi.gif(view, name, 0, ms, FPS)
    }

    /** `m`'s Home, opened: the frames go to `name`'s picture, and the last is Home as it stood before. */
    protected fun opened(m: RollModel) {
        val overture = Overture()
        play(m, overture)
        strip.save("opening_$name", from = HELD)
        assertTrue(strip.playing.any { it })
        assertFalse("still playing", strip.playing.last())
        val (before, mid, last) = listOf(HELD - 2, HELD + 14, strip.frames.lastIndex).map { strip.frames[it] }
        assertTrue("the opening leaves Home as it is", same(before, last))
        // Twin: midway it is not.
        assertFalse(same(before, mid))
    }

    private fun same(a: BufferedImage, b: BufferedImage) = (0 until a.height).all { y -> (0 until a.width).all { x -> near(a.getRGB(x, y), b.getRGB(x, y)) } }
    private fun near(a: Int, b: Int) = listOf(16, 8, 0).all { kotlin.math.abs((a shr it and 0xFF) - (b shr it and 0xFF)) <= 8 }

    protected companion object {
        const val HELD = 8
        const val FPS = 30
        const val WHOLE = 2050L
    }

    /** Whether the opening was still playing on each frame drawn: its end with the screen tells nothing. */
    protected val playing: List<Boolean> get() = strip.playing
}

/** Every frame of a run, a third of its size, laid in rows, and whether `plays` as each is drawn. */
internal class Strip(private val plays: () -> Boolean) : SnapshotHandler {
    val playing = mutableListOf<Boolean>()
    val frames = mutableListOf<BufferedImage>()

    override fun newFrameHandler(snapshot: Shot, frameCount: Int, fps: Int) = object : SnapshotHandler.FrameHandler {
        override fun handle(image: BufferedImage) {
            playing += plays()
            frames += scaled(image, 3)
        }

        override fun close() {}
    }

    private fun scaled(image: BufferedImage, by: Int) = BufferedImage(image.width / by, image.height / by, BufferedImage.TYPE_INT_RGB).apply {
        createGraphics().run {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            drawImage(image, 0, 0, width, height, null)
            dispose()
        }
    }

    fun save(name: String, from: Int, most: Int = 20, every: Int = 2) {
        val shown = frames.drop(from + 1).filterIndexed { i, _ -> i % every == 0 }.take(most)
        val (w, h) = shown.first().width to shown.first().height
        val across = if (w > h) 4 else 10
        val sheet = BufferedImage((w + 8) * across, (h + 8) * ((shown.size + across - 1) / across), BufferedImage.TYPE_INT_RGB)
        sheet.createGraphics().run {
            shown.forEachIndexed { i, f -> drawImage(f, i % across * (w + 8), i / across * (h + 8), null) }
            dispose()
        }
        ImageIO.write(sheet, "png", File("src/test/snapshots/images").apply { mkdirs() }.resolve("$name.png"))
    }

    override fun close() {}
}

class OvertureTest : OvertureShots("home", phone("fr")) {
    @Test
    fun home() = opened(model(paparazzi.context, step = Step.HOME))
}

class OvertureOneTest : OvertureShots("one", phone("fr")) {
    @Test
    fun one() = opened(model(paparazzi.context, step = Step.HOME).apply { rolls = rolls.take(1) })
}

/** A touch as it begins has Home whole within a third of a second; left alone, it still plays then. */
class OvertureTouchedTest : OvertureShots("touched", phone("fr")) {
    private fun plays(touched: Boolean): Boolean {
        play(model(paparazzi.context, step = Step.HOME), Overture(), 1000L * (HELD + 2) / 30 + 400, touched)
        assertTrue(playing.any { it })
        return playing.last()
    }

    @Test
    fun touched() = assertFalse(plays(touched = true))

    @Test
    fun leftAlone() = assertTrue(plays(touched = false))
}

class OvertureEmptyTest : OvertureShots("empty", phone("fr")) {
    @Test
    fun empty() = opened(model(paparazzi.context, step = Step.HOME).apply { rolls = emptyList() })
}

class OverturePhotosTest : OvertureShots("photos", phone("fr")) {
    @Test
    fun photos() = opened(model(paparazzi.context, step = Step.HOME).apply { singles(14) })
}

class OvertureSideTest : OvertureShots("side", phoneOnItsSide("fr")) {
    @Test
    fun side() = opened(model(paparazzi.context, step = Step.HOME))
}
