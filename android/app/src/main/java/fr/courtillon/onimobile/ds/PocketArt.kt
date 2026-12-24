package fr.courtillon.onimobile.ds

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.text.TextMeasurer

/** What a pocket is made from, its paper bare without a `film`: one with the same recipe is the same pocket, `wide` pixels across its place. */
@Immutable
data class PocketRecipe(val look: PocketLook, val film: PocketColours?, val name: String, val count: String?, val wide: Int, val fontScale: Float)

/** One sheet made once: its image, and the part of the sheet's plane it covers, in units. */
internal class PocketSheet(val image: ImageBitmap, val area: Rect) {
    /** Pixels a unit. */
    val scale = image.width / area.width
}

/** A pocket's spine alone, all there is to see of one lying on Home's shelf, and the colours of the sheets behind it. */
internal class PocketSpine(val sheet: PocketSheet, val colours: PocketPalette)

/** A pocket's sheets, each made once at the screen's own pixels: every frame only lays them. */
class PocketArt internal constructor(
    internal val look: PocketLook,
    internal val colours: PocketPalette,
    /** Pixels a unit in every image. */
    internal val scale: Float,
    internal val back: PocketSheet,
    internal val front: PocketSheet,
    /** The flap's two faces, its hinge on the back's edge. */
    internal val inner: PocketSheet?,
    internal val outer: PocketSheet?,
    /** A print's soft shadow. */
    internal val print: PocketSheet,
    internal val spine: PocketSpine,
    /** Made on fewer pixels, to be seen only while it moves. */
    internal val draft: Boolean = false,
) {
    /** What the images weigh. */
    val bytes = listOfNotNull(back, front, inner, outer, print, spine.sheet).sumOf { it.image.width * it.image.height * 4 }
}

/** `look`'s paper alone, a square of `side` pixels lit as a pocket is, cut edge to edge. */
internal fun paperArt(look: PocketLook, film: PocketColours?, side: Int, density: Float, measurer: TextMeasurer, grain: (PocketPaper) -> ImageBitmap?, blur: (Paint, Float) -> Unit): ImageBitmap {
    val area = Rect(0f, 0f, side / density, side / density)
    val colours = paletteOf(look, film)
    return PocketBench(colours, look.paper, density, grain, measurer, 1f, "", null, blur).image(area) {
        sheet(cut(-4f, -4f, area.width + 8, area.height + 8, 0f), colours.face, Lay(area, shadow = 0f, edge = 0f))
    }.apply { prepareToDraw() }
}

/** `r` made, sheet by sheet; heavy, so never on the main thread but for a shot. `blur` is a paint's, by a spread in units. */
internal fun pocketArt(r: PocketRecipe, measurer: TextMeasurer, grain: (PocketPaper) -> ImageBitmap?, blur: (Paint, Float) -> Unit): PocketArt = pocketMade(r, 1f, measurer, grain, blur)

/** `r` made on `PocketStyle.draft` of its pixels a side, laid in the same units: it stands in `r`'s place to the pixel. */
internal fun pocketDraft(r: PocketRecipe, measurer: TextMeasurer, grain: (PocketPaper) -> ImageBitmap?, blur: (Paint, Float) -> Unit): PocketArt = pocketMade(r, PocketStyle.draft, measurer, grain, blur)

private fun pocketMade(r: PocketRecipe, share: Float, measurer: TextMeasurer, grain: (PocketPaper) -> ImageBitmap?, blur: (Paint, Float) -> Unit): PocketArt {
    val s = PocketStyle
    val shape = r.look.shape
    val scale = r.wide / s.wide * s.finer * share
    val colours = paletteOf(r.look, r.film)
    val bench = PocketBench(colours, r.look.paper, scale, grain, measurer, r.fontScale, r.name, r.count, blur)
    fun made(area: Rect, draw: PocketBench.() -> Unit) = PocketSheet(bench.image(area, draw).apply { prepareToDraw() }, area)
    val sheet = Rect(-s.air, -s.over, s.across + s.air, shape.front + s.air)
    val flap = shape.flap + s.air
    val print = Rect(Offset.Zero, Size(s.printWide, s.printTall))
    return PocketArt(
        r.look, colours, scale,
        back = made(sheet) { back(shape) },
        front = made(sheet) { front(shape) },
        inner = if (shape.flap > 0f) made(Rect(-s.air, -flap, s.across + s.air, 0f)) { inner(shape) } else null,
        outer = if (shape.flap > 0f) made(Rect(-s.air, 0f, s.across + s.air, flap)) { outer(shape) } else null,
        print = made(print.inflate(s.air)) {
            for ((drop, reach, dark) in listOf(Triple(1f, 1f, 0.55f), Triple(3f, 4.5f, 0.38f))) canvas.drawRect(print.translate(0f, drop), paint(shade(dark)).also { blur(it, reach) })
        },
        spine = pocketSpine(r, measurer, grain, blur),
        draft = share < 1f,
    )
}

/** `r`'s spine alone, made as its pocket is. */
internal fun pocketSpine(r: PocketRecipe, measurer: TextMeasurer, grain: (PocketPaper) -> ImageBitmap?, blur: (Paint, Float) -> Unit): PocketSpine {
    val colours = paletteOf(r.look, r.film)
    val bench = PocketBench(colours, r.look.paper, r.wide / PocketStyle.wide * PocketStyle.finer, grain, measurer, r.fontScale, r.name, r.count, blur)
    val area = Rect(0f, 0f, PocketStyle.across, SpineStyle.deep)
    return PocketSpine(PocketSheet(bench.image(area) { spine(canned = r.film != null) }.apply { prepareToDraw() }, area), colours)
}
