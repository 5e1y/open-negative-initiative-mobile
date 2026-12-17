package fr.courtillon.onimobile.ds

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import uniffi.oni_mobile_ffi.Readout

/** What a figure is, a figure row of `DS.Type`: a tag's share, a value among words, the carousel's lit value, a big count. */
enum class FigureRole { MICRO, BODY, LIT, Z_FIGURE }

/** The role's token at the screen's font scale, clamped as its role is. */
@Composable
@ReadOnlyComposable
fun figureStyle(role: FigureRole): TextStyle = DS.Type.clamped(
    when (role) {
        FigureRole.MICRO -> DS.Type.microFigure
        FigureRole.BODY -> DS.Type.figure
        FigureRole.LIT -> DS.Type.headingLit
        FigureRole.Z_FIGURE -> DS.Type.zFigure
    },
)

/** The space the engine sets between a figure and its unit. */
const val UNIT_SPACE = "\u202F"

/**
 * The engine's readout: its lean in secondary ink, then its value, tertiary at rest and primary off it, and its unit in
 * secondary. Value and unit sit right in a box as wide as `widest` reads, so neither edge moves as it turns.
 */
@Composable
fun Figure(readout: Readout, modifier: Modifier = Modifier, role: FigureRole = FigureRole.BODY) {
    val number by animateColorAsState(
        ink(if (readout.atRest) Tone.TERTIARY else Tone.PRIMARY),
        tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing),
        label = "figure",
    )
    val style = figureStyle(role)
    val joiner = if (readout.spaced) UNIT_SPACE else ""
    val unit = ink(Tone.SECONDARY)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(DS.FigureStyle.lean), verticalAlignment = Alignment.CenterVertically) {
        readout.lean?.let { BasicText(it, style = style.copy(color = unit), maxLines = 1, softWrap = false) }
        Boxed(readout.widest + joiner + readout.unit, style) {
            BasicText(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = number)) { append(readout.value) }
                    withStyle(SpanStyle(color = unit)) { append(joiner + readout.unit) }
                },
                style = style.copy(textAlign = TextAlign.End),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * A figure the phone counts itself, a count, a share or a time, in `tone`; it sits right in a box as wide as `widest`,
 * the same format at its most, reads.
 */
@Composable
fun Figure(text: String, widest: String, modifier: Modifier = Modifier, role: FigureRole = FigureRole.BODY, tone: Tone = Tone.PRIMARY) {
    val style = figureStyle(role)
    Boxed(widest, style, modifier) {
        BasicText(text, style = style.copy(color = ink(tone), textAlign = TextAlign.End), maxLines = 1, softWrap = false)
    }
}

/** `content` at the end of a box measured once from `widest` in `style`, so its edges hold from the first frame on. */
@Composable
private fun Boxed(widest: String, style: TextStyle, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0]
    val wide = remember(widest, style, density, locale) {
        with(density) { measurer.measure(widest, style, maxLines = 1, softWrap = false).size.width.toDp() }
    }
    Box(modifier.widthIn(min = wide), contentAlignment = Alignment.CenterEnd) { content() }
}
