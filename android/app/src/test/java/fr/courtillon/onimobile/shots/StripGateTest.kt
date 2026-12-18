package fr.courtillon.onimobile.shots

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.GateStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.stageHeight
import fr.courtillon.onimobile.ui.toolsHeight
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The editor rendered and its strip read back: the gate's brackets locked round the open frame's tile, 2 dp clear of it,
 * centred on the strip's middle, clear of the glass.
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
    private val g = GateStyle
    private val ground = DS.Colour.ground.toArgb() and 0xFF
    private val ink = GateStyle.ink.toArgb() and 0xFF

    private fun px(dp: Float) = (dp * density).roundToInt()
    private fun at(dp: Float) = (dp * density).toInt()

    private fun render(laid: RollModel.() -> Unit): Pair<BufferedImage, RollModel> {
        val m = model(paparazzi.context).apply(laid)
        paparazzi.snapshot { Screen { EditorScreen(m) } }
        return capture.image!! to m
    }

    private fun grey(image: BufferedImage, x: Int, y: Int) = image.getRGB(x, y) and 0xFF

    /** How far from `x`, `y` by steps of `dx`, `dy` the picture first reads `found`, short of its edge. */
    private fun run(image: BufferedImage, x: Int, y: Int, dx: Int, dy: Int, found: (Int) -> Boolean): Int {
        var n = 0
        while (x + n * dx in 0 until image.width && y + n * dy in 0 until image.height && !found(grey(image, x + n * dx, y + n * dy))) n++
        return n
    }

    /** Outward from `x`, `y`: the ground's run, then the stroke's, each in pixels; a stroke cut by the glass runs short. */
    private fun outward(image: BufferedImage, x: Int, y: Int, dx: Int, dy: Int): Pair<Int, Int> {
        val half = (ground + ink) / 2
        val clear = run(image, x, y, dx, dy) { it >= half }
        val stroke = run(image, x + clear * dx, y + clear * dy, dx, dy) { it < half }
        return clear to stroke
    }

    /** The open frame's tile as left, top, right and bottom, read outward from the strip's middle by its own grey. */
    private fun read(image: BufferedImage, m: RollModel): IntArray {
        // The gate along the roll's run; across it, the tile row at the foot, or the column left of the parameters.
        val e = DS.EditorStyle
        val (wide, tall) = image.width / density to image.height / density
        val column = if (wide.dp < e.narrowWindow) e.columnNarrow else e.column
        val tools = toolsHeight(tall.dp, 1f)
        val stage = stageHeight(tall.dp, tools).value
        val x = if (vertical) image.width - px(column.value + s.column.value / 2) else image.width / 2
        // Upright the strip sits at the foot, under the tools.
        val y = if (vertical) image.height / 2 else px(e.bar.value + stage + tools.value + s.top.value + s.tile.value / 2)
        val own = grey(image, x, y)
        val reach = listOf(-1 to 0, 0 to -1, 1 to 0, 0 to 1).map { (dx, dy) -> run(image, x, y, dx, dy) { abs(it - own) > 6 } }
        // A run counts the pixels inside: the box's far sides lie one short of where it stopped.
        return intArrayOf(x - reach[0] + 1, y - reach[1] + 1, x + reach[2] - 1, y + reach[3] - 1)
    }

    /** Whether the stroke's far edge, `clear` and `stroke` px out from a tile edge at `edge`, lies a halo inside the glass. */
    private fun inside(edge: Int, clear: Int, stroke: Int, limit: Int, step: Int): Boolean {
        val far = edge + step * (clear + stroke)
        val halo = px(g.halo.value)
        return if (step < 0) far + 1 >= halo && stroke > 0 else far <= limit - 1 - halo && stroke > 0
    }

    private fun gated(laid: RollModel.() -> Unit) {
        // The open frame's tile in one flat grey, so its edges read where it was drawn.
        val (image, m) = render {
            laid()
            photo?.index?.toInt()?.let { tiles[it] = placeholder(96, 64, grey = 0x60, sky = false) }
        }
        val (x0, y0, x1, y1) = read(image, m)
        val out = (g.clear.value + g.stroke.value / 2) * density
        // (a) Locked ink on each side's arm, 5 dp in from the corner.
        val (l, r) = (x0 - out).toInt() to (x1 + 1 + out).toInt()
        val (t, b) = (y0 - out).toInt() to (y1 + 1 + out).toInt()
        val arms = listOf(l to y0 + at(5f), r to y0 + at(5f), l to y1 - at(5f), r to y1 - at(5f))
        arms.forEach { (x, y) -> assertTrue("ink ${grey(image, x, y)} at $x,$y", grey(image, x, y) >= 0xE0) }
        // (b) The arms stop short of each side's middle.
        val (mx, my) = (x0 + x1) / 2 to (y0 + y1) / 2
        listOf(l to my, r to my, mx to t, mx to b).forEach { (x, y) ->
            assertTrue("ground ${grey(image, x, y)} at $x,$y", abs(grey(image, x, y) - ground) <= 2)
        }
        // (c) Out from the tile's edges: the ground for `clear`, then the stroke, each within a pixel.
        val clear = g.clear.value * density
        val stroke = g.stroke.value * density
        val sides = listOf(
            outward(image, x0 - 1, y0 + at(5f), -1, 0), outward(image, x1 + 1, y0 + at(5f), 1, 0),
            outward(image, x0 + at(5f), y0 - 1, 0, -1), outward(image, x0 + at(5f), y1 + 1, 0, 1),
        )
        sides.forEach { (c, k) -> assertTrue("clear $c px, stroke $k px", abs(c - clear) <= 1.5f && abs(k - stroke) <= 1.5f) }
        // (d) The gate's middle is the strip's.
        val (lo, hi) = if (vertical) (y0 - sides[2].first - sides[2].second) to (y1 + sides[3].first + sides[3].second)
        else (x0 - sides[0].first - sides[0].second) to (x1 + sides[1].first + sides[1].second)
        val centre = (lo + hi + 1) / 2f
        val middle = if (vertical) image.height / 2f else image.width / 2f
        assertTrue("gate's centre $centre, the strip's middle $middle", abs(centre - middle) <= 1f)
        // (e) Every bracket clear of the glass by its halo.
        assertTrue(inside(x0 - 1, sides[0].first, sides[0].second, image.width, -1))
        assertTrue(inside(x1 + 1, sides[1].first, sides[1].second, image.width, 1))
        assertTrue(inside(y0 - 1, sides[2].first, sides[2].second, image.height, -1))
        assertTrue(inside(y1 + 1, sides[3].first, sides[3].second, image.height, 1))
    }

    @Test
    fun aFrameMidRollRestsInTheGate() = gated { opened(3) }

    @Test
    fun theFirstFrameRestsInTheGate() = gated { opened(0) }

    @Test
    fun theLastFrameRestsInTheGate() = gated { opened(frames.lastIndex) }

    @Test
    fun aRollOfOnePhotoRestsInTheGate() = gated { single() }

    /** Twin: a bracket cut at the glass's edge is told, one standing a halo inside it is not. */
    @Test
    fun aCutBracketIsTold() {
        val image = BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until 80) for (x in 0 until 120) image.setRGB(x, y, 0x010101 * ground)
        // A tile from x = 6, its bracket's stroke 2 px out and 5 wide: cut by the glass at x = 0.
        for (y in 20 until 60) for (x in 6 until 100) image.setRGB(x, y, 0x808080)
        for (y in 20 until 30) for (x in 0 until 4) image.setRGB(x, y, 0x010101 * ink)
        val (c, k) = outward(image, 5, 25, -1, 0)
        assertEquals(2, c)
        assertEquals(4, k)
        assertFalse(inside(5, c, k, image.width, -1))
        // Twin: on the right, 2 px clear and 5 of stroke, ending well inside.
        for (y in 20 until 30) for (x in 102 until 107) image.setRGB(x, y, 0x010101 * ink)
        val (c2, k2) = outward(image, 100, 25, 1, 0)
        assertEquals(2 to 5, c2 to k2)
        assertTrue(inside(100, c2, k2, image.width, 1))
    }
}

class StripGateTest : StripGate(phone("fr"), vertical = false)

class StripGateLandscapeTest : StripGate(phoneOnItsSide("fr"), vertical = true)
