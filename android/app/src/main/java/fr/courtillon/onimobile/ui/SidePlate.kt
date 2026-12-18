package fr.courtillon.onimobile.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import uniffi.oni_mobile_ffi.Control

/**
 * The open effect in front of the photo on its side (§3.2): its name on a plate 12 inside the photo's lower-left corner,
 * its value too while a finger holds the slider and a while after. Fills the photo's box, whose corner is the engine's
 * point `origin`, as Tags does; TalkBack hears the row.
 */
@Composable
internal fun SidePlate(
    m: RollModel, logic: ToolsLogic, state: ToolsState, sheeted: Boolean, modifier: Modifier = Modifier,
    origin: () -> Offset = { Offset.Zero },
) {
    val e = logic.over
    val opacity = fade(m.zoom?.fitted != false && m.notice == null && !m.picking && !sheeted)
    // Avant and the split judge the before whole: the plate leaves at once.
    if (e == null || m.comparing || m.splitAt != null) return
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(state.heldUntil) {
        val wait = state.heldUntil - SystemClock.uptimeMillis()
        if (wait > 0) {
            late = true
            delay(wait)
        }
        late = false
    }
    val slider = ((e as? Effect.Live)?.control as? Control.Slider)?.takeIf { it.why() == null && e.key == logic.open?.key }
    val valued = slider != null && (state.sliding || late)
    val idle = (e as? Effect.Live)?.control?.why() != null || e is Effect.IdleBlock
    val name = when (e) {
        is Effect.Live -> e.control.label()
        is Effect.KeysOf -> e.slider.label
        is Effect.IdleBlock -> e.block.name
        Effect.Base -> stringResource(R.string.base_tile)
        is Effect.Geometry -> geometryName(e.mirror)
    }
    val density = LocalDensity.current
    var wide by remember { mutableStateOf<Dp?>(null) }
    // The plate's width follows on CHROME from its first measure; the words are laid at once.
    val drawn = key(wide == null) { animateChrome(wide ?: DS.Space.none) }
    Layout(
        {
            Row(
                Modifier
                    .onSizeChanged { wide = with(density) { it.width.toDp() } }
                    .drawBehind {
                        val w = drawn.value.toPx().coerceAtMost(size.width).takeIf { wide != null } ?: size.width
                        drawRoundRect(ToolsStyle.plateFill, size = Size(w, size.height), cornerRadius = CornerRadius(size.height / 2))
                    }
                    .heightIn(min = ToolsStyle.plateHeight)
                    .padding(horizontal = ToolsStyle.platePad, vertical = ToolsStyle.plateLift),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (idle) {
                    Icon(Icons.lock, Modifier.size(ToolsStyle.lock), DS.Colour.ink2)
                    Spacer(Modifier.width(DS.Space.s))
                }
                Label(name, role = TextRole.BODY, tone = if (idle) Tone.INK2 else Tone.INK, emphasis = true, lines = 2)
                if (valued && slider != null) {
                    val r = slider.readout
                    Spacer(Modifier.width(ToolsStyle.plateGap))
                    r.lean?.let {
                        Label(it, tone = Tone.INK2)
                        Spacer(Modifier.width(DS.Space.xs))
                    }
                    Figure(r.text(), r.widest + (if (r.spaced) "\u202F" else "") + r.unit)
                }
            }
        },
        modifier.fillMaxSize().clearAndSetSemantics {}.graphicsLayer { alpha = opacity.value },
    ) { (plate), c ->
        val inset = ToolsStyle.plateInset.roundToPx()
        // Until the engine tells where the photo lies, it stands whole in the stage, as its picture does.
        val seen = m.displayed?.let { seen(it).translate(-origin()) }
            ?: m.picture?.let { wholeIn(Size(c.maxWidth.toFloat(), c.maxHeight.toFloat()), it.width, it.height) }
        val left = (seen?.left ?: 0f).toInt().coerceAtLeast(0)
        val bottom = (seen?.bottom ?: c.maxHeight.toFloat()).toInt().coerceAtMost(c.maxHeight)
        val room = ((seen?.width ?: c.maxWidth.toFloat()).toInt() - inset * 2).coerceAtLeast(0)
        val p = plate.measure(Constraints(maxWidth = room, maxHeight = c.maxHeight))
        layout(c.maxWidth, c.maxHeight) { p.place(left + inset, bottom - inset - p.height) }
    }
}
