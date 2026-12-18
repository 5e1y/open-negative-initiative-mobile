package fr.courtillon.onimobile.ds

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The bar's measures along its length: key `box`, end margins, air after Back (`spare`: the crumb's slot, or a rail's
 * first gap), between groups and before Export, Export's box and whether it shows its word.
 */
data class Chrome(
    val box: Dp,
    val start: Dp,
    val end: Dp,
    val spare: Dp,
    val gap: Dp,
    val exportGap: Dp,
    val exportBox: Dp,
    val worded: Boolean,
)

/**
 * `keys` in `groups` (Back alone first), then Export, along `length`: Back's ink `edgeStart` in, Export's face `edgeEnd`
 * in; short of room it gives up air, then Export's `word` (its width), then 4 dp a key, never a key.
 */
fun chrome(length: Dp, edgeStart: Dp, edgeEnd: Dp, word: Dp?, vertical: Boolean = false, keys: Int = 6, groups: Int = 4): Chrome {
    val s = DS.BarStyle
    val box = if (length < s.narrow) s.tight else s.key
    val ink = if (vertical) s.backInkTall else s.backInk
    val gaps = if (vertical) groups else groups - 1
    // With the air at its least, what is still short comes off the ends' margins: a rail's top first, its foot
    // kept off the system's gestures; a bar's two ends alike, so they stay mirrored while both can give.
    val first = (edgeStart - (box - ink) / 2).coerceAtLeast(0.dp)
    val last = (edgeEnd - (box - s.export) / 2).coerceAtLeast(0.dp)
    val short = (first + last + box * (keys + 1) + s.gapLeast * gaps + s.exportAir - length).coerceAtLeast(0.dp)
    val fromStart = (if (vertical) short else short / 2).coerceAtMost(first)
    val start = first - fromStart
    val end = (last - (short - fromStart)).coerceAtLeast(0.dp)
    val fixed = start + end + box * (keys + 1)
    if (vertical) {
        // Back's gap, the groups' and Export's alike, Export's a little more: the groups spread evenly down the rail.
        val gap = ((length - fixed - s.exportAir) / gaps).coerceAtLeast(s.gapLeast)
        return Chrome(box, start, end, gap, gap, gap + s.exportAir, box, false)
    }
    val free = length - fixed - s.exportAir
    val gap = (free / gaps).coerceIn(s.gapLeast, s.gap)
    val room = free - gap * gaps
    val worded = word != null && room >= word + s.wordAir
    // Worded, Export's face becomes a pill as tall, its box keeping the same margin round it.
    val exportBox = if (worded) pill(word!!) + (box - s.export) else box
    val spare = (room - (exportBox - box)).coerceAtLeast(0.dp)
    return Chrome(box, start, end, spare, gap, gap + s.exportAir, exportBox, worded)
}

/** Export's pill holding its glyph and `word`. */
fun pill(word: Dp): Dp = DS.BarStyle.let { it.wordPad * 2 + it.wordGlyph + it.wordGap + word }

/**
 * The editor's bar along `orientation`, laid by `chrome`: `groups` of keys, Back the first alone, then Export, given
 * whether it shows `word`. Placed relative to the layout's direction, so a right-to-left bar runs from the right.
 */
@Composable
fun ChromeKeys(
    orientation: Orientation,
    groups: List<List<@Composable () -> Unit>>,
    export: @Composable (worded: Boolean) -> Unit,
    word: String,
    edgeStart: Dp,
    edgeEnd: Dp,
    modifier: Modifier = Modifier,
) {
    val vertical = orientation == Orientation.Vertical
    val measurer = rememberTextMeasurer()
    // Measured as the pill draws it, in the key's own role.
    val legend = textStyle(TextRole.LABEL)
    val keys = groups.flatten()
    SubcomposeLayout(modifier) { constraints ->
        val length = (if (vertical) constraints.maxHeight else constraints.maxWidth).toDp()
        val wordWidth = if (vertical) null else measurer.measure(word, legend).size.width.toDp()
        val c = chrome(length, edgeStart, edgeEnd, wordWidth, vertical, keys.size, groups.size)
        val box = c.box.roundToPx()
        // A tight box still takes a 48 target: each key is measured that large and centred on its box, so its target
        // overlaps the air beside it and nothing drawn moves.
        val hit = maxOf(box, DS.Touch.target.roundToPx())
        val over = (hit - box) / 2
        val placed = keys.mapIndexed { i, key -> subcompose(i) { key() }.first().measure(Constraints.fixed(hit, hit)) }
        val exportWidth = (if (vertical) box else c.exportBox.roundToPx()) + hit - box
        val face = subcompose("export") { export(c.worded) }.first().measure(Constraints.fixed(exportWidth, hit))
        val across = if (vertical) constraints.maxWidth else box
        layout(if (vertical) across else constraints.maxWidth, if (vertical) constraints.maxHeight else across) {
            var at = c.start
            fun lay(p: Placeable, along: Dp) {
                val x = at.roundToPx() - over
                if (vertical) p.placeRelative((across - p.width) / 2, x) else p.placeRelative(x, (across - p.height) / 2)
                at += along
            }
            var k = 0
            groups.forEachIndexed { g, group ->
                group.forEach { _ -> lay(placed[k++], c.box) }
                at += when (g) {
                    0 -> c.spare
                    groups.lastIndex -> c.exportGap
                    else -> c.gap
                }
            }
            lay(face, c.exportBox)
        }
    }
}
