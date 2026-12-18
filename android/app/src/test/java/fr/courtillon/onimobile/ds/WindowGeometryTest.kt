package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Window

/** The measuring window's geometry: which grip a finger takes, and where a drag leaves the window. */
class WindowGeometryTest {
    private val start = Window(0.2, 0.2, 0.6, 0.6)
    private val reach = Reach(corner = 48f, side = 32f, slack = 8f, bias = 12f)
    private val box = Rect(200f, 200f, 800f, 800f)

    private fun close(a: Window, b: Window) =
        listOf(a.x - b.x, a.y - b.y, a.width - b.width, a.height - b.height).all { kotlin.math.abs(it) < 1e-9 }

    @Test
    fun aDragPastALimitAndBackMeetsTheFingerWhereItWas() {
        // The right side pushed far past the frame, then brought back to a tenth in: absolute, so no drift.
        val past = WindowGeometry.dragged(start, Grip.R, 0.5, 0.0)
        assertEquals(1.0, past.window.x + past.window.width, 1e-9)
        assertEquals(setOf(Side.RIGHT), past.clamped)
        val back = WindowGeometry.dragged(start, Grip.R, 0.1, 0.0)
        assertEquals(0.9, back.window.x + back.window.width, 1e-9)
        assertTrue(back.clamped.isEmpty())
        // Twin: an incremental sum of the same two moves would have drifted short of the finger.
        var drifted = start
        for (d in listOf(0.5, -0.4)) drifted = WindowGeometry.dragged(drifted, Grip.R, d, 0.0).window
        assertNotEquals(0.9, drifted.x + drifted.width, 1e-6)
    }

    @Test
    fun aSideIgnoresTheOtherAxis() {
        for ((grip, moved) in listOf(Grip.L to Window(0.3, 0.2, 0.5, 0.6), Grip.R to Window(0.2, 0.2, 0.7, 0.6))) {
            assertTrue(grip.name, close(WindowGeometry.dragged(start, grip, 0.1, 0.3).window, moved))
        }
        for ((grip, moved) in listOf(Grip.T to Window(0.2, 0.3, 0.6, 0.5), Grip.B to Window(0.2, 0.2, 0.6, 0.7))) {
            assertTrue(grip.name, close(WindowGeometry.dragged(start, grip, 0.3, 0.1).window, moved))
        }
        // Twin: a corner takes both axes.
        assertTrue(close(WindowGeometry.dragged(start, Grip.TL, 0.1, 0.1).window, Window(0.3, 0.3, 0.5, 0.5)))
    }

    @Test
    fun aCornerWinsUnlessASideIsNearerByTheBias() {
        // On the corner, and diagonally off it past the side's slack: the corner.
        assertEquals(Grip.TL, WindowGeometry.pick(Offset(200f, 200f), box, reach))
        assertEquals(Grip.TL, WindowGeometry.pick(Offset(190f, 190f), box, reach))
        // Along the top edge, 9 px from the corner: the side is nearer, but not by the bias.
        assertEquals(Grip.TL, WindowGeometry.pick(Offset(209f, 200f), box, reach))
        // 20 px along: the side is nearer by more than the bias.
        assertEquals(Grip.T, WindowGeometry.pick(Offset(220f, 200f), box, reach))
        // A side's middle within its reach; past it, the whole window.
        assertEquals(Grip.R, WindowGeometry.pick(Offset(825f, 500f), box, reach))
        assertEquals(Grip.MOVE, WindowGeometry.pick(Offset(840f, 500f), box, reach))
        assertEquals(Grip.MOVE, WindowGeometry.pick(Offset(500f, 500f), box, reach))
        // Beyond a side's span by more than its slack, and out of the corner's reach: the whole window.
        assertEquals(Grip.MOVE, WindowGeometry.pick(Offset(850f, 150f), box, reach))
    }

    @Test
    fun eachLimitIsToldForItsSide() {
        assertEquals(setOf(Side.LEFT, Side.TOP), WindowGeometry.dragged(start, Grip.MOVE, -0.5, -0.5).clamped)
        assertEquals(setOf(Side.RIGHT, Side.BOTTOM), WindowGeometry.dragged(start, Grip.BR, 0.5, 0.5).clamped)
        assertEquals(setOf(Side.LEFT), WindowGeometry.dragged(start, Grip.TL, -0.5, 0.1).clamped)
        // A corner pushed through its opposite side meets the least size: that side is told held.
        assertEquals(setOf(Side.RIGHT), WindowGeometry.dragged(start, Grip.TR, -0.9, 0.0).clamped)
        // Twin: a drag within bounds holds nothing.
        assertTrue(WindowGeometry.dragged(start, Grip.MOVE, 0.1, 0.1).clamped.isEmpty())
    }

    @Test
    fun noSideFallsUnderFivePercent() {
        val least = DS.WindowStyle.least
        val squeezed = WindowGeometry.dragged(start, Grip.BR, -1.0, -1.0).window
        assertEquals(least, squeezed.width, 1e-9)
        assertEquals(least, squeezed.height, 1e-9)
        assertEquals(least, WindowGeometry.dragged(start, Grip.L, 1.0, 0.0).window.width, 1e-9)
        assertEquals(least, WindowGeometry.grown(start, -1.0).width, 1e-9)
        // Twin: grown, it stays in the frame.
        val grown = WindowGeometry.grown(start, 1.0)
        assertTrue(close(grown, Window(0.0, 0.0, 1.0, 1.0)))
    }
}
