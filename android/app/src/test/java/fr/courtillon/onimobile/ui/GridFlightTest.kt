package fr.courtillon.onimobile.ui

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A box laid at `at` in a grid that starts at the root's own corner. */
private class Laid(private val at: Rect) : LayoutCoordinates {
    override val size = IntSize(at.width.toInt(), at.height.toInt())
    override val providedAlignmentLines = emptySet<AlignmentLine>()
    override val parentLayoutCoordinates: LayoutCoordinates? = null
    override val parentCoordinates: LayoutCoordinates? = null
    override val isAttached = true
    override fun windowToLocal(relativeToWindow: Offset) = relativeToWindow - at.topLeft
    override fun localToWindow(relativeToLocal: Offset) = relativeToLocal + at.topLeft
    override fun localToRoot(relativeToLocal: Offset) = relativeToLocal + at.topLeft
    override fun localPositionOf(sourceCoordinates: LayoutCoordinates, relativeToSource: Offset) = sourceCoordinates.localToRoot(relativeToSource) - at.topLeft
    override fun localBoundingBoxOf(sourceCoordinates: LayoutCoordinates, clipBounds: Boolean) =
        Rect(localPositionOf(sourceCoordinates, Offset.Zero), Size(sourceCoordinates.size.width.toFloat(), sourceCoordinates.size.height.toFloat()))
    override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
}

/** Where a photo leaves the grid from as its tile is tapped, and where it goes home to. */
class GridFlightTest {
    private val cut = Rect(Offset(0f, 1900f), Size(358f, 358f))
    private val scrolled = Rect(Offset(0f, 900f), Size(358f, 358f))
    private val grid = Laid(Rect(Offset.Zero, Size(1080f, 2000f)))

    /** A grid whose tile 7 lies at `cut`, no frame drawn yet. */
    private fun flight() = GridFlight({ false }).apply {
        scope = CoroutineScope(Dispatchers.Unconfined + Job() + BroadcastFrameClock())
        laidGrid(grid)
        laidTiles(grid)
        laidTile(7, Laid(cut))
    }

    @Test
    fun aPhotoLeavesFromWhereItsTileWasTapped() {
        val gf = flight()
        gf.open(7, null) { awaitCancellation() }
        assertEquals(cut, gf.square(7))
        gf.laidTile(7, Laid(scrolled))
        assertEquals("the grid moves on without it", cut, gf.square(7))
        gf.gone(7)
        assertEquals("its tile gone too", cut, gf.square(7))
    }

    /** The twin: on its way home, it goes to its tile as it lies now. */
    @Test
    fun aPhotoGoesHomeToItsTileAsItLies() {
        val gf = flight()
        gf.open(7, null) { awaitCancellation() }
        gf.lift(7, null, Rect(Offset(0f, 300f), Size(1080f, 720f)))
        gf.release(true)
        gf.laidTile(7, Laid(scrolled))
        assertEquals(scrolled.size.width, gf.square(7)!!.width, 25f)
        assertEquals(scrolled.center.y, gf.square(7)!!.center.y, 25f)
    }

    /** Another tile tapped while photo 7 goes home: the new one leaves from its own tile, at once, and 7 stays off its tile. */
    @Test
    fun aTileTappedWhileAnotherGoesHomeLeavesAtOnce() {
        val gf = flight()
        val other = Rect(Offset(400f, 100f), Size(358f, 358f))
        gf.laidTile(8, Laid(other))
        gf.lift(7, null, Rect(Offset(0f, 300f), Size(1080f, 720f)))
        assertFalse("still under the finger", gf.apply { follow(0.5f) }.homebound())
        gf.release(true)
        assertTrue(gf.homebound())
        val sunk = gf.gridScale()
        gf.open(8, null) { awaitCancellation() }
        assertEquals(8, gf.index)
        assertTrue("on its way in, a third waits", gf.arriving() && !gf.homebound())
        assertEquals("the grid does not spring back", sunk, gf.gridScale(), 0.0001f)
    }

    /** Tapped again on its way home, the photo turns back to the stage: no second flight from its tile. */
    @Test
    fun aPhotoTappedOnItsWayHomeTurnsBack() {
        val gf = flight()
        gf.lift(7, null, Rect(Offset(0f, 300f), Size(1080f, 720f)))
        gf.follow(0.5f)
        gf.release(true)
        val at = gf.p()
        gf.open(7, null) { awaitCancellation() }
        assertEquals(7, gf.index)
        assertEquals("from where it is", at, gf.p(), 0.0001f)
        assertFalse(gf.homebound())
    }
}
