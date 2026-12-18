package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.TrinilPaths
import fr.courtillon.onimobile.ds.trinilAt
import fr.courtillon.onimobile.roll.RollModel

/** The editor's turns, so Pivoter and Miroir in the zone move the photo as the editor's turn does. */
internal val LocalTurning = staticCompositionLocalOf<Turning?> { null }

/** Pivoter's or Miroir's name, as the row and the zone say it. */
@Composable
internal fun geometryName(mirror: Boolean): String = stringResource(if (mirror) R.string.mirror else R.string.menu_rotate)

/** The zone of Pivoter (two keys, a quarter left and right) or Miroir (a switch on the photo's mirror), centred. */
@Composable
internal fun GeometryZone(m: RollModel, mirror: Boolean) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.Space.m), verticalAlignment = Alignment.CenterVertically) {
            GeometryRow(m, mirror)
        }
    }
}

/** Pivoter's two keys or Miroir's switch, laid in `RowScope`'s width; each action one undo step. */
@Composable
internal fun RowScope.GeometryRow(m: RollModel, mirror: Boolean) {
    val turning = LocalTurning.current
    val live = m.unmeasured == null && m.live && m.photo != null
    if (mirror) {
        val on = m.photo?.mirrored == true
        val name = stringResource(R.string.mirror)
        val word = stringResource(if (on) R.string.switch_on else R.string.switch_off)
        Switch(word, on, Modifier.weight(1f).semantics { contentDescription = name }, enabled = live) { if (it != on) turning?.mirror() }
        return
    }
    val glyph = DS.Touch.glyph
    Button(stringResource(R.string.rotate_left), Modifier.weight(1f), icon = trinilAt(TrinilPaths.ARROW_ROTATE_CCW, glyph), enabled = live, wide = true) { turning?.rotateLeft() }
    Button(stringResource(R.string.rotate_right), Modifier.weight(1f), icon = trinilAt(TrinilPaths.ARROW_ROTATE_CW, glyph), enabled = live, wide = true) { turning?.rotate() }
}
