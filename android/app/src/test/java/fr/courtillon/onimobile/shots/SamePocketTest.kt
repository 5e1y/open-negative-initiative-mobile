package fr.courtillon.onimobile.shots

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPaper
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.pocketColours
import fr.courtillon.onimobile.roll.PileFacts
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.OpeningScreen
import fr.courtillon.onimobile.ui.RollPocket
import fr.courtillon.onimobile.ui.rollPocket
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Film

/** One roll on every screen its pocket stands on, on a film whose colours change with the size they are read at. */
class SamePocketTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    private val stock = "fujifilm-c200"

    /** The screens' roll, laid on a C200, in a flapped pocket. */
    private fun c200(step: Step): RollModel = model(paparazzi.context, step = step).apply {
        val path = folder!!
        getApplication<Application>().getSharedPreferences("roll", Context.MODE_PRIVATE).edit()
            .putString("pile:$path", PileFacts(Film.COLOUR, this@SamePocketTest.stock, "Fujicolor C200", List(5) { false }, null).text()).apply()
        looks.set(path, PocketLook(PocketShape.ENVELOPE, PocketPaper.LAID))
        roll = roll!!.copy(stock = this@SamePocketTest.stock, stockName = "Fujicolor C200")
        stock = this@SamePocketTest.stock
    }

    private fun shot(name: String, m: RollModel, content: @Composable (RollModel) -> Unit) = paparazzi.snapshot("pocket_$name") { Screen { content(m) } }

    @Test
    fun home() = shot("1_home", c200(Step.HOME)) { Home(it) }

    @Test
    fun workshop() = shot("2_workshop", c200(Step.HOME)) { Dressed(it, it.folder!!) }

    @Test
    fun film() = shot("3_film", c200(Step.FILM)) { FilmStep(it) }

    @Test
    fun opening() = shot("4_opening", c200(Step.OPENING).apply { live = false }) { OpeningScreen(it, said = true) }

    @Test
    fun export() = shot("5_export", c200(Step.EDITOR)) { ExportOpen(it) }

    @Test
    fun exported() = shot("6_exported", c200(Step.EDITOR).also { exportDoneRoll(it) }) { ExportOpen(it) }

    @Test
    fun thePocketIsTheSameAtEveryScreensSize() {
        val m = c200(Step.EDITOR)
        val seen = mutableMapOf<Int, RollPocket>()
        paparazzi.snapshot("pocket_0_sizes") { Screen { Inspected { for (wide in listOf(120, 200, 260, 320, 400)) seen[wide] = rollPocket(m, m.folder!!, wide.dp) } } }
        assertEquals(1, seen.values.map { it.copy(sticker = null) }.distinct().size)
        for (p in seen.values) assertNotNull("its sticker is on it", p.sticker)
        // Twin: read off a smaller canister, the same film dresses it in other colours.
        val small = fixtureCanister(stock, null, 160)!!
        val pixels = IntArray(160 * 160).also { small.getPixels(it, 0, 160, 0, 0, 160, 160) }
        assertNotEquals(seen.values.first().film, pocketColours(pixels, 160))
    }
}
