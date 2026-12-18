package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
    val reserve: Dp get() = clearance + DS.DockStyle.gap
}

@Composable
fun rememberDockState(): DockState = remember { DockState() }

/**
 * The slot at a screen's foot that holds its commit within the thumb's reach: `content` stacked over the foot, the
 * system's bar and a key's air, on a fade of the ground that hides what scrolls under it; never a target itself. While
 * `working`, a line sweeps over it, as wide as it. Its measured top goes to `state`, whatever the content's height.
 */
@Composable
fun BoxScope.Dock(state: DockState, modifier: Modifier = Modifier, working: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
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
            // The fade reaches past the slot's top, as tall as its content asks and never shorter than its own.
            .drawBehind {
                val tall = maxOf(size.height + DS.DockStyle.headroom.toPx(), (DS.DockStyle.fade + bar).toPx())
                val top = size.height - tall
                val fade = Brush.verticalGradient(0f to ground.copy(alpha = 0f), DS.DockStyle.solid to ground, startY = top, endY = size.height)
                drawRect(fade, Offset(0f, top), Size(size.width, tall))
            },
    ) {
        Box(Modifier.align(Alignment.Center).padding(start = DS.DockStyle.side, end = DS.DockStyle.side, bottom = foot)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
            // As wide as what the dock holds, over it: the wait belongs to the key pressed.
            if (working) Box(Modifier.matchParentSize()) {
                Progress(null, Modifier.align(Alignment.TopCenter).offset(y = -DS.DockStyle.waitAbove).height(DS.DockStyle.progress))
            }
        }
    }
}
