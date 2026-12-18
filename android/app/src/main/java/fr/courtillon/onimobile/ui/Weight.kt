package fr.courtillon.onimobile.ui

import android.text.format.Formatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Odometer
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.WeightStyle
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.RollModel

private const val NARROW = '\u202F'
private const val NO_BREAK = '\u00A0'

/** `bytes` to two significant figures, as far as an estimate is known. */
fun significant(bytes: Long): Long {
    var unit = 1L
    while (bytes / unit >= 100) unit *= 10
    return (bytes + unit / 2) / unit * unit
}

/** A size as `format`, the system's, writes it, its unit after a narrow no-break space in every language. */
fun sizeText(bytes: Long, format: (Long) -> String): String = format(bytes).replace(' ', NARROW).replace(NO_BREAK, NARROW)

/** An export's weight as it is said: about, since either format is an estimate until it is written. */
fun weightText(bytes: Long, format: (Long) -> String): String = "≈$NO_BREAK${sizeText(significant(bytes), format)}"

/** What a format is for, then what it will weigh once that is known. */
fun weightLine(purpose: String, weight: String?): String = if (weight == null) purpose else "$purpose · $weight"

/** Whether an export of `bytes` does not fit in `free`, a tenth of the room kept; an unknown weight or room fits. */
fun lacksRoom(bytes: Long?, free: Long?): Boolean = bytes != null && free != null && bytes * 10 > free * WeightStyle.roomTenths

/** What the photo, or the whole `roll`, would weigh in the format chosen; none until the engine has weighed it. */
internal fun RollModel.weight(roll: Boolean, jpeg: Boolean): Long? =
    weights[roll]?.let { if (jpeg) it.jpeg else it.tiff }?.toLong()?.takeIf { it > 0 }

/**
 * Under the format: what it is for and about what the export will weigh, the figure fading in as the engine gives it
 * and rolling as the choice changes; in the ink, the weight against the room left, when the phone lacks it.
 */
@Composable
internal fun WeightLine(m: RollModel, roll: Boolean, jpeg: Boolean) {
    val context = LocalContext.current
    val format = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }
    val bytes = m.weight(roll, jpeg)
    val free = m.free
    val purpose = stringResource(if (jpeg) R.string.export_purpose_jpeg else R.string.export_purpose_tiff)
    val weight = bytes?.let { weightText(it, format) }
    // Words keep their own spaces: the odometer sets its figures tabular itself, tnum would widen every space here.
    val style = textStyle(TextRole.LABEL, Tone.SECONDARY)
    val handover = tween<Float>(WeightStyle.handoverMs, easing = LinearOutSlowInEasing)
    AnimatedContent(lacksRoom(bytes, free), transitionSpec = { fadeIn(handover) togetherWith fadeOut(handover) }, label = "room") { none ->
        if (none && bytes != null && free != null) {
            val words = stringResource(R.string.export_no_room, sizeText(significant(bytes), format), sizeText(free, format))
            return@AnimatedContent BasicText(words, style = style.copy(color = DS.Ink.primary))
        }
        Row(Modifier.clearAndSetSemantics { contentDescription = weightLine(purpose, weight) }, verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(purpose, transitionSpec = { fadeIn(handover) togetherWith fadeOut(handover) }, label = "purpose") {
                BasicText(it, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AnimatedVisibility(weight != null, enter = fadeIn(tween(DS.Motion.fadeInMs)), exit = fadeOut(tween(DS.Motion.fadeOutMs))) {
                Row {
                    // No-break spaces round the dot: a plain one at a text's end would be laid with no width.
                    BasicText("$NO_BREAK·$NO_BREAK", style = style, maxLines = 1)
                    Odometer(weight.orEmpty(), style)
                }
            }
        }
    }
}
