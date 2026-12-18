package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Column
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
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.figureColumn
import fr.courtillon.onimobile.ds.readout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The phone's fonts as Android lays them: under tnum one advance a digit and a word's space, without it each its own. */
class FigureFontTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone("fr"), theme = "android:Theme.Material.NoActionBar")

    @After
    fun after() = done()

    @Test
    fun figuresShareOneAdvanceAndWordsKeepTheirs() {
        val widths = mutableMapOf<String, Float>()
        paparazzi.snapshot("figure_font") {
            val measurer = rememberTextMeasurer()
            // Large, so a unit's difference in the font is whole pixels here.
            fun width(text: String, style: TextStyle) =
                measurer.measure(text, style.copy(fontSize = LARGE.sp), softWrap = false).multiParagraph.getLineRight(0)
            for ((name, style) in listOf("figure" to DS.Type.bodyMedium, "zFigure" to DS.Type.headline, "lit" to DS.Type.title)) {
                for (digits in listOf("0000", "1111", "8888")) widths["$name:$digits"] = width(digits, style)
            }
            // Twin: the same face without tnum, as no role sets it.
            val proportional = DS.Type.body.copy(fontFeatureSettings = "")
            for (digits in listOf("0000", "1111")) widths["body:$digits"] = width(digits, proportional)
            widths["body:space"] = width("a a", proportional) - width("aa", proportional)
            widths["tnum:space"] = width("a a", DS.Type.body) - width("aa", proportional)
            Surface(ground = Ground.GROUND) {}
        }
        for (name in listOf("figure", "zFigure", "lit")) {
            val zero = widths.getValue("$name:0000")
            assertEquals("$name: ones as wide as zeros", zero, widths.getValue("$name:1111"), PRECISION)
            assertEquals("$name: eights as wide as zeros", zero, widths.getValue("$name:8888"), PRECISION)
        }
        assertTrue("a word's ones are narrower than its zeros: $widths", widths.getValue("body:1111") < widths.getValue("body:0000") - 1f)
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
