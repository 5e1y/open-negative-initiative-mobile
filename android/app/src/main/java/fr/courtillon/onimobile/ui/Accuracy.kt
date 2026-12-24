package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.AccuracyStyle
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Rise
import fr.courtillon.onimobile.ds.StepCapsule
import fr.courtillon.onimobile.ds.saidLast
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.RollModel

/**
 * The offer to measure a roll never measured, or to read a single photo with others of its roll, at the photo's foot
 * once its base is answered and a hand has `opened` its Conversion: what it brings, Dismiss, and the key that measures the
 * roll or opens the choice of photos. A roll being measured says there how many are read, in the card's stead.
 */
@Composable
internal fun BoxScope.Accuracy(m: RollModel, opened: Boolean) {
    val shown = opened && m.accuracyOffered && !m.picking && m.basePoint == null && !m.windowShown && !m.dusting.up
    val rise = with(LocalDensity.current) { AccuracyStyle.lift.roundToPx() }
    Rise(shown && !m.measuringRoll, Modifier.align(Alignment.BottomCenter), from = rise) { Card(m) }
    Rise(m.measuringRoll, Modifier.align(Alignment.BottomCenter), from = rise) { StepCapsule(saidLast(said(m).takeIf { m.measuringRoll }), Modifier.padding(bottom = AccuracyStyle.lift), clear = false) }
}

@Composable
private fun Card(m: RollModel) {
    Column(
        Modifier
            .padding(start = AccuracyStyle.margin, end = AccuracyStyle.margin, bottom = AccuracyStyle.lift)
            .widthIn(max = AccuracyStyle.maxWidth)
            .fillMaxWidth()
            .veil(AccuracyStyle.radius)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(AccuracyStyle.padding),
    ) {
        Label(stringResource(if (m.loose) R.string.accuracy_title_alone else R.string.accuracy_title), role = TextRole.BODY, wrap = true)
        Spacer(Modifier.height(AccuracyStyle.noteGap))
        Label(stringResource(if (m.loose) R.string.accuracy_note_alone else R.string.accuracy_note), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
        Spacer(Modifier.height(AccuracyStyle.keysGap))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arranged.endKeys) {
            Button(stringResource(R.string.accuracy_dismiss), kind = ButtonKind.QUIET, size = ButtonSize.SMALL) { m.dismissAccuracy() }
            val begin = stringResource(if (m.loose) R.string.accuracy_choose else R.string.accuracy_begin)
            Button(begin, kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL) { m.improveAccuracy() }
        }
    }
}
