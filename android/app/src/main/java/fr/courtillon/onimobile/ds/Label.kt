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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

/** What a word is: its face and size. SECTION is a block's title, TITLE a screen's, HEADING a mode's in the display face. */
enum class TextRole { LABEL, VALUE, CAPTION, TITLE, SECTION, HEADING, BUTTON, NOTE }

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

fun textStyle(role: TextRole, tone: Tone = Tone.PRIMARY, centred: Boolean = false): TextStyle = TextStyle(
    color = ink(tone),
    fontFamily = if (role == TextRole.HEADING) DS.Type.brandFamily else DS.Type.family,
    fontWeight = when (role) {
        TextRole.HEADING -> FontWeight.Black
        TextRole.BUTTON, TextRole.SECTION, TextRole.TITLE -> DS.Type.strong
        else -> DS.Type.regular
    },
    fontSize = when (role) {
        TextRole.VALUE, TextRole.CAPTION -> DS.Type.value
        TextRole.TITLE -> DS.Type.title
        TextRole.SECTION -> DS.Type.section
        TextRole.HEADING -> DS.Type.heading
        TextRole.LABEL, TextRole.BUTTON, TextRole.NOTE -> DS.Type.label
    },
    lineHeight = when (role) {
        TextRole.VALUE, TextRole.CAPTION -> DS.Type.captionLine
        TextRole.SECTION -> DS.Type.sectionLine
        TextRole.HEADING -> DS.Type.headingLine
        TextRole.NOTE -> DS.Type.noteLine
        else -> TextUnit.Unspecified
    },
    textAlign = if (centred) TextAlign.Center else TextAlign.Start,
)

/** The studio's words: every word on screen, its role setting the face and size, its tone the ink, its `figures` tabular. */
@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    role: TextRole = TextRole.LABEL,
    tone: Tone = Tone.PRIMARY,
    centred: Boolean = false,
    wrap: Boolean = false,
    tracking: TextUnit = TextUnit.Unspecified,
    weight: FontWeight? = null,
    figures: Boolean = false,
) {
    val style = textStyle(role, tone, centred).let { if (weight != null) it.copy(fontWeight = weight) else it }
    BasicText(
        if (figures) tabular(text) else AnnotatedString(text),
        modifier,
        style = style.copy(letterSpacing = tracking),
        maxLines = if (wrap) Int.MAX_VALUE else 1,
        softWrap = wrap,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A block's title engraved as a camera's marking (`ds::engraved`): its groove's shade a line above the words, its lit
 * edge a line below, the words over both.
 */
@Composable
fun Engraved(text: String, modifier: Modifier = Modifier, role: TextRole = TextRole.SECTION) {
    val style = textStyle(role)
    val by = DS.SectionStyle.engrave
    Box(modifier) {
        BasicText(text, Modifier.offset(y = -by).clearAndSetSemantics {}, style = style.copy(color = DS.SectionStyle.groove), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(text, Modifier.offset(y = by).clearAndSetSemantics {}, style = style.copy(color = DS.SectionStyle.grooveLight), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** `text` with its figures tabular, so dates and counts line up from one line to the next; its words and spaces as set. */
fun tabular(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    Regex("""\d+""").findAll(text).forEach { addStyle(SpanStyle(fontFeatureSettings = "tnum"), it.range.first, it.range.last + 1) }
}

/** `ds::note`: a block's explanation at a label's size on a reading leading, in the warning's ink when it warns. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, warning: Boolean = false) {
    Label(text, modifier, role = TextRole.NOTE, tone = if (warning) Tone.WARNING else Tone.SECONDARY, wrap = true)
}

/** A screen's head at the gutters under its top: what the screen is part of, quiet, over its title; a state `beside` it. */
@Composable
fun Head(over: String, title: String, modifier: Modifier = Modifier, beside: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().gutters().padding(vertical = DS.Rhythm.head),
        verticalArrangement = Arrangement.spacedBy(DS.Space.xxs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label(over, role = TextRole.VALUE, tone = Tone.SECONDARY)
            beside()
        }
        Label(title, role = TextRole.HEADING, wrap = true)
    }
}
