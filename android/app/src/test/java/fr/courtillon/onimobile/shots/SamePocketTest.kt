package fr.courtillon.onimobile.shots

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.pocketColours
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

/** One roll on every screen its pocket stands on, on a film whose colours change with the size they are read at. */
class SamePocketTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    /** Run long enough for a pocket to be laid, made and stood in its place. */
    private fun shot(name: String, m: RollModel, content: @Composable (RollModel) -> Unit) = paparazzi.settled("pocket_$name", SETTLES) { Inspected { content(m) } }

    @Test
    fun home() = shot("1_home", lisbonne(paparazzi.context, Step.HOME)) { Home(it) }

    @Test
    fun workshop() = shot("2_workshop", lisbonne(paparazzi.context, Step.HOME)) { Dressed(it, it.folder!!) }

    @Test
    fun film() = shot("3_film", lisbonne(paparazzi.context, Step.FILM)) { FilmStep(it) }

    @Test
    fun opening() = shot("4_opening", lisbonne(paparazzi.context, Step.OPENING).apply { live = false }) { OpeningScreen(it, said = true) }

    @Test
    fun export() = shot("5_export", lisbonne(paparazzi.context, Step.EDITOR)) { ExportOpen(it) }

    @Test
    fun exported() = shot("6_exported", lisbonne(paparazzi.context, Step.EDITOR).also { exportDoneRoll(it, "${it.folder}/exports") }) { ExportOpen(it) }

    @Test
    fun thePocketIsTheSameAtEveryScreensSize() {
        val m = lisbonne(paparazzi.context, Step.EDITOR)
        val seen = mutableMapOf<Int, RollPocket>()
        // Nothing is drawn: what each width is given is read.
        paparazzi.snapshot("pocket_0_sizes") { Screen { Inspected { for (wide in listOf(120, 200, 260, 320, 400)) seen[wide] = rollPocket(m, m.folder!!, wide.dp) } } }
        assertEquals(1, seen.values.map { it.copy(sticker = null) }.distinct().size)
        for (p in seen.values) assertNotNull("its sticker is on it", p.sticker)
        assertNotEquals("in its film's colours, not the plain ones", PocketStyle.plain, seen.values.first().film)
        // Twin: read off a smaller canister, the same film dresses it in other colours.
        val small = fixtureCanister(C200, null, 160)!!
        val pixels = IntArray(160 * 160).also { small.getPixels(it, 0, 160, 0, 0, 160, 160) }
        assertNotEquals(seen.values.first().film, pocketColours(pixels, 160))
    }
}

/** How long a screen with a pocket is run before it is pictured, in ms. */
internal const val SETTLES = 2000L
