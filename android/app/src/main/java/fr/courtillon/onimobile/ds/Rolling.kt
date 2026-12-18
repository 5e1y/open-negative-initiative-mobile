package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import kotlin.math.max
import kotlin.math.roundToInt

/** One figure of a rolling count: its digit, and whether it is a leading zero that only holds the count's width. */
data class Figure(val digit: Int, val pad: Boolean)

/** The figures a count up to `total` is written on. */
fun digitsOf(total: Int): Int = max(total, 0).toString().length

/** `value` on `digits` figures, the highest first; on more when it does not fit. */
fun figures(value: Int, digits: Int): List<Figure> {
    val said = max(value, 0).toString()
    return List(max(digits - said.length, 0)) { Figure(0, true) } + said.map { Figure(it - '0', false) }
}

/** The turns each figure waits as `was` becomes `now`: one for every lower figure turning with it, none if it stays. */
fun cascade(was: List<Figure>, now: List<Figure>): List<Int> {
    val waits = IntArray(now.size)
    var turning = 0
    for (place in now.indices.reversed()) {
        val before = was.getOrNull(place - now.size + was.size)
        if (before?.digit != now[place].digit) waits[place] = turning++
    }
    return waits.toList()
}

/** A figure as it is drawn; its ink is its own, so a figure leaving keeps the ink it had. */
private data class Inked(val digit: Int, val ink: Color)

/**
 * A count turning over like a film counter: `value` on `digits` tabular figures of `style`, each rolling alone when it
 * changes, a higher one a beat after the lower. Leading zeros are white at `padAlpha`; `idle`, every figure is dim.
 */
@Composable
fun RollingDigits(value: Int, digits: Int, style: TextStyle, padAlpha: Float, idle: Boolean, modifier: Modifier = Modifier) {
    val t = PreparingStyle
    val face = remember(style) { style.copy(fontFeatureSettings = "tnum", textAlign = TextAlign.Center) }
    val measurer = rememberTextMeasurer()
    // Every figure stands in the widest one's box on the face's own baseline, so a turn moves nothing around it.
    val boxes = remember(face, measurer) { (0..9).map { measurer.measure("$it", face) } }
    val base = boxes[0].firstBaseline.roundToInt()
    val density = LocalDensity.current
    val (wide, tall) = with(density) { boxes.maxOf { it.size.width }.toDp() to boxes[0].size.height.toDp() }
    val travel = with(density) { t.rollTravel.roundToPx() }
    val still = reducedMotionStandIn()
    val now = figures(value, digits)
    val last = remember { arrayOf(now) }
    val waits = cascade(last[0], now)
    SideEffect { last[0] = now }
    Row(
        modifier.layout { measurable, constraints ->
            val placed = measurable.measure(constraints)
            layout(placed.width, placed.height, mapOf(FirstBaseline to base, LastBaseline to base)) { placed.place(0, 0) }
        },
    ) {
        now.forEachIndexed { place, figure ->
            // Keyed from the units up: a count gaining a figure keeps the others where they are.
            key(now.size - place) {
                val ink = when {
                    idle -> ink(Tone.SECONDARY)
                    figure.pad -> DS.Colour.white.copy(alpha = padAlpha)
                    else -> face.color
                }
                val wait = waits[place] * t.rollCascadeMs
                AnimatedContent(
                    Inked(figure.digit, ink),
                    Modifier.size(wide, tall),
                    transitionSpec = {
                        if (still) {
                            fadeIn(tween(t.rollStillMs, wait)) togetherWith fadeOut(tween(t.rollStillMs, wait))
                        } else {
                            val slide = tween<IntOffset>(t.rollMs, wait, FastOutSlowInEasing)
                            val fade = tween<Float>(t.rollMs, wait, FastOutSlowInEasing)
                            (slideInVertically(slide) { travel } + fadeIn(fade)) togetherWith
                                (slideOutVertically(slide) { -travel } + fadeOut(fade)) using SizeTransform(clip = false)
                        }
                    },
                    contentAlignment = Alignment.Center,
                    label = "figure",
                    contentKey = { it.digit },
                ) { shown -> BasicText("${shown.digit}", style = face.copy(color = shown.ink), softWrap = false, maxLines = 1) }
            }
        }
    }
}
