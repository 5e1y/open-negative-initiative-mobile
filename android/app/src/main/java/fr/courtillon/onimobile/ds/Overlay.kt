package fr.courtillon.onimobile.ds

import kotlin.math.abs
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/** Inside a side sheet: its surface is the pane's, so a sheet or a menu card there draws none of its own. */
internal val LocalSidePane = staticCompositionLocalOf { false }

/** A bottom sheet docked at the foot, its place's width, under a scrim from `top`, risen in, a pane named `title`; a tap
 *  outside or Back, its swipe followed, says `dismissed`. `whole`, it takes all the height under `top`, replacing what lies there.
 *  A `pane` is a side sheet that wide, full height against the end edge, slid in from it, its start corners rounded, its fill
 *  under the bars and the end cutout, its content in the safe area; the scrim leaves the window rect `clear` gives uncovered. */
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
    val edge = RoundedCornerShape(topStart = s.radius, bottomStart = s.radius)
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
    // A side sheet pushed toward its edge follows the finger and goes past a share of its width or a flick, else springs back.
    var pushed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shown) { if (shown) pushed = 0f }
    val scope = rememberCoroutineScope()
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
            // A side sheet stands the window's whole height, whatever lies above it.
            if (pane == null) Spacer(Modifier.height(top))
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = if (pane != null) Alignment.CenterEnd else Alignment.BottomCenter) {
                val density = LocalDensity.current
                // From the end edge: right, or left when the language reads from the right.
                val away = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
                val lift = with(density) { if (pane != null) away * pane.roundToPx() else s.rise.roundToPx() }
                val placed = (if (whole || pane != null) Modifier.fillMaxHeight() else Modifier).then(if (pane != null) Modifier.width(pane) else Modifier)
                Rise(shown, placed, from = lift, to = lift, across = pane != null) {
                    Box(
                        Modifier
                            .graphicsLayer {
                                if (reduced) return@graphicsLayer
                                val k = 1f - (1f - s.backScale) * swiped
                                scaleX = k
                                scaleY = k
                                // A side sheet's swipe draws it back toward its edge, a bottom one's toward the foot.
                                if (pane != null) {
                                    translationX = away * s.rise.toPx() * swiped + pushed
                                    transformOrigin = TransformOrigin(if (away > 0) 1f else 0f, 0.5f)
                                } else {
                                    translationY = s.rise.toPx() * swiped
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                }
                            }
                            .semantics {
                                paneTitle = title
                                isTraversalGroup = true
                            }
                            .then(
                                if (pane == null) Modifier else Modifier.draggable(
                                    rememberDraggableState { d -> pushed = if (away > 0) (pushed + d).coerceAtLeast(0f) else (pushed + d).coerceAtMost(0f) },
                                    Orientation.Horizontal,
                                    enabled = shown,
                                    onDragStopped = { v ->
                                        val wide = with(density) { pane.toPx() }
                                        val fling = with(density) { s.flingClose.toPx() }
                                        if (abs(pushed) > wide * s.pushClose || v * away > fling) close()
                                        else scope.launch { catchOn(pushed, 0f, v) { pushed = it } }
                                    },
                                ),
                            )
                            .focusRequester(focus)
                            .focusGroup()
                            // A touch on the card is the card's, never the scrim's.
                            .pointerInput(Unit) { detectTapGestures { } },
                        propagateMinConstraints = true,
                    ) {
                        if (pane == null) content() else Box(
                            // Its fill runs under the bars and the end cutout to the screen's edges, its content clear of them.
                            Modifier.drawBehind { drawOutline(edge.createOutline(size, layoutDirection, this), DS.Colour.surface) }
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)),
                            propagateMinConstraints = true,
                        ) { CompositionLocalProvider(LocalSidePane provides true) { content() } }
                    }
                }
            }
        }
    }
}
