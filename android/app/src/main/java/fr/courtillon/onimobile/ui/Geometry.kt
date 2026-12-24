package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.roll.RollModel

/** The editor's turns, so Pivoter and Miroir in the zone move the photo as the editor's turn does. */
internal val LocalTurning = staticCompositionLocalOf<Turning?> { null }

/** Pivoter's or Miroir's name, as the row and the zone say it. */
@Composable
internal fun geometryName(mirror: Boolean): String = stringResource(if (mirror) R.string.mirror else R.string.menu_rotate)

/** Miroir's switch, laid in `RowScope`'s width, one undo step; Pivoter's quarter turn stands beside its face (`BesideKey`). */
@Composable
internal fun RowScope.GeometryRow(m: RollModel, mirror: Boolean) {
    val turning = LocalTurning.current
    val live = m.unmeasured == null && m.live && m.photo != null
    if (mirror) {
        val on = m.photo?.mirrored == true
        val name = stringResource(R.string.mirror)
        val word = stringResource(if (on) R.string.switch_on else R.string.switch_off)
        Switch(word, on, Modifier.weight(1f).semantics { contentDescription = name }, enabled = live) { if (it != on) turning?.mirror() }
    }
}
