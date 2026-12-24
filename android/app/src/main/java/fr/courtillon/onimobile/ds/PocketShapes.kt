package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * The thirteen pockets, sheet by sheet: the back from its foot up, the front from its edge (y 0) down to its foot, the
 * flap from the back's edge. Every number is in `PocketStyle`'s units.
 */

private const val W = PocketStyle.across

private fun box(x: Float, y: Float, w: Float, h: Float) = Rect(Offset(x, y), Size(w, h))

/** The back sheet of `shape`, standing over its front's edge by its own step. */
internal fun PocketBench.back(shape: PocketShape) {
    val h = shape.front
    fun plain(up: Float) = sheet(cut(0f, -up, W, h + up - 1), colours.inside, Lay(box(0f, -up, W, h + up), light = 0.7f, edge = 0.7f, body = paper.body))
    when (shape) {
        PocketShape.NOTCH -> plain(22f)
        PocketShape.TUCK, PocketShape.ENVELOPE, PocketShape.STRING, PocketShape.TEAR -> plain(0f)
        PocketShape.WINDOW, PocketShape.CUFF -> plain(14f)
        PocketShape.CLEAR -> sheet(cut(0f, -16f, W, h + 15), colours.face, Lay(box(0f, -16f, W, h + 16), body = min(paper.body, 0.26f)))
        PocketShape.TAB -> plain(20f)
        PocketShape.BIAS -> plain(12f)
        PocketShape.CASE -> sheet(cut(0f, -9f, W, h + 8, 2f), colours.inside, Lay(box(0f, -9f, W, h), body = paper.body))
        PocketShape.STAMP -> sheet(perforated(-20f, h), colours.inside, Lay(box(0f, -20f, W, h + 20), body = paper.body))
        PocketShape.GUSSET -> plain(40f)
    }
}

