package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlin.random.Random

/** Where each print and the canister lie in a pile box `w` wide (px), top print first (home.md §4). */
data class PileLayout(val box: Size, val prints: List<PilePlace>, val canister: PilePlace)

/** A place in the pile: its rect unrotated, in the box; its lean in degrees about its centre. */
data class PilePlace(val rect: Rect, val lean: Float)

/**
 * The pile's geometry: `aspects` width over height per print, top first (its size is the depth, 1 to 4), each fitted
 * and leant per its layer, the under prints jittered from `seed`; the canister's square over the top print's corner.
 */
fun pileLayout(w: Float, aspects: List<Float>, seed: Int, minCanister: Float, maxCanister: Float): PileLayout {
    val s = PileStyle
    val h = w * s.boxRatio
    val shapes = aspects.ifEmpty { listOf(s.drawnAspect) }.take(4)
    val depth = shapes.size
    val layers = s.layers.getValue(depth)
    // Drawn bottom to top, so a roll keeps its pile across visits.
    val random = Random(seed)
    val jitters = layers.indices.map { if (it == layers.lastIndex) 0f else (random.nextFloat() * 2f - 1f) * s.jitter }
    val (fitW, fitH) = w * s.printFitW to h * s.printFitH
    val prints = shapes.mapIndexed { k, aspect ->
        val i = depth - 1 - k
        val layer = layers[i]
        val a = aspect.takeIf { it > 0f } ?: s.drawnAspect
        val size = if (a > fitW / fitH) Size(fitW, fitW / a) else Size(fitH * a, fitH)
        val centre = Offset(w * (s.anchorX + layer.dx), h * (s.anchorY + layer.dy))
        PilePlace(Rect(centre - Offset(size.width / 2, size.height / 2), size), if (k == 0) s.topLean else layer.lean + jitters[i])
    }
    val c = (w * s.canisterShare).coerceIn(minCanister, maxCanister)
    val (artW, artH) = c * (s.artRight - s.artLeft) to c * (s.artBottom - s.artTop)
    val top = prints.first().rect
    val right = (top.right + (1f - s.canisterOver) * artW).coerceAtMost(w)
    val bottom = (top.bottom + s.canisterBelow * artH).coerceAtMost(h)
    val square = Rect(Offset(right - s.artRight * c, bottom - s.artBottom * c), Size(c, c))
    return PileLayout(Size(w, h), prints, PilePlace(square, s.canisterLean))
}

/** How far down its box the pile draws: its lowest print, leant, or the canister's foot. */
fun PileLayout.drawnBottom(): Float {
    val prints = prints.maxOfOrNull { p ->
        val turn = Math.toRadians(p.lean.toDouble())
        val half = (kotlin.math.abs(kotlin.math.sin(turn)) * p.rect.width + kotlin.math.abs(kotlin.math.cos(turn)) * p.rect.height).toFloat() / 2
        p.rect.center.y + half
    } ?: 0f
    val c = canister.rect
    return maxOf(prints, c.top + PileStyle.artBottom * c.height)
}

/** The canister's side for a pile box `w` wide. */
fun pileCanisterSide(w: Dp): Dp = (w * PileStyle.canisterShare).coerceIn(PileStyle.canisterMin, PileStyle.canisterMax)

/** One print of a pile: a photo (prepared, or its `negative`), a drawn negative, a blank, or a dashed outline. */
@Immutable
sealed interface PilePrint {
    val aspect: Float

    class Photo(val image: ImageBitmap, val negative: Boolean) : PilePrint {
        override val aspect get() = image.width.toFloat() / image.height.coerceAtLeast(1)
    }

    data object Drawn : PilePrint {
        override val aspect get() = PileStyle.drawnAspect
    }

    data object Blank : PilePrint {
        override val aspect get() = PileStyle.drawnAspect
    }

    data object Outline : PilePrint {
        override val aspect get() = PileStyle.drawnAspect
    }
}

/**
 * A roll as a pile (direction §4.11): `prints` top first, as wide as it is given and 0.8 of that tall, the
 * `canister` slot over the top print's corner, `after` over all, given the layout. `top`, `over` and `under` go
 * outermost on the top print, the canister and each print below, where the flight hooks. Nothing in it is focusable or
 * speaks: its cell does.
 */
