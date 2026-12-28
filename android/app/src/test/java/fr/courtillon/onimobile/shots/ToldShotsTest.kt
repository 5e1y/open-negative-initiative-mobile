package fr.courtillon.onimobile.shots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Ended
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.Over
import fr.courtillon.onimobile.ui.tell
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

    /** Memory taken back while the photo was edited: a passing notice under the bar, its key the log's. */
    @Test
    fun editorToldMemory() {
        val m = model(paparazzi.context, french)
        paparazzi.snapshot("editor_told_memory$suffix") { Screen { Notice(m, Step.EDITOR, Ended.Memory(kept = true)) { EditorScreen(m) } } }
    }

    /** A crash: the same notice, its neutral key opening the log, the export key the one accent. */
    @Test
    fun editorToldCrash() {
        val m = model(paparazzi.context, french)
        paparazzi.snapshot("editor_told_crash$suffix") { Screen { Notice(m, Step.EDITOR, Ended.Crash) { EditorScreen(m) } } }
    }

    /** A Prepare cut short and Home the first screen: the line under the mark, its link the one accent. */
    @Test
    fun homeToldPrepare() {
        val m = model(paparazzi.context, french, Step.HOME).apply {
            roll = null
            ended = Ended.Prepare(rolls.first(), window = false)
        }
        paparazzi.snapshot("home_told_prepare$suffix") { Screen { Home(m) } }
    }

    /** The roll back on its window: the step says the Prepare was cut short, its own key the way on. */
    @Test
    fun prepareWindowToldPrepare() {
        val m = model(paparazzi.context, french, Step.WINDOW)
        paparazzi.snapshot("prepare_2_window_told_prepare$suffix") { Screen { Notice(m, Step.WINDOW, Ended.Prepare(m.folder!!, window = true)) { WindowStep(m) } } }
    }
}

/** The notice said as the activity says it, over the screen. */
@Composable
private fun Notice(m: RollModel, step: Step, told: Ended, screen: @Composable () -> Unit) {
    remember { m.tell(told, step) {} }
    Over(m) { screen() }
}

class ToldFrenchTest : ToldShots("fr", false, "")
class ToldFrenchLandscapeTest : ToldShots("fr", true, "_landscape")
class ToldEnglishTest : ToldShots("en", false, "_en")
