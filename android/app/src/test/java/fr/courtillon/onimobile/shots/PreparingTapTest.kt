package fr.courtillon.onimobile.shots

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.PreparingStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A finger on the roll as its photos turn positive: it ends the wait, and the photo under it is the one that opens. */
class PreparingTapTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context, step = Step.PREPARING) }

    @After
    fun after() = done()

    /** One tap at (`x`, `y`) on the turning grid. */
    private fun tapped(x: Float, y: Float) {
        ready(m)
        val view = ComposeView(paparazzi.context)
        view.setContent {
            Screen {
                PreparingStep(m)
                val root = LocalView.current
                LaunchedEffect(Unit) {
                    repeat(3) { withFrameMillis { } }
                    tap(root, x, y)
                }
            }
        }
        paparazzi.gif(view, "preparing_tap", 0, 400, 50)
    }

    private fun tap(root: View, x: Float, y: Float) {
        val t0 = SystemClock.uptimeMillis()
        for ((action, at) in listOf(MotionEvent.ACTION_DOWN to 0L, MotionEvent.ACTION_UP to 40L))
            MotionEvent.obtain(t0, t0 + at, action, x, y, 0).let { root.dispatchTouchEvent(it); it.recycle() }
    }

    @Test
    fun thePhotoTappedIsTheOneOpened() {
        // The second row's second photo: three across, the roll's flat-field not among them.
        tapped(540f, 900f)
        assertEquals(Step.EDITOR, m.step)
        assertTrue("its grid first, the photo flying off it", m.grid)
        assertEquals(TAPPED, m.tapped)
    }

    @Test
    fun aTapOnNoPhotoOpensTheGridAlone() {
        tapped(540f, 60f)
        assertNull(m.tapped)
    }

    private companion object {
        const val TAPPED = 4
    }
}
