package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.cap
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The parameters under the photo, always in view: every dial on a rail, the one the hand turns in the lens between its
 * neighbours, its value and control in a capsule under it. A drag along the rail walks it as a vertical drag on the
 * photo does, a tap takes a dial. Upright the rail runs across; on its side, `vertical`, down a column.
 */
@Composable
internal fun Tuner(hand: Hand, m: RollModel, vertical: Boolean, modifier: Modifier = Modifier) {
    val st = DS.TunerStyle
    val density = LocalDensity.current
    SideEffect { hand.density = density.density }
    Lingers(hand)
    Column(modifier, verticalArrangement = Arranged.tuner) {
        DialRail(hand, m, vertical, Modifier.fillMaxWidth().then(if (vertical) Modifier.weight(1f) else Modifier.height(st.rail)))
        ReadoutBody(hand, m, Modifier.fillMaxWidth().padding(horizontal = if (vertical) DS.Space.none else DS.Touch.edge))
    }
}

/** Each dial's place along the rail, as last measured: where its word starts, how long it is, and the rail's length. */
private class RailPlaces {
    var starts = FloatArray(0)
    var lengths = FloatArray(0)
    var words = FloatArray(0)
    var viewport = 0f

    fun centre(i: Int): Float = starts[i] + lengths[i] / 2

    /** The point `at` dials along, met linearly between two. */
    fun along(at: Float, of: (Int) -> Float): Float {
        if (starts.isEmpty()) return 0f
        val a = floor(at).toInt().coerceIn(0, starts.lastIndex)
        val b = ceil(at).toInt().coerceIn(0, starts.lastIndex)
        return of(a) + (of(b) - of(a)) * (at - a)
    }

    /** The mean step from one dial's centre to the next, which a finger's travel is read against. */
    val step: Float get() = if (starts.size < 2) 1f else (centre(starts.lastIndex) - centre(0)) / starts.lastIndex
}

/**
 * Every dial's name in a row (a column on its side) sliding under a still lens, the owner's keycap, at its middle: the
 * dial in it semibold and white, its neighbours grey, an idle one fainter, a changed one dotted; both ends dissolve.
 */
