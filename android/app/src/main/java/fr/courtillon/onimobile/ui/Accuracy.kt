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
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.ColourProfile
import uniffi.oni_mobile_ffi.SpanMethod

/** A window width method's name: the film's proportions fitted to the longest channel, or each channel's own extreme. */
internal fun widthName(method: SpanMethod): Int = when (method) {
    SpanMethod.PRESET -> R.string.width_film
    SpanMethod.EXTREMES -> R.string.width_extremes
}

/** A colour profile's name: the stock's data sheet or the generic film's, the one measured on the roll, or the black alone. */
@Composable
internal fun profileName(profile: ColourProfile, sheet: Boolean): String = stringResource(
    when {
        profile == ColourProfile.MEASURED -> R.string.profile_measured
        profile == ColourProfile.PLAIN -> R.string.profile_plain
        sheet -> R.string.profile_sheet
        else -> R.string.profile_generic
    },
)

/**
 * The offer to measure a roll laid on the generic film, at the photo's foot once its base is answered: what measuring
 * brings, Dismiss for this roll, Begin opening Prepare's window.
 */
@Composable
internal fun BoxScope.Accuracy(m: RollModel) {
    val shown = m.accuracyOffered && !m.picking && m.basePoint == null
    val rise = with(LocalDensity.current) { AccuracyStyle.lift.roundToPx() }
    Rise(shown, Modifier.align(Alignment.BottomCenter), from = rise) { Card(m) }
}

@Composable
private fun Card(m: RollModel) {
    Column(
        Modifier
            .padding(start = AccuracyStyle.margin, end = AccuracyStyle.margin, bottom = AccuracyStyle.lift)
            .widthIn(max = AccuracyStyle.maxWidth)
            .fillMaxWidth()
            .veil(AccuracyStyle.radius, over = true, float = true)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(AccuracyStyle.padding),
    ) {
        Label(stringResource(if (m.loose) R.string.accuracy_title_alone else R.string.accuracy_title), role = TextRole.BODY, wrap = true)
        Spacer(Modifier.height(AccuracyStyle.noteGap))
        Label(stringResource(if (m.loose) R.string.accuracy_note_alone else R.string.accuracy_note), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
        Spacer(Modifier.height(AccuracyStyle.keysGap))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arranged.endKeys) {
            Button(stringResource(R.string.accuracy_dismiss), kind = ButtonKind.QUIET, size = ButtonSize.SMALL) { m.dismissAccuracy() }
            Button(stringResource(if (m.loose) R.string.accuracy_choose else R.string.accuracy_begin), kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL) { m.improveAccuracy() }
        }
    }
}
