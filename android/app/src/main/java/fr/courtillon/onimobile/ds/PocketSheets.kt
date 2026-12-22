package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tan

/** The colours one pocket is pressed in: its sheets, the ink, the accent of its strips and the ink on it, its inside. */
class PocketPalette(val face: Color, val ink: Color, val accent: Color, val inside: Color, val onAccent: Color, val film: PocketColours)

/** `film`'s colours laid on `look`'s paper. */
fun paletteOf(look: PocketLook, film: PocketColours): PocketPalette {
    val s = PocketStyle
    val (face, ink, accent) = when (look.tint) {
        PocketTint.FILM -> film
        PocketTint.BARE -> PocketColours(look.paper.bare, s.inkDark, if (film.face.luminance() > s.pale) film.stripe else film.face)
        // A black film's own colour is lost on black: its second one, else the ink, stands for it.
        PocketTint.BLACK -> PocketColours(s.black, s.inkOnBlack, listOf(film.face, film.stripe).firstOrNull { contrast(it, s.black) > s.apart } ?: s.inkOnBlack)
    }
    return PocketPalette(face, ink, accent, mixed(face, Color.Black, s.inside), if (contrast(s.inkLight, accent) >= s.legible) s.inkLight else s.inkDark, film)
}

/** `a` with `t` of `b` in it, as inks mix on screen: in sRGB. */
internal fun mixed(a: Color, b: Color, t: Float) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t)

/** A corner of a cut: where it stands and how round it is. */
internal class Corner(val x: Float, val y: Float, val r: Float = 0f)

/** A closed cut through `corners`, each rounded by its own radius. */
internal fun cut(vararg corners: Corner): Path = Path().apply {
    val n = corners.size
    for (i in 0 until n) {
        val (was, c, next) = Triple(corners[(i + n - 1) % n], corners[i], corners[(i + 1) % n])
        val (ax, ay) = was.x - c.x to was.y - c.y
        val (bx, by) = next.x - c.x to next.y - c.y
        val (a, b) = hypot(ax, ay) to hypot(bx, by)
        val angle = acos(((ax * bx + ay * by) / (a * b)).coerceIn(-1f, 1f))
        val reach = if (c.r == 0f || angle < 0.01f) 0f else min(c.r / tan(angle / 2), min(a, b) / 2)
        val (sx, sy) = c.x + ax / a * reach to c.y + ay / a * reach
        if (i == 0) moveTo(sx, sy) else lineTo(sx, sy)
        if (reach == 0f) continue
        // The circle's arc as one cubic: its handles stand this share of the way to the corner.
        val handle = 4f / 3f * tan((PI.toFloat() - angle) / 4f) * tan(angle / 2)
        val (ex, ey) = c.x + bx / b * reach to c.y + by / b * reach
        cubicTo(sx + (c.x - sx) * handle, sy + (c.y - sy) * handle, ex + (c.x - ex) * handle, ey + (c.y - ey) * handle, ex, ey)
    }
    close()
}

internal fun cut(x: Float, y: Float, w: Float, h: Float, r: Float = 2.5f) = cut(Corner(x, y, r), Corner(x + w, y, r), Corner(x + w, y + h, r), Corner(x, y + h, r))

/** How one sheet lies: `box` its light falls across, its shadow's strength and reach, its light's, its belly's. */
internal class Lay(
    val box: Rect,
    val shadow: Float = 0.5f,
    val reach: Float = 9f,
    val light: Float = 1f,
    val edge: Float = 1f,
    val belly: Float = 0f,
    val body: Float = 1f,
    val lip: Boolean = false,
)

/** A name and its count set in a pocket's own units, and how wide they stand. */
internal class Lettering(val name: TextLayoutResult, val count: TextLayoutResult?, val size: Float, val wide: Float)

/**
 * The bench a pocket's sheets are made on, once each, `scale` pixels a unit: paper lit from the top left, its grain laid
 * in hard light over colour and ink alike, words pressed into it. `blur` softens a paint by a spread in units.
 */
