package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * What a word is: its face and size. SECTION is a block's title, TITLE a screen's, HEADING a mode's in the display face;
 * SCREEN and SHEET a screen's and a sheet's title in that face, MICRO a tag, BODY a row or a note, NUMBER a count read
 * as figures, each as wide as the others so a count turning never shifts.
 */
enum class TextRole { LABEL, VALUE, CAPTION, TITLE, SECTION, HEADING, BUTTON, NOTE, MICRO, BODY, SCREEN, SCREEN_WIDE, SHEET, NUMBER }

/** Its ink. */
enum class Tone { PRIMARY, SECONDARY, TERTIARY, ON_FILL, ON_LIGHT, ON_WARNING, SELECTED, WARNING, DESTRUCTIVE }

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
}

fun textStyle(role: TextRole, tone: Tone = Tone.PRIMARY, centred: Boolean = false): TextStyle = TextStyle(
    color = ink(tone),
    fontFamily = if (display(role)) DS.Type.brandFamily else DS.Type.family,
    fontWeight = when (role) {
        TextRole.HEADING, TextRole.SCREEN, TextRole.SCREEN_WIDE, TextRole.SHEET -> FontWeight.Black
        TextRole.BUTTON, TextRole.SECTION, TextRole.TITLE -> DS.Type.strong
        TextRole.MICRO, TextRole.NUMBER -> FontWeight.Medium
        else -> DS.Type.regular
    },
    fontSize = when (role) {
        TextRole.VALUE, TextRole.CAPTION -> DS.Type.value
        TextRole.TITLE -> DS.Type.title
        TextRole.SECTION -> DS.Type.section
        TextRole.HEADING -> DS.Type.heading
        TextRole.LABEL, TextRole.BUTTON, TextRole.NOTE, TextRole.NUMBER -> DS.Type.label
        TextRole.MICRO -> DS.Type.micro
        TextRole.BODY -> DS.Type.body
        TextRole.SCREEN -> DS.Type.screen
        TextRole.SCREEN_WIDE -> DS.Type.screenWide
        TextRole.SHEET -> DS.Type.sheetTitle
    },
    lineHeight = when (role) {
        TextRole.VALUE, TextRole.CAPTION -> DS.Type.captionLine
        TextRole.SECTION -> DS.Type.sectionLine
        TextRole.HEADING -> DS.Type.headingLine
        TextRole.NOTE -> DS.Type.noteLine
        TextRole.MICRO -> DS.Type.microLine
        TextRole.BODY -> DS.Type.bodyLine
        TextRole.SCREEN -> DS.Type.screenLine
        TextRole.SCREEN_WIDE -> DS.Type.screenWideLine
        TextRole.SHEET -> DS.Type.sheetTitleLine
        else -> TextUnit.Unspecified
    },
    textAlign = if (centred) TextAlign.Center else TextAlign.Start,
    fontFeatureSettings = if (role == TextRole.NUMBER) "tnum" else null,
)

private fun display(role: TextRole) = role == TextRole.HEADING || role == TextRole.SCREEN || role == TextRole.SCREEN_WIDE || role == TextRole.SHEET

/** The studio's words: every word on screen, its role setting the face and size, its tone the ink. */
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
    lines: Int = if (wrap) Int.MAX_VALUE else 1,
) {
    val style = textStyle(role, tone, centred).let { if (weight != null) it.copy(fontWeight = weight) else it }
    BasicText(
        text,
        modifier,
        style = style.copy(letterSpacing = tracking),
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
fun Engraved(text: String, modifier: Modifier = Modifier, role: TextRole = TextRole.SECTION) {
    val style = textStyle(role)
    val by = DS.SectionStyle.engrave
    Box(modifier) {
        BasicText(text, Modifier.offset(y = -by).clearAndSetSemantics {}, style = style.copy(color = DS.SectionStyle.groove), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(text, Modifier.offset(y = by).clearAndSetSemantics {}, style = style.copy(color = DS.SectionStyle.grooveLight), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** `ds::note`: a block's explanation at a label's size on a reading leading, in the warning's ink when it warns. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, warning: Boolean = false) {
    Label(text, modifier, role = TextRole.NOTE, tone = if (warning) Tone.WARNING else Tone.SECONDARY, wrap = true)
}

/** A screen's head at the gutters under its top: what the screen is part of, quiet, over its title. */
@Composable
fun Head(over: String, title: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().gutters().padding(vertical = DS.Rhythm.head),
        verticalArrangement = Arrangement.spacedBy(DS.Space.xxs),
    ) {
        Label(over, role = TextRole.VALUE, tone = Tone.SECONDARY)
        Label(title, role = TextRole.HEADING, wrap = true)
    }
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
