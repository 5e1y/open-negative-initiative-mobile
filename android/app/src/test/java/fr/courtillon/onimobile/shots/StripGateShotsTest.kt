package fr.courtillon.onimobile.shots

import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The editor with its strip's gate locked round the open frame. */
abstract class StripGateShots(device: DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi("fr", device)

    @After
    fun after() = done()

    protected fun shot(name: String, laid: RollModel.() -> Unit = {}) {
        val m = model(paparazzi.context).opened(3).apply(laid)
        paparazzi.snapshot(name) { Screen { EditorScreen(m) } }
    }
}

class StripGateShotsTest : StripGateShots(phone("fr")) {
    /** A 3:2 roll, photo 4 open. */
    @Test
    fun gate() = shot("editor_strip_gate") {
        aspects.indices.forEach { aspects[it] = 1.5f }
    }

    /** An upright frame open between wide ones: the gate narrows with it. */
    @Test
    fun upright() = shot("editor_strip_gate_upright") {
        aspects.indices.forEach { aspects[it] = 1.5f }
        aspects[3] = 0.66f
    }
}

class StripGateFont2ShotsTest : StripGateShots(phone("fr").copy(fontScale = 2f)) {
    /** At font scale 2.0 the gate is unchanged, the number line taller. */
    @Test
    fun font2() = shot("editor_strip_gate_font2")
}

class StripGateLandscapeShotsTest : StripGateShots(phoneOnItsSide("fr")) {
    @Test
    fun landscape() = shot("editor_strip_gate_landscape")
}
