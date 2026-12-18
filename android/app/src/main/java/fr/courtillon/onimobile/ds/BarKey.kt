package fr.courtillon.onimobile.ds

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Whether a held key's caption lies beside it, as down a rail, rather than under it. */
val LocalCaptionAside = staticCompositionLocalOf { false }

/**
 * A key held: its caption shows once it has been down `holdMs` (`raised` is told), stays `lingerMs` past the lift,
 * and the lift that follows a caption is no tap.
 */
class Hold(private val scope: CoroutineScope, private val raised: () -> Unit = {}) {
    var shown by mutableStateOf(false)
        private set
    private var pressed = false
    private var run: Job? = null

    fun press() {
        run?.cancel()
        shown = false
        pressed = true
        run = scope.launch {
            delay(CaptionStyle.holdMs)
            shown = true
            raised()
        }
    }

    /** The finger lifts, or leaves the key unless `tapped`: whether its tap acts. */
    fun release(tapped: Boolean = true): Boolean {
        if (!pressed) return false
        pressed = false
        run?.cancel()
        if (!shown) return tapped
        run = scope.launch {
            delay(CaptionStyle.lingerMs)
            shown = false
        }
        return false
    }
}

/** A done tap's word on a key: `felt` where it acts, nothing where it cannot (no haptic on errors); whether it acts. */
fun Grammar.tap(enabled: Boolean, felt: Word?): Boolean {
    if (enabled && felt != null) play(felt)
    return enabled
}

/** Where a refused glyph stands, in dp, `share` of the way through its shake: eased from each stop to the next. */
fun shakeAt(share: Float): Float {
    val stops = BarKeyStyle.shake
    val along = share.coerceIn(0f, 1f) * (stops.size - 1)
    val i = along.toInt().coerceAtMost(stops.size - 2)
    val t = along - i
    return stops[i] + (stops[i + 1] - stops[i]) * (t * t * (3 - 2 * t))
}

/** How far a key has given way to its hollow, 0 to 1: in `fadeInMs` as it sinks, out in `fadeOutMs`, for every key alike. */
@Composable
private fun sinking(sunk: Boolean): State<Float> =
    animateFloatAsState(if (sunk) 1f else 0f, if (sunk) Motion.fadeIn() else Motion.fadeOut(), label = "sink")

/** The hollow a key gives way to, `inset` in on every side, corners `r`, the tabs' ridge and shade, at `alpha`. */
@Composable
private fun BoxScope.Sink(alpha: Float, inset: Dp, r: Dp) {
    if (alpha <= 0f) return
    // The layer spans the key, so the ridge under the hollow's foot is not cut while it fades.
    Box(Modifier.matchParentSize().graphicsLayer { this.alpha = alpha }.padding(inset).hollow(r, floor = DS.Colour.hollow))
}

/**
 * A bar's key around `glyph`, drawn in the ink it is handed: a round light under the finger, `felt` said as its tap is done,
 * a shake and a refusal where it cannot act; held, it shows `caption` and takes no tap. `lit`, it sits in a hollow.
 */
@Composable
fun IconButton(
    help: String,
    glyph: @Composable (ink: () -> Color) -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.REGULAR,
    enabled: Boolean = true,
    lit: Boolean = false,
    state: String? = null,
    felt: Word? = Word.TICK,
    caption: String = help,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    clicked: () -> Unit,
) {
    val side = if (size == ButtonSize.SMALL) DS.ButtonStyle.smallHeight else DS.ButtonStyle.height
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val hold = remember(haptics) { Hold(scope) { haptics.tick() } }
    val shake = remember { mutableFloatStateOf(0f) }
    var shaking by remember { mutableStateOf<Job?>(null) }
    val tapped by rememberUpdatedState {
        if (haptics.tap(enabled, felt)) clicked() else {
            shaking?.cancel()
            shaking = scope.launch {
                val start = withFrameNanos { it }
                do {
                    val share = (withFrameNanos { it } - start) / NANOS_PER_MS / BarKeyStyle.shakeMs
                    shake.floatValue = shakeAt(share)
                } while (share < 1f)
            }
        }
    }
    // A tap however short keeps the press `holdMs`, so it is seen.
    val pressed by interaction.collectIsPressedAsState()
    var down by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) down = true else if (down) {
            delay(DS.ButtonStyle.holdMs)
            down = false
        }
    }
    val on = enabled && (pressed || down)
    val sink by sinking(lit && enabled)
    // The light grows as it comes and only fades as it goes: its size falls back once it is out of sight.
    val veil by animateFloatAsState(if (on) 1f else 0f, if (on) Motion.fadeIn() else KeyMotion.VEIL_OUT.spec(), label = "veil")
    val grown by animateFloatAsState(
        if (on || lit) 1f else BarKeyStyle.veilFrom,
        if (on) Motion.press() else snap(BarKeyStyle.veilOutMs),
        label = "grown",
    )
    val held by animateFloatAsState(if (on) BarKeyStyle.glyphHeld else 1f, if (on) Motion.press() else Motion.pop(), label = "held")
    val ink by animateColorAsState(
        when {
            lit && enabled -> DS.Colour.ink
            on -> DS.Colour.ink
            else -> DS.Colour.ink2
        },
        KeyMotion.INK.spec(),
        label = "ink",
    )
    val inset = (side - DS.ButtonStyle.sunk) / 2
    Box(
        modifier
            .size(side)
            .pointerInput(interaction, hold) {
                awaitEachGesture {
                    val press = PressInteraction.Press(awaitFirstDown().position)
                    interaction.tryEmit(press)
                    hold.press()
                    val up = waitForUpOrCancellation()
                    interaction.tryEmit(if (up != null) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                    up?.consume()
                    if (hold.release(up != null)) tapped()
                }
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = help
                if (state != null) stateDescription = state
                if (!enabled) disabled()
                onClick {
                    tapped()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Sink(sink, inset, DS.ButtonStyle.sunk / 2)
        // A lit key's press darkens its floor, so it never looks raised.
        val light = if (lit) BarKeyStyle.litPress else BarKeyStyle.pressVeil
        Box(
            Modifier.matchParentSize().drawBehind {
                if (veil > 0f) drawCircle(light.copy(alpha = light.alpha * veil), DS.ButtonStyle.sunk.toPx() / 2 * grown)
            },
        )
        Box(
            Modifier.graphicsLayer {
                scaleX = held
                scaleY = held
                translationX = shake.floatValue.dp.toPx()
                translationY = DS.ButtonStyle.litDrop.toPx() * sink
                alpha = if (enabled) 1f else DS.State.disabled
            },
        ) { glyph { ink } }
        HoldCaption(caption, hold.shown, LocalCaptionAside.current)
    }
}

private const val NANOS_PER_MS = 1_000_000f
