package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.RollStyle
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.CanisterSource
import fr.courtillon.onimobile.ui.EndingBlock
import fr.courtillon.onimobile.ui.GhostDisc
import fr.courtillon.onimobile.ui.LocalCanisters
import fr.courtillon.onimobile.ui.OpeningScreen
import fr.courtillon.onimobile.ui.RollPile
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Film

/** A pile in each of its states, side by side at the width of an upright phone's column, and where else it lies. */
class PileShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = 1680, screenHeight = 2100))

    @After
    fun after() = done()

    private fun photos(n: Int, seed: Int, mono: Boolean = false, negative: Boolean = false, portrait: Boolean = false) = List(n) { k ->
        val (w, h) = if (k == 0 && portrait) 600 to 900 else if (k % 2 == 0) 900 to 600 else 600 to 400
        PilePrint.Photo(toned(scene(w, h, seed + k * 11), mono, negative), negative)
    }

    @Composable
    private fun Cell(prints: List<PilePrint>, stock: String?, film: Film?, developed: Boolean, gone: Presence? = null, pending: Boolean = false) {
        val source = if (pending) CanisterSource { _, _, _ -> null } else LocalCanisters.current
        CompositionLocalProvider(LocalCanisters provides source) {
            Box(Modifier.width(177.5.dp)) {
                RollPile(prints, prints.size * 31 + (stock?.hashCode() ?: 0), stock, film, developed, Modifier.graphicsLayer { alpha = if (gone != null) RollStyle.missing else 1f })
                GhostDisc(gone, Modifier.align(Alignment.TopStart))
            }
        }
    }

    /** Depth 1 to 4, a portrait top, negatives under a grey can, a ghost, one never seen, a can pending, B&W, CineStill. */
    @Test
    fun states() {
        paparazzi.snapshot("pile_states") {
            Screen {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Cell(photos(1, 3), "cinestill-800t", Film.COLOUR, true)
                        Cell(photos(2, 5), "kodak-gold200", Film.COLOUR, true)
                        Cell(photos(3, 9), "kodak-ektar100", Film.COLOUR, true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Cell(photos(4, 1), "kodak-portra400", Film.COLOUR, true)
                        Cell(photos(4, 17, portrait = true), "kodak-portra400", Film.COLOUR, true)
                        Cell(photos(4, 21, negative = true), "kodak-ektar100", Film.COLOUR, false)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Cell(photos(4, 27), "kodak-gold200", Film.COLOUR, true, gone = Presence.CARD_OUT)
                        Cell(List(3) { PilePrint.Outline }, null, null, false, gone = Presence.MOVED)
                        Cell(photos(3, 33), "kodak-portra400", Film.COLOUR, true, pending = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Cell(photos(4, 41, mono = true), "ilford-hp5", Film.MONOCHROME, true)
                        Cell(photos(4, 45), "cinestill-800t", Film.COLOUR, true)
                        Cell(List(3) { PilePrint.Blank }, null, null, false)
                    }
                }
            }
        }
    }

    /** No roll yet: two blank prints under the colour negative's can, in colour. */
    @Test
    fun emptyTable() {
        paparazzi.snapshot("pile_empty_table") {
            Screen { Box(Modifier.padding(32.dp).width(160.dp)) { RollPile(List(2) { PilePrint.Blank }, 0, null, null, developed = true) } }
        }
    }

    /** "Rouleau développé": the pile of the photos written, its done disc on the top print's top-right corner. */
    @Test
    fun ending() {
        val m = model(paparazzi.context, step = Step.EDITOR)
        paparazzi.snapshot("pile_ending") { Screen { Box(Modifier.padding(32.dp).width(360.dp)) { EndingBlock(m, doneRoll(), false) } } }
    }

    /** A roll still to prepare opened cold: its negatives under its grey can, its name, the wait. */
    @Test
    fun openingUnprepared() {
        val m = model(paparazzi.context, step = Step.HOME).apply { folder = rolls[2] }
        paparazzi.snapshot("pile_opening_unprepared") { Screen { OpeningScreen(m, said = true) } }
    }
}