@Composable
private fun DialRail(hand: Hand, m: RollModel, vertical: Boolean, modifier: Modifier) {
    val all = hand.all()
    if (all.isEmpty()) return Box(modifier)
    val st = DS.TunerStyle
    val haptics = LocalHaptics.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val current = hand.current(all)
    // Where the rail stands: on the hand's walk while it lists, else glided to the dial taken.
    val at = remember { motionShare(current.toFloat()) }
    LaunchedEffect(hand.listing, current) {
        if (hand.listing) snapshotFlow { hand.at }.collect { at.snapTo(it) }
        else at.settleOn(current.toFloat())
    }
    val lit by remember(all.size) { derivedStateOf { at.value.roundToInt().coerceIn(0, all.lastIndex) } }
    val places = remember { RailPlaces() }
    val (pad, blockGap, lensTall, dot, fade) = with(LocalDensity.current) {
        listOf(st.pad.toPx(), st.blockGap.toPx(), st.lens.toPx(), st.dot.toPx(), st.fade.toPx())
    }
    // The finger's travel read as the photo's walk: one dial's step along the rail is one row of the hand's.
    val rows = { travel: Float -> travel * DS.DialStyle.step.value * hand.density / places.step * if (!vertical && rtl) -1f else 1f }
    var travel = 0f
    val drag = rememberDraggableState { delta ->
        travel += delta
        hand.walk(rows(travel))
    }
    val word = textStyle(TextRole.BODY, Tone.SECONDARY)
    val litWord = textStyle(TextRole.BODY, Tone.PRIMARY, emphasis = true)
    val idleWord = textStyle(TextRole.BODY, Tone.TERTIARY)
    Layout(
        content = {
            all.forEachIndexed { i, d ->
                key(d.id) {
                    BasicText(
                        if (d.keyed) stringResource(R.string.dial_keyed, d.label, d.keys.joinToString(" / ") { it.label }) else d.label,
                        Modifier
                            .semantics { selected = i == lit }
                            .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab, onClickLabel = null) {
                                if (hand.listing || i == current) return@clickable
                                haptics.tick()
                                m.pick(d.id)
                            },
                        style = when {
                            i == lit -> litWord
                            d.idle -> idleWord
                            else -> word
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        modifier = modifier
            .draggable(
                drag,
                if (vertical) Orientation.Vertical else Orientation.Horizontal,
                onDragStarted = {
                    travel = 0f
                    hand.list()
                },
                onDragStopped = { velocity -> hand.chosen(rows(velocity)) },
            )
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val length = if (vertical) size.height else size.width
                val share = (fade / length).coerceIn(0f, 0.5f)
                val stops = arrayOf(0f to Color.Transparent, share to Color.Black, 1f - share to Color.Black, 1f to Color.Transparent)
                val mask = if (vertical) Brush.verticalGradient(*stops) else Brush.horizontalGradient(*stops)
                onDrawWithContent {
                    // The lens stays at the middle, as long as the words it holds, met between two as the rail slides.
                    val long = places.along(at.value) { places.lengths[it] }
                    val made = places.lengths.getOrElse(lit) { long }
                    val lens = if (vertical) Size(size.width, lensTall) else Size(long, lensTall)
                    val corner = Offset((size.width - lens.width) / 2, (size.height - lens.height) / 2)
                    cap(DS.Colour.lens, corner, lens, lensTall / 2, made = if (vertical) lens else Size(made, lensTall))
                    drawContent()
                    // A changed dial's dot before its word, in the word's own ink.
                    val shift = places.viewport / 2 - places.along(at.value) { places.centre(it) }
                    all.forEachIndexed { i, d ->
                        if (!d.departed || i >= places.starts.size) return@forEachIndexed
                        val c = shift + places.centre(i)
                        val ink = if (i == lit) DS.Ink.primary else DS.Ink.secondary
                        val beside = (if (vertical) size.width / 2 else c) - places.words[i] / 2 - pad / 2
                        val centre = Offset(if (rtl) size.width - beside else beside, if (vertical) c else size.height / 2)
                        drawCircle(ink, dot / 2, centre)
                    }
                    drawRect(mask, blendMode = BlendMode.DstIn)
                }
            },
    ) { words, constraints ->
        val across = if (vertical) constraints.maxWidth else constraints.maxHeight
        val loose = if (vertical) Constraints(maxWidth = (across - 4 * pad).roundToInt().coerceAtLeast(0))
        else Constraints(maxWidth = (constraints.maxWidth * st.widest).roundToInt())
        val laid = words.map { it.measure(loose) }
        val item = st.item.roundToPx().toFloat()
        val starts = FloatArray(laid.size)
        val lengths = FloatArray(laid.size)
        places.words = FloatArray(laid.size) { laid[it].width.toFloat() }
        var run = 0f
        laid.forEachIndexed { i, p ->
            if (i > 0 && all[i].block != all[i - 1].block) run += blockGap
            starts[i] = run
            lengths[i] = if (vertical) item else p.width + 2 * pad
            run += lengths[i]
        }
        places.starts = starts
        places.lengths = lengths
        places.viewport = (if (vertical) constraints.maxHeight else constraints.maxWidth).toFloat()
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Read here, the rail's slide lays the words again without composing them.
            val shift = places.viewport / 2 - places.along(at.value) { places.centre(it) }
            laid.forEachIndexed { i, p ->
                val c = shift + places.centre(i)
                if (c + lengths[i] < 0 || c - lengths[i] > places.viewport) return@forEachIndexed
                if (vertical) p.place((constraints.maxWidth - p.width) / 2, (c - p.height / 2f).roundToInt())
                else p.placeRelative((c - p.width / 2f).roundToInt(), (constraints.maxHeight - p.height) / 2)
            }
        }
    }
}
