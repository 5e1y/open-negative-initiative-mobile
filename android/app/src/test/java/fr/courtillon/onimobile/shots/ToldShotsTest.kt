package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.ToldSlot
import fr.courtillon.onimobile.ui.WindowStep
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The last run's end told by the screen the launch landed on, upright and on its side: `suffix` names the variant. */
abstract class ToldShots(locale: String, landscape: Boolean, private val suffix: String) {
    @get:Rule
    val paparazzi = paparazzi(locale, if (landscape) phoneOnItsSide(locale) else phone(locale))

    private val french = locale == "fr"

    @After
    fun after() = done()

    /** Memory taken back while the photo was edited: a passing notice under the bar, no key. */
    @Test
    fun editorToldMemory() {
        val m = model(paparazzi.context, french)
        paparazzi.snapshot("editor_told_memory$suffix") { Screen { EditorScreen(m); Notice(m, Step.EDITOR, Told.Memory(kept = true)) } }
    }

    /** A crash: the same notice, its neutral key opening the log, the export key the one blue. */
    @Test
    fun editorToldCrash() {
        val m = model(paparazzi.context, french)
        paparazzi.snapshot("editor_told_crash$suffix") { Screen { EditorScreen(m); Notice(m, Step.EDITOR, Told.Crash) } }
    }

    /** A Prepare cut short and Home the first screen: the line under the mark, its link the one blue. */
    @Test
    fun homeToldPrepare() {
        val m = model(paparazzi.context, french, Step.HOME).apply {
            roll = null
            told = Told.Prepare(rolls.first(), window = false)
        }
        paparazzi.snapshot("home_told_prepare$suffix") { Screen { Home(m) } }
    }

    /** The roll back on its window: the step says the Prepare was cut short, its own key the way on. */
    @Test
    fun prepareWindowToldPrepare() {
        val m = model(paparazzi.context, french, Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_told_prepare$suffix") { Screen { WindowStep(m); Notice(m, Step.WINDOW, Told.Prepare(m.folder!!, window = true)) } }
    }
}

/** The notice laid where the activity lays it, under the bar. */
@Composable
private fun Notice(m: RollModel, step: Step, told: Told) {
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize().padding(top = top + DS.NoticeStyle.top), contentAlignment = Alignment.TopCenter) {
        ToldSlot(m, step, {}, shown = told)
    }
}

class ToldFrenchTest : ToldShots("fr", false, "")
class ToldFrenchLandscapeTest : ToldShots("fr", true, "_landscape")
class ToldEnglishTest : ToldShots("en", false, "_en")
