package fr.courtillon.onimobile.ds

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** A film's edge print: small figures every one as wide as the next, a little apart, as a rebate numbers its frames. */
object PrintStyle {
    val size = 10.sp
    val line = 12.sp
    val weight = FontWeight.Medium
    val tracking = 0.04.em
    const val figures = "tnum"
}

/** Words printed on the film's edge, `TextRole.PRINT`: one line, never cut. */
@Composable
fun Print(text: String, modifier: Modifier = Modifier, ink: Color = DS.StripStyle.printInk) {
    val style = textStyle(TextRole.PRINT).copy(
        color = ink,
        letterSpacing = PrintStyle.tracking,
        fontFeatureSettings = PrintStyle.figures,
        textAlign = TextAlign.Center,
    )
    BasicText(text, modifier, style = style, maxLines = 1, softWrap = false)
}
