package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * Where a caption `content` wide lies by its key `anchor` in a `window`: `gap` under it and centred, or beside it
 * where `aside`, shifted along to keep `gutter` from the window's sides rather than cut. `room` is the chip's own margin.
 */
internal fun captionPlace(anchor: IntRect, window: IntSize, content: IntSize, aside: Boolean, gap: Int, gutter: Int, room: Int): IntOffset {
    val kept = { at: Int, size: Int, span: Int -> at.coerceIn(gutter - room, maxOf(gutter - room, span - gutter + room - size)) }
    val x = if (aside) anchor.right + gap - room else kept(anchor.left + (anchor.width - content.width) / 2, content.width, window.width)
    val y = if (aside) kept(anchor.top + (anchor.height - content.height) / 2, content.height, window.height) else anchor.bottom + gap - room
    return IntOffset(x, y)
}

/** A caption's chip: a small veil over whatever lies under it, the key's name in it. */
@Composable
internal fun CaptionChip(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.height(CaptionStyle.height).veil(CaptionStyle.height / 2, over = true, float = true).padding(horizontal = CaptionStyle.padding),
        contentAlignment = Alignment.Center,
    ) { Label(text, role = TextRole.CAPTION, weight = FontWeight.Medium) }
}

/**
 * A held key's name, floating by the key it is laid in while `shown`: under it, or beside it where `aside`, in a window
 * of its own so no bar cuts it. It comes with a small swell and leaves by fading; the key's own name says it aloud.
 */
@Composable
internal fun HoldCaption(text: String, shown: Boolean, aside: Boolean = false) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, if (shown) Motion.fadeIn() else Motion.fadeOut(), label = "caption")
    val gone = !shown && alpha == 0f
    val pop = Motion.pop<Float>()
    // Laid already shown, it stands whole; it swells each time it comes, and falls back only once out of sight.
    val swell = remember { Animatable(if (shown) 1f else CaptionStyle.from) }
    LaunchedEffect(shown) { if (shown) swell.animateTo(1f, pop) }
    LaunchedEffect(gone) { if (gone) swell.snapTo(CaptionStyle.from) }
    if (gone) return
    val density = LocalDensity.current
    // The chip's shadow needs room inside its window.
    val room = DS.VeilStyle.floatBlur + DS.VeilStyle.floatDrop
    val (gap, gutter, margin) = with(density) { Triple(CaptionStyle.gap.roundToPx(), CaptionStyle.gutter.roundToPx(), room.roundToPx()) }
    val chip = @Composable {
        CaptionChip(
            text,
            Modifier
                .padding(room)
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = swell.value
                    scaleY = swell.value
                }
                .clearAndSetSemantics { },
        )
    }
    if (LocalDialogInPlace.current) {
        // The shots draw one window: the chip lies in place, past its key's bounds and taking none of its room.
        Box(
            Modifier.layout { measurable, constraints ->
                val placed = measurable.measure(Constraints())
                val key = IntSize(constraints.maxWidth, constraints.maxHeight)
                val at = captionPlace(IntRect(IntOffset.Zero, key), IntSize(FAR, FAR), IntSize(placed.width, placed.height), aside, gap, -FAR, margin)
                layout(key.width, key.height) { placed.place(at) }
            },
        ) { chip() }
        return
    }
    val place = remember(aside, gap, gutter, margin) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
                captionPlace(anchorBounds, windowSize, popupContentSize, aside, gap, gutter, margin)
        }
    }
    Popup(place, properties = PopupProperties(focusable = false)) { chip() }
}

/** A window with no sides to keep from: a caption laid in place is shifted by none. */
private const val FAR = 1 shl 20