/** The front sheet of `shape`, with what is printed and fixed on it but its canister. */
internal fun PocketBench.front(shape: PocketShape) {
    val h = shape.front
    val c = colours
    val whole = box(0f, 0f, W, h)
    fun lay(belly: Float = 0f, shadow: Float = 0.5f, reach: Float = 9f, light: Float = 1f, at: Rect = whole) = Lay(at, shadow, reach, light, belly = belly, body = paper.body)
    fun sides() = listOf(10f, W - 10).forEach { crease(Offset(it, 0f), Offset(it, h), 0.75f) }
    /** The name at the front's own place, its foot `foot` over the pocket's. */
    fun name(foot: Float = 22f, x: Float = 22f, room: Float = 232f, size: Float = PocketStyle.nameSize, lines: Int = PocketStyle.nameLines) = press(words(size, room, lines), x, h - foot)
    when (shape) {
        PocketShape.NOTCH -> sheet(notched(h), c.face, lay(1f)) {
            fill(0f, h - 15, W, 15f, c.accent)
            sides()
            name(32f)
        }
        PocketShape.TUCK -> {
            sheet(cut(0f, 0f, W, h), c.face, lay(1f)) { sides(); name() }
            // The slit the tongue goes into.
            for ((by, colour, width) in listOf(Triple(0f, shade(0.6f), 2f), Triple(1.4f, lit(0.5f), 0.9f))) {
                line(Path().apply { moveTo(W / 2 - 58, TUCKED - 2 + by); quadraticBezierTo(W / 2, TUCKED + 2 + by, W / 2 + 58, TUCKED - 2 + by) }, colour, width)
            }
        }
        PocketShape.ENVELOPE -> {
            sheet(cut(Corner(0f, 0f, 1f), Corner(W / 2 - 6, 96f, 12f), Corner(W / 2 - 6, h), Corner(0f, h, 3f)), c.face, lay(shadow = 0.35f, at = box(0f, 0f, W / 2, h)))
            sheet(cut(Corner(W, 0f, 1f), Corner(W, h, 3f), Corner(W / 2 + 6, h), Corner(W / 2 + 6, 96f, 12f)), c.face, lay(shadow = 0.35f, light = 1.15f, at = box(W / 2, 0f, W / 2, h)))
            sheet(cut(Corner(0f, h, 2f), Corner(7f, h - 7, 6f), Corner(W / 2, 54f, 22f), Corner(W - 7, h - 7, 6f), Corner(W, h, 2f)), c.face, lay(0.8f, reach = 6f, at = box(0f, 54f, W, h - 54))) {
                name(13f, 62f, 196f, 23f, 1)
            }
        }
        PocketShape.STRING -> {
            sheet(cut(0f, 0f, W, h), c.face, lay(1f)) { name(size = 30f, lines = 1) }
            washer(PocketStyle.lowerWasher, c.accent)
        }
        PocketShape.WINDOW -> {
            val hole = PocketStyle.window
            val cut = cut(hole.left, hole.top, hole.width, hole.height, 3f)
            sheet(pierced(cut(0f, 0f, W, h), cut), c.face, lay()) { name(24f, 20f, 236f, lines = 1) }
            // The film over the window: the sheet's own thickness shades it, then the light slides across.
            within(cut) {
                canvas.drawPath(pierced(cut(hole.left - 30, hole.top - 30, hole.width + 60, hole.height + 60), cut(hole.left + 0.5f, hole.top + 1, hole.width, hole.height + 6, 3f)), paint(shade(0.75f)).also { blur(it, 2.5f) })
                canvas.drawRect(
                    hole,
                    fall(hole.topLeft, Offset(W - 60, 150f), 0f to lit(0.26f), 0.2f to lit(0.07f), 0.34f to lit(0.02f), 0.36f to lit(0.15f), 0.47f to lit(0.1f), 0.49f to lit(0.01f), 1f to lit(0.05f)),
                )
            }
        }
        PocketShape.CLEAR -> {
            val edge = Path().apply {
                moveTo(0f, 0f)
                lineTo(W / 2 - 42, 0f)
                cubicTo(W / 2 - 26, 0f, W / 2 - 24, 15f, W / 2, 15f)
                cubicTo(W / 2 + 24, 15f, W / 2 + 26, 0f, W / 2 + 42, 0f)
                lineTo(W, 0f)
                lineTo(W, h)
                lineTo(0f, h)
                close()
            }
            sheet(edge, c.face, Lay(whole, body = min(paper.body, 0.3f)))
            // Its welded seams.
            for (seam in listOf(box(0f, 0f, 9f, h), box(W - 9, 0f, 9f, h), box(9f, h - 9, W - 18, 9f))) {
                sheet(cut(seam.left, seam.top, seam.width, seam.height, 0f), c.face, Lay(seam, edge = 0.8f, body = 0.2f))
            }
            val words = words(27f, 218f, 1, grown = false)
            if (named) plate(box(20f, h - 62, words.wide + 30, 44f), c.film.face, 3f) { press(words, 33f, h - 30, c.film.ink) }
        }
        PocketShape.TEAR -> {
            sheet(cut(*teeth(1.5f, 3.4f).toTypedArray(), Corner(W, h, 3f), Corner(0f, h, 3f)), c.face, lay(1f)) {
                fill(0f, 56f, W, 9f, c.accent)
                name()
            }
            // The strip's two rows of stitches, cut through.
            for (y in listOf(56f, 65f)) for (k in 0..((W - 3) / 5.4f).toInt()) {
                fill(3 + k * 5.4f, y - 0.6f, 3f, 1.2f, shade(0.5f))
                fill(3 + k * 5.4f, y + 0.6f, 3f, 0.6f, lit(0.35f))
            }
        }
        PocketShape.TAB -> {
            val words = words(19f, 186f, 1)
            val tab = words.wide + 28
            sheet(
                cut(Corner(0f, -27f, 6f), Corner(tab, -27f, 7f), Corner(tab + 15, 0f, 8f), Corner(W, 0f, 3f), Corner(W, h, 3f), Corner(0f, h, 3f)),
                c.face, lay(0.8f, at = box(0f, -27f, W, h + 27)),
            ) {
                crease(Offset(0f, h - 8), Offset(W, h - 8), 0.8f)
                crease(Offset(0f, h - 13), Offset(W, h - 13), 0.5f)
                press(words, 15f, -6f)
            }
        }
        PocketShape.BIAS -> {
            val at = box(0f, -6f, W, h)
            sheet(cut(Corner(0f, 66f, 2f), Corner(W, -6f, 2f), Corner(W, h, 3f), Corner(0f, h, 3f)), c.accent, lay(shadow = 0.4f, at = at))
            sheet(cut(Corner(0f, -6f, 2f), Corner(W, 74f, 2f), Corner(W, h, 3f), Corner(0f, h, 3f)), c.face, lay(0.9f, at = at)) { name(lines = 1) }
        }
        PocketShape.CUFF -> {
            sheet(cut(0f, 3f, W, h - 3), c.face, lay(1f))
            sheet(cut(Corner(-1.5f, 0f, 4f), Corner(W + 1.5f, 0f, 4f), Corner(W + 1.5f, 40f, 1f), Corner(-1.5f, 40f, 1f)), c.accent, lay(reach = 7f, light = 1.3f, at = box(-2f, 0f, W + 4, 40f))) {
                press(words(24f, 300f, 1), 18f, 29f, c.onAccent)
            }
            // Folded over, the cuff is round where it turns.
            canvas.drawRect(box(-1f, 0.5f, W + 2, 8f), fall(Offset.Zero, Offset(0f, 9f), 0f to lit(0.34f), 1f to lit(0f)))
        }
        PocketShape.CASE -> {
            // The board's own thickness shows round the thumb's cut.
            sheet(thumbed(4f, h), mixed(PocketStyle.board, c.face, 0.25f), Lay(box(0f, -4f, W, h), reach = 12f), PocketPaper.GREYBOARD)
            sheet(thumbed(0f, h), c.face, lay(shadow = 0.55f, reach = 1.5f))
            crease(Offset(7f, 0f), Offset(7f, h), 0.9f)
            val words = words(25f, 200f, 1, grown = false)
            val at = box(22f, h - 76, words.wide + 28, 52f)
            if (named) plate(at, PocketStyle.plate, 2.5f) {
                line(Path().apply { addRect(at.deflate(4.5f)) }, if (c.film.face.luminance() > PocketStyle.pale) c.film.stripe else c.film.face, 1.4f)
                press(words, 37f, h - 41, PocketStyle.inkDark)
            }
        }
        PocketShape.STAMP -> sheet(perforated(0f, h), c.face, lay(0.6f)) {
            fill(13f, 13f, W - 26, h - 26, c.accent)
            fill(15f, 15f, W - 30, h - 30, c.face)
            number(25f, 70f, 58f, c.accent)
            press(words(25f, 212f, 1), 26f, h - 29)
        }
        PocketShape.GUSSET -> {
            for ((up, x, mix) in listOf(Triple(26f, 22f, 0.7f), Triple(13f, W - 86, 0.35f))) sheet(
                cut(
                    Corner(1f, -up, 3f), Corner(x, -up, 4f), Corner(x + 5, -up - 11, 4f), Corner(x + 59, -up - 11, 4f), Corner(x + 64, -up, 4f),
                    Corner(W - 1, -up, 3f), Corner(W - 1, h, 2f), Corner(1f, h, 2f),
                ),
                mixed(c.face, c.accent, mix), lay(reach = 5f, at = box(0f, -up - 11, W, h + up)),
            )
            sheet(cut(0f, 0f, W, h), c.face, lay(1f)) { name() }
        }
    }
}

