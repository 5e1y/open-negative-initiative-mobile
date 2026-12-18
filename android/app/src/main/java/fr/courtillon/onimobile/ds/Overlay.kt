package fr.courtillon.onimobile.ds

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** A sheet or menu card docked at the foot under a scrim from `top` (direction §4.8), risen in, a pane named `title`;
 *  a tap outside or Back, its swipe followed, says `dismissed`. `back` false leaves Back to another screen. */
@Composable
fun Overlay(
    shown: Boolean,
    title: String,
    dismissed: () -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = DS.Space.none,
    back: Boolean = true,
    content: @Composable () -> Unit,
) {
    val s = DS.SheetStyle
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
    val gutter = s.float
    Box(modifier.fillMaxSize().then(if (shown) Modifier.pointerInput(Unit) { detectTapGestures { close() } } else Modifier)) {
        // The scrim, and the ground under the card's foot gutter so no row of what lies behind shows there.
        if (veil > 0f) Box(
            Modifier.fillMaxSize().padding(top = top).graphicsLayer { alpha = veil }.drawBehind {
                val g = gutter.toPx()
                drawRect(DS.Colour.ground, Offset(0f, size.height - g), Size(size.width, g))
                drawRect(s.scrim)
            },
        )
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(top))
            Box(Modifier.fillMaxWidth().weight(1f).safeBottom().padding(gutter), contentAlignment = Alignment.BottomCenter) {
                val lift = with(LocalDensity.current) { s.rise.roundToPx() }
                Rise(shown, from = lift, to = lift) {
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
                    ) { content() }
                }
            }
        }
    }
}
