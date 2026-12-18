package fr.courtillon.onimobile.shots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.HaloStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.LocalStill
import fr.courtillon.onimobile.ui.Still
import fr.courtillon.onimobile.ui.lightOf
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.roundToInt

/** A cover's cast for the shots: a colour roll left warm, one left cool, a black and white one. */
private enum class Cast(val sky: List<Int>, val soil: List<Int>) {
    WARM(listOf(225, 200, 170), listOf(150, 105, 70)),
    GREY(listOf(205, 205, 205), listOf(80, 80, 80)),
    COOL(listOf(150, 175, 205), listOf(80, 98, 118)),
}

/** A tile of `w` by `h` in `cast`: a sky over a ground, `dim` levels darker at white so a cover's three tiles differ. */
private fun tile(w: Int, h: Int, cast: Cast, dim: Int = 0): IntArray = IntArray(w * h) { i ->
    val t = (i / w).toFloat() / (h - 1)
    // Darker as a shorter exposure is, every channel scaled: its cast keeps its saturation and never reads as the accent.
    val (r, g, b) = cast.sky.zip(cast.soil) { sky, soil -> ((sky + (soil - sky) * t) * (255 - dim) / 255).roundToInt().coerceIn(0, 255) }
    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

private fun picture(w: Int, h: Int, cast: Cast, dim: Int): ImageBitmap =
    android.graphics.Bitmap.createBitmap(tile(w, h, cast, dim), w, h, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()

/** The shots' three rolls by their casts, in the order of `rollFolders`. */
private fun casts() = rollFolders().zip(listOf(Cast.WARM, Cast.GREY, Cast.COOL)).toMap()

/** Each roll's cover as its last visit would have kept it: no file is read in a shot, which is one frame. */
private fun covers(): Map<String, List<ImageBitmap>> = casts().mapValues { (_, cast) -> listOf(0, 24, 48).map { picture(600, 400, cast, it) } }

/** Each cover's light read as the phone reads it, from the same tile a few pixels wide. */
private fun light(m: RollModel) = casts().forEach { (path, cast) -> m.lights.keep(path, lightOf(tile(24, 16, cast), 24)) }

/** Home with its covers `t` of the way from negatives to prints. */
@Composable
private fun Home(m: RollModel, t: Float, covers: Map<String, List<ImageBitmap>>) {
    Screen { CompositionLocalProvider(LocalStill provides Still(t) { covers.getValue(it) }) { HomeScreen(m, {}, { _, _ -> }) } }
}

/** Home lit by the roll left last, and its covers before and after they develop in. */
class HomeHaloTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    private fun shoot(name: String, t: Float) {
        val m = model(paparazzi.context, step = Step.HOME).also(::light)
        val covers = covers()
        paparazzi.snapshot(name) { Home(m, t, covers) }
    }

    @Test
    fun homeHalo() = shoot("home_halo", 1f)

    /** The negatives: the colour rolls under their orange mask, the black and white one plainly inverted, no halo yet. */
    @Test
    fun homeDevelop0() = shoot("home_develop_0", 0f)

    @Test
    fun homeDevelop1() = shoot("home_develop_1", 1f)
}

/** The same on a phone on its side, the cool roll left last: its halo stays in the rolls' pane. */
class HomeHaloLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun homeHalo() {
        val m = model(paparazzi.context, step = Step.HOME).also(::light)
        m.rolls = rollFolders().reversed()
        val covers = covers()
        paparazzi.snapshot("home_halo_landscape") { Home(m, 1f, covers) }
    }
}

/**
 * The halo read back from the pixels: what Home shows with the hero's light that it does not without. It is there, in
 * the roll's cast, even round the cover, and nowhere brighter than the ceiling.
 */
abstract class HaloGuard(private val device: DeviceConfig) {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = device, theme = "android:Theme.Material.NoActionBar", snapshotHandler = capture, useDeviceResolution = true)

    @After
    fun after() = done()

    private fun px(dp: Float) = (dp * device.density.dpiValue / 160f).roundToInt()

    private fun BufferedImage.rgb(x: Int, y: Int): List<Int> = getRGB(x, y).let { p -> listOf(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF) }

    private fun shot(m: RollModel, covers: Map<String, List<ImageBitmap>>): BufferedImage {
        paparazzi.snapshot { Home(m, 1f, covers) }
        return capture.image!!
    }

    /** Checks the halo round the hero of `rolls`, whose blue leads its red when `cool`, else its red its blue. */
    protected fun check(rolls: List<String>, cool: Boolean) {
        val m = model(paparazzi.context, step = Step.HOME)
        m.rolls = rolls
        val covers = covers()
        val dark = shot(m, covers)
        light(m)
        val lit = shot(m, covers)
        val (w, h) = lit.width to lit.height
        // Only the bare ground is read: where a cover's edge or a word lies over the halo, the pixel is theirs.
        val ground = DS.Colour.ground.toArgb()
        val glow = Array(h) { y -> BooleanArray(w) { x -> dark.getRGB(x, y) == ground && lit.getRGB(x, y) != ground } }
        val (xs, ys) = (0 until w).filter { x -> glow.any { it[x] } } to (0 until h).filter { y -> glow[y].any { it } }
        assertTrue("no halo shows", xs.isNotEmpty())
        val ceiling = HaloStyle.ceiling.toArgb().let { p -> listOf(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF) }
        var (red, blue) = 0L to 0L
        for (y in ys) for (x in xs) if (glow[y][x]) {
            val c = lit.rgb(x, y)
            assertTrue("($x, $y) is $c, over the ceiling $ceiling", c.zip(ceiling).all { (v, top) -> v <= top })
            red += c[0]
            blue += c[2]
        }
        assertTrue("red $red, blue $blue", if (cool) blue > red else red > blue)
        // The cover hides the halo's middle: along its two axes the glow shows as much on one side as on the other.
        val (cx, cy) = (xs.first() + xs.last()) / 2 to (ys.first() + ys.last()) / 2
        val (above, below) = (0 until cy).count { glow[it][cx] } to (cy until h).count { glow[it][cx] }
        val (before, after) = (0 until cx).count { glow[cy][it] } to (cx until w).count { glow[cy][it] }
        val least = px(HaloStyle.spill.value / 2)
        assertTrue("above $above, below $below", abs(above - below) <= px(2f) && above >= least)
        assertTrue("before $before, after $after", abs(before - after) <= px(2f) && before >= least)
    }
}

class HaloGuardTest : HaloGuard(phone("fr")) {
    @Test
    fun aWarmRollLightsHomeWarmUnderTheCeiling() = check(rollFolders(), cool = false)
}

class HaloGuardLandscapeTest : HaloGuard(phoneOnItsSide("fr")) {
    @Test
    fun aCoolRollLightsItsPaneCoolUnderTheCeiling() = check(rollFolders().reversed(), cool = true)
}
