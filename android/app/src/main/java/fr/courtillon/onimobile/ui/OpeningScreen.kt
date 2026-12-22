package fr.courtillon.onimobile.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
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
import androidx.compose.ui.semantics.contentDescription
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Pocket
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.breathing
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.roll.RollModel
import java.io.File
import kotlinx.coroutines.delay

/**
 * A roll still to prepare, opened cold: the bare ground, then, past its grace, the roll's own pocket breathing with its
 * negatives, its name and what is read under it, until Prepare's first step comes in.
 */
@Composable
internal fun OpeningScreen(m: RollModel, said: Boolean = false) {
    var late by remember { mutableStateOf(said) }
    LaunchedEffect(Unit) {
        delay(DS.Motion.waitMs)
        late = true
    }
    val shown = fade(late)
    val path = m.folder
    val name = m.roll?.name?.takeIf { it.isNotBlank() } ?: path?.let { File(it).name }.orEmpty()
    val facts = pileFacts(m, path)
    // The roll's own negatives once their previews are kept, else blank prints.
    val prints = path?.let { pileShown(m, it, cover(m, it), facts).prints } ?: List(PileStyle.unread) { PilePrint.Blank }
    val reading = stringResource(R.string.prep_reading)
    val s = DS.HomeStyle
    val breath = breathing(late)
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.padding(horizontal = gutter()), contentAlignment = Alignment.Center) {
        val side = if (maxHeight < s.shortBelow) s.emptyPocketShort else s.emptyPocket
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val pocket = path?.let { rollPocket(m, it, side) }
            Pocket(
                prints, pocket?.name.orEmpty(), pocket?.count, pocket?.sticker, Modifier.width(side).clearAndSetSemantics {},
                look = pocket?.look ?: PocketLook.PLAIN, film = pocket?.film, open = { breath.value },
            )
            Spacer(Modifier.height(s.stillGap))
            Column(Modifier.widthIn(max = s.emptyWords).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arranged.lines) {
                Label(reading, Modifier.semantics { contentDescription = "$name, $reading" }, role = TextRole.CAPTION, tone = Tone.INK2, centred = true, wrap = true)
            }
        }
    }
}
