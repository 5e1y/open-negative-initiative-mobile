package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.veil
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.roundToInt

/** A page rendered to pixels and read back: the materials' tests. */
abstract class Rendered {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    protected val density = phone("fr").density.dpiValue / 160f

    protected fun px(dp: Float) = (dp * density).roundToInt()

    protected fun render(content: @Composable () -> Unit): BufferedImage {
        paparazzi.snapshot { Screen(content) }
        return capture.image!!
    }

    /** The pixel's three channels. */
    protected fun BufferedImage.rgb(x: Int, y: Int): List<Int> = getRGB(x, y).let { p -> listOf(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF) }

    protected fun channels(c: Color): List<Int> = c.toArgb().let { p -> listOf(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF) }

    /** Whether two pixels lie within one level a channel. */
    protected fun near(a: List<Int>, b: List<Int>, by: Int = 1) = a.zip(b).all { (x, y) -> abs(x - y) <= by }
}

/** A veil is its flat raised grey, lit along its top within two dp, with no line round it; over the photo it lets 8 % through. */
class VeilTest : Rendered() {
    private val inset = 40f
    private val wide = 240f
    private val tall = 160f

    private fun sheet(over: Boolean) = render {
        Box(Modifier.fillMaxSize().background(if (over) grey else DS.Colour.ground)) {
            Box(Modifier.padding(inset.dp).size(wide.dp, tall.dp).veil(DS.SheetStyle.radius, over = over, float = over))
        }
    }

    private val grey = Color(0xFF808080)

    @Test
    fun theVeilIsItsRaisedGreyLitAlongItsTop() {
        val image = sheet(over = false)
        val raised = channels(DS.Colour.raised)
        val (x0, y0) = px(inset) to px(inset)
        val mid = y0 + px(tall / 2)
        assertTrue("centre ${image.rgb(x0 + px(wide / 2), mid)}", near(image.rgb(x0 + px(wide / 2), mid), raised))
        // No light down its sides: at mid-height its first two columns inside each side are the fill.
        val right = x0 + px(wide) - 1
        for (x in listOf(x0, x0 + 1, right - 1, right)) assertTrue("side $x ${image.rgb(x, mid)}", near(image.rgb(x, mid), raised))
        // The hairline: the top row as bright as a lit lip, the next brighter than the fill, faded back within two dp.
        val cx = x0 + px(wide / 2)
        assertTrue("top ${image.rgb(cx, y0)}", image.rgb(cx, y0)[0] in raised[0] + 15..raised[0] + 23)
        assertTrue("under the top ${image.rgb(cx, y0 + 1)}", image.rgb(cx, y0 + 1)[0] > raised[0])
        assertTrue("two dp down ${image.rgb(cx, y0 + px(2f))}", near(image.rgb(cx, y0 + px(2f)), raised))
        // Twin: the foot holds no light, its last rows the fill, so the hairline is the top's alone.
        val foot = y0 + px(tall) - 1
        for (y in listOf(foot - 1, foot)) assertTrue("foot $y ${image.rgb(cx, y)}", near(image.rgb(cx, y), raised))
    }

    @Test
    fun overThePhotoItLetsItsShareThrough() {
        val image = sheet(over = true)
        val share = DS.VeilStyle.over
        val composite = channels(DS.Colour.raised).zip(channels(grey)) { v, g -> (v * share + g * (1 - share)).roundToInt() }
        val centre = image.rgb(px(inset + wide / 2), px(inset + tall / 2))
        assertTrue("centre $centre, composite $composite", near(centre, composite))
        // Twin: the opaque veil is not the composite.
        assertTrue(!near(channels(DS.Colour.raised), composite))
    }
}

/** A group is one step above what it lies on, a grey: raised on the ground, lifted on a sheet. */
class GroupTest : Rendered() {
    @Test
    fun aGroupIsOneStepAboveItsParent() {
        val band = 200f
        val image = render {
            Column {
                Box(Modifier.fillMaxWidth().height(band.dp).padding(40.dp)) { Group(Ground.GROUND, Modifier.fillMaxSize()) {} }
                Box(Modifier.fillMaxWidth().height(band.dp).background(DS.Colour.raised).padding(40.dp)) { Group(Ground.RAISED, Modifier.fillMaxSize()) {} }
            }
        }
        val x = image.width / 2
        val onGround = image.rgb(x, px(band / 2))
        val onSheet = image.rgb(x, px(band * 3 / 2))
        assertEquals(channels(DS.Colour.raised), onGround)
        assertEquals(channels(DS.Colour.lifted), onSheet)
        for (c in listOf(onGround, onSheet)) assertTrue("$c is no grey", c.distinct().size == 1)
        // Twin: the two groups are two steps, not one grey.
        assertTrue(onGround != onSheet)
    }
}
