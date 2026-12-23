package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Offset
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.Icons
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Undo held down: its steps go back one after the other for as long as the finger stays. */
class HeldKeyTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    private var clicks = 0
    private var steps = 0

    private fun pressed(rest: Int, left: Int = Int.MAX_VALUE) = paparazzi.fingered(m, 2500, touches = { drag(Offset(60f, 60f), emptyList(), steps = 0, rest = rest) }) {
        Box { GlyphKey(Icons.undo, "Annuler", repeat = { if (steps < left) CompletableDeferred(Unit).also { steps++ } else null }) { clicks++ } }
    }

    @Test
    fun heldItStepsBackUntilItIsLetGo() {
        // 20 ms a frame: 1.6 s held, its first step past the long press.
        pressed(rest = 80)
        assertTrue("$steps", steps in 4..9)
        assertEquals("no tap as it lifts", 0, clicks)
    }

    @Test
    fun aTapIsOneStep() {
        pressed(rest = 0)
        assertEquals(1 to 0, clicks to steps)
    }

    @Test
    fun itStopsWhereNothingIsLeft() {
        pressed(rest = 80, left = 2)
        assertEquals(2, steps)
    }
}
