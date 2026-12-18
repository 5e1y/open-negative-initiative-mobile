package fr.courtillon.onimobile.ds

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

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

/**
 * A count on `digits` tabular figures of `style`: it changes in place, never rolls (direction §5.2). Leading zeros hold
 * the width in `ink2`; `idle`, every figure is `ink2`.
 */
@Composable
fun RollingDigits(value: Int, digits: Int, style: TextStyle, @Suppress("UNUSED_PARAMETER") padAlpha: Float, idle: Boolean, modifier: Modifier = Modifier) {
    val face = style.copy(fontFeatureSettings = DS.Type.figures)
    val text = buildAnnotatedString {
        for (figure in figures(value, digits)) {
            withStyle(SpanStyle(color = if (idle || figure.pad) DS.Colour.ink2 else face.color)) { append("${figure.digit}") }
        }
    }
    BasicText(text, modifier, style = face, softWrap = false, maxLines = 1)
}
