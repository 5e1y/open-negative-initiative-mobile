package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.ConversionsStyle
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.shownWorking
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel

/** Whether the open effect shows the laboratory's recipes in a row of the photo's own pictures. */
internal fun picturesRecipes(open: Effect?): Boolean = open == Effect.Lab

/**
 * The laboratory's recipes for a ruined negative (owner's call, 2026-12-24), letters that promise nothing, the open photo in
 * each as it would be drawn: a tap lays one at once, a tap on the one laid opens its amount by `dosed`.
 */
@Composable
internal fun LabRow(m: RollModel, shown: Boolean, tall: Dp, modifier: Modifier = Modifier, dosed: () -> Unit) {
    // Kept while the row leaves, on a photo that takes no recipe.
    var kept by remember { mutableStateOf(m.laboratory?.recipes) }
    m.laboratory?.recipes?.let { kept = it }
    val c = kept ?: return
    val haptics = LocalHaptics.current
    LaunchedEffect(shown, m.photo?.index, m.repictured) { if (shown) m.laboratory?.let { m.tried.read(it.recipes) } }
    val names = c.options.map { it.name }
    val dose = stringResource(R.string.lab_dose)
    val late = shownWorking(m.tried.drawing)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = ConversionsStyle.wide(maxWidth, tall, names.size)
        val lines = nameLines(names, wide)
        val chosen = c.options.indexOfFirst { it.key == c.chosen }
        SwatchRow(rememberLazyListState(), c.options, { it.key.orEmpty() }, chosen.takeIf { it >= 0 }, shown, wide, tall) { i, o, place, ringed ->
            // None is the photo's own conversion: it has no amount.
            val doses = i == chosen && o.key != null
            ConversionSwatch(m.tried.picture(c, o.key), names[i], i, names.size, i == chosen, wide, tall, lines, place, ringed, dose.takeIf { doses }, working = late && m.tried.draws(c, o.key)) {
                if (shown && (doses || i != chosen)) {
                    haptics.tick()
                    if (doses) dosed() else m.pick(c.id, o.key)
                }
            }
        }
    }
}
