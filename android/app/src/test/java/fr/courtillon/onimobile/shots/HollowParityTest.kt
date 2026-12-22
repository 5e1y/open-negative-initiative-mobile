package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Tabs
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs

/** The tabs' well is flat: its floor under one hairline edge and nothing else, beside the two drawn by hand, within one level a channel. */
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

    private val tabs = @Composable { Tabs(listOf("", ""), -1) {} }

    private fun byHand(edge: Color = DS.TabsStyle.wellEdge, relief: DrawScope.() -> Unit = {}) = @Composable {
        Box(Modifier.fillMaxWidth().height(DS.TabsStyle.height).well(edge, relief))
    }

    @Test
    fun theTabsWellIsFlat() {
        val d = delta(tabs, byHand())
        assertTrue("the tabs' well is $d off its floor and edge", d <= 1)
    }

    @Test
    fun aWellWhoseEdgeMovedIsCaught() {
        val d = delta(tabs, byHand(Color.White.copy(alpha = 0.1f)))
        assertTrue("a lit edge went unseen ($d)", d > 1)
    }

    @Test
    fun aWellInReliefIsCaught() {
        val d = delta(tabs, byHand { drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.05f), Color.Transparent)), cornerRadius = CornerRadius(size.height / 2)) })
        assertTrue("a shade down the well went unseen ($d)", d > 1)
    }
}

private fun Modifier.well(edge: Color, relief: DrawScope.() -> Unit): Modifier = drawBehind {
    val radius = CornerRadius(DS.TabsStyle.radius.toPx())
    drawRoundRect(DS.Colour.ground, cornerRadius = radius)
    relief()
    drawRoundRect(edge, Offset(density / 2, density / 2), Size(size.width - density, size.height - density), radius, style = Stroke(density))
}
