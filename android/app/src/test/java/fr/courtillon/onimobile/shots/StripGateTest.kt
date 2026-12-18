package fr.courtillon.onimobile.shots

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.roundToInt

/** The editor rendered and its strip read back: the open frame's ring whole, clear of the glass, its tile in the middle. */
abstract class StripGate(private val device: DeviceConfig, private val vertical: Boolean) {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = device,
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    private val density = device.density.dpiValue / 160f

    private fun px(dp: Float) = (dp * density).roundToInt()

    private fun render(laid: RollModel.() -> Unit): BufferedImage {
        val m = model(paparazzi.context).apply(laid)
        paparazzi.snapshot { Screen { EditorScreen(m) } }
        return capture.image!!
    }

    /** The ring's light: near-white greys, brighter than any tile or the photo, found in the strip's quarter alone. */
    private fun ring(image: BufferedImage): IntArray? {
        var (x0, y0, x1, y1) = listOf(Int.MAX_VALUE, Int.MAX_VALUE, -1, -1)
        val xs = if (vertical) image.width * 3 / 4 until image.width else 0 until image.width
        val ys = if (vertical) 0 until image.height else image.height * 3 / 4 until image.height
        for (y in ys) for (x in xs) {
            val p = image.getRGB(x, y)
            val (r, g, b) = Triple(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF)
            if (r > 200 && abs(r - g) < 4 && abs(r - b) < 4) {
                x0 = minOf(x0, x); y0 = minOf(y0, y); x1 = maxOf(x1, x); y1 = maxOf(y1, y)
            }
        }
        return if (x1 < 0) null else intArrayOf(x0, y0, x1, y1)
    }

    private fun gated(laid: RollModel.() -> Unit) {
        val image = render(laid)
        val (x0, y0, x1, y1) = ring(image) ?: error("no ring in the strip")
        val clear = px(DS.StripStyle.clear.value)
        assertTrue("ring $x0,$y0 to $x1,$y1 within ${clear}px of the glass", x0 >= clear && y0 >= clear && x1 < image.width - clear && y1 < image.height - clear)
        // The ring stands even round its tile: its middle is the tile's, the gate's at the strip's middle.
        val (centre, middle) = if (vertical) (y0 + y1) / 2f to image.height / 2f else (x0 + x1) / 2f to image.width / 2f
        assertTrue("open tile's centre $centre, the strip's middle $middle", abs(centre - middle) <= 1f)
        // The whole ring: as long as the tile and its room each side, so no end of it is cut.
        val (along, tile) = if (vertical) (y1 - y0 + 1) to DS.StripStyle.height.value else (x1 - x0 + 1) to DS.StripStyle.tile.value
        val room = DS.StripStyle.ringRoom.value
        assertTrue("ring $along px long, tile and room ${px(tile + 2 * room)} px", abs(along - px(tile + 2 * room)) <= 2)
    }

    @Test
    fun aFrameMidRollRestsInTheGate() = gated { opened(3) }

    @Test
    fun theFirstFrameRestsInTheGate() = gated { opened(0) }

    @Test
    fun theLastFrameRestsInTheGate() = gated { opened(frames.lastIndex) }

    @Test
    fun aRollOfOnePhotoRestsInTheGate() = gated { single() }

    /** Twin: a ring cut at the glass's edge, as the strip laid it before, is found against the glass. */
    @Test
    fun aCutRingIsTold() {
        val image = BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB)
        for (x in 150 until 200) image.setRGB(x, 90, 0xDEDEDE)
        val (_, _, x1, _) = ring(image)!!
        assertEquals(199, x1)
        assertTrue(x1 >= image.width - px(DS.StripStyle.clear.value))
    }
}

class StripGateTest : StripGate(phone("fr"), vertical = false)

class StripGateLandscapeTest : StripGate(phoneOnItsSide("fr"), vertical = true)
