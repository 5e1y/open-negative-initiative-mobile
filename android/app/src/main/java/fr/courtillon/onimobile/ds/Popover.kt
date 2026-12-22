package fr.courtillon.onimobile.ds

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A menu's look, the editor's ⋯ and a held pocket's alike (owner, r34 and 2026-12-22): one card on the floating surface's rhythm, 8 off the window, its rows' fills 8 inside it and
 * their words 12 inside the fill; no line anywhere, its groups set apart by air and their caption alone.
 */
object PopoverStyle {
    /** Wide enough that the French rows' words hold on one line; a narrow window takes it in to its edges. */
    val width = 296.dp
    val radius = DS.Corner.card
    /** Its air from the key and from the window's edges. */
    val gap = DS.Space.s
    val edge = DS.Space.s
    /** The card's own inset round its rows; a row's fill lies concentric with its corner. */
    val inset = DS.Space.s
    val rowRadius = DS.Corner.inner(radius, inset)
    val row = DS.Touch.target
    /** A row's glyph leading, its words after it; the words' second line, a state or a reason, under them. */
    val rowPad = DS.Space.sm
    val glyph = DS.Touch.chevron
    val glyphGap = DS.Space.sm
    val rowRoom = DS.Space.s
    /** Between two groups, the air over the caption that opens the second. */
    val groupAir = DS.Space.s
    val fill = DS.Colour.surface
    /** The window under it dimmed, lighter than a sheet's scrim: the photo stays read. */
    val scrim = Color(0x40000000)
    /** It grows from this share of its size at its key, and shrinks back to it as it goes. */
    const val from = 0.82f
}

/**
 * A menu grown from what it acts on (owner, r33): a compact card under the key or pocket `anchor` gives (window
 * coordinates), its end flush with the key's, its start with a pocket's, above it when no room is left below, or beside it, toward
 * the end, when `beside` (a rail) or when neither has room; it grows from there on CHROME as it fades in, the window
 * dimmed, clear of the system's bars. A tap away or Back says `dismissed`.
 */
@Composable
fun Popover(shown: Boolean, title: String, dismissed: () -> Unit, anchor: () -> Rect?, beside: Boolean = false, back: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val close by rememberUpdatedState(dismissed)
    val seen by fade(shown)
    val grown by animateChrome(if (shown) 1f else PopoverStyle.from)
    if (!shown && seen <= 0f) return
    if (shown && back && LocalOnBackPressedDispatcherOwner.current != null) BackHandler { close() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(PopoverStyle.radius)
    val scroll = rememberScrollState()
    val safe = WindowInsets.safeDrawing
    Layout(
        content = {
            Column(
                Modifier
                    .width(PopoverStyle.width)
                    .veil(PopoverStyle.radius)
                    .clip(shape)
                    .background(PopoverStyle.fill)
                    .padding(PopoverStyle.inset)
                    .semantics {
                        paneTitle = title
                        isTraversalGroup = true
                    }
                    // A touch on the card is the card's, never the dimmed window's.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(scroll),
                content = content,
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .drawBehind { drawRect(PopoverStyle.scrim, alpha = seen) }
            .then(if (shown) Modifier.pointerInput(Unit) { detectTapGestures { close() } } else Modifier),
    ) { measurables, constraints ->
        val edge = PopoverStyle.edge.roundToPx()
        val gap = PopoverStyle.gap.roundToPx()
        // What the bars still take of its own room: a place already laid under them loses nothing more.
        val top = (safe.getTop(this) - origin.y.roundToInt()).coerceAtLeast(0) + edge
        val foot = constraints.maxHeight - safe.getBottom(this) - edge
        val card = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth - 2 * edge, maxHeight = (foot - top).coerceAtLeast(0)))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val w = constraints.maxWidth
            val a = anchor()?.translate(-origin) ?: Rect(Offset(w.toFloat() - edge, edge.toFloat()), Offset(w.toFloat() - edge, edge.toFloat()))
            val x: Int
            val y: Int
            val below = a.bottom.roundToInt() + gap
            val above = a.top.roundToInt() - gap - card.height
            if (beside || (below + card.height > foot && above < top)) {
                val left = a.left.roundToInt() - gap - card.width
                val right = a.right.roundToInt() + gap
                // Toward the end, unless the other side alone has room.
                x = if (rtl) (if (left >= edge || right + card.width > w - edge) left else right) else if (right + card.width <= w - edge || left < edge) right else left
                y = a.top.roundToInt()
            } else {
                // Flush with its end, a key's; with its start, where its words lead, under what is wider than the card.
                x = if (rtl != (a.width > card.width)) a.left.roundToInt() else a.right.roundToInt() - card.width
                y = if (below + card.height <= foot) below else above
            }
            val px = x.coerceIn(edge, (w - card.width - edge).coerceAtLeast(edge))
            val py = y.coerceIn(top, (foot - card.height).coerceAtLeast(top))
            // It grows from the key's centre, wherever that falls on the card.
            val pivot = TransformOrigin(((a.center.x - px) / card.width).coerceIn(0f, 1f), ((a.center.y - py) / card.height).coerceIn(0f, 1f))
            card.placeWithLayer(px, py) {
                alpha = seen
                scaleX = grown
                scaleY = grown
                transformOrigin = pivot
            }
        }
    }
}

/**
 * A popover's row: its `glyph` leading in `ink2`, its words Body `ink` (two lines at most), nothing under them; out of
 * use, glyph and words in `inkOff`, `why` read aloud alone. A press lights its rounded fill.
 */
@Composable
fun PopoverRow(text: String, glyph: ImageVector? = null, enabled: Boolean = true, why: String? = null, clicked: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lit by fade(pressed)
    val haptics = LocalHaptics.current
    val shape = RoundedCornerShape(PopoverStyle.rowRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = PopoverStyle.row)
            .clip(shape)
            .drawBehind { if (lit > 0f) drawRect(DS.CapStyle.press, alpha = lit) }
            .clickable(interaction, null, enabled = enabled, role = Role.Button) {
                haptics.tick()
                clicked()
            }
            // Why a row is out of use is read aloud alone: the menu shows its words, never a description.
            .semantics { if (!enabled && why != null) stateDescription = why }
            .padding(horizontal = PopoverStyle.rowPad, vertical = PopoverStyle.rowRoom),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            Icon(glyph, Modifier.size(PopoverStyle.glyph), if (enabled) DS.Colour.ink2 else DS.Colour.inkOff)
            Spacer(Modifier.width(PopoverStyle.glyphGap))
        }
        Label(text, Modifier.weight(1f), tone = if (enabled) Tone.INK else Tone.OFF, lines = 2)
    }
}

/** A quiet caption opening a group, what its rows act on, aligned on their glyphs; `first` takes no air above it. */
@Composable
fun PopoverCaption(text: String, first: Boolean = false) {
    Label(
        text,
        Modifier.fillMaxWidth().semantics { heading() }
            .padding(start = PopoverStyle.rowPad, end = PopoverStyle.rowPad, top = if (first) PopoverStyle.rowRoom else PopoverStyle.groupAir + PopoverStyle.rowRoom, bottom = DS.Space.xs),
        role = TextRole.CAPTION,
        tone = Tone.INK2,
    )
}
