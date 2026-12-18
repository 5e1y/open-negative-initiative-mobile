package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Slider
import fr.courtillon.onimobile.ds.SliderFill
import fr.courtillon.onimobile.ds.Studio
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.SwitchFeel
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.cap
import fr.courtillon.onimobile.ds.onFirstLine
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs

/**
 * The owner's hollow drawn by `Hollow` keeps the pixels of the tabs' well it replaced, beside a frozen copy of its
 * former drawing, within one level a channel.
 */
class HollowParityTest {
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

    // 336 px, a whole number of the gradients' dither tiles, so the two bands dither alike.
    private val band = 128.dp

    /** The largest channel difference between the drawing `now` and `before`, each in a band of the same page. */
    private fun delta(now: @Composable () -> Unit, before: @Composable () -> Unit): Int {
        paparazzi.snapshot {
            Screen {
                Column {
                    Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { now() }
                    Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { before() }
                }
            }
        }
        val image = capture.image!!
        val tall = (band.value * phone("fr").density.dpiValue / 160f).toInt()
        return largest(image, tall)
    }

    private fun largest(image: BufferedImage, tall: Int): Int {
        var most = 0
        for (y in 0 until tall) for (x in 0 until image.width) {
            val a = image.getRGB(x, y)
            val b = image.getRGB(x, y + tall)
            for (shift in listOf(0, 8, 16)) most = maxOf(most, abs((a shr shift and 0xFF) - (b shr shift and 0xFF)))
        }
        return most
    }

    @Test
    fun theTabsWellKeepsItsPixels() {
        val d = delta({ Tabs(listOf("", ""), -1) {} }, { Box(Modifier.fillMaxWidth().height(DS.TabsStyle.height).formerHollow(DS.TabsStyle.radius)) })
        assertTrue("the tabs' well moved by $d", d <= 1)
    }

    @Test
    fun aWellWhoseEdgeMovedIsCaught() {
        val edge = DS.TabsStyle.wellEdge.let { it.copy(alpha = it.alpha + 0x10 / 255f) }
        val d = delta(
            { Tabs(listOf("", ""), -1) {} },
            { Box(Modifier.fillMaxWidth().height(DS.TabsStyle.height).formerHollow(DS.TabsStyle.radius, edge = edge)) },
        )
        assertTrue("an edge 0x10 darker went unseen ($d)", d > 1)
    }
}

// The wells as they were drawn before `Hollow`, frozen: the parity's reference.

private fun Modifier.formerHollow(r: Dp, floor: Color = DS.TabsStyle.floor, edge: Color = DS.TabsStyle.wellEdge): Modifier = drawWithContent {
    val radius = CornerRadius(r.toPx())
    val line = 1f * density
    drawRoundRect(DS.SliderStyle.lip, Offset(0f, line), size, radius)
    drawRoundRect(floor, cornerRadius = radius)
    val reach = DS.TabsStyle.reach.toPx() + DS.TabsStyle.drop.toPx()
    drawRoundRect(Brush.verticalGradient(listOf(DS.TabsStyle.shade, Color.Transparent), 0f, reach), cornerRadius = radius)
    drawRoundRect(edge, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), radius, style = Stroke(line))
    drawContent()
}
