package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Every end of an export upright, at the font's two scales: its words whole above its keys, never cut mid-line. */
abstract class EndingShots(private val scale: Float) {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = scale))

    private val m by lazy { model(paparazzi.context) }
    private val tag = "ending_" + (scale * 10).toInt()

    @After
    fun after() = done()

    private fun shot(name: String, set: (RollModel) -> Unit) {
        set(m)
        paparazzi.snapshot("${tag}_$name") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun idle() = shot("idle") { exports(it, "roll;tiff") }

    @Test
    fun developed() = shot("done") { exportDoneRoll(it) }

    @Test
    fun stopped() = shot("stopped") { stoppedEnding(it) }

    @Test
    fun failed() = shot("failed") { failedEnding(it) }

    @Test
    fun refused() = shot("read_only") { readOnly(it) }

    @Test
    fun elsewhere() = shot("elsewhere") {
        it.roll = it.roll?.copy(refusal = "Read-only file system")
        it.ending = elsewhereRoll()
    }

    @Test
    fun skipped() = shot("skipped") {
        it.marks = exportedMarks(unwritten = setOf(12))
        it.ending = skippedRoll()
    }
}

class EndingShotsTest : EndingShots(1f)

class EndingLargeTextShotsTest : EndingShots(1.3f)
