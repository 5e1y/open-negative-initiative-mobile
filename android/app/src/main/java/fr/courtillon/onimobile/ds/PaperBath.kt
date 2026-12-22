package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** A ring on the water: how far it has run, as a share of its reach, and how much of its light is left. */
class Ring(val reach: Float, val light: Float)

/** Ring `k` behind the first of a drop fallen `age` of its life ago: none before it has fallen or once it has run out. */
fun ringAt(age: Float, k: Int): Ring? {
    val s = DarkroomStyle
    val reach = age - k * s.ringGap
    if (reach <= 0f || age >= 1f) return null
    return Ring(reach, min(1f, reach * 8f) * (1f - age).pow(1.4f) * s.ringLess.pow(k))
}

/** A wait whose length nobody knows: a blank sheet floating in the developer, drops ringing across it; still when motion is reduced. */
@Composable
fun PaperBath(modifier: Modifier = Modifier, side: Dp = DarkroomStyle.sheet) {
    val angle by turn(DarkroomStyle.floatMs)
    Spacer(
        modifier.size(side).drawWithCache {
            val u = size.minDimension
            val paper = Size(u * 0.86f, u * 0.86f / PileStyle.drawnAspect)
            val sheet = Rect(Offset((size.width - paper.width) / 2, (size.height - paper.height) / 2), paper)
            val corner = CornerRadius(PileStyle.printRadius.toPx() / 2)
            val edge = Path().apply { addRoundRect(RoundRect(sheet, corner)) }
            val s = DarkroomStyle
            val face = Brush.linearGradient(listOf(s.paperLit, s.paper, s.paperDeep), sheet.topLeft, sheet.bottomRight)
            val shade = Brush.radialGradient(listOf(DS.Colour.black.copy(alpha = 0.8f), DS.Colour.black.copy(alpha = 0f)), Offset(size.width / 2, sheet.bottom), u * 0.5f)
            onDrawBehind {
                val t = angle / 360f
                val sway = sin(2 * PI.toFloat() * t)
                val bob = sin(2 * PI.toFloat() * (t * 2 + 0.2f))
                val lean = s.paperLean + s.sway * sway
                val lift = u * 0.008f * bob
                rings(t, u, DS.Colour.white, s.ringOnWater)
                rotate(lean, center) {
                    // Its shade on the tray's floor: a round light squashed flat, so it has no edge.
                    scale(1f, 0.3f, Offset(center.x, sheet.bottom)) { drawCircle(shade, u * 0.5f, Offset(center.x, sheet.bottom)) }
                    drawContext.transform.translate(0f, lift)
                    drawPath(edge, face)
                    clipPath(edge) {
                        // The rings lie level on the water, whichever way the sheet under them leans.
                        rotate(-lean, center) {
                            drawContext.transform.translate(0f, u * 0.012f)
                            rings(t, u, DS.Colour.black, s.ringShade)
                            drawContext.transform.translate(0f, -u * 0.012f)
                            rings(t, u, DS.Colour.white, 1f)
                        }
                    }
                    drawContext.transform.translate(0f, -lift)
                }
            }
        },
    )
}

/** Every drop's rings at `t` of the round in `ink`, at `alpha`: laid flat on the water, so wider than they are tall. */
private fun DrawScope.rings(t: Float, u: Float, ink: Color, alpha: Float) {
    val s = DarkroomStyle
    for ((x, y, at) in s.drops) {
        val age = (t - at).mod(1f) / s.dropLife
        if (age >= 1f) continue
        val c = Offset(size.width / 2 + x * u, size.height / 2 + y * u)
        for (k in 0 until s.ringsEach) {
            val ring = ringAt(age, k) ?: break
            val r = ring.reach * u * s.ringReach
            drawOval(ink.copy(alpha = ring.light * alpha), Offset(c.x - r, c.y - r * s.ringFlat), Size(r * 2, r * 2 * s.ringFlat), style = Stroke(u * s.ringWide * (0.6f + age)))
        }
    }
}

/** The sheet as a wait stands on a screen: afloat, or, still when motion is reduced, over the one light that keeps passing. */
@Composable
fun Waiting(modifier: Modifier = Modifier, side: Dp = DarkroomStyle.sheet) {
    Column(modifier.width(side), horizontalAlignment = Alignment.CenterHorizontally) {
        PaperBath(side = side)
        if (reducedMotion()) {
            val phase by sweep()
            Spacer(Modifier.padding(top = DS.Space.s).fillMaxWidth().height(DS.ProgressStyle.pass).drawBehind { lightPass(0f, 0f, size.width, size.height, phase) })
        }
    }
}
