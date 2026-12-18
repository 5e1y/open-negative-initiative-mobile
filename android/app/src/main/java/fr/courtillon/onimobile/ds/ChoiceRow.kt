package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import fr.courtillon.onimobile.R
import kotlin.math.roundToInt

/**
 * A choice's cells in whole pixels, from each name's width with its air: what `room` has left is shared equally, the
 * odd pixels to the first cells; names that do not fit keep their widths, and the row scrolls.
 */
internal fun choiceCells(natural: List<Int>, room: Int): List<Int> {
    val spare = room - natural.sum()
    if (natural.isEmpty() || spare <= 0) return natural
    val each = spare / natural.size
    val odd = spare % natural.size
    return natural.mapIndexed { i, wide -> wide + each + if (i < odd) 1 else 0 }
}

/**
 * Where a row `total` wide scrolls in `room` so the cell at `start`, `wide`, shows whole with `air` either side: `now`
 * where that already holds, else the nearest place it does; a cell too wide for the room shows from its start.
 */
internal fun choiceScroll(start: Int, wide: Int, room: Int, total: Int, air: Int, now: Int): Int {
    val most = (total - room).coerceAtLeast(0)
    val least = start + wide + air - room
    val past = start - air
    return (if (least > past) past else now.coerceIn(least, past)).coerceIn(0, most)
}

/**
 * One choice among names of any length: the tabs' hollow, each name in its own cell, the keycap pill sliding to the
 * one taken; names that do not fit scroll. `departed`, what the chosen name laid has moved since: it reads with a plus.
 */
@Composable
fun ChoiceRow(
    names: List<String>,
    chosen: Int,
    modifier: Modifier = Modifier,
    departed: Boolean = false,
    enabled: Boolean = true,
    picked: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val still = reducedMotion()
    val moved = stringResource(R.string.modified)
    val plus = stringResource(R.string.choice_departed, names.getOrElse(chosen) { "" })
    val shown = if (departed && chosen in names.indices) names.mapIndexed { i, name -> if (i == chosen) plus else name } else names
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.BODY, Tone.SELECTED, centred = true)
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(DS.TabsStyle.height)
            .alpha(if (enabled) 1f else DS.State.disabled)
            .hollow(DS.TabsStyle.radius)
            .padding(DS.TabsStyle.inset),
    ) {
        val room = constraints.maxWidth
        val cells = remember(shown, room, density) {
            val pad = with(density) { ChoiceStyle.cellPad.roundToPx() }
            choiceCells(shown.map { measurer.measure(it, style, maxLines = 1).size.width + 2 * pad }, room)
        }
        val starts = remember(cells) { cells.runningFold(0) { at, wide -> at + wide } }
        val total = starts.last()
        val runs = total > room
        val air = with(density) { ChoiceStyle.air.roundToPx() }
        val aim = { now: Int -> if (chosen in cells.indices) choiceScroll(starts[chosen], cells[chosen], room, total, air, now) else now }
        // It opens with the chosen name whole in view, and brings there one chosen from elsewhere (Undo, a name half shown).
        val scroll = rememberScrollState(aim(0))
        LaunchedEffect(chosen, cells, room) {
            val to = aim(scroll.value)
            if (!runs || to == scroll.value) return@LaunchedEffect
            if (still) scroll.scrollTo(to) else scroll.animateScrollTo(to, Motion.reveal())
        }
        // The pill's place and width go together, so it stretches to a longer name as it slides.
        val at = animateFloatAsState(starts.getOrElse(chosen) { 0 }.toFloat(), Motion.pop<Float>().unless(still), label = "pill")
        val wide = animateFloatAsState(cells.getOrElse(chosen) { 0 }.toFloat(), Motion.pop<Float>().unless(still), label = "pill width")
        Row(
            Modifier
                .fillMaxSize()
                .then(if (runs) Modifier.clip(CircleShape).fadingEdges(scroll).horizontalScroll(scroll, enabled = enabled) else Modifier)
                .drawBehind {
                    // Its width changes every frame of the slide: one cap made, its middle stretched.
                    if (chosen in cells.indices) capSpan(DS.TabsStyle.pill, Offset(at.value, 0f), Size(wide.value, size.height), size.height / 2, vertical = false)
                },
        ) {
            cells.forEachIndexed { i, cell ->
                Box(
                    Modifier
                        .width(with(density) { cell.toDp() })
                        .fillMaxHeight()
                        .semantics {
                            role = Role.Tab
                            selected = i == chosen
                            if (departed && i == chosen) stateDescription = moved
                        }
                        .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) {
                            // Another name is a step of the choice, and so is the one departed from, laid back.
                            if (i != chosen || departed) haptics.tick()
                            picked(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    // The chosen name in the selection's white, the others faded to the unchosen ink, as the tabs'.
                    val ink by animateFloatAsState(
                        if (i == chosen) 1f else DS.TabsStyle.unchosen.alpha / DS.Ink.selected.alpha,
                        tween(DS.Motion.fadeInMs),
                        label = "ink",
                    )
                    Label(shown[i], Modifier.graphicsLayer { alpha = ink }, tone = Tone.SELECTED, centred = true)
                }
            }
        }
    }
}

/** The row's ends fading to the hollow's floor as far as names lie scrolled past them, a full fade a fade's width in. */
private fun Modifier.fadingEdges(scroll: ScrollState): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = ChoiceStyle.fade.toPx()
        val before = (scroll.value / fade).coerceIn(0f, 1f)
        val after = ((scroll.maxValue - scroll.value) / fade).coerceIn(0f, 1f)
        val tall = Size(fade, size.height)
        if (before > 0f) {
            val edge = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 1f - before), Color.Black), 0f, fade)
            drawRect(edge, Offset.Zero, tall, blendMode = BlendMode.DstIn)
        }
        if (after > 0f) {
            val edge = Brush.horizontalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - after)), size.width - fade, size.width)
            drawRect(edge, Offset(size.width - fade, 0f), tall, blendMode = BlendMode.DstIn)
        }
    }
