package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/** What a word is, a role of `DS.Type`: Caption, Body, Body Medium (LABEL), Title, Headline. */
enum class TextRole { CAPTION, BODY, LABEL, TITLE, HEADLINE }

/** Its ink: `ink`, `ink2`, `inkOff`, near black on the accent, the ground on a red key, the two signals. */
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

/**
 * A word on a ground that never grows with the type: whole on its one line, drawn smaller once it is wider than its place;
 * `lined`, a few words one under the other, smaller only once the longest is.
 */
fun Modifier.shrinks(lined: Boolean = false): Modifier = layout { it, c ->
    val word = it.measure(if (lined && c.hasBoundedWidth) Constraints(maxWidth = maxOf(c.maxWidth, it.minIntrinsicWidth(c.maxHeight))) else Constraints(maxHeight = c.maxHeight))
    val k = if (c.hasBoundedWidth) minOf(1f, c.maxWidth.toFloat() / word.width.coerceAtLeast(1)) else 1f
    layout((word.width * k).toInt(), (word.height * k).toInt()) { word.shrunk(this, 0f, k) }
}

/** Lays it at `x` on the first line, `k` of its size. */
internal fun Placeable.shrunk(scope: Placeable.PlacementScope, x: Float, k: Float) = with(scope) {
    placeWithLayer(0, 0) {
        transformOrigin = TransformOrigin(0f, 0f)
        translationX = x
        scaleX = k
        scaleY = k
    }
}
