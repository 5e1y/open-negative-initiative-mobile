package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.fitted
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.HandoffStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Taken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import fr.courtillon.onimobile.roll.Handoff as Still

/** A still's place as a move of where the photo now lies: its scale across and down and its centre's shift, none at rest. */
internal data class Pose(val scaleX: Float, val scaleY: Float, val dx: Float, val dy: Float) {
    /** `share` of the way to rest. */
    fun at(share: Float) = Pose(scaleX + (1f - scaleX) * share, scaleY + (1f - scaleY) * share, dx * (1f - share), dy * (1f - share))

    companion object {
        val REST = Pose(1f, 1f, 0f, 0f)
    }
}

/**
 * Where a still that lay at `from` on a surface of `oldBox` sets off on the one of `newBox`, as a pose of `to`, where
 * the photo now lies: upright, as far along each side as it was, no larger than the new surface and whole inside it.
 */
internal fun glide(from: Rect, oldBox: Size, newBox: Size, to: Rect): Pose {
    if (from.isEmpty || to.isEmpty || oldBox.isEmpty() || newBox.isEmpty()) return Pose.REST
    val fit = min(1f, min(newBox.width / from.width, newBox.height / from.height))
    val (w, h) = from.width * fit to from.height * fit
    val cx = (from.center.x / oldBox.width * newBox.width).coerceIn(w / 2, newBox.width - w / 2)
    val cy = (from.center.y / oldBox.height * newBox.height).coerceIn(h / 2, newBox.height - h / 2)
    return Pose(w / to.width, h / to.height, cx - to.center.x, cy - to.center.y)
}

/** Where the engine says the photo lies, once it tells of it fitted in `stage` as it now stands; none while it tells of another. */
internal fun told(d: Displayed?, stage: Rect): Rect? {
    val on = d?.takeIf { it.fitted }?.stage?.rect() ?: return null
    val near = abs(on.left - stage.left) <= 1f && abs(on.top - stage.top) <= 1f && abs(on.right - stage.right) <= 1f && abs(on.bottom - stage.bottom) <= 1f
    return if (near) d.photo.rect() else null
}

/** Whether the live frame may take the still's place: its glide has ended and the surface it waits for has shown a frame. */
internal fun ready(glided: Boolean, wanted: IntSize?, presented: IntSize?): Boolean = glided && wanted != null && wanted == presented

/**
 * The hand-back of a still held since `since` on `now`'s clock: returns once `ready` says so, or `timeoutMs` after it
 * was taken at most, so a surface that never draws leaves no still on the screen.
 */
internal suspend fun handBack(ready: Flow<Boolean>, since: Long, now: () -> Long) {
    withTimeoutOrNull((HandoffStyle.timeoutMs - (now() - since)).coerceAtLeast(0L)) { ready.first { it } }
}

/** The one thread the screen answers a copy on, for the process's life: the main one waits for it. */
private val copier by lazy { HandlerThread("oni-shutter").apply { start() } }

/**
 * Takes the photo's still off the screen as the phone turns. The viewer lends it the view the engine draws on, so the
 * model holds none.
 */
internal class Shutter {
    private var view: SurfaceView? = null
    private var model: RollModel? = null
    private var kept: Kept? = null

    /** The fitted photo `photo` as edited to `blocks`, copied at stage scale after its last edit: the turn's still, ready. */
    private class Kept(val photo: Int, val blocks: Any, val still: androidx.compose.ui.graphics.ImageBitmap)

    fun keep(photo: Int, blocks: Any, still: androidx.compose.ui.graphics.ImageBitmap) {
        kept = Kept(photo, blocks, still)
    }

    fun lend(view: SurfaceView, m: RollModel) {
        this.view = view
        model = m
    }

    fun back(view: SurfaceView) {
        if (this.view !== view) return
        this.view = null
        model = null
        kept = null
    }

    /** The photo as the screen shows it now, kept as the model's hand-off: called before the surface changes size. */
    fun take() {
        val m = model ?: return
        val v = view ?: return
        val open = m.photo?.index?.toInt() ?: return
        val d = m.displayed
        // Pictures are the view's own, and a photo with no frame yet keeps its tile's path.
        if (m.pictures || (m.waiting != null && d == null)) return
        // What of the photo the stage shows; a surface still covered has no frame of its own to copy.
        val seen = d?.takeIf { m.handoff == null && m.presented != null }?.let { it.photo.rect().intersect(it.stage.rect()) }?.let(::whole)
        // The fitted photo kept since its last edit goes at once; else a copy at stage scale, a frame waited at most.
        val ready = kept?.takeIf { it.photo == open && it.blocks === m.blocks && d?.fitted == true && !m.comparing }
        val still = seen?.let { ready?.still ?: copy(v, it) }
        val lay = if (seen != null && d != null) Taken(seen, d.stage.rect(), Size(v.width.toFloat(), v.height.toFloat()), !d.fitted) else null
        val now = SystemClock.uptimeMillis()
        m.handoff = when {
            still != null && lay != null -> Still(still, lay, now, null)
            // The screen gave no pixels in time: the strip's tile, the whole photo, from where it lay if it lay whole.
            else -> m.tiles[open]?.let { tile -> Still(tile, lay?.takeIf { !it.zoomed }, now, null) } ?: m.handoff
        }
    }

