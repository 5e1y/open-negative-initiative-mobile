package fr.courtillon.onimobile.ds

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** A bottom sheet docked at the foot, its place's width, under a scrim from `top`, risen in, a pane named `title`; a tap
 *  outside or Back, its swipe followed, says `dismissed`. `whole`, it takes all the height under `top`, replacing what lies there. */
@Composable
fun Overlay(
    shown: Boolean,
    title: String,
    dismissed: () -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = DS.Space.none,
    back: Boolean = true,
    whole: Boolean = false,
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
    Box(modifier.fillMaxSize().then(if (shown) Modifier.pointerInput(Unit) { detectTapGestures { close() } } else Modifier)) {
        if (veil > 0f) Box(Modifier.fillMaxSize().padding(top = top).graphicsLayer { alpha = veil }.drawBehind { drawRect(s.scrim) })
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(top))
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                val lift = with(LocalDensity.current) { s.rise.roundToPx() }
                Rise(shown, if (whole) Modifier.fillMaxHeight() else Modifier, from = lift, to = lift) {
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
