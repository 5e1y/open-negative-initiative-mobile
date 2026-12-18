package fr.courtillon.onimobile.shots

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.majority
import fr.courtillon.onimobile.ui.stageHeight
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The editor rendered and its strip read back: the gate's pad in the strip's middle, its rim even round the open
 * frame's tile, clear of the glass.
 */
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
    private val s = DS.StripStyle

    private fun px(dp: Float) = (dp * density).roundToInt()

    private fun render(laid: RollModel.() -> Unit): Pair<BufferedImage, RollModel> {
        val m = model(paparazzi.context).apply(laid)
        paparazzi.snapshot { Screen { EditorScreen(m) } }
        return capture.image!! to m
    }

    /** The pad's box and its tile's, each as left, top, right and bottom. */
    private class Read(val pad: IntArray, val tile: IntArray)

    private fun grey(image: BufferedImage, x: Int, y: Int) = image.getRGB(x, y) and 0xFF

    /** How far from `x`, `y` by steps of `dx`, `dy` the picture first reads `found`, short of its edge. */
    private fun run(image: BufferedImage, x: Int, y: Int, dx: Int, dy: Int, found: (Int) -> Boolean): Int {
        var n = 0
        while (x + n * dx in 0 until image.width && y + n * dy in 0 until image.height && !found(grey(image, x + n * dx, y + n * dy))) n++
        return n
    }

    /**
     * The open frame's tile and the pad under it, read outward from the tile's middle: the tile ends where its own grey
     * does, the pad where the ground begins.
     */
    private fun read(image: BufferedImage, m: RollModel): Read {
        // The gate along the roll's run; across it, the tile row under the stage, or the column left of the parameters.
        val e = DS.EditorStyle
        val (wide, tall) = image.width / density to image.height / density
        val column = if (wide.dp < e.narrowWindow) e.columnNarrow else e.column
        val stage = stageHeight(wide.dp, tall.dp, majority(m.aspects)).value
        val x = if (vertical) image.width - px(column.value + s.column.value / 2) else image.width / 2
        val y = if (vertical) image.height / 2 else px(e.bar.value + stage + s.top.value + s.tile.value / 2)
        val own = grey(image, x, y)
        val steps = listOf(-1 to 0, 0 to -1, 1 to 0, 0 to 1)
        val tile = steps.map { (dx, dy) -> run(image, x, y, dx, dy) { abs(it - own) > 6 } }
        // The pad ends where its own flat face does: on the ground, or against a neighbour 4 apart.
        val face = DS.StripStyle.padFace.toArgb() and 0xFF
        val pad = steps.mapIndexed { k, (dx, dy) -> tile[k] + run(image, x + tile[k] * dx, y + tile[k] * dy, dx, dy) { abs(it - face) > 1 } }
        // A run counts the pixels inside: the box's far sides lie one short of where it stopped.
        fun box(reach: List<Int>) = intArrayOf(x - reach[0] + 1, y - reach[1] + 1, x + reach[2] - 1, y + reach[3] - 1)
        return Read(box(pad), box(tile))
    }

    private fun gated(laid: RollModel.() -> Unit) {
        val (image, m) = render(laid)
        val found = read(image, m)
        val (x0, y0, x1, y1) = found.pad
        val clear = px(s.rim.value)
        assertTrue("pad $x0,$y0 to $x1,$y1 within ${clear}px of the glass", x0 >= clear && y0 >= clear && x1 < image.width - clear && y1 < image.height - clear)
        // The pad never moves: its middle is the strip's.
        val (centre, middle) = if (vertical) (y0 + y1 + 1) / 2f to image.height / 2f else (x0 + x1 + 1) / 2f to image.width / 2f
        assertTrue("pad's centre $centre, the strip's middle $middle", abs(centre - middle) <= 1f)
        // Its rim stands even round the tile it holds.
        val rims = listOf(found.tile[0] - x0, found.tile[1] - y0, x1 - found.tile[2], y1 - found.tile[3])
        val rim = s.rim.value * density
        assertTrue("rims $rims px, each ${rim}px", rims.all { abs(it - rim) <= 1.5f })
    }

    @Test
    fun aFrameMidRollRestsInTheGate() = gated { opened(3) }

    @Test
    fun theFirstFrameRestsInTheGate() = gated { opened(0) }

    @Test
    fun theLastFrameRestsInTheGate() = gated { opened(frames.lastIndex) }

    @Test
    fun aRollOfOnePhotoRestsInTheGate() = gated { single() }

    /** Twin: a pad cut at the glass's edge is read against the glass, a rim a tile ate into is read short. */
    @Test
    fun aCutPadIsTold() {
        val ground = DS.Colour.ground.toArgb() and 0xFF
        val image = BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until 80) for (x in 0 until 120) image.setRGB(x, y, 0x010101 * ground)
        // A pad from x = 40 to the picture's right edge, its tile 10 px inside on the left and 4 on the right.
        val face = DS.StripStyle.padFace.toArgb() and 0xFF
        for (y in 20 until 60) for (x in 40 until 120) image.setRGB(x, y, 0x010101 * face)
        for (y in 30 until 50) for (x in 50 until 116) image.setRGB(x, y, 0x808080)
        val own = grey(image, 80, 40)
        val right = run(image, 80, 40, 1, 0) { abs(it - own) > 6 }
        assertEquals(36, right)
        val reach = right + run(image, 80 + right, 40, 1, 0) { abs(it - face) > 1 }
        assertEquals(40, reach)
        assertTrue(80 + reach - 1 >= image.width - px(s.rim.value))
        // Twin: upward the tile and the pad end where they were drawn.
        assertEquals(11, run(image, 80, 40, 0, -1) { abs(it - own) > 6 })
    }
}

class StripGateTest : StripGate(phone("fr"), vertical = false)

class StripGateLandscapeTest : StripGate(phoneOnItsSide("fr"), vertical = true)
