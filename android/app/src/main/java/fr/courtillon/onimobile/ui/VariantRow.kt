package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.ConversionsStyle
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.shownWorking
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.KINDS
import fr.courtillon.onimobile.roll.Variant
import fr.courtillon.onimobile.roll.Variants
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.kindName
import fr.courtillon.onimobile.roll.variants
import fr.courtillon.onimobile.roll.pictured
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Film

/** What `e` offers on the open photo, as variants; none for an effect turned otherwise. */
@Composable
private fun variantsOf(m: RollModel, e: Effect): Variants? = when {
    !e.pictured -> null
    e == Effect.Kind -> Variants(e.key, KINDS.map { Variant(it.name, stringResource(kindName(it))) }, m.kindLit?.name)
    e == Effect.Lab -> m.laboratory?.recipes?.let(::variants)
    e is Effect.Live -> variants(e.control as Control.Choice)
    else -> Variants(e.key, listOf(Variant("false", stringResource(R.string.mirror_none)), Variant("true", stringResource(R.string.mirror))), (m.photo?.mirrored == true).toString())
}

/**
 * The rows of variants (owner's call, 2026-12-25), one for each effect of `logic` chosen on the photo's own pictures: its type,
 * its paper, the vignette's shape, the laboratory's recipes, its mirror. The open one's stands in the control's place, `tall`
 * high; `dosed` opens a recipe's amount.
 */
@Composable
internal fun VariantRows(m: RollModel, logic: ToolsLogic, tall: Dp, modifier: Modifier = Modifier, dosed: () -> Unit) {
    // Each kept once met, so it leaves as it came on a photo that offers it no more.
    val met = remember { LinkedHashMap<String, Effect>() }
    for (e in logic.all) if (e.pictured) met[e.key] = e
    for (e in met.values) key(e.key) { VariantRow(m, e, logic.open?.key == e.key && logic.open.pictured, tall, modifier, dosed) }
}

/** The open photo under each variant `e` offers: a tap lays one at once, the row staying under the finger; on a recipe laid, a tap opens its amount. */
@Composable
private fun VariantRow(m: RollModel, e: Effect, shown: Boolean, tall: Dp, modifier: Modifier, dosed: () -> Unit) {
    val kept = remember { arrayOfNulls<Variants>(1) }
    val l = variantsOf(m, e)?.also { kept[0] = it } ?: kept[0] ?: return
    val haptics = LocalHaptics.current
    val turning = LocalTurning.current
    LaunchedEffect(shown, m.photo?.index, m.repictured, l.options) { if (shown) m.tried.read(l) }
    val names = l.options.map { it.name }
    val dose = stringResource(R.string.lab_dose)
    val late = shownWorking(m.tried.drawing)
    val cornered = m.edges(l.id)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val even = ConversionsStyle.wide(maxWidth, tall, names.size)
        val wide = if (even * names.size > maxWidth) nameWide(names, maxWidth, tall) else even
        val chosen = l.options.indexOfFirst { it.key == l.chosen }
        SwatchRow(rememberLazyListState(), l.options, { it.key.orEmpty() }, chosen.takeIf { it >= 0 }, shown, wide, tall) { i, o, place, ringed ->
            // None is the photo's own conversion: it has no amount.
            val doses = e == Effect.Lab && i == chosen && o.key != null
            ConversionSwatch(m.tried.picture(l.id, o.key), o.name, i, names.size, i == chosen, wide, tall, place, ringed, dose.takeIf { doses }, working = late && m.tried.draws(l.id, o.key), cornered = cornered) {
                if (!shown || i == chosen && !doses) return@ConversionSwatch
                when {
                    doses -> dosed()
                    e == Effect.Kind -> m.chooseLooseFilm(Film.valueOf(o.key.orEmpty()))
                    e == Effect.Mirror -> if (m.live && m.unmeasured == null) turning?.mirror() else return@ConversionSwatch
                    else -> m.pick(l.id, o.key)
                }
                haptics.tick()
            }
        }
    }
}
