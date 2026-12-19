package fr.courtillon.onimobile.ui

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.TILE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import fr.courtillon.onimobile.ds.DS
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

/** The surface the engine draws the photo on, held by the editor for whoever copies what it shows. */
internal class Glass {
    var view: SurfaceView? = null
}

/** `width` by `height` brought to `side` on its long side, neither side under a pixel. */
internal fun scaledTo(width: Int, height: Int, side: Int): Pair<Int, Int> {
    val by = side.toFloat() / max(1, max(width, height))
    return max(1, (width * by).roundToInt()) to max(1, (height * by).roundToInt())
}

/** What `view`'s surface shows inside `rect`, as a picture `side` on its long side; none when the surface gives nothing. */
internal suspend fun snapshot(view: SurfaceView, rect: Rect, side: Int): Bitmap? {
    if (rect.isEmpty || !view.holder.surface.isValid) return null
    val (w, h) = scaledTo(rect.width(), rect.height(), side)
    // Made off the main thread: a stage-sized picture is megabytes, and the copy that fills it is asynchronous anyway.
    val into = spare?.takeIf { it.width == w && it.height == h && !it.isRecycled }?.also { spare = null }
        ?: withContext(Dispatchers.Default) { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
    val copied = suspendCancellableCoroutine { next ->
        val heard = PixelCopy.OnPixelCopyFinishedListener { result -> if (next.isActive) next.resume(result == PixelCopy.SUCCESS) }
        // A surface let go between the check and the copy refuses it: no picture, as any failed copy.
        runCatching { PixelCopy.request(view, rect, into, heard, Handler(Looper.getMainLooper())) }.onFailure { if (next.isActive) next.resume(false) }
    }
    // A refused copy's picture is no one's: the next copy of its size fills it again.
    if (!copied) spare = into
    return into.takeIf { copied }
}

/** The picture a refused copy left, reused by the next one of its size; touched on the main thread only. */
private var spare: Bitmap? = null

/**
 * The open photo's tile kept as the edit leaves it: a moment after the last edit of the same photo, the photo the screen
 * shows, fitted, becomes its tile with no render asked; zoomed, or the copy refused, the tile waits for it to be left.
 */
@Composable
internal fun Retile(m: RollModel, glass: Glass) {
    val shutter = LocalShutter.current
    LaunchedEffect(m, glass, shutter) {
        var was: Any? = null
        snapshotFlow { m.photo?.index to m.blocks }.collectLatest { (at, _) ->
            // A photo just opened keeps the tile it came with: only its own edits are copied.
            val same = at == was
            was = at
            if (!same) return@collectLatest
            delay(DS.EditorStyle.retileMs)
            m.releasing?.join()
            val i = m.photo?.index?.toInt() ?: return@collectLatest
            // Only the photo landed and drawn, still on show: a copy read across a change of photo is another's.
            if (m.comparing || m.grid || m.askedPhoto != null || m.waiting != null || m.unmeasured != null) return@collectLatest
            val tile = if (m.pictures) m.picture?.asAndroidBitmap()?.let { shown ->
                val (w, h) = scaledTo(shown.width, shown.height, TILE)
                withContext(Dispatchers.Default) { Bitmap.createScaledBitmap(shown, w, h, true) }
            } else {
                val view = glass.view ?: return@collectLatest
                val at = m.displayed?.takeIf { it.fitted }?.photo ?: return@collectLatest
                val rect = Rect(at.left.roundToInt(), at.top.roundToInt(), at.right.roundToInt(), at.bottom.roundToInt())
                if (!rect.intersect(0, 0, view.width, view.height)) return@collectLatest
                // One copy at stage scale: kept for the turn's still, brought down to the tile.
                val blocks = m.blocks
                val still = snapshot(view, rect, maxOf(TILE, stageSide(view, rect.width(), rect.height()))) ?: return@collectLatest
                shutter?.keep(i, blocks, still.asImageBitmap())
                val (w, h) = scaledTo(still.width, still.height, TILE)
                withContext(Dispatchers.Default) { Bitmap.createScaledBitmap(still, w, h, true) }
            }
            if (tile != null) m.retile(i, tile.asImageBitmap())
        }
    }
}
