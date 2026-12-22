package fr.courtillon.onimobile.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import kotlin.math.roundToInt
import uniffi.oni_mobile_ffi.Wait
import uniffi.oni_mobile_ffi.Waited

/** A wait's name on Home. */
internal fun named(wait: Wait): Int = when (wait) {
    Wait.OPEN -> R.string.times_open
    Wait.EDIT -> R.string.times_edit
    Wait.TILE -> R.string.times_tile
    Wait.AHEAD -> R.string.times_ahead
    Wait.FILE -> R.string.times_file
}

/**
 * How long this phone truly made the person wait since the app started, under the update key for the time of
 * development: the only place a speed is read, no container rendering as a phone does. Nothing before a photo opened.
 */
@Composable
fun Times(read: suspend () -> List<Waited>) {
    val waits by produceState(emptyList<Waited>()) { value = read() }
    Column(verticalArrangement = Arrangement.spacedBy(DS.Space.xs), horizontalAlignment = Alignment.End) {
        waits.forEach { w ->
            Label(
                stringResource(R.string.times_line, stringResource(named(w.wait)), w.median.roundToInt(), w.worst.roundToInt()),
                role = TextRole.CAPTION, tone = Tone.INK2, figures = true,
            )
        }
    }
}
