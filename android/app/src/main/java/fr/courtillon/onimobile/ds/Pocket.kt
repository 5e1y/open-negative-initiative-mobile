package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where a pocket `w` pixels wide lays its parts, in its own box: its prints rise out of the front's edge, the `slit`. */
class PocketLayout(w: Float) {
    /** One unit of `PocketStyle`, in pixels. */
    val unit = w / PocketStyle.wide
    val box = Size(w, PocketStyle.tall * unit)
    val back = Rect(0f, box.height - PocketStyle.back * unit, w, box.height)
    val front = Rect(0f, box.height - PocketStyle.front * unit, w, box.height)
    val slit = front.top
    /** The canister's art, upright. */
    val sticker = Rect(
        Offset(w - (PocketStyle.stickerRight + PocketStyle.stickerWide) * unit, box.height - (PocketStyle.stickerFoot + PocketStyle.stickerTall) * unit),
        Size(PocketStyle.stickerWide * unit, PocketStyle.stickerTall * unit),
    )

    /**
     * Print `k` of `n`, the first one the rightmost, on top: its rect before its lean, the fan `open` from 0 to 1, every
     * print leaning `sway` more, this one lifted out by `lift`.
     */
    fun print(k: Int, n: Int, open: Float, sway: Float = 0f, lift: Float = 0f): PilePlace {
        val s = PocketStyle
        val lean = ((n - 1) / 2f - k) * lerp(s.shut, s.spread, open) + sway
        val turn = Math.toRadians(lean.toDouble())
        val r = s.pivot * unit
        val grow = 1f + s.liftGrow * lift
        val size = Size(s.printWide * unit * grow, s.printTall * unit * grow)
        val centre = Offset(
            box.width / 2 + (sin(turn) * r).toFloat(),
            slit + (s.printTall / 2 - s.out + lerp(s.sunk, 0f, open) - s.liftRise * lift) * unit + (r - cos(turn) * r).toFloat(),
        )
        return PilePlace(Rect(centre - Offset(size.width / 2, size.height / 2), size), lean * lerp(1f, s.liftLean, lift))
    }

    /** The print of `n` under a finger at `x` sliding across them. */
    fun under(x: Float, n: Int): Int {
        val across = box.width * PocketStyle.slide
        val place = ((x - (box.width - across) / 2) / across * n).toInt().coerceIn(0, n - 1)
        return n - 1 - place
    }
}

