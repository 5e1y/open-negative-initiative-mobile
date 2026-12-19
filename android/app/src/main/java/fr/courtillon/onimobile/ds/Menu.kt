package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.max

/** Above its anchor and flush with its end, `gap` away; under it when the screen leaves no room above; never past `edge`. */
private class Above(private val gap: Int, private val edge: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.right - popupContentSize.width else anchorBounds.left
        val above = anchorBounds.top - gap - popupContentSize.height
        val y = if (above >= edge) above else anchorBounds.bottom + gap
        return IntOffset(x.coerceIn(edge, max(edge, windowSize.width - popupContentSize.width - edge)), y)
    }
}

/**
 * `ds::menu_card` (direction §4.13) risen above the box it is called in, a key's: its `MenuRow`s on a `surface` card,
 * corner 20, the lit hairline and the float shadow, 240 to 280 wide; a tap away or Back sends it off. The shots, which
 * draw one window, lay it in place.
 */
@Composable
fun BoxScope.Menu(dismissed: () -> Unit, rows: @Composable ColumnScope.() -> Unit) {
    val card = @Composable { MenuCard(content = rows) }
    val gap = with(LocalDensity.current) { MenuStyle.gap.roundToPx() }
    val edge = with(LocalDensity.current) { DS.Touch.edge.roundToPx() }
    if (LocalDialogInPlace.current) {
        // It takes the key's own room, none when only asked its size, and is placed out of it above the key.
        Box(
            Modifier.matchParentSize().layout { measurable, constraints ->
                val menu = measurable.measure(Constraints())
                layout(constraints.minWidth, constraints.minHeight) { menu.place(constraints.minWidth - menu.width, -gap - menu.height) }
            },
        ) { card() }
        return
    }
    Popup(remember(gap, edge) { Above(gap, edge) }, dismissed, PopupProperties(focusable = true)) { card() }
}

/** The menu's card alone, for a place that lays it itself: its rows on the floating `surface`; `docked`, full width. */
@Composable
fun MenuCard(modifier: Modifier = Modifier, docked: Boolean = false, foot: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val r = MenuStyle.radius
    // Docked, a bottom sheet: its top corners alone round, its foot clearing the system's bar.
    val shape = if (docked) RoundedCornerShape(topStart = r, topEnd = r) else RoundedCornerShape(r)
    // The float shadow needs room round the card; docked, its place is the caller's.
    Box(if (docked) Modifier else Modifier.padding(DS.VeilStyle.floatBlur)) {
        Column(
            modifier
                .then(if (docked) Modifier.fillMaxWidth() else Modifier.widthIn(MenuStyle.narrowest, MenuStyle.widest).width(IntrinsicSize.Max))
                // In a side sheet the pane is its ground.
                .then(if (docked && LocalSidePane.current) Modifier else Modifier.veil(r, docked = docked).clip(shape))
                // `foot` false: the caller clears the system's bar inside what it scrolls.
                .then(if (docked && foot) Modifier.safeBottom() else Modifier)
                .padding(top = DS.Rhythm.rowInset, bottom = if (docked && !foot) DS.Space.none else DS.Rhythm.rowInset),
            content = content,
        )
    }
}

/**
 * A menu's row, one flat key (r29): its `glyph` and words Body Medium `ink` (two lines at most) on the control's fill,
 * `trailing` state under them in Caption `ink2`, a check on the `current` one; the press veil under the finger.
 * Disabled, it loses its fill, so only what acts looks like a key, and `why` says why in Caption.
 */
@Composable
fun MenuRow(text: String, glyph: ImageVector? = null, trailing: String? = null, current: Boolean = false, enabled: Boolean = true, why: String? = null, clicked: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState().value
    val lit by fade(pressed)
    val depth by pressDepth(pressed)
    // A row going out of use fades its fill into the hairline rather than swapping them.
    val on by fade(enabled)
    val haptics = LocalHaptics.current
    val shape = RoundedCornerShape(MenuStyle.key)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = DS.Rhythm.rowInset, vertical = MenuStyle.keyGap / 2)
            .heightIn(min = MenuStyle.row)
            .graphicsLayer {
                val k = 1f - (1f - MenuStyle.held) * depth
                scaleX = k
                scaleY = k
            }
            .clip(shape)
            .border(DS.Stroke.hairline, DS.Colour.hairline.copy(alpha = DS.Colour.hairline.alpha * (1f - on)), shape)
            .drawBehind {
                if (on > 0f) drawRect(DS.Colour.control, alpha = on)
                if (lit > 0f) drawRect(DS.CapStyle.press, alpha = lit)
            }
            .clickable(interaction, null, enabled = enabled, role = Role.Button) {
                haptics.tick()
                clicked()
            }
            .semantics { if (current) selected = true }
            .padding(horizontal = DS.Rhythm.rowText, vertical = DS.Space.xs),
        horizontalArrangement = Arrangement.spacedBy(DS.Rhythm.rowText),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) Icon(glyph, Modifier.size(MenuStyle.glyph), if (enabled) DS.Colour.ink else DS.Colour.inkOff)
        // The trailing state under the words, never beside them: a long section name cannot squeeze them.
        Column(Modifier.weight(1f)) {
            Label(text, tone = if (enabled) Tone.INK else Tone.OFF, emphasis = true, lines = 2)
            if (trailing != null) Label(trailing, role = TextRole.CAPTION, tone = Tone.INK2, lines = 2)
            if (!enabled && why != null) Label(why, role = TextRole.CAPTION, tone = Tone.INK2)
        }
        if (current) Icon(Icons.check, Modifier.size(MenuStyle.glyph), DS.Colour.ink)
    }
}

/** A quiet caption over a menu's group, at the rows' own text edge: what the rows under it act on. */
@Composable
fun MenuCaption(text: String) {
    Label(
        text,
        Modifier.fillMaxWidth().semantics { heading() }.padding(start = MenuStyle.inset, end = MenuStyle.inset, top = DS.Space.m, bottom = DS.Space.xs),
        role = TextRole.CAPTION,
        tone = Tone.INK2,
    )
}

/** The air between a menu's groups: no line, its keys already apart (r29). */
@Composable
fun MenuRule() {
    Box(Modifier.fillMaxWidth().height(MenuStyle.groupGap))
}
