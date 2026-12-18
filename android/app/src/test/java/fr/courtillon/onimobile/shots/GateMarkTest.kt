package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.GateStyle
import fr.courtillon.onimobile.ds.gate
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import java.awt.image.BufferedImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** The gate's parts: round a wide and an upright tile, loose, half way and locked, on ground and on white. */
class GateMarkTest {
    private val capture = Capture()

    private val density = phone("fr").density.dpiValue / 160f

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 0.0,
        snapshotHandler = Both(capture, LastFrame(RuleGuard(AccentGuard.around(density), density))),
        useDeviceResolution = true,
    )
    private val cell = 120.dp
    private val sizes = listOf(Size(78f, 52f), Size(34f, 52f))
    private val locks = listOf(0f, 0.5f, 1f)

    @Test
    fun parts() {
        paparazzi.snapshot("strip_gate_parts") {
            Column(Modifier.fillMaxSize().background(DS.Colour.ground).padding(24.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                listOf(DS.Colour.ground, Color.White).forEach { fill ->
                    sizes.forEach { box ->
                        Row {
                            locks.forEach { lock ->
                                val path = remember { Path() }
                                Box(
                                    Modifier.size(cell).drawBehind {
                                        val w = box.width.dp.toPx()
                                        val h = box.height.dp.toPx()
                                        val tile = Rect(Offset((size.width - w) / 2, (size.height - h) / 2), Size(w, h))
                                        drawRect(fill, tile.topLeft, tile.size)
                                        gate(tile, lock, path)
                                    },
                                    contentAlignment = Alignment.Center,
                                ) {}
                            }
                        }
                    }
                }
            }
        }
        // On the white wide box, locked: the stroke's neighbours outward and inward are the ground's keyline.
        val image = capture.image!!
        val px = { dp: Float -> (dp * density).roundToInt() }
        val ground = DS.Colour.ground.toArgb() and 0xFF
        val ink = GateStyle.ink.toArgb() and 0xFF
        val row = 2
        val cx = px(24f) + px(120f) * 2 + px(60f)
        val cy = px(24f) + px(120f) * row + px(60f)
        val y = cy - px(26f) + px(5f)
        val grey = { x: Int -> image.getRGB(x, y) and 0xFF }
        // The white box's first column, then out from it: ground, the stroke, ground again.
        var x = cx
        while (grey(x - 1) > 0xF0) x--
        var at = x - 1
        // Past the box's own soft edge.
        while (grey(at) >= (ground + ink) / 2) at--
        x = at + 1
        while (grey(at) < (ground + ink) / 2) at--
        val inner = at + 1
        while (grey(at) >= (ground + ink) / 2) at--
        assertTrue("clear ${x - inner} px", x - inner >= px(GateStyle.clear.value) - 1)
        assertTrue("inward ${grey(inner + 1)}", abs(grey(inner + 1) - ground) <= 2)
        assertTrue("stroke ${grey(at + 2)}", abs(grey(at + 2) - ink) <= 0x10)
        assertTrue("outward ${grey(at - 1)}", abs(grey(at - 1) - ground) <= 2)
        done()
    }
}

/** The golden kept as every shot's, and the picture kept here to be read back. */
private class Both(private val a: SnapshotHandler, private val b: SnapshotHandler) : SnapshotHandler {
    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
        val (x, y) = a.newFrameHandler(snapshot, frameCount, fps) to b.newFrameHandler(snapshot, frameCount, fps)
        return object : SnapshotHandler.FrameHandler {
            override fun handle(image: BufferedImage) {
                x.handle(image)
                y.handle(image)
            }

            override fun close() {
                x.close()
                y.close()
            }
        }
    }

    override fun close() {
        a.close()
        b.close()
    }
}
