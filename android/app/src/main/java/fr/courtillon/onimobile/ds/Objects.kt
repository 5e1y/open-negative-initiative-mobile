package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import kotlin.math.roundToInt

/**
 * `ds::progress` with its line (direction §4.7): "verb · n sur N" Body Medium `ink` at the left, the time Body `ink2`
 * at the right, 8 above the bar; `fraction` null for work with no count. When both do not fit on one line, as at a
 * large font, the time goes under the words and neither is cut.
 */
@Composable
fun ProgressLine(words: String, fraction: Float?, modifier: Modifier = Modifier, time: String? = null) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.ProgressStyle.lineGap)) {
        Layout({
            Label(words, emphasis = true, wrap = true)
            if (time != null) Label(time, tone = Tone.INK2, wrap = true)
        }, Modifier.fillMaxWidth()) { parts, c ->
            val gap = DS.Space.s.roundToPx()
            val loose = c.copy(minWidth = 0, minHeight = 0)
            val said = parts.getOrNull(1)
            val beside = said != null && parts[0].maxIntrinsicWidth(c.maxHeight) + gap + said.maxIntrinsicWidth(c.maxHeight) <= c.maxWidth
            val first = parts[0].measure(loose)
            val second = said?.measure(loose)
            val tall = if (second == null) first.height else if (beside) maxOf(first.height, second.height) else first.height + second.height
            layout(c.maxWidth, tall) {
                first.placeRelative(0, 0)
                if (second != null) {
                    if (beside) second.placeRelative(c.maxWidth - second.width, 0) else second.placeRelative(0, first.height)
                }
            }
        }
        Progress(fraction)
    }
}

/**
 * The entry sheet's row (direction §4.9 c): a − key, the value as typed, a + key, each key one engine step; the sheet
 * round it names the parameter and holds "Appliquer" at its foot.
 */
@Composable
fun EntryRow(value: String, edited: (String) -> Unit, less: () -> Unit, more: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button("", icon = Icons.minus, help = stringResource(R.string.entry_less), size = ButtonSize.SMALL, clicked = less)
        TextField(value, "", Modifier.weight(1f), edited = edited)
        Button("", icon = Icons.plus, help = stringResource(R.string.entry_more), size = ButtonSize.SMALL, clicked = more)
    }
}

/** The entry sheet: `name` as its title, the `EntryRow`, "Appliquer" pinned at its foot. */
@Composable
fun EntrySheet(
    name: String,
    value: String,
    edited: (String) -> Unit,
    less: () -> Unit,
    more: () -> Unit,
    applied: () -> Unit,
    closed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Sheet(
        name,
        modifier,
        kind = SheetKind.FLOATING,
        closed = closed,
        pinned = true,
        foot = { Button(stringResource(R.string.entry_apply), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT, clicked = applied) },
    ) { EntryRow(value, edited, less, more) }
}

/**
 * `ds::roll_object` (direction §4.11): a square sleeve in `control`, `prints` fanned out of its top (null, a roll not
 * prepared: blank `chosen` cards), its front face white 8 % over their blur with the lit hairline; under it the `name`
 * and a count pill, `count` photos or "À préparer". `missing`, the whole at 0.4 with `why` under it.
 */
@Composable
fun RollObject(
    name: String,
    count: Int,
    prints: List<ImageBitmap>?,
    modifier: Modifier = Modifier,
    missing: Boolean = false,
    why: String? = null,
) {
    val s = DS.RollObjectStyle
    val pill = if (prints == null) stringResource(R.string.roll_prepare) else pluralStringResource(R.plurals.photos, count, count)
    Column(
        modifier.alpha(if (missing) s.missing else 1f).semantics(mergeDescendants = true) { contentDescription = "$name, $pill" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(s.gap),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val side = maxWidth
            val shape = RoundedCornerShape(s.radius)
            val frontTop = side * (1f - s.front)
            Box(Modifier.fillMaxSize().clip(shape).background(s.body)) {
                Fan(prints, side)
                // The front face: the prints' blur seen through white 8 %, its top edge lit.
                Box(Modifier.fillMaxWidth().height(side * s.front).align(Alignment.BottomCenter).clip(RoundedCornerShape(bottomStart = s.radius, bottomEnd = s.radius))) {
                    Box(Modifier.size(side).shiftedUp(frontTop).blur(s.frontBlur)) { Fan(prints, side) }
                    Box(
                        Modifier.fillMaxSize().background(s.frontFill).drawBehind {
                            drawLine(DS.Colour.lit, Offset(0f, 0f), Offset(size.width, 0f), DS.Stroke.hairline.toPx())
                        },
                    )
                }
            }
        }
        Label(name, emphasis = true, centred = true)
        CountPill(pill)
        if (missing && why != null) Label(why, role = TextRole.CAPTION, tone = Tone.INK2, centred = true, wrap = true)
    }
}

/** Laid as its parent's size and drawn `by` higher, so a copy lines up with what lies above its clip. */
private fun Modifier.shiftedUp(by: Dp): Modifier = layout { measurable, constraints ->
    val placed = measurable.measure(Constraints.fixed(constraints.maxWidth, constraints.maxWidth))
    layout(placed.width, placed.height) { placed.place(0, -by.toPx().roundToInt()) }
}

/** Two or three prints fanned from the sleeve's top, or blank cards for a roll not prepared. */
@Composable
private fun Fan(prints: List<ImageBitmap>?, side: Dp) {
    val s = DS.RollObjectStyle
    val shown = prints?.take(s.fan.size) ?: List(2) { null }
    val wide = side * s.printWide
    val tall = wide * 2 / 3
    val top = side * (1f - s.front) - side * s.printTall
    val shape = RoundedCornerShape(s.printRadius)
    val spread = (side - wide) / 2
    shown.forEachIndexed { i, print ->
        val angle = s.fan[if (shown.size == 2) i * 2 else i]
        val along = if (shown.size == 1) 0f else i / (shown.size - 1f) * 2 - 1
        Box(
            Modifier
                .offset(x = (side - wide) / 2 + spread * along * s.spread, y = top)
                .width(wide)
                .height(tall)
                .rotate(angle)
                .shadow(s.printBlur, shape, ambientColor = s.printShadow, spotColor = s.printShadow)
                .clip(shape)
                .background(if (print == null) DS.Colour.chosen else s.printEdge)
                .border(s.printBorder, if (print == null) DS.Colour.chosen else s.printEdge, shape),
        ) {
            if (print != null) Image(print, null, Modifier.fillMaxSize().padding(s.printBorder).clip(RoundedCornerShape(s.printRadius - s.printBorder)), contentScale = ContentScale.Crop)
        }
    }
}
