package fr.courtillon.onimobile.ui

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.coverOf
import fr.courtillon.onimobile.roll.decoded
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

    /** `path`'s tiles at `key`, else at any size kept, so a new size starts on the pictures rather than on none. */
    fun any(path: String, key: String): List<ImageBitmap>? =
        tiles[key]?.second ?: tiles.snapshot().entries.firstOrNull { it.key.startsWith("$path|") }?.value?.second
}

/**
 * A roll's cover tiles as its last visit kept them, read off the main thread, each no larger than `least` pixels on its
 * long side needs (the screen's long side unless said), and decoded again only when its files changed; none for a roll
 * never left.
 */
@Composable
internal fun cover(m: RollModel, path: String, least: Int = screenSide()): List<ImageBitmap> {
    LocalCovers.current?.let { return it(path) }
    val context = LocalContext.current
    // Sizes bucketed, so a turn of the phone reads the covers it already holds.
    val key = "$path|${bucketed(least)}"
    val tiles by produceState(Kept.any(path, key) ?: emptyList(), key, m.covered) {
        value = withContext(Dispatchers.IO) {
            val files = (0 until COVER_TILES).map { File(coverOf(context, path), "$it.jpg") }.filter { it.isFile }
            val stamp = files.fold(files.size.toLong()) { a, f -> a * 31 + f.lastModified() + f.length() }
            Kept.tiles[key]?.takeIf { it.first == stamp }?.second
                ?: files.mapNotNull { decoded(it, bucketed(least)) }.also { Kept.tiles.put(key, stamp to it) }
        }
    }
    return tiles
}

/** `least` rounded up to a whole step of 256 pixels. */
private fun bucketed(least: Int): Int = (least + 255) / 256 * 256

/** The screen's long side in pixels: no cover is drawn larger. */
@Composable
private fun screenSide(): Int {
    val c = LocalConfiguration.current
    return with(LocalDensity.current) { maxOf(c.screenWidthDp, c.screenHeightDp).dp.roundToPx() }
}
