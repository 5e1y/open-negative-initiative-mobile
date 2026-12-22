package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R
import kotlin.math.roundToInt

/** The parts a plate shows, one under another, so every pair `between` knows is seen once. */
private val played = listOf(
    Part.HEAD, Part.HEAD, Part.TITLE, Part.CONTROL, Part.HEAD, Part.SECTION, Part.CONTROL, Part.TITLE, Part.CONTROL, Part.SECTION, Part.GROUP, Part.SECTION, Part.ROW, Part.ROW, Part.FOOT,
)

/** Where the marks stand, in the plate's right margin past its content. */
private val markRoom = 40.dp

/**
 * The rhythm's plate: a `Stack` of every pair of parts, each gap marked at the right with its measure in dp, read off the
 * laid children themselves, so the plate shows what `Stack` lays, not what it was meant to.
 */
@Composable
fun RhythmPlate(modifier: Modifier = Modifier) {
    val tops = remember { FloatArray(played.size) }
    val feet = remember { FloatArray(played.size) }
    val measurer = rememberTextMeasurer()
    val caption = textStyle(TextRole.CAPTION, Tone.INK2)
    val mark = DS.Colour.ink2
    val side = gutter()
    val marked = Modifier.drawWithContent {
        drawContent()
        // The marks stand in the room the stack leaves at its right, inside the gutter.
        val tick = DS.Space.xs.toPx()
        val (x, line) = size.width - side.toPx() - markRoom.toPx() + tick * 2 to DS.Stroke.hairline.toPx()
        for (i in 1 until played.size) {
            val (from, to) = feet[i - 1] to tops[i]
            drawLine(mark, Offset(x, from), Offset(x, to), line)
            drawLine(mark, Offset(x - tick, from), Offset(x + tick, from), line)
            drawLine(mark, Offset(x - tick, to), Offset(x + tick, to), line)
            val said = measurer.measure("${((to - from) / density).roundToInt()}", caption)
            drawText(said, topLeft = Offset(x + tick * 2, (from + to - said.size.height) / 2))
        }
    }
    val title = stringResource(R.string.specimen_block)
    Box(modifier.fillMaxWidth().then(marked)) {
        Stack(Modifier.fillMaxWidth().gutters().padding(end = markRoom)) {
            played.forEachIndexed { i, part ->
                val at = Modifier.part(part).onPlaced {
                    tops[i] = it.positionInParent().y
                    feet[i] = tops[i] + it.size.height
                }
                when (part) {
                    Part.SECTION -> Label(title, at, role = TextRole.TITLE)
                    Part.TITLE -> Label(stringResource(R.string.format), at, tone = Tone.INK2)
                    Part.CONTROL -> Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), 0, at) {}
                    Part.GROUP -> Group(modifier = at) {
                        Label(stringResource(R.string.specimen_rows))
                        Label(stringResource(R.string.specimen_rows))
                    }
                    Part.ROW -> ValueRow(title, stringResource(R.string.specimen_stock_value), at) {}
                    Part.HEAD -> ValueRow(title, stringResource(R.string.specimen_stock_value), at) {}
                    Part.FOOT -> Button(stringResource(R.string.next), at.fillMaxWidth(), kind = ButtonKind.NEUTRAL) {}
                }
            }
        }
    }
}

/** A shape's corner, said small inside its top left, as `Corner.inner` gives it where it lies. */
@Composable
private fun Said(name: Int, corner: Dp, modifier: Modifier = Modifier) {
    Label("${stringResource(name)} · ${corner.value.roundToInt()}", modifier, role = TextRole.CAPTION, tone = Tone.INK2)
}

/**
 * The corners nested: a sheet, the well and the group it holds, a row in the group and a tile in the row, each shape
 * rounding at what `Corner.inner` derives from the one round it, none written.
 */
@Composable
fun NestPlate(modifier: Modifier = Modifier) {
    val sheet = DS.SheetStyle.radius
    Nest(sheet, DS.SheetStyle.nest, modifier.fillMaxWidth().veil(sheet)) {
        CompositionLocalProvider(LocalGround provides Ground.RAISED) { NestOnSheet(sheet) }
    }
}

/** What the nest plate's sheet holds, on the sheet's raised grey. */
@Composable
private fun NestOnSheet(sheet: Dp) {
    Stack(Modifier.fillMaxWidth()) {
        Said(R.string.specimen_sheet, sheet, Modifier.part(Part.TITLE))
        val well = DS.Corner.inner()
        Box(Modifier.fillMaxWidth().height(DS.Touch.target).hollow(well, floor = DS.Colour.hollow).padding(horizontal = DS.Space.m), contentAlignment = Alignment.CenterStart) {
            Said(R.string.specimen_well, well)
        }
        Group(modifier = Modifier.part(Part.GROUP)) {
            Said(R.string.specimen_group, DS.GroupStyle.radius, Modifier.part(Part.TITLE))
            val row = DS.Corner.inner()
            val inset = DS.Space.xs + DS.Space.xs
            Nest(row, inset, Modifier.fillMaxWidth().hollow(row, floor = DS.Colour.hollow)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val tile = DS.Corner.inner()
                    Surface(Modifier.width(DS.StripStyle.tile).height(DS.StripStyle.tile), ground = Ground.SKELETON, rounded = true)
                    Box(Modifier.padding(start = DS.Space.m)) {
                        Said(R.string.specimen_row, row)
                        Said(R.string.specimen_tile, tile, Modifier.padding(top = DS.Space.l))
                    }
                }
            }
        }
    }
}
