package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.Hand
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Idle

/** Control `id` of the panel laid again by `change`. */
private fun RollModel.relay(id: String, change: (Control) -> Control) {
    blocks = blocks.map { b -> b.copy(controls = b.controls.map { c -> if (idOf(c) == id) change(c) else c }) }
}

private fun idOf(c: Control): String = when (c) {
    is Control.Slider -> c.id
    is Control.Choice -> c.id
    is Control.Switch -> c.id
    is Control.Keys -> c.id
}

/** Saturation as a black and white photo leaves it: idle, the engine saying why. */
private fun RollModel.withoutColour() = relay("saturation") {
    (it as Control.Slider).copy(idle = true, idleReason = Idle("Sans effet en noir et blanc", null))
}

/** The turned dial's states over the photo, each laid by hand on `m`. */
private class Turns(private val paparazzi: Paparazzi, private val suffix: String) {
    val m by lazy { model(paparazzi.context) }

    private fun shoot(name: String, hand: Hand) = paparazzi.snapshot("$name$suffix") { Screen { EditorScreen(m, hand) } }

    private fun turning(dial: String, lay: Hand.() -> Unit = {}) = Hand(m, recording()).apply {
        m.pick(dial)
        turning = true
        shown = true
        lay()
    }

    /** A slow hand on Temperature: one more decimal, its caption, the ruler either side of the knob. */
    fun fine() {
        m.relay("temperature") { c -> (c as Control.Slider).let { it.copy(fine = it.readout.copy(value = "−0,482")) } }
        shoot("editor_turning_fine", turning("temperature") {
            live = 0.38f
            fine = true
        })
    }

    /** A choice leaned toward its next option, not yet crossed. */
    fun leaning() = shoot("editor_turning_choice_leaning", turning("profile") {
        aimed = 0
        drift = 0.4f
    })

    /** A choice off its rest: its reset key beside its name, its third dot lit. */
    fun chosen() {
        m.relay("profile") { (it as Control.Choice).copy(chosen = "punchy", atRest = false, departed = true) }
        shoot("editor_turning_choice_off_rest", turning("profile"))
    }

    /** A switch as a rail of two stops. */
    fun switch() = shoot("editor_turning_switch", turning("camera_matrix") { aimed = 1 })

    /** A row of keys pushed past its last, the rail giving. */
    fun keys() = shoot("editor_turning_keys_end", turning("balance") {
        aimed = 4
        drift = 1f
        overshoot = 18f
    })

    /** A slider with its Auto key pressed, a keycap on its line. */
    fun keyed() = shoot("editor_turning_keys", turning("exposure") { live = 0.58f })

    /** An idle dial lit all the same: the reason in its control's place. */
    fun idle() {
        m.withoutColour()
        shoot("editor_turning_idle", turning("saturation"))
    }

    /** The column on Exposure, its key a chip on its row, an idle row among the others. */
    fun carousel() {
        m.withoutColour()
        shoot("editor_carousel_chips", Hand(m, recording()).apply {
            listing = true
            at = 4f
        })
    }
}

/** The turned dial's parts, upright, in French. */
class TurnShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val turns by lazy { Turns(paparazzi, "") }

    @After
    fun after() = done()

    @Test fun editorTurningFine() = turns.fine()
    @Test fun editorTurningChoiceLeaning() = turns.leaning()
    @Test fun editorTurningChoiceOffRest() = turns.chosen()
    @Test fun editorTurningSwitch() = turns.switch()
    @Test fun editorTurningKeysEnd() = turns.keys()
    @Test fun editorTurningKeys() = turns.keyed()
    @Test fun editorTurningIdle() = turns.idle()
    @Test fun editorCarouselChips() = turns.carousel()
}

/** The same on a phone on its side. */
class TurnShotsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    private val turns by lazy { Turns(paparazzi, "_landscape") }

    @After
    fun after() = done()

    @Test fun editorTurningFine() = turns.fine()
    @Test fun editorTurningChoiceLeaning() = turns.leaning()
    @Test fun editorTurningChoiceOffRest() = turns.chosen()
    @Test fun editorTurningSwitch() = turns.switch()
    @Test fun editorTurningKeysEnd() = turns.keys()
    @Test fun editorTurningKeys() = turns.keyed()
    @Test fun editorTurningIdle() = turns.idle()
    @Test fun editorCarouselChips() = turns.carousel()
}
