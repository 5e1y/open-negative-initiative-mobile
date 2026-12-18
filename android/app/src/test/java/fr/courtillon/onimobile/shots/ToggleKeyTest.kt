package fr.courtillon.onimobile.shots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.ToggleGlyph
import fr.courtillon.onimobile.ds.ToggleKey
import fr.courtillon.onimobile.ds.hollow
import fr.courtillon.onimobile.ds.toggled
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs

/**
 * The Settings key's toggle: lit it is the bar's sunk Export's well to the pixel, its drawn glyph is the vector's at
 * rest, it starts lit with nothing replayed, and TalkBack reads it a switch that says its state in French.
 */
class ToggleKeyTest {
    private val capture = Probe()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    private val density = phone("fr").density.dpiValue / 160f
    private val band = 128.dp

    /** `now` over `before`, each centred in a band of one page, and the band's height in pixels. */
    private fun bands(now: @Composable () -> Unit, before: @Composable () -> Unit): Pair<BufferedImage, Int> {
        paparazzi.snapshot {
            Screen {
                Column {
                    Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { now() }
                    Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { before() }
                }
            }
        }
        return capture.image!! to (band.value * density).toInt()
    }

    /** The largest channel difference between the two bands, outside a square `hole` wide at their centre. */
    private fun largest(image: BufferedImage, tall: Int, hole: Dp = 0.dp): Int {
        val half = hole.value * density / 2
        val (cx, cy) = image.width / 2f to tall / 2f
        var most = 0
        for (y in 0 until tall) for (x in 0 until image.width) {
            if (abs(x + 0.5f - cx) < half && abs(y + 0.5f - cy) < half) continue
            val a = image.getRGB(x, y)
            val b = image.getRGB(x, y + tall)
            for (shift in listOf(0, 8, 16)) most = maxOf(most, abs((a shr shift and 0xFF) - (b shr shift and 0xFF)))
        }
        return most
    }

    /** The export key's sunk well alone: the tabs' recipe on the hollow's floor, `sunk` round. */
    @Composable
    private fun Well() = Box(Modifier.size(DS.Touch.target), contentAlignment = Alignment.Center) {
        Box(Modifier.size(DS.ButtonStyle.sunk).hollow(DS.ButtonStyle.sunk / 2, style = DS.HollowStyle.control))
    }

    /** The bar's Export sunk, as while its sheet is open, in the box the bar gives it. */
    @Composable
    private fun SunkExport() =
        Button("", Modifier.size(DS.Touch.target), icon = Icons.share, size = ButtonSize.BAR, kind = ButtonKind.ACCENT, sunk = true) {}

    /** The Settings key in the box the bar gives it. */
    @Composable
    private fun Key(on: Boolean, depth: Float? = null, name: String = "", lit: String = "", unlit: String = "") =
        ToggleKey(on, name, lit, unlit, ToggleGlyph.Sliders, Modifier.size(DS.Touch.target), depth = depth) {}

    // The glyph's square and a dp round it, where the lit glyph lies a hair lower.
    private val glyph = DS.ButtonStyle.icon + 2.dp

    @Test
    fun litItIsTheSunkWell() {
        val (image, tall) = bands({ Key(true, depth = 1f) }, { SunkExport() })
        val d = largest(image, tall, glyph)
        assertTrue("the lit well strays $d from the sunk Export's", d <= 1)
    }

    @Test
    fun halfwayItIsShallower() {
        val (image, tall) = bands({ Key(false, depth = 0.5f) }, { Well() })
        val d = largest(image, tall, glyph)
        assertTrue("a well half pressed went unseen ($d)", d > 1)
    }

    @Test
    fun offItLeavesNoWell() {
        val (image, tall) = bands({ Key(false, depth = 0f) }, { Box(Modifier.size(DS.Touch.target)) })
        assertEquals(0, largest(image, tall, glyph))
    }

    @Test
    fun theDrawnGlyphIsTheVectorAtRest() {
        for (side in listOf(DS.ButtonStyle.icon, 48.dp)) {
            val (image, tall) = bands(
                { Drawn(0f, side) },
                { Icon(Icons.sliders, Modifier.size(side), DS.Ink.selected) },
            )
            val d = largest(image, tall)
            assertTrue("the drawn glyph at $side strays $d from the vector", d <= GLYPH)
        }
    }

    @Test
    fun theTradedGlyphIsNotTheVector() {
        val (image, tall) = bands(
            { Drawn(1f, DS.ButtonStyle.icon) },
            { Icon(Icons.sliders, Modifier.size(DS.ButtonStyle.icon), DS.Ink.selected) },
        )
        assertTrue(largest(image, tall) > GLYPH)
    }

    @Test
    fun composedOnItIsLitWithNothingReplayed() {
        var lit: Float? = null
        var unlit: Float? = null
        paparazzi.snapshot {
            val on = toggled(true)
            val off = toggled(false)
            if (lit == null) lit = on.depth.value.also { assertEquals(1f, on.swap.value) }
            if (unlit == null) unlit = off.depth.value
        }
        assertEquals(1f, lit)
        assertEquals(0f, unlit)
    }

    @Test
    fun talkBackReadsASwitchThatSaysItsState() {
        var root: ViewRootForTest? = null
        var key: SemanticsNode? = null
        capture.then = { key = root!!.semanticsOwner.unmergedRootSemanticsNode.find { SemanticsProperties.Role in it.config } }
        paparazzi.snapshot {
            Screen {
                root = LocalView.current as ViewRootForTest
                Key(true, name = stringResource(R.string.settings), lit = stringResource(R.string.panel_open), unlit = stringResource(R.string.panel_closed))
            }
        }
        val config = key!!.config
        assertEquals(Role.Switch, config[SemanticsProperties.Role])
        assertEquals(ToggleableState.On, config[SemanticsProperties.ToggleableState])
        assertEquals("Panneau ouvert", config[SemanticsProperties.StateDescription])
        assertEquals(listOf("Réglages"), config.getOrNull(SemanticsProperties.ContentDescription))
    }
}

/**
 * How far the drawn glyph may stray from the vector: one of a pixel's 16 coverage samples, as the set writes its knobs'
 * arms rounded unevenly (1.2426 and 1.24264) where the drawn knob keeps one.
 */
private const val GLYPH = 16

/** The Sliders glyph drawn `swap` traded, `side` square. */
@Composable
private fun Drawn(swap: Float, side: Dp) = Canvas(Modifier.size(side)) {
    val outline = Path().also { ToggleGlyph.Sliders.outline(swap, it) }
    with(ToggleGlyph.Sliders) { draw(outline, DS.Ink.selected) }
}

private fun SemanticsNode.find(found: (SemanticsNode) -> Boolean): SemanticsNode? =
    if (found(this)) this else children.firstNotNullOfOrNull { it.find(found) }

/** The last frame kept, and `then` run while the composition still stands. */
private class Probe : SnapshotHandler {
    var image: BufferedImage? = null
    var then: () -> Unit = {}

    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int) = object : SnapshotHandler.FrameHandler {
        override fun handle(image: BufferedImage) {
            this@Probe.image = image
            then()
        }

        override fun close() {}
    }

    override fun close() {}
}
