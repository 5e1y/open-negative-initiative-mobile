package fr.courtillon.onimobile.shots

import android.content.Context
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Shown
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.PreparingStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage
import java.io.File

/** Home and Preparing on a phone on its side, in the states their fit and their soft ends show. */
class OnItsSideTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    /** Nine rolls, the band scrolled part of the way up: both ends of the grid melt into the canvas. */
    @Test
    fun homeScrolled() {
        val m = shelf(paparazzi.context, 9)
        paparazzi.snapshot("home_landscape_scrolled") { Screen { HomeScreen(m, {}, { _, _ -> }, grid = rememberLazyGridState(0, 200)) } }
    }

    /** One roll alone: its band at its deepest, at the pane's top. */
    @Test
    fun homeOneRoll() {
        val m = shelf(paparazzi.context, 1)
        paparazzi.snapshot("home_landscape_one_roll") { Screen { HomeScreen(m, {}, { _, _ -> }) } }
    }

    /** No roll yet: what a roll is, in the middle of the pane's height. */
    @Test
    fun homeEmpty() {
        val m = shelf(paparazzi.context, 0)
        paparazzi.snapshot("home_empty_landscape") { Screen { HomeScreen(m, {}, { _, _ -> }) } }
    }

    /** Prepare at its first frame: the strip whole at the roll's start, melting only where the roll runs on. */
    @Test
    fun preparingStart() {
        val m = model(paparazzi.context).apply {
            step = Step.PREPARING
            prepareBegan = android.os.SystemClock.elapsedRealtime() - 2_000
            measured.add(Shown(0, negative(480, 320, 0), true))
            progress = Progress(1u, 24u, true, true, Stage.WAITING, null)
        }
        paparazzi.snapshot("prepare_3_preparing_landscape_start") { Screen { PreparingStep(m) } }
    }
}

/** A home of `count` rolls, as folders that exist, each with what it held when it was left. */
@OptIn(ExperimentalCoroutinesApi::class)
private fun shelf(context: Context, count: Int): RollModel {
    Dispatchers.setMain(StandardTestDispatcher())
    val stocks = listOf("Portra 400", "HP5 Plus", "Ektar 100", "Tri-X 400", "Gold 200", "Delta 3200", "CineStill 800T", "Fomapan 100", "Ultramax 400")
    val folders = stocks.take(count).mapIndexed { i, stock ->
        File("build/shots-rolls", "2024-%02d %s".format(12 - i, stock)).apply { mkdirs() }.absolutePath
    }
    val app = FakeApp(context)
    val kept = app.getSharedPreferences("oni", 0).edit()
    folders.forEachIndexed { i, path -> kept.putString("meta:$path", if (i % 2 == 0) "36;36" else "24;24") }
    return RollModel(app).apply {
        step = Step.HOME
        rolls = folders
        folder = folders.firstOrNull()
    }
}
