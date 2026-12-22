package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ParentDataModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * What a child of a `Stack` is to the page: the air above and under it follows from it and its neighbour's. A SECTION
 * is a section's title, the head of a part of the page; a TITLE labels a control inside one; a HEAD is a folding
 * block's head row, its own height its air.
 */
enum class Part { SECTION, TITLE, CONTROL, ROW, GROUP, FOOT, HEAD }

/**
 * The air between two children of a `Stack`, by their parts: a title holds to what it names, sections, groups and
 * block heads stand apart, rows and controls keep a row's gap, and a control leaves a foot's air before the next title.
 */
fun between(above: Part, below: Part): Dp {
    return when {
        // A section stands 32 under whatever precedes it and holds 12 to what it heads.
        below == Part.SECTION -> DS.Rhythm.section
        above == Part.SECTION -> DS.Rhythm.sectionBelow
        // Closed heads and rows stack with no gap; an open block keeps 8 above and below it.
        above == Part.HEAD && below == Part.HEAD -> DS.Space.none
        above == Part.ROW && below == Part.ROW -> DS.Space.none
        above == Part.HEAD || below == Part.HEAD -> DS.Space.s
        above == Part.GROUP || below == Part.GROUP -> DS.Rhythm.section
        above == Part.TITLE -> DS.Rhythm.label
        below == Part.TITLE || below == Part.FOOT -> DS.Rhythm.content
        else -> DS.Rhythm.keys
    }
}

/** This child of a `Stack` is a `part`; with `fill`, it takes the height its siblings leave. Untold, a child is a row. */
fun Modifier.part(part: Part, fill: Boolean = false): Modifier = this then Played(part, fill)

/**
 * Children one under another, the air between each pair given by their parts (see `between`), so no call site writes
 * a gap. A child said to `fill` takes what height is left, shared with any other.
 */
@Composable
fun Stack(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier, StackPolicy)
}

/** The arrangements a row or a list of the screens may take, each named by what it spaces. */
object Arranged {
    val keys = Arrangement.spacedBy(DS.Rhythm.keys)
    /** Keys side by side at the middle of their room, on a second row where one does not hold them. */
    val keysCentred = Arrangement.spacedBy(DS.Rhythm.keys, Alignment.CenterHorizontally)
    val inline = Arrangement.spacedBy(DS.Rhythm.inline)
    val lines = Arrangement.spacedBy(DS.Rhythm.under)
    /** Lines held together in the middle of their room. */
    val linesCentred = Arrangement.spacedBy(DS.Rhythm.under, Alignment.CenterVertically)
    val covers = Arrangement.spacedBy(DS.HomeStyle.gap)
    /** The access card's parts, one under the other. */
    val steps = Arrangement.spacedBy(DS.AccessStyle.stepPad)
    /** Home's grid columns, the hero's lines, a card's lines under its print, the rolls' count beside their title. */
    val columns = Arrangement.spacedBy(DS.HomeStyle.columnGap)
    val heroLines = Arrangement.spacedBy(DS.HomeStyle.heroLines)
    val cardLines = Arrangement.spacedBy(DS.HomeStyle.cardLines)
    val count = Arrangement.spacedBy(DS.HomeStyle.countGap)
    /** A title to what it names, one under the other. */
    val titled = Arrangement.spacedBy(DS.Rhythm.sectionBelow)
    /** A roll's grid of photos, its tiles a hair apart. */
    val grid = Arrangement.spacedBy(DS.GridStyle.gap)
    /** The thin seams between a contact print's tiles. */
    val seams = Arrangement.spacedBy(DS.Stroke.emphasis)
    /** The menu's two half keys side by side. */
    val halves = Arrangement.spacedBy(DS.EditorStyle.menuInset)
    /** A section head over its control and the caption under it. */
    val headed = Arrangement.spacedBy(DS.Rhythm.label)
    /** A card's keys side by side at its end. */
    val endKeys = Arrangement.spacedBy(DS.Rhythm.keys, Alignment.End)
}

private data class Played(val part: Part, val fill: Boolean) : ModifierNodeElement<PlayedNode>() {
    override fun create() = PlayedNode(part, fill)
    override fun update(node: PlayedNode) {
        node.part = part
        node.fill = fill
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "part"
        properties["part"] = part
        properties["fill"] = fill
    }
}

private class PlayedNode(var part: Part, var fill: Boolean) : Modifier.Node(), ParentDataModifierNode {
    override fun Density.modifyParentData(parentData: Any?) = this@PlayedNode
}

private val IntrinsicMeasurable.played get() = parentData as? PlayedNode

private fun IntrinsicMeasurable.part() = played?.part ?: Part.ROW

private object StackPolicy : MeasurePolicy {
    /** The gap above each child, the first's none. */
    private fun Density.gaps(children: List<IntrinsicMeasurable>) = IntArray(children.size) { i ->
        if (i == 0) 0 else between(children[i - 1].part(), children[i].part()).roundToPx()
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gaps = gaps(measurables)
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placed = arrayOfNulls<Placeable>(measurables.size)
        var used = gaps.sum()
        measurables.forEachIndexed { i, child ->
            if (child.played?.fill == true) return@forEachIndexed
            val room = if (constraints.hasBoundedHeight) maxOf(0, constraints.maxHeight - used) else Constraints.Infinity
            placed[i] = child.measure(loose.copy(maxHeight = room)).also { used += it.height }
        }
        val fills = measurables.indices.filter { placed[it] == null }
        if (fills.isNotEmpty()) {
            val share = if (constraints.hasBoundedHeight) maxOf(0, constraints.maxHeight - used) / fills.size else -1
            for (i in fills) {
                val c = if (share >= 0) loose.copy(minHeight = share, maxHeight = share) else loose
                placed[i] = measurables[i].measure(c).also { used += it.height }
            }
        }
        val width = (placed.maxOfOrNull { it!!.width } ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = used.coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            var y = 0
            placed.forEachIndexed { i, p ->
                y += gaps[i]
                p!!.placeRelative(0, y)
                y += p.height
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        gaps(measurables).sum() + measurables.sumOf { it.minIntrinsicHeight(width) }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        gaps(measurables).sum() + measurables.sumOf { it.maxIntrinsicHeight(width) }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables.maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0
}
