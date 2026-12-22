package fr.courtillon.onimobile.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.pileDepth
import kotlinx.coroutines.delay

/**
 * A roll still to prepare, opened cold: the bare ground, then, past its grace, the roll's pile of negatives under its
 * grey can, its name, what is read, and the bar of a wait with no count, until Prepare's first step comes in.
 */
@Composable
internal fun OpeningScreen(m: RollModel, said: Boolean = false) {
    var late by remember { mutableStateOf(said) }
    LaunchedEffect(Unit) {
        delay(DS.Motion.waitMs)
        late = true
    }
    val shown = fade(late)
    val name = m.roll?.name.orEmpty()
    val count = m.roll?.photos?.size ?: 0
    // The roll's own negatives once their previews are kept, else blank prints, under its film's grey can.
    val path = m.folder
    val facts = pileFacts(m, path)
    val tiles = path?.let { cover(m, it) }.orEmpty()
    val prints = if (tiles.isNotEmpty()) tiles.take(4).map { PilePrint.Photo(it, true) } else List(if (count > 0) pileDepth(count) else PileStyle.unread) { PilePrint.Blank }
    val s = DS.HomeStyle
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.padding(horizontal = gutter()), contentAlignment = Alignment.Center) {
        val side = if (maxHeight < s.shortBelow) s.emptyObjectShort else s.emptyObject
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(side).clearAndSetSemantics {}) { RollPile(prints, path.hashCode(), facts?.stock, facts?.film, developed = false) }
            Spacer(Modifier.height(s.stillGap))
            Column(Modifier.widthIn(max = s.emptyWords).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arranged.lines) {
                Label(name, role = TextRole.TITLE, centred = true, wrap = true)
                Label(stringResource(R.string.prep_reading), role = TextRole.CAPTION, tone = Tone.INK2, centred = true, wrap = true)
            }
            Spacer(Modifier.height(s.stillGap))
            Progress(null, Modifier.width(side))
        }
    }
}
