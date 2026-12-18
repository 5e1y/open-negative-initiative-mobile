package fr.courtillon.onimobile.ds

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign

/** Words printed on the film's edge, `TextRole.CAPTION`: one line, never cut, every figure as wide as the next. */
@Composable
fun Print(text: String, modifier: Modifier = Modifier, ink: Color = DS.Colour.ink2) {
    val style = textStyle(TextRole.CAPTION).copy(color = ink, fontFeatureSettings = DS.Type.figures, textAlign = TextAlign.Center)
    BasicText(text, modifier, style = style, maxLines = 1, softWrap = false)
}
