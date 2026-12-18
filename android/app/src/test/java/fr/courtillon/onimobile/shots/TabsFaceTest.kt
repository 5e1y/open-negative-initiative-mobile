package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Keyset
import fr.courtillon.onimobile.ds.Tabs
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

private val balance = listOf("Original", "Neutre", "Doux", "Chaud", "Froid")

/** Every case of the segmented control's flat face, once on the ground and once on a surface card. */
@Composable
private fun FaceSheet() {
    val two = listOf(stringResource(R.string.film_colour), stringResource(R.string.film_bw))
    val export = listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll))
    Column(Modifier.fillMaxWidth().padding(DS.Space.m), verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
        listOf(false, true).forEach { card ->
            val ground = if (card) Modifier.clip(RoundedCornerShape(DS.Corner.card)).background(DS.Colour.surface).padding(DS.Space.m) else Modifier
            Column(Modifier.fillMaxWidth().then(ground), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Tabs(two, 0) {}
                Tabs(export, 1) {}
                Tabs(listOf("JPEG", "TIFF", "DNG"), 1) {}
                Keyset(balance, 1) {}
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                    Keyset(balance, 4, Modifier.width(360.dp)) {}
                }
                Keyset(listOf("Original", "Pellicule inversible très contrastée au grain serré", "Doux"), 1) {}
                Tabs(balance, 1, enabled = false) {}
                Tabs(two, -1) {}
            }
        }
    }
}

/** Export's two choices at font scale 2.0 in a 360 dp sheet: the control grows, no label is cut. */
@Composable
private fun FaceLarge() {
    Column(Modifier.width(360.dp).padding(DS.Space.m), verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
        Tabs(listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll)), 0) {}
        Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), 1) {}
        Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), 1, enabled = false) {}
    }
}

class TabsFaceTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenHeight = 3400))

    @After
    fun after() = done()

    @Test
    fun tabsFlat() = paparazzi.snapshot("tabs_flat") { Screen { FaceSheet() } }

    @Test
    fun tabsFlatFont2() = paparazzi.snapshot("tabs_flat_font2") {
        Screen {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) { FaceLarge() }
        }
    }
}

class TabsFaceEnglishTest {
    @get:Rule
    val paparazzi = paparazzi("en", phone("en").copy(screenHeight = 3400))

    @After
    fun after() = done()

    @Test
    fun tabsFlat() = paparazzi.snapshot("tabs_flat") { Screen { FaceSheet() } }

    @Test
    fun tabsFlatFont2() = paparazzi.snapshot("tabs_flat_font2") {
        Screen {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) { FaceLarge() }
        }
    }
}

/** The chosen face is flat (one fill, no lit edge nor shade), sits on the floor, and idle is only an outline. */
class TabsFacePixelsTest {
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

    private fun near(argb: Int, colour: Color, tolerance: Int): Boolean {
        val want = colour.toArgb()
        return (0..2).all { abs((argb shr (it * 8) and 0xFF) - (want shr (it * 8) and 0xFF)) <= tolerance }
    }

    @Test
    fun theFaceIsFlatAndIdleIsAnOutline() {
        paparazzi.snapshot {
            Screen {
                Column {
                    Tabs(listOf("A", "B"), 0, Modifier.height(DS.TabsStyle.height)) {}
                    Tabs(listOf("A", "B"), 0, Modifier.height(DS.TabsStyle.height), enabled = false) {}
                }
            }
        }
        val image = capture.image!!
        val px = phone("fr").density.dpiValue / 160f
        val tall = (DS.TabsStyle.height.value * px).toInt()
        val inset = DS.TabsStyle.inset.value * px
        val face = DS.TabsStyle.faceRadius.value * px
        // The face's straight body, left of the label and clear of its rounded end and antialiased edges.
        val body = (inset + face + 2).toInt()..(inset + face + 2 * px * DS.Space.s.value).toInt()
        val rows = (inset + 2 * px).toInt()..(tall - inset - 2 * px).toInt()
        val off = body.flatMap { x -> rows.map { y -> image.getRGB(x, y) } }.filterNot { near(it, DS.TabsStyle.face, 1) }
        assertTrue("the face is one flat fill, ${off.size} pixels off it", off.isEmpty())
        // Beside it, in the other segment and below the rim's shade, the hollow's floor.
        val floor = image.getRGB((image.width * 0.6f).toInt(), tall / 2)
        assertTrue("the floor beside the face", near(floor, DS.TabsStyle.floor, 2))
        // Idle: the face's body reads the floor, its top edge the outline.
        val idleInside = image.getRGB(body.first, tall + tall / 2)
        assertTrue("idle, no fill", near(idleInside, DS.TabsStyle.floor, 2))
        val edge = image.getRGB(body.first, tall + (inset + DS.TabsStyle.idleStroke.value * px / 2).toInt())
        assertTrue("idle, an inkOff outline", near(edge, DS.TabsStyle.idleEdge, 2))
    }
}
