package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.Hand
import fr.courtillon.onimobile.ui.Turned
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Control
import kotlin.math.roundToInt

/** The readout's capsule is one height whatever it holds, so the photo's foot never jumps between dials. */
class ReadoutHeightTest {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    @Test
    fun everyKindOfDialHasTheSameHeight() {
        val m = model(paparazzi.context)
        val hand = Hand(m, recording())
        val all = hand.all()
        // A slider, a choice, a switch and a row of keys, as the panel lays them.
        val kinds = listOf(
            all.first { it.control is Control.Slider && !it.keyed },
            all.first { it.control is Control.Choice },
            all.first { it.control is Control.Switch },
            all.first { it.control is Control.Keys },
        )
        val tall = IntArray(kinds.size)
        paparazzi.snapshot("readout_heights") {
            Screen {
                Column(verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
                    kinds.forEachIndexed { i, d -> Turned(hand, m, d, Modifier.onGloballyPositioned { tall[i] = it.size.height }) }
                }
            }
        }
        val density = phone("fr").density.dpiValue / 160f
        val expected = (DS.ReadoutStyle.height.value * density).roundToInt()
        assertEquals(listOf(expected, expected, expected, expected), tall.toList())
        // Twin: the four parts sum to the height, so none of them can drift alone.
        val st = DS.ReadoutStyle
        assertEquals(st.height, st.padTop + st.line + st.control + st.padBottom)
    }
}
