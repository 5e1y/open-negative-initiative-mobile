package fr.courtillon.onimobile.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.coverOf
import java.io.File
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Covers laid by hand in place of the cache's and read at once: a shot draws one frame, before any file is read. */
internal val LocalCovers = staticCompositionLocalOf<((String) -> List<ImageBitmap>)?> { null }

/**
 * A roll's cover as light: its lead photo blurred small (`frost`, seen through a sleeve), darkened until `ink` reads
 * 4.5:1 on it (`fill`), and its `halo` spilling past the tile's edge. Each drawn stretched, nothing blurred per frame.
 */
class Glow(val fill: ImageBitmap, val frost: ImageBitmap, val halo: ImageBitmap)

/** The decoded covers and their glows, kept for the process: a card scrolled back into view draws at once. */
private object Kept {
    private const val BUDGET_KB = 24 * 1024
    val tiles = object : LruCache<String, Pair<Long, List<ImageBitmap>>>(BUDGET_KB) {
        override fun sizeOf(key: String, value: Pair<Long, List<ImageBitmap>>) =
            value.second.sumOf { it.asAndroidBitmap().byteCount / 1024 }.coerceAtLeast(1)
    }
    val glows = LruCache<String, Glow>(32)
}

/**
 * A roll's cover tiles as its last visit kept them, read off the main thread, each no larger than `least` pixels on its
 * long side needs, and decoded again only when its files changed; none for a roll never left.
 */
@Composable
internal fun cover(m: RollModel, path: String, least: Int = Int.MAX_VALUE): List<ImageBitmap> {
    LocalCovers.current?.let { return it(path) }
    val context = LocalContext.current
    val key = "$path|$least"
    val tiles by produceState(Kept.tiles[key]?.second ?: emptyList(), key, m.covered) {
        value = withContext(Dispatchers.IO) {
            val files = (0 until COVER_TILES).map { File(coverOf(context, path), "$it.jpg") }.filter { it.isFile }
            val stamp = files.fold(files.size.toLong()) { a, f -> a * 31 + f.lastModified() + f.length() }
            Kept.tiles[key]?.takeIf { it.first == stamp }?.second
                ?: files.mapNotNull { decoded(it, least) }.also { Kept.tiles.put(key, stamp to it) }
        }
    }
    // The open roll's photo as the screen last showed it is its cover until the one written since has been read.
    val own = m.lastCover?.second?.takeIf { path == m.folder && m.covered <= m.coveredAt }
    return remember(own, tiles) { if (own != null) listOf(own) + tiles.drop(1) else tiles }
}

/** `file` read at the coarsest halving that keeps `least` pixels on its long side. */
private fun decoded(file: File, least: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (2 * sample) >= least) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

/**
 * `lead`'s glow for a tile `width` by `height` with corners `radius`, made once off the main thread (at once in a
 * shot); none until it is made.
 */
@Composable
internal fun glowOf(lead: ImageBitmap?, width: Dp, height: Dp, radius: Dp): Glow? {
    lead ?: return null
    val key = "${System.identityHashCode(lead)}|${width.value.roundToInt()}|${height.value.roundToInt()}"
    if (LocalInspectionMode.current) return remember(key) { Kept.glows[key] ?: glow(lead, width, height, radius).also { Kept.glows.put(key, it) } }
    val made by produceState(Kept.glows[key], key) {
        value = Kept.glows[key] ?: withContext(Dispatchers.Default) { glow(lead, width, height, radius) }.also { Kept.glows.put(key, it) }
    }
    return made
}

/** The glow itself: the photo cropped to the tile's shape, read small, blurred, then darkened and spilled. */
private fun glow(lead: ImageBitmap, width: Dp, height: Dp, radius: Dp): Glow {
    val s = DS.HomeStyle
    val w = (width / s.blurStep).roundToInt().coerceAtLeast(2)
    val h = (height / s.blurStep).roundToInt().coerceAtLeast(2)
    val small = cropped(lead.asAndroidBitmap(), w, h)
    val px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
    repeat(s.blurPasses) { blur(px, w, h, s.blurRadius) }
    val frost = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    // Darkened as a whole, its hues kept, until its brightest point is dim enough for ink over it.
    var (lo, hi) = 0f to 1f
    repeat(12) {
        val f = (lo + hi) / 2
        if (px.maxOf { luminance(it, f) } <= s.coverLight) lo = f else hi = f
    }
    val fill = Bitmap.createBitmap(px.map { scaled(it, lo) }.toIntArray(), w, h, Bitmap.Config.ARGB_8888)
    return Glow(fill.asImageBitmap(), frost.asImageBitmap(), halo(px, w, h, width, height, radius).asImageBitmap())
}

