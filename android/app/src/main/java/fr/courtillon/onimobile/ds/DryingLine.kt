package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** How far print `k` leans while the line stands at `line` and its weight trails at `hung`, both in prints: more as it lags. */
fun hangs(k: Int, line: Float, hung: Float): Float {
    val s = DarkroomStyle
    // No two prints weigh the same, so they never swing as one.
    val own = 0.8f + 0.4f * ((k * 37 % 11) / 10f)
    return ((line - hung) * s.swing * own).coerceIn(-s.swingMost, s.swingMost)
}

/**
 * An export under way: its prints pegged on a wire, the one being made at the middle, coming up in white paper by `stage`
 * of its own work; as each is `done` the line is drawn along and they swing, those made drying to its left.
 */
@Composable
fun DryingLine(count: Int, done: Int, stage: Float, modifier: Modifier = Modifier, picture: (Int) -> ImageBitmap?) {
    val s = DarkroomStyle
    val at = done.coerceIn(0, (count - 1).coerceAtLeast(0))
    val whole = done >= count
    val still = stillPicture()
    val reduced = reducedMotion()
    // The first print is drawn in too, from the line's end.
    val line = remember { motionShare(if (still) at.toFloat() else at - 1f) }
    val hung = remember { motionShare(if (still) at.toFloat() else at - 1f) }
    LaunchedEffect(at) {
        coroutineScope {
            launch { line.settleOn(at.toFloat(), reduced) }
            launch { hung.springTo(at.toFloat(), s.swingDamping, s.swingStiffness, reduced) }
        }
    }
    val made = remember(at) { motionShare(if (still) stage else 0f) }
    LaunchedEffect(at, stage, whole) { made.settleOn(if (whole) 1f else stage) }
    val pictured by rememberUpdatedState(picture)
    Spacer(
        modifier.fillMaxWidth().height(s.line).fadeEnds(vertical = false, 1f, 1f, reach = DS.Space.l)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(((done + stage) / count.coerceAtLeast(1)).coerceIn(0f, 1f), 0f..1f) }
            .drawWithCache {
                val wire = Path()
                val half = size.width / 2
                val top = s.wireTop.toPx()
                val sag = s.sag.toPx()
                fun low(x: Float): Float = ((x - half) / half).let { top + sag * (1f - it * it) }
                wire.moveTo(0f, top)
                // One parabola: its control stands twice the sag down.
                wire.quadraticBezierTo(half, top + sag * 2, size.width, top)
                val pitch = s.printPitch.toPx()
                val around = ceil(half / pitch).toInt() + 1
                onDrawBehind {
                    drawPath(wire, DS.Colour.switchOn, style = Stroke(s.wire.toPx()))
                    val l = line.value
                    val h = hung.value
                    val from = (floor(l).toInt() - around).coerceAtLeast(0)
                    // Nothing past the one being made: the next sheet is still in its box.
                    for (k in from..at) {
                        val x = half + (k - l) * pitch
                        val share = if (k < at) 1f else made.value
                        // The sheet being hung comes up from under the line as it reaches the middle.
                        val up = (1f - (k - l)).coerceIn(0f, 1f)
                        hungPrint(pictured(k), Offset(x, low(x)), hangs(k, l, h), share, up)
                    }
                }
            },
    )
}

/** One print hung at `peg`, leaning by `lean`: white paper its photo comes up on by `made`, `up` of the way to its place. */
private fun DrawScope.hungPrint(photo: ImageBitmap?, peg: Offset, lean: Float, made: Float, up: Float) {
    val s = DarkroomStyle
    val most = s.print.toPx()
    val aspect = photo?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: PileStyle.drawnAspect
    val paper = if (aspect >= 1f) Size(most, most / aspect) else Size(most * aspect, most)
    val drop = (1f - up) * most * 0.6f
    val border = PileStyle.printBorder.toPx()
    val round = CornerRadius(border)
    rotate(lean, peg) {
        val sheet = Rect(Offset(peg.x - paper.width / 2, peg.y + s.pegOver.toPx() + drop), paper)
        // Its shade on the wall behind, falling away as it swings out.
        for (k in 1..3) {
            val spread = border * k
            drawRoundRect(DS.Colour.black, Offset(sheet.left - spread / 2 - lean * border * 0.15f, sheet.top + spread), Size(sheet.width + spread, sheet.height + spread), CornerRadius(border + spread), alpha = up * s.hungShade / k)
        }
        drawRoundRect(PileStyle.printEdge, sheet.topLeft, sheet.size, round, alpha = up)
        if (photo != null && made > 0f) fill(photo, sheet.deflate(border), null, made * up)
        // Glossy paper: the lamp's light slides across it with the swing.
        val x = sheet.center.x + lean / s.swingMost * sheet.width * 0.6f
        val lit = DS.Colour.white.copy(alpha = s.sheen * up)
        val clear = lit.copy(alpha = 0f)
        drawRoundRect(Brush.linearGradient(0f to clear, 0.5f to lit, 1f to clear, start = Offset(x - sheet.width * 0.3f, sheet.top), end = Offset(x + sheet.width * 0.3f, sheet.top + sheet.height * 0.35f)), sheet.topLeft, sheet.size, round)
        val w = s.pegWidth.toPx()
        val h = s.pegHeight.toPx()
        val top = peg.y - h * 0.45f
        drawRoundRect(s.wood, Offset(peg.x - w / 2, top), Size(w, h), CornerRadius(w * 0.25f), alpha = up)
        drawRoundRect(s.woodDeep, Offset(peg.x + w * 0.12f, top), Size(w * 0.38f, h), CornerRadius(w * 0.2f), alpha = up)
        drawRoundRect(s.spring, Offset(peg.x - w * 0.62f, peg.y - w * 0.18f), Size(w * 1.24f, w * 0.36f), CornerRadius(w * 0.18f), alpha = up)
    }
}
