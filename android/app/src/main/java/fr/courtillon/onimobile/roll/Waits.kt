package fr.courtillon.onimobile.roll

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** A glimpse read for frame `asked` while `shown` is the frame on show, with its index; none once the step walked on. */
fun <T> glimpseFor(asked: Int, shown: Int, read: T?): Pair<Int, T>? = if (asked == shown) read?.let { asked to it } else null

/**
 * What stands in for photo `index` until its first frame lands: its strip tile, else its roll's cover when the roll
 * was `left` on that photo, read only then.
 */
suspend fun <T> standInOf(index: Int, tile: T?, left: Int?, cover: suspend () -> T?): T? = tile ?: if (left == index) cover() else null

/** The halving a picture `long` on its long side is decoded at: the deepest that leaves it `side` or more. */
fun sampleFor(long: Int, side: Int): Int {
    var sample = 1
    while (side > 0 && long / (sample * 2) >= side) sample *= 2
    return sample
}

/** The screen's long side in pixels: no stand-in is decoded larger. */
fun longSide(context: Context): Int = context.resources.displayMetrics.let { max(it.widthPixels, it.heightPixels) }

/** The picture kept in `file`, decoded off the main thread no larger than a screen `side` long shows it; none if unread. */
suspend fun coverPicture(file: File, side: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    if (!file.exists()) return@withContext null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val sampled = BitmapFactory.Options().apply { inSampleSize = sampleFor(max(bounds.outWidth, bounds.outHeight), side) }
    BitmapFactory.decodeFile(file.path, sampled)?.also { it.prepareToDraw() }?.asImageBitmap()
}
