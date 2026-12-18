package fr.courtillon.onimobile.ds

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R

/**
 * `ds::progress` with its line (direction §4.7): "verb · n sur N" Body Medium `ink` at the left, the time Body `ink2`
 * at the right, 8 above the bar; `fraction` null for work with no count. When both do not fit on one line, as at a
 * large font, the time goes under the words and neither is cut.
 */
@Composable
fun ProgressLine(words: String, fraction: Float?, modifier: Modifier = Modifier, time: String? = null) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.ProgressStyle.lineGap)) {
        Layout({
            Label(words, emphasis = true, wrap = true, figures = true)
            if (time != null) Label(time, tone = Tone.INK2, wrap = true, figures = true)
            // The words told politely as they change; the bar's fill is never read out.
        }, Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) { parts, c ->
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
fun EntryRow(value: String, edited: (String) -> Unit, less: () -> Unit, more: () -> Unit, modifier: Modifier = Modifier, applied: () -> Unit = {}, lean: String? = null, stacked: Boolean = false) {
    // The figure centred in its field, the lean it reads in (Froid) under it inside; − and + at equal gaps.
    val field = @Composable { m: Modifier ->
        TextField(
            value, "", m,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { applied() }),
            centred = true,
            caption = lean,
            edited = edited,
        )
    }
    // In a narrow sheet the field takes the whole width, − and + under it as one pair of keys sharing it.
    if (stacked) return Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        field(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.ButtonStyle.groupGap)) {
            Button("", Modifier.weight(1f), icon = Icons.minus, help = stringResource(R.string.entry_less), size = ButtonSize.SMALL, clicked = less)
            Button("", Modifier.weight(1f), icon = Icons.plus, help = stringResource(R.string.entry_more), size = ButtonSize.SMALL, clicked = more)
        }
    }
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button("", icon = Icons.minus, help = stringResource(R.string.entry_less), size = ButtonSize.SMALL, clicked = less)
        field(Modifier.weight(1f))
        Button("", icon = Icons.plus, help = stringResource(R.string.entry_more), size = ButtonSize.SMALL, clicked = more)
    }
}

/** Whether the entry's line stacks in a sheet `wide` across: the field under `FieldStyle.entryMin` beside − and +. */
fun entryStacks(wide: Dp): Boolean = wide - DS.SheetStyle.padding * 2 - (DS.Touch.target + DS.Space.s) * 2 < DS.FieldStyle.entryMin

/** The entry sheet: `name` as its title, the `EntryRow`, "Appliquer" at its foot (under the row in the side pane). */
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
    kind: SheetKind = SheetKind.FLOATING,
    lean: String? = null,
    stacked: Boolean = false,
) {
    // In the side pane Appliquer follows the line, not the pane's far foot.
    Sheet(
        name,
        modifier,
        kind = kind,
        closed = closed,
        pinned = !LocalSidePane.current,
        foot = { Button(stringResource(R.string.entry_apply), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT, clicked = applied) },
    ) { EntryRow(value, edited, less, more, applied = applied, lean = lean, stacked = stacked) }
}
