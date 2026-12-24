package fr.courtillon.onimobile.ui

import android.content.Context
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
internal object Kept {
    /** The pictures of ten rolls or so, an eighth of the memory the phone gives the app. */
    private val budgetKb = (Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()
    val tiles = object : LruCache<String, Pair<Long, List<ImageBitmap>>>(budgetKb) {
        override fun sizeOf(key: String, value: Pair<Long, List<ImageBitmap>>) =
            value.second.sumOf { it.asAndroidBitmap().byteCount / 1024 }.coerceAtLeast(1)
    }

    /** `path`'s tiles at `key`, else at any size kept, so a new size starts on the pictures rather than on none. */
    fun any(path: String, key: String): List<ImageBitmap>? =
        tiles[key]?.second ?: tiles.snapshot().entries.filter { it.key.startsWith("$path|") }.maxByOrNull { it.key.substringAfterLast('|').toInt() }?.value?.second
}

/** The app is cached by the system: only the covers used last stay. */
internal fun letCoversGo() = Kept.tiles.trimToSize(Kept.tiles.maxSize() / 4)

/**
 * A roll's cover tiles as its last visit kept them, read off the main thread, each no larger than `least` pixels on its
 * long side needs (the screen's long side unless said), and decoded again only when its files changed; none for a roll
 * never left.
 */
@Composable
internal fun cover(m: RollModel, path: String, least: Int = screenSide()): List<ImageBitmap> {
    LocalCovers.current?.let { return it(path) }
    val context = LocalContext.current
    val key = keyOf(path, least)
    val tiles by produceState(Kept.any(path, key) ?: emptyList(), key, m.covered) { value = coverRead(context, path, least) }
    return tiles
}

/** Roll `path`'s cover read off the main thread and kept, as `cover` asks for it. */
internal suspend fun coverRead(context: Context, path: String, least: Int): List<ImageBitmap> = withContext(Dispatchers.IO) {
    val key = keyOf(path, least)
    val files = (0 until COVER_TILES).map { File(coverOf(context, path), "$it.jpg") }.filter { it.isFile }
    val stamp = files.fold(files.size.toLong()) { a, f -> a * 31 + f.lastModified() + f.length() }
    Kept.tiles[key]?.takeIf { it.first == stamp }?.second
        ?: files.mapNotNull { decoded(it, bucketed(least)) }.also { Kept.tiles.put(key, stamp to it) }
}

/** Sizes bucketed, so a turn of the phone reads the covers it already holds. */
private fun keyOf(path: String, least: Int) = "$path|${bucketed(least)}"

/** `least` rounded up to a whole step of 256 pixels. */
private fun bucketed(least: Int): Int = (least + 255) / 256 * 256

/** The screen's long side in pixels: no cover is drawn larger. */
@Composable
private fun screenSide(): Int {
    val c = LocalConfiguration.current
    return with(LocalDensity.current) { maxOf(c.screenWidthDp, c.screenHeightDp).dp.roundToPx() }
}
