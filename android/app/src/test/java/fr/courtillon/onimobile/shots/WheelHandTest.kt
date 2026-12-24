package fr.courtillon.onimobile.shots

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import fr.courtillon.onimobile.ds.Wheel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** A wheel flicked, then taken off the screen or touched again as it still turns: each gesture is let go once, before the next. */
class WheelHandTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    private val told = mutableListOf<String>()

    private fun flicked(then: suspend Finger.(gone: () -> Unit) -> Unit) {
        val view = ComposeView(paparazzi.context)
        view.setContent {
            Screen {
                var there by remember { mutableStateOf(true) }
                if (there) Wheel("Papier", (0..40).map { "Papier $it" }, 5, "", "", grab = { told += "grab" }, release = { told += "release" }) {}
                val root = androidx.compose.ui.platform.LocalView.current
                LaunchedEffect(Unit) {
                    pause(3)
                    Finger(root).apply {
                        val at = named("Papier")!!.center + Offset(200f, 0f)
                        drag(at, listOf(Offset(-400f, 0f)), steps = 4, gap = 8)
                        then { there = false }
                    }
                }
            }
        }
        paparazzi.gif(view, "wheel", 0, 2500, 50)
    }

    @Test
    fun goneAsItTurnsItIsLetGo() {
        flicked { gone -> told += "gone"; gone(); pause(10); told += "after" }
        assertEquals(listOf("grab", "gone", "release", "after"), told)
    }

    @Test
    fun touchedAgainAsItTurnsItStops() {
        flicked { drag(named("Papier")!!.center, listOf(Offset(60f, 0f)), steps = 6, rest = 4) }
        assertEquals(listOf("grab", "release", "grab", "release"), told)
    }
}
