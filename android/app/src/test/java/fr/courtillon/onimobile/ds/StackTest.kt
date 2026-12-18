package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.shots.Capture
import fr.courtillon.onimobile.shots.phone
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** `Stack` laid by layoutlib: the air between its children is what their parts make, measured off the placed children. */
class StackTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone("fr"), theme = "android:Theme.Material.NoActionBar", snapshotHandler = Capture())

    private val density = phone("fr").density.dpiValue / 160f

    /** The children's tops and feet in dp, laid in a `Stack` of `height` (or as tall as they are), each `tall` dp. */
    private fun laid(parts: List<Pair<Part, Boolean>>, tall: Int = 40, height: Int? = null): List<Pair<Float, Float>> {
        val at = Array(parts.size) { 0f to 0f }
        paparazzi.snapshot {
            // The window's root is held to the whole screen: the stack's own height is laid inside it.
            Box { Stack(if (height == null) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().height(height.dp)) {
                parts.forEachIndexed { i, (part, fill) ->
                    val sized = if (fill) Modifier else Modifier.height(tall.dp)
                    Box(sized.fillMaxWidth().part(part, fill).onPlaced {
                        val top = it.positionInParent().y / density
                        at[i] = top to top + it.size.height / density
                    })
                }
            } }
        }
        return at.toList()
    }

    @Test
    fun eachPairOfPartsKeepsItsGap() {
        val parts = listOf(
            Part.SECTION, Part.CONTROL, Part.TITLE, Part.CONTROL, Part.SECTION, Part.GROUP, Part.ROW, Part.ROW, Part.TITLE,
            Part.ROW, Part.CONTROL, Part.GROUP, Part.SECTION, Part.ROW, Part.FOOT,
        )
        val at = laid(parts.map { it to false })
        val gaps = (1 until at.size).map { Math.round(at[it].first - at[it - 1].second) }
        // A section holds 12 to what it heads and stands 32 under what precedes it; groups stand 32 apart; a label
        // holds 8 to its control; rows stack with no gap; content leaves 24 before the next label or the foot.
        assertEquals(listOf(12, 24, 8, 32, 12, 32, 0, 24, 8, 8, 32, 32, 12, 24), gaps)
        assertEquals(DS.Rhythm.sectionBelow.value.toInt(), gaps[0])
        assertEquals(DS.Rhythm.section.value.toInt(), gaps[3])
    }

    @Test
    fun aSectionHasAGroupsAirAboveWhateverPrecedesIt() {
        for (above in Part.values()) assertEquals(above.name, DS.Rhythm.section, between(above, Part.SECTION))
        // Twin: a label inside one group keeps a control's foot above it, not a section's air.
        assertEquals(DS.Rhythm.content, between(Part.CONTROL, Part.TITLE))
    }

    @Test
    fun aControlsFootLeavesTheFootsAirBeforeTheKeys() {
        val at = laid(listOf(Part.CONTROL to false, Part.FOOT to false))
        assertEquals(DS.Rhythm.content.value.toInt(), Math.round(at[1].first - at[0].second))
    }

    @Test
    fun anUntoldChildIsARow() {
        val at = laid(listOf(Part.ROW to false, Part.ROW to false))
        assertEquals(DS.Space.none.value.toInt(), Math.round(at[1].first - at[0].second))
    }

    @Test
    fun aFillingChildTakesTheHeightLeft() {
        val at = laid(listOf(Part.TITLE to false, Part.ROW to true, Part.FOOT to false), height = 400)
        // 400 less two children of 40, the label's 8 and the foot's 24.
        assertEquals(400f - 80f - 8f - 24f, at[1].second - at[1].first, 1f)
        assertEquals(400f, at[2].second, 1f)
    }
}
