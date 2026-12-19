package fr.courtillon.onimobile.ds

import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** The wheel's own measures: how much of its middle one option takes, and how its neighbours fade. */
object WheelStyle {
    /** One option's pitch, as a share of the room between the chevrons. */
    const val pitch = 0.36f
    /** A neighbour one option off reads at this opacity; past `seen` options off, none is drawn. */
    const val neighbour = 0.28f
    const val seen = 1.4f
    /** The share of the names' room, at each end, over which they fade into the face. */
    const val fade = 0.12f
    /** A flick past this many options a second turns on by itself, slowed by `friction`, a tick at each option. */
    const val flingFrom = 3f
    const val friction = 2.5f
}

/**
 * A choice as a wheel (owner, r29): the blob's squircle face, ‹ and › at its ends, the option chosen in its middle and
 * its neighbours fading beside it. A drag turns it, each option passed taken at once with a tick, the whole turn one
 * `grab` to `release`; let go, it settles on the option it stands on. No list.
 */
@Composable
fun Wheel(
    label: String,
    names: List<String>,
    chosen: Int,
    lessHelp: String,
    moreHelp: String,
    modifier: Modifier = Modifier,
    said: String = names.getOrNull(chosen).orEmpty(),
    grab: () -> Unit = {},
    release: () -> Unit = {},
    picked: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val face = LocalControlFace.current ?: BlobStyle.face
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.BODY, Tone.INK, centred = true)
    val scope = rememberCoroutineScope()
    val pick by rememberUpdatedState(picked)
    val count by rememberUpdatedState(names.size)
    val held by rememberUpdatedState(chosen)
    // The wheel's place in options, the chosen one under the middle at rest; a drag carries it between them.
    val turn = remember { motionShare(chosen.toFloat()) }
    val reduced = reducedMotion()
    var turning by remember { mutableStateOf(false) }
    // Where a flick has turned the wheel, frame by frame, while it runs on by itself.
    var flung by remember { mutableStateOf<Float?>(null) }
    if (!turning && !turn.isRunning && turn.value != chosen.toFloat()) scope.launch { turn.snapTo(chosen.toFloat()) }
    val step = { by: Int ->
        val to = (held + by).coerceIn(0, count - 1)
        if (to == held) haptics.edge() else {
            haptics.tick()
            pick(to)
            scope.launch { turn.settleOn(to.toFloat(), reduced) }
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = BlobStyle.tall)
            .semantics {
                contentDescription = label
                stateDescription = said
            }
            .drawBehind {
                val end = BlobStyle.end.toPx()
                val room = (size.width - 2 * end).coerceAtLeast(1f)
                val pitch = room * WheelStyle.pitch
                clipPath(squircle(Rect(Offset.Zero, size), min(BlobStyle.radius.toPx(), size.height / 2))) {
                    drawRect(face)
                    clipRect(end, 0f, size.width - end, size.height) {
                        // The names on their own layer, faded into the face at the chevrons as a drum turns them away.
                        val room = Rect(end, 0f, size.width - end, size.height)
                        drawContext.canvas.saveLayer(room, Paint())
                        val at = flung ?: turn.value
                        for (k in names.indices) {
                            val off = k - at
                            if (abs(off) > WheelStyle.seen) continue
                            val laid = measurer.measure(names[k], style, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = pitch.roundToInt().coerceAtLeast(1)))
                            val x = size.width / 2 + off * pitch - laid.size.width / 2
                            val alpha = 1f - (1f - WheelStyle.neighbour) * min(1f, abs(off))
                            drawText(laid, topLeft = Offset(x, (size.height - laid.size.height) / 2), alpha = alpha * (1f - (abs(off) - 1f).coerceIn(0f, 1f)))
                        }
                        drawRect(
                            Brush.horizontalGradient(0f to Color.Transparent, WheelStyle.fade to Color.Black, 1f - WheelStyle.fade to Color.Black, 1f to Color.Transparent, startX = room.left, endX = room.right),
                            room.topLeft, room.size, blendMode = BlendMode.DstIn,
                        )
                        drawContext.canvas.restore()
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    var dx = 0f
                    val grabbed = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over -> change.consume(); dx = over } ?: return@awaitEachGesture
                    val pitch = ((size.width - 2 * BlobStyle.end.toPx()) * WheelStyle.pitch).coerceAtLeast(1f)
                    val start = held
                    var at = held
                    val speed = VelocityTracker()
                    speed.addPosition(grabbed.uptimeMillis, grabbed.position)
                    turning = true
                    grab()
                    val follow = { scope.launch { turn.snapTo((start - dx / pitch).coerceIn(-0.4f, count - 0.6f)) } }
                    follow()
                    try {
                        horizontalDrag(grabbed.id) { change ->
                            dx += change.positionChange().x
                            speed.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            follow()
                            val now = (start - dx / pitch).roundToInt().coerceIn(0, count - 1)
                            if (now != at) {
                                at = now
                                haptics.tick()
                                pick(now)
                            }
                        }
                    } finally {
                        // A flick runs on through the options, each taken with its tick, in the same one step.
                        val options = -speed.calculateVelocity().x / pitch
                        scope.launch {
                            if (!reduced && abs(options) >= WheelStyle.flingFrom) {
                                val from = turn.value
                                glide(from, options, WheelStyle.friction) { x ->
                                    val c = x.coerceIn(-0.4f, count - 0.6f)
                                    flung = c
                                    val now = c.roundToInt().coerceIn(0, count - 1)
                                    if (now != at) {
                                        at = now
                                        haptics.tick()
                                        pick(now)
                                    }
                                    c == x
                                }
                                turn.snapTo(flung ?: from)
                                flung = null
                            }
                            turning = false
                            release()
                            turn.settleOn(at.toFloat(), reduced)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth().fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            WheelEnd(Icons.chevronLeft, lessHelp, chosen > 0) { step(-1) }
            Box(Modifier.weight(1f))
            WheelEnd(Icons.chevronRight, moreHelp, chosen < names.lastIndex) { step(1) }
        }
    }
}

/** One end of the wheel, ‹ or ›: a press steps one option, an end refused with its edge. */
@Composable
private fun WheelEnd(icon: androidx.compose.ui.graphics.vector.ImageVector, help: String, enabled: Boolean, step: () -> Unit) {
    val go by rememberUpdatedState(step)
    Box(
        Modifier
            .width(BlobStyle.end)
            .fillMaxHeight()
            .semantics {
                role = Role.Button
                contentDescription = help
                if (enabled) onClick { go(); true } else disabled()
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    go()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, Modifier.size(BlobStyle.glyph), if (enabled) DS.Colour.ink2 else DS.Colour.inkOff)
    }
}

/** Whether every one of `names` fits whole in its cell of one row of `Tabs` `width` wide, at the current font scale: else a wheel. */
@Composable
fun fitsOneRow(names: List<String>, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = textStyle(TextRole.LABEL)
    return remember(names, width, density, style) {
        if (names.isEmpty()) return@remember true
        val cell = with(density) { ((width - DS.TabsStyle.inset * 2) / names.size - DS.Space.xs * 2).toPx() }
        names.all { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width <= cell }
    }
}
