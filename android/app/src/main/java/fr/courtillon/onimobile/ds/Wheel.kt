package fr.courtillon.onimobile.ds

import kotlin.math.max
import kotlin.math.floor
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextLayoutResult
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** The wheel's own measures: how much of its middle one option takes, and how its neighbours fade. */
object WheelStyle {
    /** One option's least pitch, as a share of the room between the chevrons; longer names stand `gap` apart, whole. */
    const val pitch = 0.36f
    val gap = DS.Space.xl
    /** Come in place of another control, the drum turns in from this many options off (owner, r33). */
    const val arrive = 0.6f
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
    arriving: Boolean = false,
    picked: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val face = LocalControlFace.current ?: BlobStyle.face
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.BODY, Tone.INK, centred = true)
    val scope = rememberCoroutineScope()
    val pick by rememberUpdatedState(picked)
    val count by rememberUpdatedState(names.size)
    val held by rememberUpdatedState(chosen)
    // The wheel's place in options, the chosen one under the middle at rest; a drag carries it between them.
    val reduced = reducedMotion()
    val turn = remember { motionShare(if (arriving && !reduced) chosen + WheelStyle.arrive else chosen.toFloat()) }
    var arrived by remember { mutableStateOf(!arriving || reduced) }
    LaunchedEffect(Unit) {
        if (!arrived) turn.settleOn(held.toFloat(), reduced)
        arrived = true
    }
    var turning by remember { mutableStateOf(false) }
    // Where a flick has turned the wheel, frame by frame, while it runs on by itself.
    var flung by remember { mutableStateOf<Float?>(null) }
    val spin = remember { arrayOfNulls<Spin>(1) }
    if (arrived && !turning && !turn.isRunning && turn.value != chosen.toFloat()) scope.launch { turn.snapTo(chosen.toFloat()) }
    // The names laid whole along the drum, once a size: the chosen one never cut short of the room.
    val endPx = with(density) { BlobStyle.end.roundToPx() }
    var room by remember { mutableIntStateOf(0) }
    val gap = with(density) { WheelStyle.gap.toPx() }
    val drum = remember(names, style, room, gap) { Drum.laid(names, room, gap) { name, most -> measurer.measure(name, style, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = most)) } }
    val drumNow by rememberUpdatedState(drum)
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
            .onSizeChanged { room = (it.width - 2 * endPx).coerceAtLeast(0) }
            .semantics {
                contentDescription = label
                stateDescription = said
            }
            .drawBehind {
                val end = BlobStyle.end.toPx()
                clipPath(squircle(Rect(Offset.Zero, size), min(BlobStyle.radius.toPx(), size.height / 2))) {
                    drawRect(face)
                    clipRect(end, 0f, size.width - end, size.height) {
                        // The names on their own layer, faded into the face at the chevrons as a drum turns them away.
                        val room = Rect(end, 0f, size.width - end, size.height)
                        drawContext.canvas.saveLayer(room, Paint())
                        val at = flung ?: turn.value
                        val here = drum.place(at)
                        for (k in drum.laid.indices) {
                            val off = k - at
                            if (abs(off) > WheelStyle.seen) continue
                            val laid = drum.laid[k]
                            val x = size.width / 2 + drum.centres[k] - here - laid.size.width / 2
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
                    // A finger on a wheel still turning stops it where it is, that turn's step ended before this one's begins.
                    spin[0]?.stop()
                    var dx = 0f
                    val grabbed = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over -> change.consume(); dx = over } ?: return@awaitEachGesture
                    val laid = drumNow
                    val start = held
                    val from = laid.place(start.toFloat())
                    var at = held
                    val speed = VelocityTracker()
                    speed.addPosition(grabbed.uptimeMillis, grabbed.position)
                    turning = true
                    grab()
                    val follow = { scope.launch { turn.snapTo(laid.option(from - dx).coerceIn(-0.4f, count - 0.6f)) } }
                    follow()
                    try {
                        horizontalDrag(grabbed.id) { change ->
                            dx += change.positionChange().x
                            speed.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            follow()
                            val now = laid.option(from - dx).roundToInt().coerceIn(0, count - 1)
                            if (now != at) {
                                at = now
                                haptics.tick()
                                pick(now)
                            }
                        }
                    } finally {
                        // A flick runs on through the options, each taken with its tick, in the same one step.
                        val options = -speed.calculateVelocity().x / laid.pitch(turn.value)
                        val mine = Spin {
                            flung?.let { at -> scope.launch { turn.snapTo(at) } }
                            flung = null
                            turning = false
                            release()
                        }
                        spin[0] = mine
                        mine.job = scope.launch {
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
                            mine.end()
                            turn.settleOn(at.toFloat(), reduced)
                        }.also { it.invokeOnCompletion { mine.end() } }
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

/** What a lifted hand leaves the wheel at: its flick running on, then its gesture let go, once, however the turn ends. */
private class Spin(private val release: () -> Unit) {
    var job: Job? = null
    private var over = false

    fun end() {
        if (over) return
        over = true
        release()
    }

    fun stop() {
        if (over) return
        end()
        job?.cancel()
    }
}

/** The names laid on the drum, each whole up to the room, and each one's centre along it from the first's. */
private class Drum(val laid: List<TextLayoutResult>, val centres: FloatArray, private val least: Float) {
    private val last = centres.size - 1

    /** Where option `at` stands along the drum, the end pitches carried on past either end. */
    fun place(at: Float): Float {
        if (last <= 0) return at * least
        val i = floor(at).toInt().coerceIn(0, last - 1)
        return centres[i] + (at - i) * (centres[i + 1] - centres[i])
    }

    /** The option standing at `x` along the drum. */
    fun option(x: Float): Float {
        if (last <= 0) return x / least
        var i = 0
        while (i < last - 1 && x > centres[i + 1]) i++
        return i + (x - centres[i]) / (centres[i + 1] - centres[i])
    }

    /** The drum's pitch about option `at`. */
    fun pitch(at: Float): Float = if (last <= 0) least else floor(at).toInt().coerceIn(0, last - 1).let { centres[it + 1] - centres[it] }

    companion object {
        /** `names` measured at most the room less its fades, `gap` apart and never closer than the least pitch. */
        fun laid(names: List<String>, room: Int, gap: Float, measure: (String, Int) -> TextLayoutResult): Drum {
            val least = (room * WheelStyle.pitch).coerceAtLeast(1f)
            if (room <= 0) return Drum(emptyList(), FloatArray(0), least)
            val most = (room * (1f - 2 * WheelStyle.fade)).roundToInt().coerceAtLeast(1)
            val laid = names.map { measure(it, most) }
            val centres = FloatArray(names.size)
            for (k in 1 until names.size) centres[k] = centres[k - 1] + max(least, laid[k - 1].size.width / 2f + gap + laid[k].size.width / 2f)
            return Drum(laid, centres, least)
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
