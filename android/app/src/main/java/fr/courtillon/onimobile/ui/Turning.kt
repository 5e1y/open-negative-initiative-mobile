package fr.courtillon.onimobile.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DevelopStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.appendLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The photo as it stood when an edit began: its snapshot, and where it lay in the stage's pixels. */
data class Print(val image: ImageBitmap, val from: Rect)

/**
 * An edit drawing the photo again in place: the photo's snapshot held over the stage while the engine lays the edit under
 * it, then handed back to the engine's frame, with no pop, once that frame is in.
 */
@Stable
internal class Turning(private val m: RollModel) {
    var scope: CoroutineScope? = null
    /** Animations off: the edit lands at once, nothing held. */
    var still = false
    /** The surface the engine draws on, its snapshot's source; with pictures, the tile stands in. */
    var surface: SurfaceView? = null

    private var kept: Bitmap? = null

    /** The overlay dropped at once: the open photo changed or the surface went, the stand-in covering the photo. */
    fun drop() {
        redrawing?.cancel()
    }

    /** The photo as it stood, held where it lay over the new frame and dissolved once that frame is in. */
    var held by mutableStateOf<Print?>(null)
        private set
    val heldAlpha = motionShare(1f)
    private var redrawing: Job? = null
    private var edits: Job? = null

    /**
     * An edit that draws the photo again in place (a paste, a reset, an undo): the photo as it stood held over the stage
     * until the edit's frame is in, then dissolved as an opening's tile is; edits landing meanwhile join the same hold.
     */
    fun redraw(edit: () -> Job?): Job? {
        val s = scope
        if (redrawing != null) return edit().also { edits = it ?: edits }
        if (s == null || still || m.pictures || m.waiting != null) return edit()
        val d = m.displayed ?: return edit()
        val open = m.photo?.index
        val done = kotlinx.coroutines.CompletableDeferred<Unit>()
        val asked = m.askedFrame()
        redrawing = s.launch {
            try {
                val shot = surface?.let { view -> Rect(0f, 0f, view.width.toFloat(), view.height.toFloat()).intersect(d.photo.rect()) }
                // The copy and the edit set out together: the edit's frame needs a render, so the copy still reads the old one.
                val copying = shot?.takeIf { it.width > 0f && it.height > 0f }?.let { r -> async { copy(r) } }
                edits = edit()
                done.complete(Unit)
                val image = copying?.await()
                if (image == null || shot == null) return@launch
                heldAlpha.snapTo(1f)
                held = Print(image, shot)
                // Dissolved as soon as the edit's own frame ran, never waiting for the edit's tail; an undo tapped again
                // asks a newer frame, which moves the mark on.
                val inside = withTimeoutOrNull(DS.TurnStyle.giveUpMs) {
                    while (true) {
                        if (m.photo?.index != open) break
                        val now = m.askedFrame()
                        if (m.paintedFrame() >= now && (now > asked || edits?.isActive != true)) break
                        withFrameNanos {}
                    }
                }
                if (inside == null) appendLog(m.getApplication<android.app.Application>(), "redraw: no frame in ${DS.TurnStyle.giveUpMs} ms, dissolved without it")
                if (m.photo?.index == open) heldAlpha.easeTo(0f, DevelopStyle.surfaceMs, false, Curve.LINEAR)
            } finally {
                done.complete(Unit)
                held = null
                redrawing = null
                edits = null
            }
        }
        return s.launch { done.await(); edits?.join() }
    }

    /** The surface's pixels under `at`, copied by the compositor; none if it refuses, the tile standing in. */
    private suspend fun copy(at: Rect): ImageBitmap? {
        val view = surface ?: return null
        val src = android.graphics.Rect(
            max(0, at.left.roundToInt()), max(0, at.top.roundToInt()),
            min(view.width, at.right.roundToInt()), min(view.height, at.bottom.roundToInt()),
        )
        if (src.width() <= 0 || src.height() <= 0) return null
        // Only a picture a refused copy left is used again: one handed out may still be on screen, held or dissolving.
        val bitmap = kept?.takeIf { it.width == src.width() && it.height == src.height() }?.also { kept = null }
            ?: Bitmap.createBitmap(src.width(), src.height(), Bitmap.Config.ARGB_8888)
        return suspendCancellableCoroutine { k ->
            val request = runCatching {
                PixelCopy.request(view, src, bitmap, { result ->
                    if (result != PixelCopy.SUCCESS) kept = bitmap
                    if (k.isActive) k.resume(if (result == PixelCopy.SUCCESS) bitmap.asImageBitmap() else null)
                }, Handler(Looper.getMainLooper()))
            }
            if (request.isFailure) {
                kept = bitmap
                if (k.isActive) k.resume(null)
            }
        }
    }
}

/** The photo as it stood over the frame an edit draws, while that frame comes and as it dissolves into it. */
@Composable
internal fun RedrawOverlay(t: Turning) {
    val p = t.held ?: return
    val (w, h) = with(LocalDensity.current) { p.from.width.toDp() to p.from.height.toDp() }
    Image(
        p.image,
        null,
        Modifier.offset { IntOffset(p.from.left.roundToInt(), p.from.top.roundToInt()) }.size(w, h).graphicsLayer { alpha = t.heldAlpha.value },
        contentScale = ContentScale.FillBounds,
    )
}