internal class PocketBench(
    val colours: PocketPalette,
    val paper: PocketPaper,
    private val scale: Float,
    private val grain: (PocketPaper) -> ImageBitmap?,
    private val measurer: TextMeasurer,
    private val fontScale: Float,
    private val label: String,
    private val number: String?,
    val blur: (Paint, Float) -> Unit,
) {
    private var seed = label.hashCode().mod(997)
    /** A pocket too small for its name wears no label either. */
    val named = label.isNotEmpty()
    lateinit var canvas: Canvas
        private set

    /** One image of `area`, in units, drawn by `draw`. */
    fun image(area: Rect, draw: PocketBench.() -> Unit): ImageBitmap {
        val image = ImageBitmap(max(1, (area.width * scale).roundToInt()), max(1, (area.height * scale).roundToInt()))
        canvas = Canvas(image)
        canvas.scale(scale, scale)
        canvas.translate(-area.left, -area.top)
        draw()
        return image
    }

    fun paint(colour: Color = Color.Black, shader: Shader? = null) = Paint().apply {
        isAntiAlias = true
        color = colour
        this.shader = shader
    }

    fun within(path: Path, draw: () -> Unit) {
        canvas.save()
        canvas.clipPath(path)
        draw()
        canvas.restore()
    }

    fun fall(from: Offset, to: Offset, vararg stops: Pair<Float, Color>) =
        paint(shader = LinearGradientShader(from, to, stops.map { it.second }, stops.map { it.first }))

    /** A sheet of `made` cut along `path`, `colour` under its `ink`, lying as `lay` says. */
    fun sheet(path: Path, colour: Color, lay: Lay, made: PocketPaper = paper, ink: () -> Unit = {}) {
        val box = lay.box
        if (lay.body < 1f) {
            canvas.drawPath(path, paint(shade(0.35f * lay.body)).also { blur(it, 3f) })
            canvas.saveLayer(box.inflate(20f), Paint().apply { alpha = lay.body })
            sheet(path, colour, Lay(box, 0f, lay.reach, lay.light, lay.edge, lay.belly, lip = lay.lip), made, ink)
            canvas.restore()
            return
        }
        if (lay.shadow > 0f) for ((reach, drop) in listOf(lay.reach to 2f, 1.6f to 0.6f)) {
            canvas.save()
            canvas.translate(0f, if (lay.lip) -drop else drop)
            canvas.drawPath(path, paint(shade(lay.shadow)).also { blur(it, reach / 2) })
            canvas.restore()
        }
        val whole = box.inflate(20f)
        within(path) {
            canvas.drawRect(whole, paint(colour))
            ink()
            canvas.drawRect(whole, fall(box.topLeft, Offset(box.left + box.width * 0.55f, box.top + box.height * 1.5f), 0f to lit(0.13f * lay.light), 0.42f to lit(0f), 0.6f to shade(0f), 1f to shade(0.24f * lay.light)))
            // A full pocket's belly.
            if (lay.belly > 0f) canvas.drawRect(
                whole,
                paint(shader = RadialGradientShader(Offset(box.left + box.width * 0.46f, box.top + box.height * 0.42f), box.width * 0.56f, listOf(lit(0.1f * lay.belly), lit(0f), shade(0f), shade(0.17f * lay.belly)), listOf(0f, 0.6f, 0.61f, 1f))),
            )
            if (made == PocketPaper.SATIN) canvas.drawRect(whole, fall(box.topLeft, Offset(box.right, box.top + box.height * 0.9f), 0f to lit(0.05f), 0.22f to lit(0.2f), 0.36f to lit(0.04f), 0.7f to lit(0f), 0.82f to lit(0.09f), 0.92f to lit(0f)))
            grain(made)?.let { grained(it, whole) }
            // The cut edge: bright toward the light, dark away from it.
            if (lay.edge > 0f) canvas.drawPath(
                path,
                (if (lay.lip) fall(box.topLeft, box.bottomLeft, 0f to lit(0.12f), 1f to shade(0.4f))
                else fall(box.topLeft, Offset(box.left + box.width * 0.3f, box.bottom), 0f to lit(0.55f * lay.edge), 0.45f to lit(0.16f * lay.edge), 1f to shade(0.4f * lay.edge)))
                    .apply { style = PaintingStyle.Stroke; strokeWidth = 1.7f },
            )
        }
    }

    /** The grain's tile laid over `area` in hard light, each sheet cut from another part of it. */
    private fun grained(tile: ImageBitmap, area: Rect) {
        seed = (seed * 73 + 41) % 997
        val by = PocketStyle.grain / tile.width
        val at = Offset(seed % PocketStyle.grain, seed * 7 % PocketStyle.grain)
        canvas.save()
        canvas.translate(at.x, at.y)
        canvas.scale(by, by)
        val shader = ImageShader(tile, TileMode.Repeated, TileMode.Repeated)
        canvas.drawRect(Rect((area.topLeft - at) / by, area.size / by), paint(shader = shader).apply { blendMode = BlendMode.Hardlight })
        canvas.restore()
    }

    fun shade(a: Float) = Color.Black.copy(alpha = a.coerceIn(0f, 1f))
    fun lit(a: Float) = Color.White.copy(alpha = a.coerceIn(0f, 1f))

    fun fill(x: Float, y: Float, w: Float, h: Float, colour: Color) = canvas.drawRect(Rect(Offset(x, y), Size(w, h)), paint(colour))

    fun line(path: Path, colour: Color, width: Float) =
        canvas.drawPath(path, paint(colour).apply { style = PaintingStyle.Stroke; strokeWidth = width; strokeCap = StrokeCap.Round })

    /** A fold pressed into the sheet: its shade, and the light its far side takes. */
    fun crease(from: Offset, to: Offset, deep: Float = 1f) {
        for ((by, colour) in listOf(0f to shade(0.2f * deep), 0.9f to lit(0.2f * deep))) canvas.drawLine(
            from + Offset(by, by), to + Offset(by, by), paint(colour).apply { strokeWidth = 0.9f; strokeCap = StrokeCap.Round },
        )
    }

    fun disc(at: Offset, r: Float) = Path().apply { addOval(Rect(at, r)) }

    /** A card washer held by its brass eyelet, what the string winds round. */
    fun washer(at: Offset, colour: Color, r: Float = 10f) {
        sheet(disc(at, r), colour, Lay(Rect(at, r), 0.6f, 3f), PocketPaper.GREYBOARD)
        canvas.drawCircle(at, 3.2f, paint(shader = RadialGradientShader(at - Offset(0.8f, 0.8f), 3.8f, PocketStyle.brass, listOf(0f, 0.55f, 1f))))
        canvas.drawCircle(at + Offset(0.2f, 0.3f), 1.1f, paint(shade(0.55f)))
    }

    /**
     * The roll's name `size` tall in `room` units: on one line down to `nameOne` of it, else on `lines` unbroken lines,
     * else smaller still, then cut. Its count is raised after its last word.
     */
    fun words(size: Float, room: Float, lines: Int = PocketStyle.nameLines, grown: Boolean = true): Lettering {
        val s = PocketStyle
        val flat = Density(1f)
        fun set(style: TextStyle, text: String, px: Float, wide: Float, most: Int) = measurer.measure(
            text, style.copy(fontSize = (px * scale).sp, lineHeight = (px * s.nameLine * scale).sp), TextOverflow.Ellipsis, softWrap = most > 1, maxLines = most,
            constraints = Constraints(maxWidth = (wide * scale).roundToInt().coerceAtLeast(1)), density = flat,
        )
        fun counted(share: Float) = number?.let { set(DS.Type.pocketCount, it, size * share * s.countSize, room, 1) }
        fun after(share: Float) = counted(share)?.let { it.size.width / scale + s.countGap } ?: 0f
        // Fitted by its measure, it is laid unbounded: a pixel's rounding would cut it.
        fun one(share: Float, fits: Boolean) = set(DS.Type.pocket, label, size * share, if (fits) 2 * room else room - after(share), 1)
        val whole = measurer.measure(label, DS.Type.pocket.copy(fontSize = (size * scale).sp), softWrap = false, maxLines = 1, density = flat).size.width / scale
        val most = if (grown) fontScale.coerceIn(1f, DS.Type.pocketMost) else 1f
        val share = min(most, (room - 1f) / (whole + after(1f)))
        fun TextLayoutResult.unbroken(at: Float): Boolean {
            if (hasVisualOverflow) return false
            val ends = (0 until lineCount - 1).map { getLineEnd(it) }
            return ends.all { label[it - 1].let { c -> c.isWhitespace() || c == '-' } } && getLineRight(lineCount - 1) / scale + after(at) <= room
        }
        val (name, at) = if (share >= s.nameOne || lines == 1) max(share, s.nameLeast).let { one(it, share >= s.nameLeast) to it } else {
            generateSequence(s.nameOne) { it - s.nameStep }.takeWhile { it >= s.nameLeast }.map { set(DS.Type.pocket, label, size * it, room, lines) to it }
                .firstOrNull { (set, at) -> set.unbroken(at) } ?: max(share, s.nameLeast).let { one(it, share >= s.nameLeast) to it }
        }
        return Lettering(name, counted(at), size * at, (0 until name.lineCount).maxOf { name.getLineRight(it) } / scale + after(at))
    }

    /** `words` pressed into the sheet, their last line standing on `y`. */
    fun press(words: Lettering, x: Float, y: Float, ink: Color = colours.ink) {
        val last = words.name.lineCount - 1
        press(words.name, x, y - words.name.getLineBaseline(last) / scale, ink)
        val count = words.count ?: return
        val at = Offset(x + words.name.getLineRight(last) / scale + PocketStyle.countGap, y - words.size * PocketStyle.countSize - count.firstBaseline / scale)
        type(count, at, ink.copy(alpha = PocketStyle.countAlpha))
    }

    /** Lettering stamped into paper: the far lip of each letter takes the light, the near one its shade. */
    private fun press(text: TextLayoutResult, x: Float, y: Float, ink: Color) {
        type(text, Offset(x, y + 0.8f), lit(0.3f))
        type(text, Offset(x, y - 0.6f), shade(0.4f))
        type(text, Offset(x, y), ink)
    }

    private fun type(text: TextLayoutResult, at: Offset, ink: Color) {
        canvas.save()
        canvas.translate(at.x, at.y)
        canvas.scale(1 / scale, 1 / scale)
        text.multiParagraph.paint(canvas, ink)
        canvas.restore()
    }

    /** The roll's count alone, set large. */
    fun number(x: Float, y: Float, size: Float, ink: Color) {
        val text = measurer.measure(number ?: return, DS.Type.pocket.copy(fontSize = (size * scale).sp), density = Density(1f), maxLines = 1)
        press(text, x, y - text.firstBaseline / scale, ink)
    }
}

/** `a` with the holes of `b` cut in it. */
internal fun pierced(a: Path, b: Path) = Path().apply {
    fillType = PathFillType.EvenOdd
    addPath(a)
    addPath(b)
}
