package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextOverflow

/**
 * A lesson or a whisper: a fact floating over the photo in the notice's veil, never a key's face, one line of `text`
 * led by `glyph`, which a check traced in replaces once `checked`. TalkBack hears `said`, the gesture in words.
 */
@Composable
fun Lesson(text: String, said: String, glyph: ImageVector?, modifier: Modifier = Modifier, checked: Boolean = false) {
    Row(
        modifier
            .clearAndSetSemantics {
                contentDescription = said
                liveRegion = LiveRegionMode.Polite
            }
            // The veil is drawn outside the width's spring, so it follows the capsule as it grows.
            .veil(DS.NoticeStyle.height / 2, float = true)
            .settleSize()
            .heightIn(min = DS.NoticeStyle.height)
            .padding(horizontal = DS.NoticeStyle.padding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null || checked) {
            // A check the capsule came with is whole; one that comes later traces itself in over the glyph it replaces.
            val came = remember { checked }
            Box(Modifier.size(DS.NoticeStyle.glyph)) {
                if (checked) Traced(Modifier.size(DS.NoticeStyle.glyph), whole = came)
                else if (glyph != null) Icon(glyph, Modifier.size(DS.NoticeStyle.glyph), DS.Ink.secondary)
            }
            Spacer(Modifier.width(DS.LessonStyle.gap))
        }
        Handover(text) { words ->
            BasicText(words, style = textStyle(TextRole.BODY, Tone.PRIMARY), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The check traced along its stroke on POP, held at its end, to the shape `Icons.check` draws; whole if `whole` or motion is off. */
@Composable
private fun Traced(modifier: Modifier, whole: Boolean, ink: Color = DS.Ink.secondary) {
    val traced by trace(whole)
    val path = remember { PathParser().parsePathString(CHECK).toPath() }
    val measure = remember { PathMeasure().apply { setPath(path, false) } }
    val part = remember { Path() }
    Canvas(modifier) {
        part.reset()
        measure.getSegment(0f, measure.length * traced.coerceIn(0f, 1f), part, true)
        // The glyph's own grid and stroke, so the traced check ends as the drawn one.
        scale(size.minDimension / GRID, pivot = Offset.Zero) {
            drawPath(part, ink, style = Stroke(STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private const val GRID = 24f
private const val STROKE = 1.5f

/** The ghost fingertip at `at`: a disc of ink, its halo fading to nothing past its edge, at `alpha`. */
fun DrawScope.ghost(at: Offset, alpha: Float) {
    if (alpha <= 0f) return
    val st = DS.LessonStyle
    val disc = st.ghost.toPx() / 2
    val reach = disc + st.halo.toPx()
    val ink = st.ghostInk
    val brush = Brush.radialGradient(0f to ink, disc / reach to ink, 1f to ink.copy(alpha = 0f), center = at, radius = reach)
    drawCircle(brush, reach, at, alpha = alpha)
}
