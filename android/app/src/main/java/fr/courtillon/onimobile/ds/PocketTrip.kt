package fr.courtillon.onimobile.ds

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Where a pocket stands in a window: its front's foot, its size as a share of the one laid, how the eye sees it. */
@Immutable
internal data class PocketPose(val foot: Offset, val scale: Float, val tilt: Tilt) {
    /** `k` of the way to `to`, a spring's swing past it included; its turn alone never swings far. */
    fun toward(to: PocketPose, k: Float): PocketPose {
        return PocketPose(foot + (to.foot - foot) * k, lerp(scale, to.scale, k), tilt.toward(to.tilt, min(k, 1.12f)))
    }
}

/** A spring let go from 0 toward 1 `t` seconds ago, `swings` a second, `damping` under 1: it passes its place once. */
internal fun sprung(t: Float, swings: Float, damping: Float): Float {
    if (t <= 0f) return 0f
    val w = 2 * PI.toFloat() * swings
    val d = w * sqrt(1 - damping * damping)
    return 1f - exp(-damping * w * t) * (cos(d * t) + damping * w / d * sin(d * t))
}

/** The give of a pocket `t` seconds after a print left it or went in, 0 to 1 at its most. */
internal fun knocked(t: Float): Float =
    if (t <= 0f || t > 1f) 0f else exp(-TripStyle.knockFades * t) * sin(TripStyle.knockSwings * t)

/** How far over the edge of its front a pocket's highest part stands, in units. */
internal val PocketShape.lip: Float
    get() = when (this) {
        PocketShape.TAB -> 27f
        PocketShape.GUSSET -> 37f
        PocketShape.BIAS -> 6f
        PocketShape.CASE -> 4f
        else -> 0f
    }

/** A photo's picture as its print shows it, cut to whatever shape the print takes; `bare`, it is a sheet of its own, whole and with no border. */
internal class Picture(val image: ImageBitmap, val bare: Boolean = false) {
    val brush = ShaderBrush(ImageShader(image))
    /** The border of its print, in units, and the print's size: a bare one's own shape, no larger than a photo's. */
    val border: Float get() = if (bare) 0f else PocketStyle.printBorder
    val size: Size get() = if (bare) fitted(Rect(0f, 0f, PocketStyle.printWide, PocketStyle.printTall), image.width.toFloat() / image.height).size else Size(PocketStyle.printWide, PocketStyle.printTall)
    fun crop(aspect: Float): Rect {
        val (w, h) = image.width.toFloat() to image.height.toFloat()
        val size = if (w / h > aspect) Size(h * aspect, h) else Size(w, w / aspect)
        return Rect(Offset((w - size.width) / 2, (h - size.height) / 2), size)
    }
}

/** A print in the air: its middle in the window, its size and border in units, how it is turned, how much it bends. */
@Immutable
internal data class Airborne(
    val at: Offset, val size: Size, val border: Float, val pitch: Float = 0f, val yaw: Float = 0f, val roll: Float = 0f, val bend: Float = 0f,
)

/** A pocket `wide` pixels across, made as `art`, that a window's own canvas moves about and takes prints out of. */
internal class PocketCast(val art: PocketArt, val sticker: PocketSticker?, val wide: Float) {
    private val l = PocketLayout(wide, art.look.shape)
    private val string = PocketString()
    private val foot = Offset(wide / 2, l.origin.y + art.look.shape.front * l.unit)
    val unit = l.unit
    /** Its front's height in pixels, and all it stands over its foot with its fan open and its flap up. */
    val front = art.look.shape.front * unit
    val tall = foot.y

    fun stand(tilt: Tilt, open: Float, shut: Float = 0f, seat: Float = 1f) =
        Stand(l, art, open, shut, tilt, PocketStyle.prints, sticker, seat, string)

    /** Where the point `p` of the pocket's own box stands in the window. */
    fun out(p: Offset, pose: PocketPose) = pose.foot + (p - foot) * pose.scale

    inline fun DrawScope.standing(pose: PocketPose, crossinline draw: DrawScope.() -> Unit) = withTransform({
        translate(pose.foot.x, pose.foot.y)
        scale(pose.scale, pose.scale, Offset.Zero)
        translate(-foot.x, -foot.y)
    }) { draw() }

    /** The sticker's middle, height and lean where it is pressed on the front, in the window. */
    fun pressed(stand: Stand, pose: PocketPose): StickerAt {
        val shape = art.look.shape
        val front = stand.hinged()
        val at = front.point(shape.stickerAt.x, shape.stickerAt.y)
        val down = front.point(shape.stickerAt.x, shape.stickerAt.y + 1f) - at
        return StickerAt(out(at, pose), down.getDistance() * shape.stickerTall * pose.scale, PocketStyle.stickerLean)
    }