/** The spill past the tile: the frost's colour at the nearest edge, `haloEdge` strong at the edge, fading to nothing. */
private fun halo(px: IntArray, w: Int, h: Int, width: Dp, height: Dp, radius: Dp): Bitmap {
    val s = DS.HomeStyle
    val step = s.haloStep.value
    val spill = s.halo.value
    val (tw, th, r) = Triple(width.value, height.value, radius.value)
    val hw = ((tw + 2 * spill) / step).roundToInt()
    val hh = ((th + 2 * spill) / step).roundToInt()
    val out = IntArray(hw * hh)
    for (y in 0 until hh) for (x in 0 until hw) {
        // Where the pixel lies on the tile, in dp, and its distance out from the rounded edge.
        val (dx, dy) = (x + 0.5f) * step - spill to (y + 0.5f) * step - spill
        val qx = max(r - dx, dx - (tw - r)).coerceAtLeast(0f)
        val qy = max(r - dy, dy - (th - r)).coerceAtLeast(0f)
        val beyond = hypot(qx, qy) - r
        val share = when {
            beyond <= 0f -> 1f
            beyond >= spill -> 0f
            else -> (1f - beyond / spill).pow(2)
        }
        val sx = (dx.coerceIn(0f, tw - 1) / tw * w).toInt().coerceIn(0, w - 1)
        val sy = (dy.coerceIn(0f, th - 1) / th * h).toInt().coerceIn(0, h - 1)
        val c = px[sy * w + sx]
        out[y * hw + x] = ((s.haloEdge * share * 255).roundToInt() shl 24) or (c and 0xFFFFFF)
    }
    return Bitmap.createBitmap(out, hw, hh, Bitmap.Config.ARGB_8888)
}

/** `src` cropped to the middle of its `w` by `h` shape and read that small, through a larger step so it averages. */
private fun cropped(src: Bitmap, w: Int, h: Int): Bitmap {
    val aspect = w.toFloat() / h
    val (cw, ch) = if (src.width.toFloat() / src.height > aspect) (src.height * aspect).roundToInt() to src.height else src.width to (src.width / aspect).roundToInt()
    val from = Rect((src.width - cw) / 2, (src.height - ch) / 2, (src.width + cw) / 2, (src.height + ch) / 2)
    val mid = Bitmap.createBitmap(w * 4, h * 4, Bitmap.Config.ARGB_8888)
    Canvas(mid).drawBitmap(src.copy(Bitmap.Config.ARGB_8888, false), from, Rect(0, 0, mid.width, mid.height), Paint(Paint.FILTER_BITMAP_FLAG))
    return Bitmap.createScaledBitmap(mid, w, h, true)
}

/** One box blur of `radius` pixels, across then down, its edges held. */
private fun blur(px: IntArray, w: Int, h: Int, radius: Int) {
    val tmp = IntArray(px.size)
    fun pass(from: IntArray, to: IntArray, across: Boolean) {
        val (n, lines) = if (across) w to h else h to w
        for (line in 0 until lines) for (i in 0 until n) {
            var (r, g, b) = Triple(0, 0, 0)
            for (k in -radius..radius) {
                val j = (i + k).coerceIn(0, n - 1)
                val c = from[if (across) line * w + j else j * w + line]
                r += c shr 16 and 0xFF
                g += c shr 8 and 0xFF
                b += c and 0xFF
            }
            val d = 2 * radius + 1
            to[if (across) line * w + i else i * w + line] = (0xFF shl 24) or (r / d shl 16) or (g / d shl 8) or (b / d)
        }
    }
    pass(px, tmp, true)
    pass(tmp, px, false)
}

private fun linear(c: Float): Float = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

/** Relative luminance of `c` with its channels scaled by `f`. */
private fun luminance(c: Int, f: Float): Float {
    val ch = { shift: Int -> linear((c shr shift and 0xFF) / 255f * f) }
    return 0.2126f * ch(16) + 0.7152f * ch(8) + 0.0722f * ch(0)
}

private fun scaled(c: Int, f: Float): Int {
    val ch = { shift: Int -> min(255, ((c shr shift and 0xFF) * f).roundToInt()) }
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}