/** How far open a pocket is whose eye stands `at` of the way along its screen: whole about `near`, shut past the fall. */
fun pocketOpen(at: Float, near: Float, plateau: Float, fall: Float): Float {
    val t = 1f - ((abs(at - near) - plateau) / fall).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** A roll's canister as a sticker cut out with a white edge, drawn once: `art` is where its canister lies in `image`. */
@Immutable
class PocketSticker(val image: ImageBitmap, val art: Rect, val colours: PocketColours)

/** One print's picture as it is drawn each frame: its shader, and the part of it the print shows. */
private class Shown(image: ImageBitmap) {
    val brush = ShaderBrush(ImageShader(image))
    val crop: Rect

    init {
        val (w, h) = image.width.toFloat() to image.height.toFloat()
        val aspect = PocketStyle.printWide / PocketStyle.printTall
        val size = if (w / h > aspect) Size(h * aspect, h) else Size(w, w / aspect)
        crop = Rect(Offset((w - size.width) / 2, (h - size.height) / 2), size)
    }
}

/** The pocket's paper, cut once for its size: its back, its front with the thumb's notch, the stripe along its foot. */
private class Paper(l: PocketLayout) {
    private val u = l.unit
    private fun sheet(r: Rect, top: Float) = Path().apply {
        val foot = CornerRadius(PocketStyle.footCorner * u)
        val head = CornerRadius(top * u)
        addRoundRect(RoundRect(r, head, head, foot, foot))
    }

    val back = sheet(l.back, PocketStyle.backCorner)
    private val thumb = Path().apply { addOval(Rect(Offset(l.front.center.x, l.front.top - PocketStyle.notchRise * u), PocketStyle.notch * u)) }
    val front = Path.combine(PathOperation.Difference, sheet(l.front, PocketStyle.frontCorner), thumb)
    val stripe = Path.combine(
        PathOperation.Intersect, front,
        Path().apply { addRect(Rect(l.front.left, l.front.bottom - PocketStyle.stripe * u, l.front.right, l.front.bottom)) },
    )
}

/** The name and its count as they are printed, and where each starts in the pocket's box. */
private class Printed(val name: TextLayoutResult, val nameAt: Offset, val count: TextLayoutResult?, val countAt: Offset)

/**
 * `name` as large as the pocket lets it be: on one line down to `nameOne` of its size, else on two unbroken lines, else
 * smaller still, then cut; `count` raised after its last word.
 */
private fun TextMeasurer.printed(name: String, count: String?, l: PocketLayout, density: Density): Printed {
    val s = PocketStyle
    // The pocket's own units, not the system's: a label grows with the text size only as far as its pocket holds it.
    val flat = Density(density.density)
    val grown = density.fontScale.coerceIn(1f, DS.Type.pocketMost)
    fun size(v: Float) = (v * l.unit / flat.density).sp
    val said = count?.let { measure(it, DS.Type.pocketCount.copy(fontSize = size(s.countSize)), density = flat, maxLines = 1) }
    val after = if (said == null) 0f else said.size.width + s.countGap * l.unit
    val room = s.nameRoom * l.unit
    fun set(share: Float, lines: Int) = measure(
        name, DS.Type.pocket.copy(fontSize = size(s.nameSize * share), lineHeight = size(s.nameLine * share)),
        overflow = TextOverflow.Ellipsis, maxLines = lines, density = flat,
        constraints = Constraints(maxWidth = (if (lines == 1) room - after else room).roundToInt().coerceAtLeast(1)),
    )

    fun TextLayoutResult.whole(): Boolean {
        if (hasVisualOverflow) return false
        val ends = (0 until lineCount - 1).map { getLineEnd(it) }
        return ends.all { name[it - 1].let { c -> c.isWhitespace() || c == '-' } } && getLineRight(lineCount - 1) + after <= room
    }

    val wide = measure(name, DS.Type.pocket.copy(fontSize = size(s.nameSize)), density = flat, maxLines = 1, softWrap = false).size.width
    val one = min(grown, (room - after - 1f) / max(1, wide))
    val laid = if (one >= s.nameOne) set(one, 1) else {
        generateSequence(s.nameOne) { it - s.nameStep }.takeWhile { it >= s.nameLeast }.map { set(it, s.nameLines) }.firstOrNull { it.whole() }
            ?: if (one >= s.nameLeast) set(one, 1) else set(s.nameLeast, 1)
    }
    val at = Offset(s.nameLeft * l.unit, l.box.height - s.nameFoot * l.unit - laid.size.height)
    val last = laid.lineCount - 1
    return Printed(laid, at, said, at + Offset(laid.getLineRight(last) + s.countGap * l.unit, laid.getLineTop(last) + s.countDrop * l.unit * one.coerceIn(s.nameLeast, 1f)))
}

/**
 * A roll as its lab's pocket (owner, 2026-12-22): `prints` fanned out of it, the first on top at the right, its `name`
 * and `count` printed on its front beside its canister's `sticker`, in that film's own colours. `open`, `label` (the
 * name's opacity), `sway`, `lift` (each print's) and `seat` (the sticker's) are read as it is drawn, so none recomposes.
 * With `key`, its first print is where that flight lands and leaves from, the front drawn over it. It speaks of nothing.
 */
@Composable
fun Pocket(
    prints: List<PilePrint>,
    name: String,
    count: String?,
    sticker: PocketSticker?,
    modifier: Modifier = Modifier,
    key: String? = null,
    open: () -> Float = { 1f },
    label: () -> Float = { 1f },
    sway: () -> Float = { 0f },
    lift: (Int) -> Float = { 0f },
    seat: () -> Float = { 1f },
) {
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(PocketStyle.wide / PocketStyle.tall)) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val laid = remember(w) { PocketLayout(w) }
        val paper = remember(laid) { Paper(laid) }
        val measurer = rememberTextMeasurer(0)
        val words = remember(name, count, laid, density) { if (name.isEmpty()) null else measurer.printed(name, count, laid, density) }
        val shown = prints.take(PocketStyle.prints)
        val pictures = remember(shown.map { (it as? PilePrint.Photo)?.image }) { shown.map { p -> (p as? PilePrint.Photo)?.let { Shown(it.image) } } }
        val colours = sticker?.colours ?: PocketStyle.plain
        val face by rememberUpdatedState<DrawScope.() -> Unit> { front(laid, paper, colours, words, label(), sticker, open(), sway(), seat()) }
        val flight = LocalFlight.current
        val hooked = if (key == null || shown.isEmpty()) Modifier else Modifier.pocketFlight(flight, key, { face() }) { laid.print(0, shown.size, open()) }
        Spacer(
            hooked.fillMaxSize().drawBehind {
                drawPath(paper.back, colours.face)
                drawPath(paper.back, DS.Colour.black, alpha = PocketStyle.inside)
                val (o, lean) = open() to sway()
                var raised = -1
                for (k in shown.indices.reversed()) {
                    if (lift(k) > LIFTED && (raised < 0 || lift(k) > lift(raised))) raised = k
                }
                for (k in shown.indices.reversed()) if (k != raised) print(shown[k], pictures[k], laid, laid.print(k, shown.size, o, lean, lift(k)), flight, key.takeIf { k == 0 })
                if (raised >= 0) print(shown[raised], pictures[raised], laid, laid.print(raised, shown.size, o, lean, lift(raised)), flight, key.takeIf { raised == 0 })
                face()
            },
        )
    }
}