/** A flap's cut from the back's edge, up while it is open (`way` -1), down over the front once shut (1). */
private fun flapCut(shape: PocketShape, way: Float): Path = when (shape) {
    PocketShape.TUCK -> cut(
        Corner(0f, 0f), Corner(W, 0f), Corner(W - 3, 34 * way, 7f), Corner(W / 2 + 52, 37 * way, 6f), Corner(W / 2 + 44, 66 * way, 24f),
        Corner(W / 2 - 44, 66 * way, 24f), Corner(W / 2 - 52, 37 * way, 6f), Corner(3f, 34 * way, 7f),
    )
    PocketShape.ENVELOPE -> cut(Corner(0f, 0f), Corner(W, 0f), Corner(W - 6, 8 * way, 8f), Corner(W / 2, 124 * way, 22f), Corner(6f, 8 * way, 8f))
    PocketShape.STRING -> cut(Corner(0f, 0f), Corner(W, 0f), Corner(W - 18, 60 * way, 9f), Corner(18f, 60 * way, 9f))
    else -> cut(Corner(0f, 0f), Corner(W, 0f), *teeth(44 * way, 3.4f * way).reversed().toTypedArray())
}

/** The flap's inside, standing up from the back's edge. */
internal fun PocketBench.inner(shape: PocketShape) {
    val f = shape.flap
    val lined = shape == PocketShape.ENVELOPE
    sheet(
        flapCut(shape, -1f), if (lined) colours.face else mixed(colours.face, Color.Black, 0.1f),
        Lay(box(0f, -f, W, f), 0.3f, 4f, edge = 0.8f, body = paper.body),
    )
    if (lined) sheet(cut(Corner(14f, -1f), Corner(W - 14, -1f), Corner(W / 2, -111f, 18f)), colours.accent, Lay(box(14f, -f, W - 28, f), 0f, edge = 0.4f), PocketPaper.SATIN)
    if (shape == PocketShape.TEAR) fill(8f, -34f, W - 16, 14f, lit(0.2f))
    if (shape == PocketShape.STRING) washer(Offset(W / 2, -PocketStyle.upperWasher.y), mixed(colours.face, Color.Black, 0.2f), 4.5f)
}

