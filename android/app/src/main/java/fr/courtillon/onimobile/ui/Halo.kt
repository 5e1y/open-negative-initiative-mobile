package fr.courtillon.onimobile.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.ColorUtils
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.CoverDevelopStyle
import fr.courtillon.onimobile.ds.HaloStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.coverOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

/** A cover's light: its first tile a few pixels wide, held back to a deep glow; no `image` for a roll with no cover. */
class Halo(val image: ImageBitmap?, val monochrome: Boolean)

/** The brightest level a halo's pixel may hold: laid at the halo's alpha on the ground, it just meets the ceiling. */
internal val haloTop: Int = (DS.Colour.ground.red * 255f).let { ground -> (ground + (HaloStyle.ceiling.red * 255f - ground) / HaloStyle.alpha).toInt() }

/**
 * A cover's pixels as its halo's: saturation eased, chroma held under `chroma` in CIELAB, no lighter than `haloTop`,
 * so the glow keeps the roll's own cast and never outshines a deep grey.
 */
fun haloPixels(pixels: IntArray, chroma: Float = HaloStyle.chroma): IntArray {
    val top = haloTop
    val lab = DoubleArray(3)
    ColorUtils.RGBToLAB(top, top, top, lab)
    val lightest = lab[0]
    val xyz = DoubleArray(3)
    return IntArray(pixels.size) { i ->
        val p = pixels[i]
        val (r, g, b) = Triple(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF)
        // Saturation about the pixel's own luma, as a colour matrix sets it.
        val luma = 0.213f * r + 0.715f * g + 0.072f * b
        fun eased(c: Int) = (luma + HaloStyle.saturation * (c - luma)).roundToInt().coerceIn(0, 255)
        ColorUtils.RGBToLAB(eased(r), eased(g), eased(b), lab)
        val held = hypot(lab[1], lab[2]).let { if (it > chroma) chroma / it else 1.0 }
        ColorUtils.LABToXYZ(minOf(lab[0], lightest), lab[1] * held, lab[2] * held, xyz)
        // sRGB from XYZ as ColorUtils computes it, kept clear of the platform's Color so the JVM's tests run it.
        fun level(linear: Double): Int {
            val v = if (linear > 0.0031308) 1.055 * linear.pow(1 / 2.4) - 0.055 else 12.92 * linear
            return (v * 255).roundToInt().coerceIn(0, top)
        }
        val (x, y, z) = xyz
        val red = level((x * 3.2406 + y * -1.5372 + z * -0.4986) / 100)
        val green = level((x * -0.9689 + y * 1.8758 + z * 0.0415) / 100)
        val blue = level((x * 0.0557 + y * -0.2040 + z * 1.0570) / 100)
        (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    }
}

/** Whether `pixels` are a black and white photo's: their mean saturation under the token's. */
fun monochrome(pixels: IntArray): Boolean {
    if (pixels.isEmpty()) return false
    val mean = pixels.sumOf { p ->
        val (r, g, b) = Triple(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF)
        val most = maxOf(r, g, b)
        if (most == 0) 0.0 else (most - minOf(r, g, b)).toDouble() / most
    } / pixels.size
    return mean < CoverDevelopStyle.bwSaturation
}

/** `pixels`, `w` wide, each `by` × `by` block averaged into one pixel: a cover's light is its areas, not its grain. */
internal fun averaged(pixels: IntArray, w: Int, by: Int): Pair<IntArray, Int> {
    if (by <= 1) return pixels to w
    val (cols, rows) = maxOf(w / by, 1) to maxOf(pixels.size / w / by, 1)
    val (bw, bh) = minOf(by, w) to minOf(by, pixels.size / w)
    val out = IntArray(cols * rows) { i ->
        val sums = IntArray(3)
        for (dy in 0 until bh) for (dx in 0 until bw) {
            val p = pixels[(i / cols * by + dy) * w + i % cols * by + dx]
            sums[0] += p shr 16 and 0xFF
            sums[1] += p shr 8 and 0xFF
            sums[2] += p and 0xFF
        }
        val n = bw * bh
        (0xFF shl 24) or (sums[0] / n shl 16) or (sums[1] / n shl 8) or sums[2] / n
    }
    return out to cols
}

/** The light of a cover whose first tile is `pixels`, `w` wide; a black and white roll's is a plain grey. */
internal fun lightOf(pixels: IntArray, w: Int): Halo {
    val mono = monochrome(pixels)
    val held = haloPixels(pixels, if (mono) 0f else HaloStyle.chroma)
    return Halo(Bitmap.createBitmap(held, w, held.size / w, Bitmap.Config.ARGB_8888).asImageBitmap(), mono)
}

/** The decoder's own halvings are averaged ones up to this; past it, it would drop pixels. */
private const val DECODED = 8

/** The light of the cover whose first tile is `file`, read no wider than the halo needs; none when it is not there. */
private fun lightOf(file: File): Halo = runCatching {
    if (!file.isFile) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var shrink = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / shrink > HaloStyle.side) shrink *= 2
    val sample = minOf(shrink, DECODED)
    val small = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching null
    val pixels = IntArray(small.width * small.height)
    small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
    val (areas, w) = averaged(pixels, small.width, shrink / sample)
    lightOf(areas, w)
}.getOrNull() ?: Halo(null, false)

/** Each cover's light as last read, for the session: read once per cover written, whoever asks, off the main thread. */
class Lights(private val scope: CoroutineScope) {
    private val kept = mutableStateMapOf<String, Halo>()
    private val asked = mutableMapOf<String, Int>()

    /** Roll `path`'s light as last read, the one before while a newer is read; null until the first. */
    operator fun get(path: String): Halo? = kept[path]

