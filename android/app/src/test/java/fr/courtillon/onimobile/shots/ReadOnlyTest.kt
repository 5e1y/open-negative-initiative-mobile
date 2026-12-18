package fr.courtillon.onimobile.shots

import android.app.Application
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.HomeScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The system's words for a folder that takes no write, as the engine hands them over. */
private const val REFUSAL = "Permission denied (os error 13)"

/** A roll whose folder refuses writes, its first photo landed: the pill is in. */
private fun RollModel.readOnly() = apply {
    readOnly = REFUSAL
    waiting = null
}

/** A read-only roll on a phone held upright: its pill, its card, its cover, where its exports go, and its healing. */
class ReadOnlyTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** The lock beside Back, its glyph alone: a 412 dp bar has no room for its words. */
    @Test
    fun editor() {
        m.readOnly()
        paparazzi.snapshot("editor_readonly") { Screen { EditorScreen(m) } }
    }

    /** The lock's tap: the trouble card says why the roll is read-only, no blue in it. */
    @Test
    fun card() {
        m.readOnly()
        m.readOnly?.let { m.raise(fr.courtillon.onimobile.roll.Trouble(fr.courtillon.onimobile.roll.Trouble.Kind.READ_ONLY, it, fault = false)) }
        paparazzi.snapshot("editor_readonly_card") { Screen { EditorScreen(m) } }
    }

    /** The roll left last was read-only: its cover says so behind the lock. */
    @Test
    fun home() {
        m.step = Step.HOME
        m.getApplication<Application>().getSharedPreferences("roll", 0).edit().putBoolean("readonly:${m.rolls.first()}", true).apply()
        paparazzi.snapshot("home_readonly") { Screen { HomeScreen(m, {}, { _, _ -> }) } }
    }

    /** The export sheet says where the files go; Export stays its one blue. */
    @Test
    fun export() {
        m.readOnly()
        paparazzi.snapshot("export_1_idle_readonly") { Screen { EditorScreen(m, export = true) } }
    }

    /** The folder takes writes again: the pill gone, the fact said awhile under the bar. */
    @Test
    fun healed() {
        m.waiting = null
        m.tell(paparazzi.context.getString(R.string.writing_restored))
        paparazzi.snapshot("editor_healed") { Screen { EditorScreen(m) } }
    }
}

/** The same roll on a phone on its side: the lock under Back at the rail's head. */
class ReadOnlyLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun editor() {
        val m = model(paparazzi.context).readOnly()
        paparazzi.snapshot("editor_readonly_landscape") { Screen { EditorScreen(m) } }
    }
}