/** The flap's outside, hanging from the back's edge. */
internal fun PocketBench.outer(shape: PocketShape) {
    sheet(flapCut(shape, 1f), colours.face, Lay(box(0f, 0f, W, shape.flap), 0.6f, 7f, body = max(paper.body, 0.7f)))
    if (shape == PocketShape.STRING) washer(PocketStyle.upperWasher, colours.accent)
}

/** The spine, the one side of a pocket lying on Home's shelf the eye sees: its strip, its name, its folds, its canister's room if `canned`. */
internal fun PocketBench.spine(canned: Boolean) {
    val s = SpineStyle
    val at = box(0f, 0f, W, s.deep)
    sheet(cut(at.left, at.top, at.width, at.height, s.corner), colours.face, Lay(at, shadow = 0f, light = 0.8f)) {
        fill(0f, 0f, s.strip, s.deep, colours.accent)
        for (y in s.folds) crease(Offset(s.foldFrom, s.deep * y), Offset(W - if (canned) s.foldCanned else s.foldBare, s.deep * y))
        press(words(s.name, s.foldFrom - s.nameAt - s.nameAir, lines = 1, least = PocketStyle.nameOne), s.nameAt, s.nameFoot)
    }
}

/** How deep a tongue goes before the front's slit hides it. */
internal const val TUCKED = 45f

/** A label stuck on the pocket, cut square. */
private fun PocketBench.plate(at: Rect, colour: Color, reach: Float, ink: () -> Unit) =
    sheet(cut(at.left, at.top, at.width, at.height, 1.75f), colour, Lay(at, reach = reach), PocketPaper.WOVE, ink)

/** An edge cut by pinking shears: `high` teeth along `y`. */
private fun teeth(y: Float, high: Float): List<Corner> {
    val n = (W / 7).roundToInt()
    return (0..2 * n).map { Corner(W * it / (2 * n), if (it % 2 == 0) y else y - high) }
}

/** A front whose edge is notched for the thumb. */
private fun notched(h: Float) = Path().apply {
    val r = 29f
    val q = sqrt(r * r - 16)
    val from = 180f - Math.toDegrees(0.32).toFloat()
    moveTo(3f, 0f)
    lineTo(W / 2 - q - 5, 0f)
    quadraticBezierTo(W / 2 - q - 0.6f, 0f, W / 2 - q + 0.4f, 5f)
    arcTo(Rect(Offset(W / 2, -4f), r), from, 180f - 2 * from, false)
    quadraticBezierTo(W / 2 + q + 0.6f, 0f, W / 2 + q + 5, 0f)
    lineTo(W - 3, 0f)
    quadraticBezierTo(W, 0f, W, 3f)
    lineTo(W, h - 3)
    quadraticBezierTo(W, h, W - 3, h)
    lineTo(3f, h)
    quadraticBezierTo(0f, h, 0f, h - 3)
    lineTo(0f, 3f)
    quadraticBezierTo(0f, 0f, 3f, 0f)
    close()
}

/** A board front, `up` over its edge, with a deep round cut for the thumb. */
private fun thumbed(up: Float, h: Float) = Path().apply {
    val r = 38f
    moveTo(0f, -up)
    lineTo(W / 2 - r - 5, -up)
    quadraticBezierTo(W / 2 - r, -up, W / 2 - r, 5 - up)
    cubicTo(W / 2 - r, r - 6 - up, W / 2 + r, r - 6 - up, W / 2 + r, 5 - up)
    quadraticBezierTo(W / 2 + r, -up, W / 2 + r + 5, -up)
    lineTo(W, -up)
    lineTo(W, h)
    lineTo(0f, h)
    close()
}

/** A stamp's edge, half holes torn evenly along its four sides, from `top` to `h`. */
private fun perforated(top: Float, h: Float) = Path().apply {
    val r = 3.1f
    fun side(x1: Float, y1: Float, x2: Float, y2: Float) {
        val long = hypot(x2 - x1, y2 - y1)
        val n = (long / 10.4f).roundToInt()
        val (ux, uy) = (x2 - x1) / long to (y2 - y1) / long
        val turn = (atan2(uy, ux) * 180 / PI).toFloat()
        for (i in 0 until n) {
            val at = (i + 0.5f) * long / n
            lineTo(x1 + ux * (at - r), y1 + uy * (at - r))
            arcTo(Rect(Offset(x1 + ux * at, y1 + uy * at), r), turn + 180, -180f, false)
        }
        lineTo(x2, y2)
    }
    moveTo(0f, top)
    side(0f, top, W, top)
    side(W, top, W, h)
    side(W, h, 0f, h)
    side(0f, h, 0f, top)
    close()
}
