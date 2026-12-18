package fr.courtillon.onimobile.ui

import android.graphics.BitmapFactory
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
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.coverOf
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Covers laid by hand in place of the cache's and read at once: a shot draws one frame, before any file is read. */
internal val LocalCovers = staticCompositionLocalOf<((String) -> List<ImageBitmap>)?> { null }

/** The decoded covers, kept for the process: a card scrolled back into view draws at once. */
private object Kept {
    private const val BUDGET_KB = 24 * 1024
    val tiles = object : LruCache<String, Pair<Long, List<ImageBitmap>>>(BUDGET_KB) {
        override fun sizeOf(key: String, value: Pair<Long, List<ImageBitmap>>) =
            value.second.sumOf { it.asAndroidBitmap().byteCount / 1024 }.coerceAtLeast(1)
    }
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