    /** The sticker's middle, height and lean in the spine of a pocket lying down, in the window. */
    fun slid(pose: PocketPose): StickerAt {
        val spine = spined(l, pose.tilt)
        val at = spine.point(PocketStyle.across - SpineStyle.canEnd, SpineStyle.deep / 2)
        val along = spine.point(PocketStyle.across - SpineStyle.canEnd + 1f, SpineStyle.deep / 2) - at
        return StickerAt(out(at, pose), along.getDistance() * SpineStyle.canTall * pose.scale, 90f)
    }

    /** The slot of a fan of `n` a print stands in, `k` from the front, waiting ones lower behind; `climbed` of its way out, or `down` units lower in it. */
    private fun slot(s: Stand, k: Float, n: Int, fan: Float, climbed: Float, down: Float = 0f, plane: Plane.() -> Unit = {}): Pair<Plane, Float> {
        val p = PocketStyle
        val rank = min(k, p.prints - 1f)
        val lean = ((min(n, p.prints) - 1) / 2f - rank) * lerp(p.shut, p.spread, s.open) * fan
        val turn = Math.toRadians(lean.toDouble())
        val x = p.across / 2 + (sin(turn) * p.pivot).toFloat()
        val y = p.printTall / 2 - p.out + art.look.shape.sunk + lerp(p.sunk, 0f, s.open) + (p.pivot - cos(turn) * p.pivot).toFloat() +
            ((k - (p.prints - 1)) * TripStyle.waits).coerceIn(0f, TripStyle.waitsMost)
        val low = y + p.printTall / 2 * cos(turn).toFloat() + p.printWide / 2 * abs(sin(turn)).toFloat()
        val climb = (low + art.look.shape.lip + TripStyle.clear) / cos(turn).toFloat()
        val z = s.gap * (1f - (low + 8f) / s.h).coerceIn(0.05f, 1f) * (p.prints - rank) / (p.prints + 1.5f)
        return s.plane().move(x, y, z).roll(lean).move(0f, down - climb * climbed).apply(plane) to climb
    }

    /** How far a print of slot `k` climbs from its place to be clear of the pocket's edge, in units. */
    fun climb(s: Stand, k: Float, n: Int, fan: Float): Float = slot(s, k, n, fan, 0f).second

    /** `picture`'s print standing in the pocket at slot `k` of `n`, `climbed` of its way straight out of it, or `down` units lower in it. */
    fun DrawScope.print(picture: Picture?, s: Stand, k: Float, n: Int, fan: Float, climbed: Float = 0f, down: Float = 0f) {
        val (plane) = slot(s, k, n, fan, climbed, down)
        val p = PocketStyle
        val soft = art.print
        val size = picture?.size ?: Size(p.printWide, p.printTall)
        val corner = if (picture?.bare == true) 0f else p.printCorner
        withTransform({ transform(plane.seen()) }) {
            if (picture?.bare != true) translate(-p.printWide / 2 + soft.area.left, -p.printTall / 2 + soft.area.top) { scale(1 / art.scale, 1 / art.scale, Offset.Zero) { drawImage(soft.image) } }
            translate(0f, -size.height / 2) { paper(picture, size, picture?.border ?: p.printBorder, 0f, size.height, corner) }
            translate(-size.width / 2, -size.height / 2) { drawRoundRect(p.gloss, Offset.Zero, size, CornerRadius(corner)) }
        }
    }

    /** How many units print `k` of `n` climbs to be just clear of the pocket's edge. */
    fun climb(s: Stand, k: Float, n: Int): Float = slot(s, k, n, 1f, 1f).second

    /** The print of `picture` at slot `k` just clear of the pocket's edge, and how far in pixels it climbed to be. */
    fun clear(s: Stand, pose: PocketPose, k: Float, n: Int, fan: Float, picture: Picture? = null): Pair<Airborne, Float> {
        val (plane, climb) = slot(s, k, n, fan, 1f)
        val p = PocketStyle
        val at = plane.point(0f, 0f)
        val across = plane.point(p.printWide / 2, 0f) - plane.point(-p.printWide / 2, 0f)
        val grow = across.getDistance() / (p.printWide * unit) * pose.scale
        val lean = Math.toDegrees(atan2(across.y, across.x).toDouble()).toFloat()
        return Airborne(out(at, pose), (picture?.size ?: Size(p.printWide, p.printTall)) * grow, (picture?.border ?: p.printBorder) * grow, pose.tilt.rise, pose.tilt.turn, lean) to climb * unit * grow
    }
}

/** A canister's sticker in the window: its middle, its height in pixels, its lean. */
@Immutable
internal data class StickerAt(val at: Offset, val tall: Float, val lean: Float)

/** The sticker drawn as `s` places it, foreshortened by `turn` degrees as it flips over in the air. */
internal fun DrawScope.sticker(sticker: PocketSticker, s: StickerAt, turn: Float = 0f) {
    val by = s.tall / sticker.art.height
    withTransform({
        translate(s.at.x, s.at.y)
        rotate(s.lean, Offset.Zero)
        scale(by * cos(Math.toRadians(turn.toDouble())).toFloat(), by, Offset.Zero)
        translate(-sticker.art.center.x, -sticker.art.center.y)
    }) { drawImage(sticker.image) }
}

