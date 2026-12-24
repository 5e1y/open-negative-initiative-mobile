package fr.courtillon.onimobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.RollModel

/**
 * The other photos of a single photo's pile to read with it: those that can be read with it ticked at a tap, the
 * rest left grey; Read hands them to the engine with the open one.
 */
@Composable
internal fun GatherSheet(m: RollModel) {
    val names = m.roll?.photos.orEmpty()
    val open = m.photo?.index?.toInt()
    val others = names.indices.filter { it != open }
    Sheet(m.gathering, stringResource(R.string.gather_title), { m.gathering = false }) {
        if (others.none { m.gatherable.getOrNull(it) == true }) Label(
            stringResource(R.string.gather_none),
            Modifier.padding(horizontal = DS.SheetStyle.gutter, vertical = DS.SheetStyle.wordPad),
            tone = Tone.INK2, wrap = true,
        )
        for (i in others) GatherRow(names[i], i in m.gathered, m.gatherable.getOrNull(i) == true) { m.gather(i) }
        Row(Modifier.fillMaxWidth().padding(horizontal = DS.SheetStyle.gutter, vertical = DS.SheetStyle.wordPad), horizontalArrangement = Arrangement.End) {
            Button(stringResource(R.string.gather_read), kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL, enabled = m.gathered.isNotEmpty()) { m.readTogether() }
        }
    }
}

/** A photo's row: its name whole, a check once picked, grey and dead when it cannot be read with the open one. */
@Composable
private fun GatherRow(name: String, picked: Boolean, able: Boolean, tap: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(DS.SheetStyle.row).padding(horizontal = DS.SheetStyle.rowInset)) {
        Row(
            Modifier.fillMaxSize()
                .background(if (picked) DS.Colour.control else Color.Transparent, RoundedCornerShape(DS.Corner.inner(DS.Corner.sheet, DS.SheetStyle.rowInset)))
                .clickable(enabled = able, onClick = tap)
                .padding(horizontal = DS.SheetStyle.gutter - DS.SheetStyle.rowInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(name, Modifier.weight(1f), role = TextRole.BODY, tone = if (picked) Tone.INK else Tone.INK2, emphasis = picked)
            if (picked) Icon(Icons.check, Modifier.size(DS.SheetStyle.check), DS.Colour.ink)
        }
    }
}
