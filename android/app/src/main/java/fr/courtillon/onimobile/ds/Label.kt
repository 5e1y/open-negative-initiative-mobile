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

/**
 * What a word is, a row of `DS.Type`: a tag, an edge print, meta, a label, a key, a section's title; in the display
 * face a sheet's title, a screen's or a roll's name, a big count, and the mark.
 */
enum class TextRole { MICRO, PRINT, CAPTION, BODY, KEY, HEADING, Z_TITLE, Z_SCREEN, Z_FIGURE, MARK }

/** Its ink. */
enum class Tone { PRIMARY, SECONDARY, TERTIARY, ON_FILL, ON_LIGHT, ON_WARNING, SELECTED, WARNING, DESTRUCTIVE, ACCENT }

fun ink(tone: Tone): Color = when (tone) {
    Tone.PRIMARY -> DS.Ink.primary
    Tone.SECONDARY -> DS.Ink.secondary
    Tone.TERTIARY -> DS.Ink.tertiary
    Tone.ON_FILL -> DS.Ink.onFill
    Tone.ON_LIGHT -> DS.Ink.onLight
    Tone.ON_WARNING -> DS.Ink.onWarning
    Tone.SELECTED -> DS.Ink.selected
    Tone.WARNING -> DS.Signal.warning
    Tone.DESTRUCTIVE -> DS.Signal.destructive
    Tone.ACCENT -> DS.Signal.accent
}

/** The role's token; a screen's title a step less tall on a phone on its side. */
@Composable
@ReadOnlyComposable
fun token(role: TextRole): TextStyle = when (role) {
    TextRole.MICRO -> DS.Type.micro
    TextRole.PRINT -> DS.Type.print
    TextRole.CAPTION -> DS.Type.caption
    TextRole.BODY -> DS.Type.body
    TextRole.KEY -> DS.Type.key
    TextRole.HEADING -> DS.Type.heading
    TextRole.Z_TITLE -> DS.Type.zTitle
    TextRole.Z_SCREEN -> LocalConfiguration.current.let { if (it.screenWidthDp > it.screenHeightDp) DS.Type.zScreenWide else DS.Type.zScreen }
    TextRole.Z_FIGURE -> DS.Type.zFigure
    TextRole.MARK -> DS.Type.mark
}

/**
 * `role` in `tone`'s ink at the screen's font scale, clamped. `emphasis` sets a regular role's words in Medium; `caps`
 * spaces capitals and sets figures to their height, the words themselves written in capitals by their source.
 */
@Composable
@ReadOnlyComposable
fun textStyle(
    role: TextRole,
    tone: Tone = Tone.PRIMARY,
    centred: Boolean = false,
    emphasis: Boolean = false,
    caps: Boolean = false,
): TextStyle {
    val base = DS.Type.clamped(token(role))
    val regular = base.fontWeight == null || base.fontWeight!! < DS.Type.emphasis
    return base.merge(
        TextStyle(
            color = ink(tone),
            fontWeight = if (emphasis && regular) DS.Type.emphasis else null,
            letterSpacing = if (caps) DS.Type.capsTrack else TextUnit.Unspecified,
            fontFeatureSettings = if (caps) DS.Type.caps else null,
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
    tone: Tone = Tone.PRIMARY,
    centred: Boolean = false,
    wrap: Boolean = false,
    emphasis: Boolean = false,
    caps: Boolean = false,
    lines: Int = if (wrap) Int.MAX_VALUE else 1,
) {
    BasicText(
        text,
        modifier,
        style = textStyle(role, tone, centred, emphasis, caps),
        maxLines = lines,
        softWrap = wrap || lines > 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A block's title engraved as a camera's marking (`ds::engraved`): its groove's shade a line above the words, its lit
 * edge a line below, the words over both.
 */
@Composable
fun Engraved(text: String, modifier: Modifier = Modifier, role: TextRole = TextRole.HEADING) {
    val style = textStyle(role)
    val by = DS.SectionStyle.engrave
    Box(modifier) {
        BasicText(text, Modifier.offset(y = -by).clearAndSetSemantics {}, style = style.copy(color = DS.SectionStyle.groove), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(text, Modifier.offset(y = by).clearAndSetSemantics {}, style = style.copy(color = DS.SectionStyle.grooveLight), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** `ds::note`: a block's explanation in body words, in the warning's ink when it warns. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, warning: Boolean = false) {
    Label(text, modifier, role = TextRole.BODY, tone = if (warning) Tone.WARNING else Tone.SECONDARY, wrap = true)
}

/** A screen's head at the gutters under its top: what the screen is part of, quiet, over its title; a state `beside` it. */
@Composable
fun Head(over: String, title: String, modifier: Modifier = Modifier, beside: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().gutters().padding(vertical = DS.Rhythm.head),
        verticalArrangement = Arrangement.spacedBy(DS.Space.xxs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label(over, role = TextRole.CAPTION, tone = Tone.SECONDARY)
            beside()
        }
        Label(title, role = TextRole.Z_SCREEN, wrap = true)
    }
}

/**
 * ONI's mark over its tagline in sentence case, a breath of air between its letters; `compact`, the mark smaller. The
 * tagline lies in `room` under the mark, and fades out while `quiet`.
 */
@Composable
fun Masthead(tagline: String, modifier: Modifier = Modifier, compact: Boolean = false, quiet: Boolean = false, room: Modifier = Modifier) {
    val mark = DS.Type.clamped(if (compact) DS.Type.markCompact else DS.Type.mark)
    val seen by fade(!quiet)
    Column(modifier) {
        BasicText(MARK, style = mark.copy(color = DS.Ink.primary), maxLines = 1)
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
        style = textStyle(TextRole.CAPTION, Tone.TERTIARY).copy(letterSpacing = DS.Type.taglineTrack),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** ONI's mark in the title face at `size`, `track` between its letters: Home's, sized to its place. */
@Composable
fun Mark(size: TextUnit, track: TextUnit, modifier: Modifier = Modifier) {
    BasicText(MARK, modifier, style = DS.Type.mark.copy(fontSize = size, lineHeight = size, letterSpacing = track, color = DS.Ink.primary), maxLines = 1)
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
