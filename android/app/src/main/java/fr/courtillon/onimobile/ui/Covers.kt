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
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Covers laid by hand in place of the cache's and read at once: a shot draws one frame, before any file is read. */
internal val LocalCovers = staticCompositionLocalOf<((String) -> List<ImageBitmap>)?> { null }

/** The decoded covers and their frosts, kept for the process: a card scrolled back into view draws at once. */
private object Kept {
    private const val BUDGET_KB = 24 * 1024
    val tiles = object : LruCache<String, Pair<Long, List<ImageBitmap>>>(BUDGET_KB) {
        override fun sizeOf(key: String, value: Pair<Long, List<ImageBitmap>>) =
            value.second.sumOf { it.asAndroidBitmap().byteCount / 1024 }.coerceAtLeast(1)
    }
    val frosts = LruCache<String, ImageBitmap>(32)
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
 * `lead` blurred small for a sleeve's front `side` wide (seen through it as through glassine), made once off the main
 * thread (at once in a shot); none until it is made.
 */
@Composable
internal fun frostOf(lead: ImageBitmap?, side: Dp): ImageBitmap? {
    lead ?: return null
    val key = "${System.identityHashCode(lead)}|${side.value.roundToInt()}"
    if (LocalInspectionMode.current) return remember(key) { Kept.frosts[key] ?: frost(lead, side).also { Kept.frosts.put(key, it) } }
    val made by produceState(Kept.frosts[key], key) {
        value = Kept.frosts[key] ?: withContext(Dispatchers.Default) { frost(lead, side) }.also { Kept.frosts.put(key, it) }
    }
    return made
}

/** The frost itself: the photo cropped square, read small, blurred. */
private fun frost(lead: ImageBitmap, side: Dp): ImageBitmap {
    val s = DS.HomeStyle
    val n = (side / s.blurStep).roundToInt().coerceAtLeast(2)
    val small = cropped(lead.asAndroidBitmap(), n, n)
    val px = IntArray(n * n).also { small.getPixels(it, 0, n, 0, 0, n, n) }
    repeat(s.blurPasses) { blur(px, n, n, s.blurRadius) }
    return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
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
