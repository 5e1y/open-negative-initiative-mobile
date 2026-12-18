package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Zoom

/** The photo's full resolution on these shots, a 3:2 frame as the model's picture is. */
private const val FULL_WIDTH = 6000.0
private const val FULL_HEIGHT = 4000.0

/** The stage's inset round a fitted photo, in the shots' pixels. */
private const val MAT = 21.0

/** The photo fitted in a stage of `width` by `height` pixels inside its inset, as the engine tells it of the stage's own box. */
private fun fittedIn(width: Double, height: Double): Displayed {
    val fit = minOf((width - 2 * MAT) / FULL_WIDTH, (height - 2 * MAT) / FULL_HEIGHT)
    val (w, h) = FULL_WIDTH * fit to FULL_HEIGHT * fit
    val photo = Bounds((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
    return Displayed(photo, Bounds(0.0, 0.0, width, height), fit, fit, true, FULL_WIDTH, FULL_HEIGHT, 0u, false, 8 * fit)
}

/** The same photo at 100 % about its centre: every edge far past the stage. */
private fun zoomedIn(width: Double, height: Double): Displayed {
    val fitted = fittedIn(width, height)
    val photo = Bounds((width - FULL_WIDTH) / 2, (height - FULL_HEIGHT) / 2, (width + FULL_WIDTH) / 2, (height + FULL_HEIGHT) / 2)
    return fitted.copy(photo = photo, scale = 1.0, fitted = false)
}

/** The three states of the tags on the model's photo, on a stage of `width` by `height` pixels. */
private fun RollModel.tagZoom(width: Double, height: Double) {
    displayed = fittedIn(width, height)
    zoom = Zoom(fitted = true, scale = displayed!!.fit)
    zoomSaid = true
}

private fun RollModel.tagZoomed(width: Double, height: Double) {
    displayed = zoomedIn(width, height)
    zoom = Zoom(fitted = false, scale = 1.0)
    zoomSaid = true
}

private fun RollModel.tagBefore(width: Double, height: Double) {
    displayed = fittedIn(width, height)
    comparing = true
}

/**
 * The tags pinned on the print, upright: the stage is the phone's width under the bar, the roll's frame high, told here
 * as the engine would. `STAGE_HEIGHT` is to be read off the shot if the bar or the stage changes.
 */
class TagsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** A letterboxed photo: the zoom's tag inside its top right corner, far from the stage's. */
    @Test
    fun zoom() {
        m.tagZoom(STAGE_WIDTH, STAGE_HEIGHT)
        paparazzi.snapshot("editor_tag_zoom") { Screen { EditorScreen(m) } }
    }

    /** Zoomed past the stage, the tag holds to the stage's corner. */
    @Test
    fun zoomed() {
        m.tagZoomed(STAGE_WIDTH, STAGE_HEIGHT)
        paparazzi.snapshot("editor_tag_zoomed") { Screen { EditorScreen(m) } }
    }

    /** Compared, Before sits inside the photo's top left corner. */
    @Test
    fun before() {
        m.tagBefore(STAGE_WIDTH, STAGE_HEIGHT)
        paparazzi.snapshot("editor_tag_before") { Screen { EditorScreen(m) } }
    }

    private companion object {
        const val STAGE_WIDTH = 1080.0
        const val STAGE_HEIGHT = 734.0
    }
}

/** The same on a phone on its side: the stage left of the strip, the phone's whole height. */
class TagsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun zoom() {
        m.tagZoom(STAGE_WIDTH, STAGE_HEIGHT)
        paparazzi.snapshot("editor_tag_zoom_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun zoomed() {
        m.tagZoomed(STAGE_WIDTH, STAGE_HEIGHT)
        paparazzi.snapshot("editor_tag_zoomed_landscape") { Screen { EditorScreen(m) } }
    }

    @Test
    fun before() {
        m.tagBefore(STAGE_WIDTH, STAGE_HEIGHT)
        paparazzi.snapshot("editor_tag_before_landscape") { Screen { EditorScreen(m) } }
    }

    private companion object {
        const val STAGE_WIDTH = 1224.0
        const val STAGE_HEIGHT = 1080.0
    }
}
