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
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan

/** The tank's lean and its liquid's, in degrees, at a moment of its round: the hand turns it over, waits, turns it back. */
class Pour(val lean: Float, val slop: Float)

/** The round at `t`, 0 to 1: over in its first third, back in its third third, the liquid slopping on after each turn. */
fun pourAt(t: Float): Pour {
    val turn = 0.32f
    val half = 0.5f
    val back = t >= half
    val since = if (back) t - half else t
    val x = (since / turn).coerceIn(0f, 1f)
    // Eased both ways, a hair past its place and back, as a wrist stops.
    val eased = x * x * x * (x * (x * 6 - 15) + 10) + 0.035f * sin(PI.toFloat() * x) * sin(2 * PI.toFloat() * x) * -1f
    val lean = if (back) 180f * (1f - eased) else 180f * eased
    val way = if (back) -1f else 1f
    val moving = sin(PI.toFloat() * x)
    val rest = (since - turn * 0.7f).coerceAtLeast(0f)
    val ring = exp(-9f * rest) * sin(2 * PI.toFloat() * 5.2f * rest)
    return Pour(lean, way * DarkroomStyle.slop * (0.75f * moving - ring))
}

/** A wait whose length nobody knows: the developing tank turned over and back, its liquid keeping its level; upright when motion is reduced. */
@Composable
fun Tank(modifier: Modifier = Modifier, side: Dp = DarkroomStyle.tank) {
    val angle by turn(DarkroomStyle.tankMs)
    Spacer(
        modifier.size(side).drawWithCache {
            val paths = TankPaths()
            onDrawBehind { tank(pourAt(angle / 360f), paths) }
        },
    )
}

/** What the tank is drawn with, kept with it and filled again each frame, so a turn makes none. */
private class TankPaths {
    val inner = Path()
    val liquid = Path()
    val turn = Matrix()
    operator fun component1() = inner
    operator fun component2() = liquid
}

/** The tank as a wait stands on a screen: turning, or, still when motion is reduced, over the one light that keeps passing. */
@Composable
fun Waiting(modifier: Modifier = Modifier, side: Dp = DarkroomStyle.tank) {
    Column(modifier.width(side), horizontalAlignment = Alignment.CenterHorizontally) {
        Tank(side = side)
        if (reducedMotion()) {
            val phase by sweep()
            Spacer(Modifier.padding(top = DS.Space.s).fillMaxWidth().height(DS.ProgressStyle.pass).drawBehind { lightPass(0f, 0f, size.width, size.height, phase) })
        }
    }
}

/** The tank in this box, its wall cut open on the film's reel, the liquid between them. */
private fun DrawScope.tank(at: Pour, paths: TankPaths) {
    val (inner, liquid) = paths
    val s = DarkroomStyle
    val u = size.minDimension
    val c = center
    val body = Rect(Offset(c.x - u * 0.27f, c.y - u * 0.31f), Size(u * 0.54f, u * 0.68f))
    val wall = u * 0.035f
    val room = Rect(body.left + wall, body.top + wall, body.right - wall, body.bottom - wall)
    rotate(at.lean, c) {
        // Its cap, its lid, its wall.
        drawRoundRect(DS.Colour.switchOn, Offset(c.x - u * 0.12f, c.y - u * 0.45f), Size(u * 0.24f, u * 0.1f), CornerRadius(u * 0.025f))
        drawRoundRect(DS.Colour.chosen, Offset(c.x - u * 0.3f, c.y - u * 0.385f), Size(u * 0.6f, u * 0.1f), CornerRadius(u * 0.03f))
        drawRoundRect(DS.Colour.control, body.topLeft, body.size, CornerRadius(u * 0.06f))
        drawRoundRect(DS.Colour.ground, room.topLeft, room.size, CornerRadius(u * 0.035f))
        reel(room, u)
    }
    // The liquid lies level in the room as it stands now: the room turned with the tank, the surface with the slop alone.
    paths.turn.reset()
    paths.turn.translate(c.x, c.y)
    paths.turn.rotateZ(at.lean)
    paths.turn.translate(-c.x, -c.y)
    inner.rewind()
    inner.addRoundRect(RoundRect(room, CornerRadius(u * 0.035f)))
    inner.transform(paths.turn)
    clipPath(inner) {
        // The turning room is wider than tall at its side: the level drops there, as the same liquid spreads.
        val lean = at.lean * PI.toFloat() / 180f
        val tall = abs(cos(lean)) * room.height + abs(sin(lean)) * room.width
        val centre = c.y + cos(lean) * (room.center.y - c.y)
        val level = centre + tall * (0.5f - s.filled)
        val rise = tan(at.slop * PI.toFloat() / 180f) * u / 2
        liquid.rewind()
        liquid.moveTo(c.x - u / 2, level + rise)
        liquid.cubicTo(c.x - u * 0.16f, level + rise * 0.1f, c.x + u * 0.16f, level - rise * 0.1f, c.x + u / 2, level - rise)
        liquid.lineTo(c.x + u / 2, c.y + u)
        liquid.lineTo(c.x - u / 2, c.y + u)
        liquid.close()
        drawPath(liquid, s.developer, alpha = s.developerAlpha)
    }
    // The reel again, faint through the liquid, so it stands in it rather than behind it.
    rotate(at.lean, c) { reel(room, u, 0.35f) }
}

/** The reel in `room`: its core, its two flanges and the film wound between them, seen from its side. */
private fun DrawScope.reel(room: Rect, u: Float, alpha: Float = 1f) {
    val x = room.center.x
    val wide = room.width * 0.84f
    val top = room.top + room.height * 0.2f
    val bottom = room.bottom - room.height * 0.1f
    val thick = u * 0.03f
    val round = CornerRadius(thick / 2)
    drawRect(DS.Colour.surface, Offset(x - wide * 0.43f, top), Size(wide * 0.86f, bottom - top), alpha = alpha)
    // The film's turns, edge on: their perforations in two rows.
    val hole = Size(u * 0.022f, u * 0.03f)
    for (i in 0 until 7) for (y in floatArrayOf(top + u * 0.05f, bottom - u * 0.08f)) {
        drawRoundRect(DS.Colour.ground, Offset(x - wide * 0.38f + i * wide * 0.76f / 6 - hole.width / 2, y), hole, CornerRadius(hole.width * 0.3f), alpha = alpha)
    }
    drawRoundRect(DS.Colour.switchOn, Offset(x - thick, room.top + room.height * 0.06f), Size(thick * 2, bottom - room.top - room.height * 0.06f), round, alpha = alpha)
    drawRoundRect(DS.Colour.ink2, Offset(x - wide / 2, top - thick / 2), Size(wide, thick), round, alpha = alpha)
    drawRoundRect(DS.Colour.ink2, Offset(x - wide / 2, bottom - thick / 2), Size(wide, thick), round, alpha = alpha)
}
