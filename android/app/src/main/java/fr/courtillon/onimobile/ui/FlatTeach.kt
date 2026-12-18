package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.FlatDiagramStyle
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.round

/**
 * What the photo of the light does, drawn: uneven light, an arrow, even light. With `none` chosen the right tile turns
 * back to uneven and the arrow dims. One drawing, scaled to the room it is given and centred in it.
 */
@Composable
fun FlatDiagram(none: Boolean, modifier: Modifier = Modifier) {
    val st = FlatDiagramStyle
    // The first frame stands on its target: only a change of the choice hands over.
    val uneven by animateFloatAsState(if (none) 1f else 0f, tween(st.handoverMs, easing = LinearOutSlowInEasing), label = "flat")
    val said = stringResource(if (none) R.string.flat_diagram_none else R.string.flat_diagram)
    Canvas(modifier.size(st.width, st.height).semantics { contentDescription = said; role = Role.Image }) {
        val scale = min(size.width / st.width.toPx(), size.height / st.height.toPx())
        // Whole pixels, so the tiles' edges are sharp and the arrow lies centred between them.
        val tile = Size(round(st.tileWidth.toPx() * scale), round(st.tileHeight.toPx() * scale))
        val gap = round(st.tileGap.toPx() * scale)
        val left = Offset(round((size.width - 2 * tile.width - gap) / 2), round((size.height - tile.height) / 2))
        val right = left + Offset(tile.width + gap, 0f)
        val corner = CornerRadius(st.tileRadius.toPx() * scale)
        // The fall-off reaches its darkest grey at the tile's corners exactly.
        val vignette = { at: Offset ->
            Brush.radialGradient(listOf(st.centre, st.corner), at + Offset(tile.width / 2, tile.height / 2), hypot(tile.width, tile.height) / 2)
        }
        drawRoundRect(vignette(left), left, tile, corner)
        drawRoundRect(st.even, right, tile, corner)
        if (uneven > 0f) drawRoundRect(vignette(right), right, tile, corner, alpha = uneven)

        val ink = lerp(st.arrow, st.arrowOff, uneven)
        val stroke = st.arrowStroke.toPx() * scale
        val middle = Offset(left.x + tile.width + gap / 2, left.y + tile.height / 2)
        val tail = middle - Offset(st.arrowLength.toPx() * scale / 2, 0f)
        val tip = middle + Offset(st.arrowLength.toPx() * scale / 2, 0f)
        val head = st.arrowHead.toPx() * scale
        drawLine(ink, tail, tip, stroke, StrokeCap.Round)
        drawLine(ink, tip, tip + Offset(-head, -head), stroke, StrokeCap.Round)
        drawLine(ink, tip, tip + Offset(-head, head), stroke, StrokeCap.Round)
    }
}

/** The sheet's body: the diagram drawn larger, on the roll's own choice, then why, how and that it is optional. */
@Composable
fun FlatWhy(m: RollModel, modifier: Modifier = Modifier) {
    val st = FlatDiagramStyle
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(st.paragraph)) {
        FlatDiagram(m.flat == null, Modifier.size(st.bigWidth, st.bigHeight).align(Alignment.CenterHorizontally))
        for (paragraph in listOf(R.string.flat_why_1, R.string.flat_why_2, R.string.flat_why_3)) Note(stringResource(paragraph))
    }
}
