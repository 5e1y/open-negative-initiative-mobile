package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.ConversionSwatch
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.GridScreen
import fr.courtillon.onimobile.ui.PreparingStep
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Act
import uniffi.oni_mobile_ffi.Doing
import uniffi.oni_mobile_ffi.Film

/** What each wait says of the work under it: a roll's black looked for, a photo read as another type, a conversion drawn. */
class WaitsSaidTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    private fun on(act: Act, done: Int = 0, total: Int = 0, under: List<Int> = emptyList(), share: Float? = null): RollModel = model(paparazzi.context).apply {
        photo = photo!!.negative(true)
        signalling = true
        doing = Doing(act, done.toUInt(), total.toUInt(), under.map { it.toUInt() }, share)
    }

    /** Two of the six photos a roll's black is looked for on read, the other four marked. */
    @Test
    fun black() {
        val m = on(Act.BLACK, 2, 6, listOf(1, 9, 17, 21)).apply {
            step = Step.PREPARING
            prepRunning = true
            prepareBegan = android.os.SystemClock.elapsedRealtime() - 2_000
            for (i in aspects.indices) negatives[i] = negative(288, 288, i)
        }
        paparazzi.settled("wait_black", SETTLED) { PreparingStep(m) }
    }

    @Test
    fun kind() {
        val m = on(Act.BLACK).apply { folder = apart }
        m.photo = m.photo!!.copy(laidFilm = Film.MONOCHROME)
        paparazzi.settled("wait_kind", SETTLED) { Inspected { EditorScreen(m, tool = Effect.Kind, raised = true) } }
    }

    @Test
    fun together() {
        val m = on(Act.MEASURING, 1, 4).apply { pictures() }
        paparazzi.settled("wait_together", SETTLED) { Inspected { EditorScreen(m, tool = Effect.Conversion, raised = true) } }
    }

    /** A photo open on a slow disk, two fifths of its file come. */
    @Test
    fun read() {
        val m = on(Act.READING, share = 0.4f)
        paparazzi.settled("wait_read", SETTLED) { Inspected { EditorScreen(m) } }
    }

    /** The grid while two photos wait: one whose tile is not drawn yet, one read again over the roll's new black. */
    @Test
    fun tiles() {
        val m = model(paparazzi.context).apply {
            grid = true
            tiles.remove(7)
            drawing = 7
            rereading = 4
        }
        paparazzi.settled("wait_tiles", SETTLED) { Inspected { GridScreen(m, back = {}) {} } }
    }

    /** A swatch whose first picture is being drawn, beside one waiting its turn. */
    @Test
    fun drawn() = paparazzi.settled("wait_drawn", SETTLED) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            for ((i, name) in listOf("Redressé", "Grand jury").withIndex())
                ConversionSwatch(null, name, i, 2, chosen = i == 1, SIDE, SIDE, 1, Modifier, { true }, working = i == 0) {}
        }
    }

    private companion object {
        const val SETTLED = 1500L
        val SIDE = 84.dp
    }
}
