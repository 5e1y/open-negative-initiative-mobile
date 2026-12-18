package fr.courtillon.onimobile.ds

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** A bottom sheet docked at the foot, its place's width, under a scrim from `top`, risen in, a pane named `title`; a tap
 *  outside or Back, its swipe followed, says `dismissed`. `whole`, it takes all the height under `top`, replacing what lies there.
 *  A `pane` docks it that wide against the end edge, under the end cutout; the scrim leaves the window rect `clear` gives uncovered. */
@Composable
fun Overlay(
    shown: Boolean,
    title: String,
    dismissed: () -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = DS.Space.none,
    back: Boolean = true,
    whole: Boolean = false,
    pane: Dp? = null,
    clear: (() -> Rect?)? = null,
    content: @Composable () -> Unit,
) {
    val s = DS.SheetStyle
    val edge = RoundedCornerShape(topStart = s.radius, topEnd = s.radius)
    val close by rememberUpdatedState(dismissed)
    val veil by band(shown)
    // The back swipe's share, followed on CHROME so a cancelled one settles back rather than jumps.
    val swiping = remember { mutableFloatStateOf(0f) }
    val swiped by animateChrome(swiping.floatValue)
    val reduced = reducedMotion()
    if (shown && back && LocalOnBackPressedDispatcherOwner.current != null) PredictiveBackHandler { progress ->
        try {
            progress.collect { swiping.floatValue = it.progress }
            close()
        } finally {
            swiping.floatValue = 0f
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(shown) { if (shown) runCatching { focus.requestFocus() } }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.fillMaxSize().then(if (shown) Modifier.pointerInput(Unit) { detectTapGestures { close() } } else Modifier)) {
        if (veil > 0f) Box(
            Modifier.fillMaxSize().padding(top = top).onGloballyPositioned { origin = it.positionInWindow() }.graphicsLayer { alpha = veil }.drawBehind {
                // The hole is the stage's: the photo stays judged while the pane is up.
                val hole = clear?.invoke()?.translate(-origin)
                if (hole == null) drawRect(s.scrim) else clipRect(hole.left, hole.top, hole.right, hole.bottom, ClipOp.Difference) { drawRect(s.scrim) }
            },
        )
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(top))
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = if (pane != null) Alignment.BottomEnd else Alignment.BottomCenter) {
                val lift = with(LocalDensity.current) { s.rise.roundToPx() }
                val placed = (if (whole) Modifier.fillMaxHeight() else Modifier).then(if (pane != null) Modifier.width(pane) else Modifier)
                Rise(shown, placed, from = lift, to = lift) {
                    Box(
                        Modifier
                            .graphicsLayer {
                                if (reduced) return@graphicsLayer
                                val k = 1f - (1f - s.backScale) * swiped
                                scaleX = k
                                scaleY = k
                                translationY = s.rise.toPx() * swiped
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }
                            .semantics {
                                paneTitle = title
                                isTraversalGroup = true
                            }
                            .focusRequester(focus)
                            .focusGroup()
                            // A touch on the card is the card's, never the scrim's.
                            .pointerInput(Unit) { detectTapGestures { } },
                        propagateMinConstraints = true,
                    ) {
                        if (pane == null) content() else Box(
                            // Docked at the end, its fill runs under the cutout to the window's edge, its content clear of it.
                            Modifier.drawBehind { drawOutline(edge.createOutline(size, layoutDirection, this), DS.Colour.surface) }
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End)),
                            propagateMinConstraints = true,
                        ) { content() }
                    }
                }
            }
        }
    }
}