    internal fun keep(path: String, light: Halo) {
        kept[path] = light
    }

    /** Reads roll `path`'s light from its cover's first tile, `file`, unless it was asked for this `version` of the cover. */
    fun ask(path: String, version: Int, file: File) {
        if (asked.put(path, version) == version) return
        scope.launch {
            val light = withContext(Dispatchers.IO) { lightOf(file) }
            if (asked[path] == version) kept[path] = light
        }
    }
}

/** Roll `path`'s light, read again behind the one shown each time its cover is written. */
@Composable
internal fun halo(m: RollModel, path: String): Halo? {
    val context = LocalContext.current
    val version = m.covered
    LaunchedEffect(path, version) { m.lights.ask(path, version, File(coverOf(context, path), "0.jpg")) }
    return m.lights[path]
}

private class Piece(val brush: Brush, val at: Offset, val size: Size)

/**
 * The halo's mask round a cover of `w` by `h` pixels with corners of `r`: whole over the cover, falling to nothing
 * `s` pixels out, along its sides and round its corners. Laid on whole pixels, so no seam shows where two pieces meet.
 */
private class Feather {
    private var cut = listOf<Int>()
    private var pieces = listOf<Piece>()

    fun pieces(w: Int, h: Int, r: Int, s: Int): List<Piece> {
        val asked = listOf(w, h, r, s)
        if (asked == cut) return pieces
        cut = asked
        val side = HaloStyle.fall.map { (at, left) -> at to Color.Black.copy(alpha = left) }.toTypedArray()
        val round = (listOf(0f to Color.Black) + HaloStyle.fall.map { (at, left) -> (r + at * s) / (r + s) to Color.Black.copy(alpha = left) }).toTypedArray()
        val (wf, hf, rf, sf) = asked.map { it.toFloat() }
        val (along, down) = Size(wf - 2 * rf, sf) to Size(sf, hf - 2 * rf)
        val corner = Size(rf + sf, rf + sf)
        fun turned(cx: Float, cy: Float) = Brush.radialGradient(*round, center = Offset(cx, cy), radius = rf + sf)
        pieces = listOf(
            Piece(Brush.verticalGradient(*side, startY = 0f, endY = -sf), Offset(rf, -sf), along),
            Piece(Brush.verticalGradient(*side, startY = hf, endY = hf + sf), Offset(rf, hf), along),
            Piece(Brush.horizontalGradient(*side, startX = 0f, endX = -sf), Offset(-sf, rf), down),
            Piece(Brush.horizontalGradient(*side, startX = wf, endX = wf + sf), Offset(wf, rf), down),
            Piece(turned(rf, rf), Offset(-sf, -sf), corner),
            Piece(turned(wf - rf, rf), Offset(wf - rf, -sf), corner),
            Piece(turned(rf, hf - rf), Offset(-sf, hf - rf), corner),
            Piece(turned(wf - rf, hf - rf), Offset(wf - rf, hf - rf), corner),
        )
        return pieces
    }
}

/**
 * The roll left last lights the ground round its cover with the cover's own colours, behind the whole grid and moving
 * with it. Home alone has it: the editor, Prepare and Preparing stay on the plain canvas, where a photo is judged.
 */
@Composable
internal fun Modifier.halo(m: RollModel, hero: String?, grid: LazyGridState, padding: PaddingValues): Modifier {
    val light = hero?.let { halo(m, it) }
    var shown by remember { mutableStateOf(light?.image) }
    var gone by remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(1f) }
    // While a new hero's light is read, the one shown stays: it gives way once, to the light that is.
    val image = if (hero != null && light == null) shown else light?.image
    LaunchedEffect(image) {
        if (image === shown) return@LaunchedEffect
        gone = shown
        shown = image
        fade.snapTo(0f)
        fade.animateTo(1f, tween(HaloStyle.fadeMs, easing = EaseInOut))
        gone = null
    }
    val still = LocalStill.current
    val layer = remember { Paint().apply { alpha = HaloStyle.alpha } }
    val feather = remember { Feather() }
    val start = padding.calculateStartPadding(LocalLayoutDirection.current)
    val key = "hero:$hero"
    return drawBehind {
        val info = grid.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return@drawBehind
        // No light of the print shows round a negative: the halo comes up with the cover's first tile.
        val lit = if (hero == null) 0f else still?.t ?: m.tray.lit(hero, m.developed)
        val (old, new) = gone to shown.takeIf { lit > 0f }
        if (old == null && new == null) return@drawBehind
        val (spill, radius) = HaloStyle.spill.roundToPx() to DS.HomeStyle.cardRadius.roundToPx()
        val (w, h) = item.size.width to item.size.height
        // An item's offset is counted from inside the grid's content padding.
        val (x, y) = item.offset.x + start.roundToPx() to item.offset.y + info.beforeContentPadding
        val (corner, whole) = IntOffset(-spill, -spill) to IntSize(w + 2 * spill, h + 2 * spill)
        clipRect {
            translate(x.toFloat(), y.toFloat()) {
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(-spill.toFloat(), -spill.toFloat(), (w + spill).toFloat(), (h + spill).toFloat()), layer)
                    // A few pixels drawn this wide are their own blur.
                    old?.let { drawImage(it, dstOffset = corner, dstSize = whole, alpha = 1f - fade.value, filterQuality = FilterQuality.Low) }
                    new?.let { drawImage(it, dstOffset = corner, dstSize = whole, alpha = fade.value * lit, filterQuality = FilterQuality.Low) }
                    for (piece in feather.pieces(w, h, radius, spill)) drawRect(piece.brush, piece.at, piece.size, blendMode = BlendMode.DstIn)
                    canvas.restore()
                }
            }
        }
    }
}
