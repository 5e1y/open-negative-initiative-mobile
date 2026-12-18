package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The stop's question on screen and the stop itself are two flags: asking never stops, a stop never asks. */
class StopFlagsTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = Capture(),
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    @Test
    fun askingNeverStopsAndStoppingNeverAsks() = alone {
        val m = underWay(model(paparazzi.context))
        m.askingStop = true
        assertFalse(m.stopping)
        m.askingStop = false
        m.stop()
        assertTrue(m.stopping)
        assertFalse(m.askingStop)
    }
}
