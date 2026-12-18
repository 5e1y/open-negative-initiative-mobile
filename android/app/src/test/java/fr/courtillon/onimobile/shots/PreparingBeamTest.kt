package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ds.PreparingStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Shown
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.PreparingStep
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage

/** How far down the window the beam stands in Preparing's shot: no clock runs under layoutlib, so it is held there. */
const val MID_PASS = 0.45f

/** Prepare under way, nine photos in of twenty-four, the third frame the flat-field's on a black and white roll. */
private fun reading(m: RollModel, film: Film = Film.COLOUR) = m.apply {
    step = Step.PREPARING
    this.film = film
    if (film == Film.MONOCHROME) flat = 2
    prepareBegan = android.os.SystemClock.elapsedRealtime() - 7_000
    for (i in 0 until 9) measured.add(Shown(i, negative(480, 320, i), i != 6))
    progress = Progress(9u, 24u, true, true, Stage.WAITING, null)
}

/** Preparing's beam kept waiting by a late engine, and the film's grey edge print on a black and white roll. */
class PreparingBeamTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun late() {
        val m = reading(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_late") { Screen { PreparingStep(m, still = PreparingStyle.beamHold) } }
    }

    @Test
    fun mono() {
        val m = reading(model(paparazzi.context), Film.MONOCHROME)
        paparazzi.snapshot("prepare_3_preparing_mono") { Screen { PreparingStep(m, still = MID_PASS) } }
    }
}

/** The same on a phone on its side. */
class PreparingBeamLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun late() {
        val m = reading(model(paparazzi.context))
        paparazzi.snapshot("prepare_3_preparing_late_landscape") { Screen { PreparingStep(m, still = PreparingStyle.beamHold) } }
    }

    @Test
    fun mono() {
        val m = reading(model(paparazzi.context), Film.MONOCHROME)
        paparazzi.snapshot("prepare_3_preparing_mono_landscape") { Screen { PreparingStep(m, still = MID_PASS) } }
    }
}
