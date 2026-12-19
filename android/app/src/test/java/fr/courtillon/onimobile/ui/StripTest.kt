package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.aspectOf
import fr.courtillon.onimobile.roll.farTiles
import fr.courtillon.onimobile.roll.nextTile
import fr.courtillon.onimobile.roll.revealAt
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Extent

/** The strip's arithmetic: a tile's shape, the edge print's numbers, where the roll rests, which tile is drawn next. */
class StripTest {
    private val s = DS.StripStyle

    @Test
    fun aTileTakesItsFramesShapeBetweenAnUprightAndAWideOne() {
        assertEquals(1.5f, tileAspect(1.5f), 0f)
        assertEquals(1f, tileAspect(1f), 0f)
        // A panorama and a sliver are held to the widest and the narrowest tile.
        assertEquals(s.aspectMax, tileAspect(2.7f), 0f)
        assertEquals(s.aspectMin, tileAspect(0.4f), 0f)
        // In a row a wide frame is longer, in a column shorter.
        assertEquals(108f, tileLength(72f, 1.5f, vertical = false), 0f)
        assertEquals(48f, tileLength(72f, 1.5f, vertical = true), 0f)
        // The column beside a photo on its side: its tile and its side each way.
        assertEquals(s.columnTile + s.columnSide * 2, s.column)
    }

    @Test
    fun aFrameNoHeaderGaveIsLaidAsAThreeByTwo() {
        assertEquals(s.aspectUnknown, tileAspect(null), 0f)
        assertEquals(s.aspectUnknown, tileAspect(Float.NaN), 0f)
        assertEquals(s.aspectUnknown, tileAspect(0f), 0f)
        assertEquals(s.aspectUnknown, aspectOf(null), 0f)
        assertEquals(s.aspectUnknown, aspectOf(Extent(6000.0, 0.0)), 0f)
        // Twin: a size read is the frame's own shape.
        assertEquals(2f / 3f, aspectOf(Extent(4000.0, 6000.0)), 1e-6f)
    }

    @Test
    fun theEdgePrintNumbersThePhotosAndSkipsTheFlatField() {
        // No flat-field: the roll's own order, from 1.
        assertEquals(listOf(1, 2, 3, 4), (0..3).map { frameNumber(it, null) })
        assertEquals(4, frameCount(4, null))
        // A flat-field mid-roll has no number and takes none.
        assertEquals(listOf(1, null, 2, 3), (0..3).map { frameNumber(it, 1) })
        assertEquals(3, frameCount(4, 1))
        // Last, as a scan session leaves it.
        assertEquals(listOf(1, 2, 3, null), (0..3).map { frameNumber(it, 3) })
        // Twin: a flat-field outside the roll is not counted out.
        assertEquals(4, frameCount(4, 9))
    }

    @Test
    fun aFlickRestsOnTheNearestFrameAheadOfIt() {
        // Three frames in sight, the roll dragged 30 px past the middle one.
        val centres = listOf(-130f, -30f, 70f)
        val all = listOf(true, true, true)
        assertEquals(70f, restTarget(centres, all, velocity = 900f, flick = 400f))
        assertEquals(-30f, restTarget(centres, all, velocity = -900f, flick = 400f))
        // Let go with no flick, the nearest takes the gate, whichever side it lies.
        assertEquals(-30f, restTarget(centres, all, velocity = 100f, flick = 400f))
    }

    @Test
    fun theRollNeverRestsOnAFrameThatCannotOpen() {
        val centres = listOf(-130f, -30f, 70f, 170f)
        // The frame ahead cannot open: the flick goes on to the next that can.
        assertEquals(170f, restTarget(centres, listOf(true, true, false, true), velocity = 900f, flick = 400f))
        // None ahead can: back to the nearest that can, either way.
        assertEquals(-30f, restTarget(centres, listOf(true, true, false, false), velocity = 900f, flick = 400f))
        // None in sight can: the list's own rest stands.
        assertNull(restTarget(centres, listOf(false, false, false, false), velocity = 900f, flick = 400f))
        assertNull(restTarget(emptyList(), emptyList(), velocity = 0f))
    }

    @Test
    fun theGatesPadTakesTheLengthOfTheTileSlidingThroughIt() {
        val lengths = listOf(108f, 48f, 72f)
        // A frame at rest in the gate: its own length.
        assertEquals(48f, gateSpan(listOf(-90f, 0f, 70f), lengths)!!, 0f)
        // Half way from one frame to the next: half way between their lengths.
        assertEquals(78f, gateSpan(listOf(-43f, 43f, 110f), lengths)!!, 1e-3f)
        // Past the roll's ends: the end tile's.
        assertEquals(108f, gateSpan(listOf(20f, 110f, 180f), lengths)!!, 0f)
        assertEquals(72f, gateSpan(listOf(-180f, -110f, -20f), lengths)!!, 0f)
        assertNull(gateSpan(emptyList(), emptyList()))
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

    /** A row 400 px wide laid with tiles of these lengths, 8 apart, the first starting `first` px in. */
    private fun laid(first: Int, lengths: List<Int>): LazyListLayoutInfo {
        var at = first
        val items = lengths.mapIndexed { k, size ->
            val offset = at
            at += size + 8
            object : LazyListItemInfo {
                override val index = k
                override val key: Any = k
                override val offset = offset
                override val size = size
            }
        }
        return object : LazyListLayoutInfo {
            override val visibleItemsInfo = items
            override val viewportStartOffset = 0
            override val viewportEndOffset = 400
            override val totalItemsCount = items.size
            override val viewportSize = IntSize(400, 88)
        }
    }

    @Test
    fun gateSpanOfMatchesGateSpan() {
        val lay = Laying(vertical = false, across = 52, extra = 0)
        val lengths = listOf(78, 34, 78)
        fun both(first: Int): Pair<Float?, Float?> {
            val info = laid(first, lengths)
            val ref = gateSpan(info.visibleItemsInfo.map { it.offset + it.size / 2f - 200f }, lengths.map(Int::toFloat))
            return ref to gateSpanOf(info, lay)
        }
        // At rest on the upright: its own length.
        val rest = both(200 - 17 - 8 - 78)
        assertEquals(34f, rest.second!!, 0f)
        assertEquals(rest.first!!, rest.second!!, 1e-4f)
        // 40 % of the way from the 3:2 before it to the upright.
        val between = both(200 - 39 - 8 - 78 + (0.6f * 64).toInt())
        assertEquals(between.first!!, between.second!!, 1e-4f)
        assertTrue(between.second!! in 34f..78f)
        // Past the last frame: the last tile's.
        val past = both(-300)
        assertEquals(78f, past.second!!, 0f)
        assertEquals(past.first!!, past.second!!, 1e-4f)
        assertNull(gateSpanOf(laid(0, emptyList()), lay))
    }

    @Test
    fun gateLocksOnlyStillAndOnStage() {
        assertTrue(gateLocked(moving = false, gated = 3, stage = 3))
        // Twin: the same frame while the roll moves is loose.
        assertFalse(gateLocked(moving = true, gated = 3, stage = 3))
        assertFalse(gateLocked(moving = false, gated = 3, stage = null))
        assertFalse(gateLocked(moving = false, gated = 3, stage = 4))
    }
}
