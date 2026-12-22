package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/** What a dock measured of itself: how far its top stands over the screen's foot, for what scrolls under it to keep clear. */
@Stable
class DockState {
    var clearance by mutableStateOf(0.dp)
        internal set

    /** The foot a list under the dock pads itself with, so its last item scrolls whole above the dock's top. */
    val reserve: Dp get() = clearance + max(DS.DockStyle.gap, DS.DockStyle.headroom)
}

@Composable
fun rememberDockState(): DockState = remember { DockState() }

/**
 * The slot at a screen's foot that holds its commit within the thumb's reach: `content` stacked over the foot, the
 * system's bar and a key's air, on a fade of the ground that hides what scrolls under it; never a target itself. Its
 * measured top goes to `state`, whatever the content's height. It has `come` up from under the screen's edge, 0 to 1.
 */
@Composable
fun BoxScope.Dock(state: DockState, modifier: Modifier = Modifier, come: () -> Float = { 1f }, content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    val bar = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val foot = max(DS.DockStyle.foot, bar + DS.DockStyle.overBar)
    val ground = DS.Colour.ground
    Box(
        modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .onPlaced { placed ->
                val parent = placed.parentLayoutCoordinates?.size?.height ?: return@onPlaced
                state.clearance = with(density) { (parent - placed.positionInParent().y).toDp() }
            }
            // Ground as tall as the key, its foot and `headroom`: whole from the slot's top, fading over the headroom.
            .drawBehind {
                val air = DS.DockStyle.headroom.toPx()
                val fade = Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground), startY = -air, endY = 0f)
                drawRect(fade, Offset(0f, -air), Size(size.width, air), alpha = come())
                drawRect(ground, Offset.Zero, size, alpha = come())
            },
    ) {
        Column(
            // On the content alone: on the slot, its own measure would move with it.
            Modifier.align(Alignment.Center).graphicsLayer {
                translationY = (1f - come()) * size.height
                alpha = come()
            }.padding(start = DS.DockStyle.side, end = DS.DockStyle.side, bottom = foot),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}
