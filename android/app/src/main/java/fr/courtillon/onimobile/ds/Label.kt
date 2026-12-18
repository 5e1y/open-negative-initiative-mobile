package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer

/** What a word is, a role of `DS.Type`: Caption, Body, Body Medium (LABEL), Title, Headline; the Mark alone apart. */
enum class TextRole { CAPTION, BODY, LABEL, TITLE, HEADLINE, MARK }

/** Its ink: `ink`, `ink2`, `inkOff`, white on the accent, the ground on `ink` (a snackbar), the two signals. */
enum class Tone { INK, INK2, OFF, ON_ACCENT, ON_INK, WARNING, DESTRUCTIVE }

fun ink(tone: Tone): Color = when (tone) {
    Tone.INK -> DS.Colour.ink
    Tone.INK2 -> DS.Colour.ink2
    Tone.OFF -> DS.Colour.inkOff
    Tone.ON_ACCENT -> DS.Colour.onAccent
    Tone.ON_INK -> DS.Colour.ground
    Tone.WARNING -> DS.Colour.warning
    Tone.DESTRUCTIVE -> DS.Colour.destructive
}

/** The role's token. */
@Composable
@ReadOnlyComposable
fun token(role: TextRole): TextStyle = when (role) {
    TextRole.CAPTION -> DS.Type.caption
    TextRole.BODY -> DS.Type.body
    TextRole.LABEL -> DS.Type.bodyMedium
    TextRole.TITLE -> DS.Type.title
    TextRole.HEADLINE -> DS.Type.headline
    TextRole.MARK -> DS.Type.markStyle()
}

/** `role` in `tone`'s ink; `emphasis` sets a Regular role in Medium; `figures` makes a live readout's digits tabular. */
@Composable
@ReadOnlyComposable
fun textStyle(
    role: TextRole,
    tone: Tone = Tone.INK,
    centred: Boolean = false,
    emphasis: Boolean = false,
    figures: Boolean = false,
): TextStyle {
    val base = if (figures) DS.Type.tabular(token(role)) else token(role)
    val regular = base.fontWeight == null || base.fontWeight!! < DS.Type.emphasis
    return base.merge(
        TextStyle(
            color = ink(tone),
            fontWeight = if (emphasis && regular) DS.Type.emphasis else null,
            textAlign = if (centred) TextAlign.Center else TextAlign.Start,
        ),
    )
}

/** The studio's words: every word on screen, its role setting the face and size, its tone the ink. */
@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    role: TextRole = TextRole.BODY,
    tone: Tone = Tone.INK,
    centred: Boolean = false,
    wrap: Boolean = false,
    emphasis: Boolean = false,
    lines: Int = if (wrap) Int.MAX_VALUE else 1,
    figures: Boolean = false,
) {
    val heading = role == TextRole.TITLE || role == TextRole.HEADLINE
    BasicText(
        text,
        if (heading) modifier.semantics { heading() } else modifier,
        style = textStyle(role, tone, centred, emphasis, figures),
        maxLines = lines,
        softWrap = wrap || lines > 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A section's title: Title in `ink`, announced as a heading. */
@Composable
fun Engraved(text: String, modifier: Modifier = Modifier, role: TextRole = TextRole.TITLE) {
    Label(text, modifier, role = role)
}

/** `ds::note`: a block's explanation in body words, in the warning's ink when it warns. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, warning: Boolean = false) {
    Label(text, modifier, role = TextRole.BODY, tone = if (warning) Tone.WARNING else Tone.INK2, wrap = true)
}

/** A screen's head at the gutters under its top: what the screen is part of, quiet, over its title; a state `beside` it. */
@Composable
fun Head(over: String, title: String, modifier: Modifier = Modifier, beside: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().gutters().padding(vertical = DS.Rhythm.content),
        verticalArrangement = Arrangement.spacedBy(DS.Space.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label(over, role = TextRole.CAPTION, tone = Tone.INK2)
            beside()
        }
        Label(title, role = TextRole.HEADLINE, wrap = true)
    }
}

/**
 * ONI's mark over its tagline in sentence case, a breath of air between its letters; `compact`, the mark smaller. The
 * tagline lies in `room` under the mark, and fades out while `quiet`.
 */
@Composable
fun Masthead(tagline: String, modifier: Modifier = Modifier, compact: Boolean = false, quiet: Boolean = false, room: Modifier = Modifier) {
    val mark = DS.Type.markStyle()
    val seen by fade(!quiet)
    Column(modifier) {
        BasicText(MARK, style = mark.copy(color = DS.Colour.ink), maxLines = 1)
        Box(room) {
            Tagline(tagline, Modifier.graphicsLayer { alpha = seen })
        }
    }
}

/** The mark's word, a name in every language. */
private const val MARK = "ONI"

/** The tagline in sentence case, a breath of air between its letters. */
@Composable
fun Tagline(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier,
        style = textStyle(TextRole.CAPTION, Tone.INK2),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** ONI's mark, the one word in the display face: Home's. */
@Composable
fun Mark(modifier: Modifier = Modifier) {
    BasicText(MARK, modifier, style = DS.Type.markStyle().copy(color = DS.Colour.ink), maxLines = 1)
}
/** `long` if it fits on one line of `style` within `maxWidth`, else `short`: a key's words are cut to a shorter verb, never to an ellipsis. */
@Composable
fun fittingLabel(long: String, short: String, style: TextStyle, maxWidth: Dp): String {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val room = with(density) { maxWidth.roundToPx() }
    return remember(long, short, style, room, density) {
        val wide = measurer.measure(long, style, maxLines = 1, softWrap = false, density = density).size.width
        if (wide <= room) long else short
    }
}
