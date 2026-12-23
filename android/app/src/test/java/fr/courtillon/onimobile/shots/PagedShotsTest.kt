package fr.courtillon.onimobile.shots

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.zIndex
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.Pager
import fr.courtillon.onimobile.ui.PagerOverlay
import fr.courtillon.onimobile.ui.paged
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Zoom

/**
 * The owner's case: a swipe before any copy of the photo is in. The stage itself moves with the finger,
 * the neighbour's picture beside it past the gap, never laid over a photo left standing.
 */
class PagedShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun theStageMovesWithTheFingerWithNoCopyOfIt() {
        val m = model(paparazzi.context).apply {
            waiting = null
            // The neighbour's own picture, darker than the photo left, so the two read apart.
            tiles[4] = placeholder(900, 600, grey = 0x20)
        }
        val pager = Pager(m, recording())
        pager.begin()
        pager.drag(-PULL)
        assertNull(pager.here)
        assertEquals(pager.shift, pager.stageShift())
        paparazzi.snapshot("paged_no_copy") {
            Screen {
                Box(Modifier.fillMaxSize().padding(DS.EditorStyle.stageInset)) {
                    Box(Modifier.fillMaxSize().paged(pager)) {
                        Image(m.picture!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    }
                    PagerOverlay(m, pager, Modifier.zIndex(1f))
                }
            }
        }
    }

    /** Zoomed, the photo fills the window past its stage: it goes whole with the finger, the next one coming in after its edge. */
    @Test
    fun aZoomedPhotoGoesWithNoBandLeftBehind() {
        val m = model(paparazzi.context).apply {
            waiting = null
            zoom = Zoom(false, 1.0)
            tiles[4] = placeholder(900, 600, grey = 0x20)
        }
        val pager = Pager(m, recording())
        pager.room = 1036f
        pager.begin()
        pager.drag(-PULL)
        assertTrue(pager.zoomed)
        paparazzi.snapshot("paged_zoomed") {
            Screen {
                Box(Modifier.fillMaxSize().paged(pager)) {
                    Image(m.picture!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                PagerOverlay(m, pager, Modifier.zIndex(1f), Rect(22f, 443f, 1058f, 1900f))
            }
        }
    }

    private companion object {
        /** How far the finger has pulled the photo toward its next, in pixels. */
        const val PULL = 400f
    }
}
