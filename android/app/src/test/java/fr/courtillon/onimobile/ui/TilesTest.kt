package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.aspectOf
import fr.courtillon.onimobile.roll.farTiles
import fr.courtillon.onimobile.roll.nextTile
import fr.courtillon.onimobile.roll.revealAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.oni_mobile_ffi.Extent

/** The tiles' arithmetic: a frame's shape, its number, which tile is drawn next and when it shows. */
class TilesTest {
    private val s = DS.StripStyle

    @Test
    fun aFrameNoHeaderGaveIsLaidAsAThreeByTwo() {
        assertEquals(s.aspectUnknown, aspectOf(null), 0f)
        assertEquals(s.aspectUnknown, aspectOf(Extent(6000.0, 0.0)), 0f)
        // Twin: a size read is the frame's own shape.
        assertEquals(2f / 3f, aspectOf(Extent(4000.0, 6000.0)), 1e-6f)
    }

    @Test
    fun theEdgePrintNumbersThePhotosAndSkipsTheFlatField() {
        // No flat-field: the roll's own order, from 1.
        assertEquals(listOf(1, 2, 3, 4), (0..3).map { frameNumber(it, null) })
        // A flat-field mid-roll has no number and takes none.
        assertEquals(listOf(1, null, 2, 3), (0..3).map { frameNumber(it, 1) })
        // Last, as a scan session leaves it.
        assertEquals(listOf(1, 2, 3, null), (0..3).map { frameNumber(it, 3) })
    }

    @Test
    fun tilesAreDrawnOutwardFromTheGate() {
        val drawn = mutableSetOf<Int>()
        val order = generateSequence { nextTile(7, gate = 3, seen = 2..4, reach = 99) { it in drawn }?.also { drawn += it } }.toList()
        // The gate, then each step out, the frame ahead before the one behind.
        assertEquals(listOf(3, 4, 2, 5, 1, 6, 0), order)
        assertNull(nextTile(7, 3, 2..4, reach = 99) { true })
    }

    @Test
    fun aLongRollDrawsAndKeepsOnlyTheTilesNearWhatIsInSight() {
        // Past the reach beyond those in sight, nothing is drawn: a long roll never fills memory with tiles.
        assertNull(nextTile(1000, gate = 500, seen = 500..510, reach = 5) { it in 495..515 })
        // Twin: one frame nearer, it is drawn.
        assertEquals(494, nextTile(1000, gate = 500, seen = 500..510, reach = 6) { it in 495..515 })
        // A tile twice the reach away is let go, one just within kept.
        assertEquals(listOf(489, 521), farTiles(listOf(489, 490, 500, 520, 521), 500..510, reach = 5))
        assertEquals(emptyList<Int>(), farTiles(listOf(1, 2), IntRange.EMPTY, reach = 0))
    }

    @Test
    fun aTileInSightIsDrawnBeforeOneOutOfSightAsFar() {
        // The gate at the strip's start: frame 2 is in sight, none lies as far behind it.
        assertEquals(2, nextTile(9, gate = 4, seen = 0..4, reach = 99) { it in setOf(3, 4, 5) })
        // Twin: both in sight, the one ahead goes first.
        assertEquals(6, nextTile(9, gate = 4, seen = 0..8, reach = 99) { it in setOf(3, 4, 5) })
        // A tile already drawn is passed over.
        assertEquals(1, nextTile(9, gate = 4, seen = 0..4, reach = 99) { it in setOf(2, 3, 4, 5, 6) })
        // A grid's foot in sight goes before the frames just above its first row.
        assertEquals(21, nextTile(40, gate = 10, seen = 10..33, reach = 99) { it in 10..20 })
    }

    @Test
    fun tilesLandingTogetherComeUpOneAfterAnother() {
        // The first, and one landing long after it, show at once.
        assertEquals(1000L, revealAt(1000L, null, null))
        assertEquals(1000L, revealAt(1000L, 1000L - s.revealWindowMs, 1000L - s.revealWindowMs))
        // One landing within the window waits its turn after the last shown.
        assertEquals(1000L + s.revealStaggerMs, revealAt(1010L, 1000L, 1000L))
        assertEquals(1000L + 2 * s.revealStaggerMs, revealAt(1020L, 1010L, 1000L + s.revealStaggerMs))
        // Twin: landing in the window but after its turn, it shows as it lands.
        assertEquals(1090L, revealAt(1090L, 1000L, 1000L))
    }

    @Test
    fun aSnapshotIsScaledToATilesLongSide() {
        assertEquals(256 to 171, scaledTo(1800, 1200, 256))
        assertEquals(171 to 256, scaledTo(1200, 1800, 256))
        // Twin: a sliver keeps a pixel.
        assertEquals(256 to 1, scaledTo(4000, 2, 256))
    }
}