/** A lift under this is a print at rest: it keeps its place in the fan's order. */
private const val LIFTED = 0.01f

/** One print at its place: its white border and its picture, blank, or a ghost's outline; left out while its flight flies. */
private fun DrawScope.print(print: PilePrint, picture: Shown?, l: PocketLayout, at: PilePlace, flight: Flight, key: String?) {
    if (key != null && flight.flies(key)) return
    val u = l.unit
    val box = at.rect
    val down = if (key == null) 0f else flight.setDown(key)
    if (down > 0f) with(flight) { drawAir(box, at.lean, PocketStyle.printCorner * u, down) }
    val grow = 1f + (FlightStyle.lift - 1f) * down
    withTransform({
        rotate(at.lean, box.center)
        scale(grow, grow, box.center)
    }) {
        val corner = CornerRadius(PocketStyle.printCorner * u)
        if (print == PilePrint.Outline) {
            val line = RollStyle.sleeveLine.toPx()
            val dashes = PathEffect.dashPathEffect(floatArrayOf(RollStyle.sleeveDash.toPx(), RollStyle.sleeveGap.toPx()))
            drawRoundRect(DS.Colour.ground, box.topLeft, box.size, corner)
            return@withTransform drawRoundRect(PileStyle.outline, box.topLeft + Offset(line / 2, line / 2), Size(box.width - line, box.height - line), corner, Stroke(line, pathEffect = dashes))
        }
        drawRoundRect(PocketStyle.paper, box.topLeft, box.size, corner)
        val inner = box.deflate(PocketStyle.printBorder * u)
        val inside = (PocketStyle.printCorner - PocketStyle.printBorder) * u
        if (picture == null) return@withTransform drawRoundRect(PocketStyle.blank, inner.topLeft, inner.size, CornerRadius(inside))
        // The picture is a shader, so its rounded corners are smooth and no layer is cut.
        val fill = inner.width / picture.crop.width
        translate(inner.left - picture.crop.left * fill, inner.top - picture.crop.top * fill) {
            scale(fill, fill, Offset.Zero) {
                drawRoundRect(picture.brush, picture.crop.topLeft, Size(picture.crop.width, inner.height / fill), CornerRadius(inside / fill))
            }
        }
    }
}

/** The pocket's front over its prints: its paper, its stripe, its words at `label`, its canister pressed on by `seat`. */
private fun DrawScope.front(l: PocketLayout, paper: Paper, colours: PocketColours, words: Printed?, label: Float, sticker: PocketSticker?, open: Float, sway: Float, seat: Float) {
    val s = PocketStyle
    drawPath(paper.front, colours.face)
    drawPath(paper.stripe, colours.stripe)
    if (words != null && label > 0f) {
        drawText(words.name, colours.ink, words.nameAt, alpha = label)
        words.count?.let { drawText(it, colours.ink, words.countAt, alpha = label * s.countAlpha) }
    }
    if (sticker == null || seat <= 0f) return
    val at = l.sticker
    val by = at.height / sticker.art.height
    val grow = lerp(s.stickerFrom, 1f, seat)
    withTransform({
        rotate(lerp(s.stickerShut, s.stickerOpen, open) + sway, at.center)
        scale(grow, grow, at.center)
        translate(at.center.x - sticker.art.center.x * by, at.center.y - sticker.art.center.y * by)
        scale(by, by, Offset.Zero)
    }) { drawImage(sticker.image, alpha = min(1f, seat * 2)) }
}

/** A pocket's first print told to the flight under `key` where `place` lays it, and its front, drawn over what lands there. */
@Composable
private fun Modifier.pocketFlight(flight: Flight, key: String, front: DrawScope.() -> Unit, place: () -> PilePlace): Modifier {
    val owner = remember { Any() }
    val drawn by rememberUpdatedState(front)
    val cover = remember { CoverLook { drawn() } }
    val laid by rememberUpdatedState(place)
    val density = LocalDensity.current
    DisposableEffect(flight, key) {
        onDispose {
            flight.left(key, owner)
            flight.uncovered(key, owner)
        }
    }
    return onGloballyPositioned {
        val box = it.wholeInRoot()
        val print = laid()
        val unit = box.width / PocketStyle.wide
        val look = with(density) { PrintLook(Corners((PocketStyle.printCorner * unit).toDp()), print.lean, (PocketStyle.printBorder * unit).toDp(), PocketStyle.paper) }
        flight.lies(key, owner, print.rect.translate(box.topLeft), look, null)
        flight.covered(key, owner, box, cover)
    }
}