@Composable
fun Pile(
    prints: List<PilePrint>,
    seed: Int,
    modifier: Modifier = Modifier,
    top: Modifier = Modifier,
    over: Modifier = Modifier,
    under: (k: Int, lean: Float) -> Modifier = { _, _ -> Modifier },
    after: @Composable BoxScope.(PileLayout) -> Unit = {},
    canister: @Composable BoxScope.() -> Unit = {},
) {
    val s = PileStyle
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(1f / s.boxRatio)) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val shown = prints.ifEmpty { listOf(PilePrint.Drawn) }.take(4)
        val laid = remember(w, shown.map { it.aspect }, seed, density) {
            with(density) { pileLayout(w, shown.map { it.aspect }, seed, s.canisterMin.toPx(), s.canisterMax.toPx()) }
        }
        // Bottom print first, the top one last, then the canister over them.
        for (k in shown.indices.reversed()) {
            val place = laid.prints[k]
            PrintNode(shown[k], place, if (k == 0) top else under(k, place.lean))
        }
        val can = laid.canister
        Box(Modifier.at(can.rect).then(over).graphicsLayer { rotationZ = can.lean }, content = canister)
        after(laid)
    }
}

/** A node laid at `rect` (px) in its box. */
@Composable
private fun Modifier.at(rect: Rect): Modifier {
    val density = LocalDensity.current
    return offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
        .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
}

/** One print at its place: leant, its table shadow, then its paper and photo, its negative, its blank or its outline. */
@Composable
private fun PrintNode(print: PilePrint, place: PilePlace, hook: Modifier) {
    val s = PileStyle
    val shape = RoundedCornerShape(s.printRadius)
    val base = Modifier.at(place.rect).then(hook).graphicsLayer { rotationZ = place.lean }
    val shaded = base.shadow(s.printBlur, shape, ambientColor = s.printShadow, spotColor = s.printShadow)
    when (print) {
        is PilePrint.Photo -> if (print.negative) {
            Image(
                print.image, null,
                shaded.clip(shape).drawWithContent {
                    drawContent()
                    val line = s.negativeLine.toPx()
                    drawRoundRect(s.negativeEdge, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(s.printRadius.toPx() - line / 2), style = Stroke(line))
                },
                contentScale = ContentScale.Crop,
            )
        } else Box(shaded.background(s.printEdge, shape).padding(s.printBorder)) {
            Image(print.image, null, Modifier.fillMaxSize().clip(RoundedCornerShape(s.printRadius - s.printBorder)), contentScale = ContentScale.Crop)
        }
        PilePrint.Drawn -> Box(shaded.clip(shape).drawBehind { negative() })
        PilePrint.Blank -> Box(shaded.background(s.blank, shape))
        PilePrint.Outline -> Box(base.drawBehind { outline() })
    }
}

/** A ghost's print never seen: its outline dashed, no fill. */
private fun DrawScope.outline() {
    val line = RollStyle.sleeveLine.toPx()
    val dashes = PathEffect.dashPathEffect(floatArrayOf(RollStyle.sleeveDash.toPx(), RollStyle.sleeveGap.toPx()))
    drawRoundRect(
        PileStyle.outline, Offset(line / 2, line / 2), Size(size.width - line, size.height - line),
        CornerRadius(PileStyle.printRadius.toPx() - line / 2), style = Stroke(line, pathEffect = dashes),
    )
}

/** A strip of uncut negative in the orange mask: one denser frame, its holes along both edges, its edge print. */
private fun DrawScope.negative() {
    val s = PileStyle
    val w = size.width
    val h = size.height
    drawRect(s.mask)
    drawRoundRect(s.maskFrame, Offset(w * 0.08f, h * 0.26f), Size(w * 0.84f, h * 0.48f), CornerRadius(h * 0.04f))
    val hole = Size(w / 16f, h * 0.08f)
    for (i in 0 until 7) {
        val x = w * (i + 0.5f) / 7f - hole.width / 2
        drawRoundRect(s.maskHole, Offset(x, h * 0.07f), hole, CornerRadius(hole.height / 3))
        drawRoundRect(s.maskHole, Offset(x, h * 0.85f), hole, CornerRadius(hole.height / 3))
    }
    // The edge print: short marks between the frame and the holes, as a maker's numbers read from afar.
    val y = h * 0.2f
    listOf(0.12f to 0.2f, 0.24f to 0.27f, 0.31f to 0.42f, 0.62f to 0.66f, 0.7f to 0.8f).forEach { (a, b) ->
        drawLine(s.maskInk, Offset(w * a, y), Offset(w * b, y), h * 0.035f)
    }
}