    /** `r` on whole pixels, none if it holds none. */
    private fun whole(r: Rect): Rect? =
        Rect(r.left.roundToInt().toFloat(), r.top.roundToInt().toFloat(), r.right.roundToInt().toFloat(), r.bottom.roundToInt().toFloat()).takeIf { it.width >= 1f && it.height >= 1f }

    /** The surface's pixels in `src` at stage scale, waited for `captureMs` at most: the turn is never held for a still. */
    private fun copy(v: SurfaceView, src: Rect): androidx.compose.ui.graphics.ImageBitmap? {
        if (!v.holder.surface.isValid) return null
        val from = android.graphics.Rect(src.left.toInt(), src.top.toInt(), src.right.toInt(), src.bottom.toInt())
        val (w, h) = scaledTo(from.width(), from.height(), stageSide(v, from.width(), from.height()))
        val into = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val done = CountDownLatch(1)
        val result = AtomicInteger(PixelCopy.ERROR_UNKNOWN)
        // Answered on a thread of its own: this one waits for it.
        val asked = runCatching {
            PixelCopy.request(v, from, into, { result.set(it); done.countDown() }, Handler(copier.looper))
        }
        if (asked.isFailure || !done.await(HandoffStyle.captureMs, TimeUnit.MILLISECONDS) || result.get() != PixelCopy.SUCCESS) return null
        return into.asImageBitmap()
    }
}

/** A `w` by `h` copy's long side at the stage's scale once turned: the view's short side over its long one, at most whole. */
internal fun stageSide(v: SurfaceView, w: Int, h: Int): Int =
    (maxOf(w, h) * minOf(v.width, v.height).toFloat() / maxOf(1, v.width, v.height)).roundToInt().coerceAtLeast(1)

/** The activity's shutter, which the editor's viewer lends its view to. */
internal val LocalShutter = staticCompositionLocalOf<Shutter?> { null }

/**
 * What covers the engine's surface until its first frame: the canvas's ground, so no stale or empty buffer shows, and
 * on it the photo's still, gliding to where the photo now lies then melting into the live frame; `held` keeps its share.
 */
@Composable
internal fun Handoff(m: RollModel, staged: Staged, held: Float? = null) {
    val ground = DS.Colour.ground
    // Read as it is drawn: the bare ground goes in the very frame the surface's first one is told.
    Box(Modifier.fillMaxSize().drawBehind { if (!m.pictures && m.presented == null) drawRect(ground) })
    val h = m.handoff ?: return
    // One still, one run: a turn made before the last still is handed back starts afresh.
    key(h.since) { HeldStill(m, h, staged, held) }
}

@Composable
private fun HeldStill(m: RollModel, h: Still, staged: Staged, held: Float?) {
    val reduced = reducedMotion()
    // A still taken fitted glides; one zoomed, or a tile laid where the photo lies, stays and gives way in place.
    val glides = h.from?.zoomed == false && !reduced
    val share = remember { Animatable(held ?: if (glides) 0f else 1f) }
    val fade = remember { Animatable(1f) }
    var glided by remember { mutableStateOf(!glides) }
    if (held == null) {
        LaunchedEffect(Unit) {
            if (glides) share.animateTo(1f, Motion.sheet(0.001f))
            glided = true
        }
        LaunchedEffect(Unit) {
            handBack(snapshotFlow { ready(glided, m.handoff?.size, m.presented) }, h.since) { SystemClock.uptimeMillis() }
            if (reduced) withContext(Motion.Driven) { fade.animateTo(0f, tween(DS.Motion.fadeOutMs, easing = LinearEasing)) }
            else fade.animateTo(0f, tween(HandoffStyle.handoverMs, easing = LinearOutSlowInEasing))
            if (m.handoff?.since == h.since) m.handoff = null
        }
    }
    // A still lives no longer than its overlay: the editor left takes it along.
    DisposableEffect(Unit) { onDispose { if (m.handoff?.since == h.since) m.handoff = null } }
    val ground = DS.Colour.ground
    val layer = Modifier.graphicsLayer {
        alpha = fade.value
        clip = true
    }
    Box(Modifier.fillMaxSize().then(layer).drawBehind {
        drawRect(ground)
        val still = h.bitmap
        val stage = staged.stage.takeIf { !it.isEmpty } ?: Rect(Offset.Zero, size)
        val from = h.from
        if (from != null && from.zoomed) {
            // The engine keeps the scale and the photo's point at the stage's centre: the still lies about that point.
            val at = stage.center - (from.stage.center - from.at.topLeft)
            clipRect(stage.left, stage.top, stage.right, stage.bottom) { drawImage(still, at) }
        } else {
            val aspect = from?.at?.let { it.width / it.height } ?: (still.width.toFloat() / still.height)
            val to = told(m.displayed, stage) ?: fitted(stage, aspect)
            val pose = if (from != null) glide(from.at, from.box, size, to).at(share.value) else Pose.REST
            val (w, tall) = to.width * pose.scaleX to to.height * pose.scaleY
            val centre = to.center + Offset(pose.dx, pose.dy)
            withTransform({
                translate(centre.x - w / 2, centre.y - tall / 2)
                scale(w / still.width, tall / still.height, Offset.Zero)
            }) { drawImage(still) }
        }
    })
}
