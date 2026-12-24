package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.StepSaid
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.Act

private fun actName(act: Act): Int = when (act) {
    Act.READING -> R.string.step_reading
    Act.BLACK -> R.string.step_black
    Act.MEASURING -> R.string.step_measuring
    Act.CONVERTING -> R.string.step_converting
    Act.WRITING -> R.string.step_writing
}

/** `act` as a wait says it: over `total` photos, the one in hand counted from `done`; with one or none, its name alone. */
@Composable
internal fun said(act: Act, done: Int = 0, total: Int = 0, share: Float? = if (total > 1) done.toFloat() / total else null): StepSaid =
    StepSaid(stringResource(actName(act)), if (total > 1) stringResource(R.string.step_count, (done + 1).coerceAtMost(total), total) else null, share)

/** What the wait under way does, as the engine says it; none for work with no name. */
@Composable
internal fun said(m: RollModel): StepSaid? = m.underWay?.let { act ->
    val counted = m.doing?.takeIf { it.act == act }
    said(act, counted?.done?.toInt() ?: 0, counted?.total?.toInt() ?: 0)
}
