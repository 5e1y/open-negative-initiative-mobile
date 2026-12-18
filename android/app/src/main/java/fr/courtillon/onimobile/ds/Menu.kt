package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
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
 * A menu risen above the box it is called in, a key's: a few `MenuRow`s on the lifted grey, as wide as the widest;
 * a tap away or Back sends it off. The shots, which draw one window, lay it in place.
 */
@Composable
fun BoxScope.Menu(dismissed: () -> Unit, rows: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(MenuStyle.radius)
    val card = @Composable { Column(Modifier.width(IntrinsicSize.Max).clip(shape).background(DS.Colour.lifted), content = rows) }
    val gap = with(LocalDensity.current) { MenuStyle.gap.roundToPx() }
    val edge = with(LocalDensity.current) { DS.Touch.edge.roundToPx() }
    if (LocalDialogInPlace.current) {
        // It takes the key's own room and is placed out of it, so the row it rises from is not laid again.
        Box(
            Modifier.matchParentSize().layout { measurable, constraints ->
                val menu = measurable.measure(Constraints())
                layout(constraints.maxWidth, constraints.maxHeight) { menu.place(constraints.maxWidth - menu.width, -gap - menu.height) }
            },
        ) { card() }
        return
    }
    Popup(remember(gap, edge) { Above(gap, edge) }, dismissed, PopupProperties(focusable = true)) { card() }
}

/** A menu's row: its words in the ink, the hand's veil under the finger, felt as it is taken. */
@Composable
fun MenuRow(text: String, clicked: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHaptics.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(MenuStyle.row)
            .background(if (pressed) DS.Colour.pressed else Color.Transparent)
            .clickable(interaction, null, role = Role.Button) {
                haptics.tick()
                clicked()
            }
            .padding(horizontal = MenuStyle.inset),
        contentAlignment = Alignment.CenterStart,
    ) { Label(text) }
}
