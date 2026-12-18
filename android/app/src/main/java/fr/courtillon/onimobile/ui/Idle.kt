package fr.courtillon.onimobile.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Idle

/** Why the control stands idle on this photo, when the engine says; none for a live control or a row of keys. */
internal fun Control.why(): Idle? = when (this) {
    is Control.Slider -> idleReason.takeIf { idle }
    is Control.Choice -> idleReason.takeIf { idle }
    is Control.Switch -> idleReason.takeIf { idle }
    is Control.Keys -> null
}

/** Where a block's idle reasons are said: once under its title, or under each of the rows in `rows`. */
internal data class IdleNotes(val block: Idle?, val rows: Set<Int>)

/**
 * A block whose controls all stand idle for one same reason says it once under its title; otherwise each idle control
 * with a reason says its own under it.
 */
internal fun idleNotes(controls: List<Control>): IdleNotes {
    val whys = controls.map { it.why() }
    val first = whys.firstOrNull()
    if (first != null && whys.all { it == first }) return IdleNotes(first, emptySet())
    return IdleNotes(null, whys.indices.filter { whys[it] != null }.toSet())
}

/**
 * An idle control's reason under it, a caption in the secondary ink; where Prepare can change it, a quiet key opens
 * Prepare at that step, the panel coming back on control `back` once Prepare ends.
 */
@Composable
internal fun IdleNote(m: RollModel, idle: Idle, back: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Label(idle.said, Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
        idle.prepare?.let { step -> PrepareKey(enabled = !m.busy && !m.exporting) { m.startPrepare(at = step, back = back) } }
    }
}

/** `Prepare again ›`: a plain text key in the primary ink, never the accent, never a cap. */
@Composable
private fun PrepareKey(enabled: Boolean, clicked: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val veil by animateColorAsState(if (enabled && pressed) DS.Colour.pressed else Color.Transparent, tween(DS.Motion.quickMs.toInt()), label = "veil")
    Row(
        Modifier
            // Laid as one caption line beside the reason's first, its touch the key's whole height round it.
            .layout { content, c ->
                val p = content.measure(c)
                val line = DS.Type.captionLine.toPx().roundToInt()
                layout(p.width, line) { p.place(0, (line - p.height) / 2) }
            }
            .height(DS.PanelStyle.reasonKey)
            .clip(RoundedCornerShape(DS.Corner.tile))
            .background(veil)
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = clicked)
            .padding(horizontal = DS.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.Space.xxs),
    ) {
        Label(stringResource(R.string.prepare_again), role = TextRole.CAPTION, tone = if (enabled) Tone.PRIMARY else Tone.TERTIARY, emphasis = true)
        Icon(Icons.chevronRight, Modifier.size(DS.PanelStyle.reasonChevron), ink = if (enabled) DS.Ink.primary else DS.Ink.tertiary)
    }
}
