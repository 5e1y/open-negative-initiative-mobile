package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.core.VisibilityThreshold

/**
 * A lesson or a whisper: a fact floating over the photo in the notice's veil, never a key's face, one line of `text`
 * led by `glyph`, which a check traced in replaces once `checked`. TalkBack hears `said`, the gesture in words.
 */
@Composable
fun Lesson(text: String, said: String, glyph: ImageVector?, modifier: Modifier = Modifier, checked: Boolean = false) {
    val st = DS.LessonStyle
    Row(
        modifier
            .clearAndSetSemantics {
                contentDescription = said
                liveRegion = LiveRegionMode.Polite
            }
            // The veil is drawn outside the width's spring, so it follows the capsule as it grows.
            .veil(st.height / 2, float = true)
            .animateContentSize(spring(st.settleDamping, st.settleStiffness, IntSize.VisibilityThreshold))
            .heightIn(min = st.height)
            .padding(horizontal = st.pad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null || checked) {
            // A check the capsule came with is whole; one that comes later traces itself in over the glyph it replaces.
            val came = remember { checked }
            Box(Modifier.size(st.glyph)) {
                if (checked) Traced(Modifier.size(st.glyph), whole = came)
                else if (glyph != null) Icon(glyph, Modifier.size(st.glyph))
            }
            Spacer(Modifier.width(st.gap))
        }
        AnimatedContent(
            text,
            transitionSpec = { fadeIn(tween(st.handoverMs, easing = LinearOutSlowInEasing)) togetherWith fadeOut(tween(DS.Motion.fadeOutMs)) },
            label = "words",
        ) { words ->
            BasicText(words, style = textStyle(TextRole.LABEL, Tone.PRIMARY), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The check traced along its stroke on POP, held at its end, to the shape `Icons.check` draws; whole if `whole` or motion is off. */
@Composable
private fun Traced(modifier: Modifier, whole: Boolean, ink: Color = DS.Ink.secondary) {
    val st = DS.LessonStyle
    val still = whole || reducedMotion()
    val traced = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { traced.animateTo(1f, spring(st.popDamping, st.popStiffness)) }
    val path = remember { PathParser().parsePathString(CHECK).toPath() }
    val measure = remember { PathMeasure().apply { setPath(path, false) } }
    val part = remember { Path() }
    Canvas(modifier) {
        part.reset()
        measure.getSegment(0f, measure.length * traced.value.coerceIn(0f, 1f), part, true)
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