/**
 * A print's flight from just clear of its pocket (`from`, having climbed `climb` pixels) onto the square `cell`: it
 * leaves at the speed it came out at, `side` -1 to 1 the side of the screen it lands on.
 */
internal fun flown(from: Airborne, climb: Float, cell: Rect, side: Float, w: Float, unit: Float, leaves: Float, lands: Float): Airborne {
    val t = TripStyle
    val turn = Math.toRadians(from.roll.toDouble())
    val way = Offset(sin(turn).toFloat(), -cos(turn).toFloat())
    val speed = max(2 * climb / t.slide, leaves) * t.fly / 3
    val (a, b, c, d) = listOf(from.at, from.at + way * speed, cell.center - Offset(0f, lands), cell.center)
    val u = 1f - w
    val at = a * (u * u * u) + b * (3 * u * u * w) + c * (3 * u * w * w) + d * (w * w * w)
    val air = sin(PI * w.toDouble().pow(0.85)).toFloat() * eased(w * 4)
    val shape = eased(w, t.shapes, t.shaped)
    val grow = 1f + t.nears * air
    val size = Size(lerp(from.size.width, cell.width / unit, shape), lerp(from.size.height, cell.height / unit, shape)) * grow
    val still = 1f - eased(w * 1.2f)
    return Airborne(
        at, size, from.border * (1f - shape),
        from.pitch * still + t.tips * air, from.yaw * still + side * t.turns * air, from.roll * still + side * t.rolls * air, t.bend * air,
    )
}

/** `picture`'s print in the air as `a` says, a run of bands each hinged on the one before while it bends. */
internal fun DrawScope.airborne(picture: Picture?, a: Airborne, unit: Float) {
    val n = if (a.bend < 0.5f) 1 else TripStyle.bands
    val band = a.size.height / n
    fun angle(i: Int) = Math.toRadians((a.bend * (0.5f - (i + 0.5f) / n)).toDouble())
    // The sheet's own middle stays on its path: half of the run stands before it.
    var y = -(0 until n).sumOf { cos(angle(it)) }.toFloat() * band / 2
    var z = -(0 until n / 2).sumOf { sin(angle(it)) }.toFloat() * band / 2
    for (i in 0 until n) {
        val turn = angle(i)
        val plane = Plane(a.at, unit).roll(a.roll).yaw(a.yaw).pitch(a.pitch).move(0f, y, z).pitch(Math.toDegrees(turn).toFloat()).move(0f, -band * i)
        withTransform({ transform(plane.seen()) }) {
            paper(picture, a.size, a.border, band * i, min(a.size.height, band * (i + 1) + if (i < n - 1) TripStyle.under else 0f), if (n == 1) a.border / 2 else 0f, a.bend / TripStyle.bend)
        }
        y += (cos(turn) * band).toFloat()
        z += (sin(turn) * band).toFloat()
    }
}

/**
 * What of a print shows between `from` and `to` down it, its top edge at the origin's middle. In bands (no `corner`) its
 * paper is laid round the picture, never under it: it would show as a light line where two bands meet.
 */
private fun DrawScope.paper(picture: Picture?, size: Size, border: Float, from: Float, to: Float, corner: Float, sheen: Float = 0f) {
    val left = -size.width / 2
    val inner = Rect(left + border, border, -left - border, size.height - border)
    val (top, foot) = max(from, inner.top) to min(to, inner.bottom)
    if (border > 0f) {
        if (corner > 0f) drawRoundRect(PocketStyle.paper, Offset(left, from), Size(size.width, to - from), CornerRadius(corner)) else {
            for (x in listOf(left, inner.right)) drawRect(PocketStyle.paper, Offset(x, from), Size(border, to - from))
            if (from < inner.top) drawRect(PocketStyle.paper, Offset(inner.left, from), Size(inner.width, inner.top - from))
            if (to > inner.bottom) drawRect(PocketStyle.paper, Offset(inner.left, inner.bottom), Size(inner.width, to - inner.bottom))
        }
    }
    if (foot <= top) return
    if (picture == null) drawRect(PocketStyle.blank, Offset(inner.left, top), Size(inner.width, foot - top)) else {
        val crop = picture.crop(inner.width / inner.height)
        val fill = inner.width / crop.width
        translate(inner.left - crop.left * fill, inner.top - crop.top * fill) {
            scale(fill, fill, Offset.Zero) { drawRect(picture.brush, Offset(crop.left, crop.top + (top - inner.top) / fill), Size(crop.width, (foot - top) / fill)) }
        }
    }
    if (sheen > 0f) scale(1f, size.height, Offset.Zero) { drawRect(TripStyle.sheen, Offset(left, from / size.height), Size(size.width, (to - from) / size.height), alpha = min(1f, sheen)) }
}
