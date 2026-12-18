package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.figureStyle
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.figureColumn
import fr.courtillon.onimobile.ds.readout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The phone's fonts as Android lays them: readouts under tnum, one advance a digit; names and prose proportional, so
 * "2024-11" never reads "2024-1 1". The shot sets the two side by side.
 */
class FigureFontTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone("fr"), theme = "android:Theme.Material.NoActionBar")

    @After
    fun after() = done()

    @Test
    fun readoutsAreTabularAndWordsProportional() {
        val widths = mutableMapOf<String, Float>()
        paparazzi.snapshot("figure_font") {
            val measurer = rememberTextMeasurer()
            // Large, so a unit's difference in the font is whole pixels here.
            fun width(text: String, style: TextStyle) =
                measurer.measure(text, style.copy(fontSize = LARGE.sp), softWrap = false).multiParagraph.getLineRight(0)
            val readouts = listOf("value" to figureStyle(FigureRole.BODY), "tag" to figureStyle(FigureRole.CAPTION))
            val words = listOf("caption" to DS.Type.caption, "body" to DS.Type.body, "title" to DS.Type.title, "headline" to DS.Type.headline)
            for ((name, style) in readouts + words) {
                for (digits in listOf("0000", "1111", "8888")) widths["$name:$digits"] = width(digits, style)
            }
            widths["body:space"] = width("a a", DS.Type.body) - width("aa", DS.Type.body)
            widths["tnum:space"] = width("a a", DS.Type.tabular(DS.Type.body)) - width("aa", DS.Type.tabular(DS.Type.body))
            Surface(ground = Ground.GROUND, alignment = Alignment.TopStart) {
                Column(Modifier.fillMaxWidth().padding(DS.Space.l), verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
                    Label("2024-11 Portra 400", role = TextRole.TITLE)
                    Label("Reprendre les 11 photos", tone = Tone.INK2)
                    Label("Photo 11 sur 36", role = TextRole.CAPTION, tone = Tone.INK2)
                    Label("11 sur 23 · encore 1 min", emphasis = true, figures = true)
                    Figure("\u2212" + "0,11", "\u22120,00")
                    Figure("100 %", "100 %", role = FigureRole.CAPTION)
                }
            }
        }
        for (name in listOf("value", "tag")) {
            val zero = widths.getValue("$name:0000")
            assertEquals("$name: ones as wide as zeros", zero, widths.getValue("$name:1111"), PRECISION)
            assertEquals("$name: eights as wide as zeros", zero, widths.getValue("$name:8888"), PRECISION)
        }
        for (name in listOf("caption", "body", "title", "headline")) {
            assertTrue("$name: a word's ones are narrower than its zeros: $widths", widths.getValue("$name:1111") < widths.getValue("$name:0000") - 1f)
        }
        assertEquals("a word space is a word space under tnum", widths.getValue("body:space"), widths.getValue("tnum:space"), PRECISION)
    }
}

/** A column of readouts stands on one right edge, and a readout turned through its whole track never moves an edge. */
class FigureColumnTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone("fr").copy(screenHeight = TALL), theme = "android:Theme.Material.NoActionBar")

    @After
    fun after() = done()

    @Test
    fun theColumnAndASweepHoldTheirEdges() {
        val column = mutableListOf<Rect>()
        val sweep = mutableMapOf<Int, Rect>()
        paparazzi.snapshot("figure_column") {
            Surface(ground = Ground.GROUND, alignment = Alignment.TopCenter) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    for (r in figureColumn()) Figure(r, Modifier.onGloballyPositioned { column += it.boundsInRoot() })
                    // A held control's readout from one end of its track to the other, as the hand would turn it.
                    for (v in SWEEP) {
                        val shown = if (v < 0) "\u2212${-v}" else if (v > 0) "+$v" else "0"
                        Figure(readout(shown, "%", "\u2212100", atRest = v == 0), Modifier.onGloballyPositioned { sweep[v] = it.boundsInRoot() })
                    }
                }
            }
        }
        assertEquals(6, column.size)
        assertEquals("one right edge: $column", 1, column.map { it.right }.distinct().size)
        assertEquals(SWEEP.count(), sweep.size)
        assertEquals("one box through the sweep: ${sweep.values.distinct()}", 1, sweep.values.map { it.left to it.right }.distinct().size)
        // Twin: the column's readouts differ in width, so one edge is the box's doing, not their sameness.
        assertTrue(column.map { it.left }.distinct().size > 1)
    }
}

private const val LARGE = 400
/** A page tall enough for the whole sweep, every readout laid in full. */
private const val TALL = 9000
private const val PRECISION = 0.01f
private val SWEEP = -100..5
