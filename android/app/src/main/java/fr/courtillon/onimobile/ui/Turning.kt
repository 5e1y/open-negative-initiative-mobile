package fr.courtillon.onimobile.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.Share
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DevelopStyle
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.ground
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.appendLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import uniffi.oni_mobile_ffi.Displayed
import kotlin.coroutines.resume
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The photo as it stood when a turn began: its snapshot, where it lay and the stage it is fitted in, in the stage's pixels. */
data class Print(val image: ImageBitmap, val from: Rect, val stage: Rect)

/**
 * Rotate and Mirror moving the photo: the photo's snapshot laid over the stage's ground, turned a quarter clockwise or
 * turned over like a print on the light table, while the engine lays the new geometry under it; handed back to the
 * engine's frame, with no pop, once that frame is in. A burst of taps is one continuous move and one undo step.
 */
@Stable
internal class Turning(private val m: RollModel, private val haptics: Grammar) {
    var scope: CoroutineScope? = null
    /** Animations off: the snapshot holds its pose, then crossfades. */
    var still = false
    /** The surface the engine draws on, its snapshot's source; with pictures, the tile stands in. */
    var surface: SurfaceView? = null

    var print by mutableStateOf<Print?>(null)
        private set
    /** The print's turn and its flip, in degrees; the Rotate glyph may turn with `angleZ`. */
    val angleZ = motionShare(0f)
    val angleY = motionShare(0f)
    val shown = motionShare(1f)

    /** Taps not yet sent, a quarter right 1, left -1 and Mirror 0, and the springs moving. */
    private val taps = mutableStateListOf<Int>()
    private var moving by mutableIntStateOf(0)
    private var job: Job? = null
    private var last: Job? = null
    private var kept: Bitmap? = null

    fun rotate() = tapped(RIGHT)

    fun mirror() = tapped(MIRROR)

    /** The overlay dropped at once: the open photo changed or the surface went, the stand-in covering the photo. */
    fun drop() {
        job?.cancel()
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
        if (s == null || still || m.pictures || job != null || m.waiting != null) return edit()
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
                held = Print(image, shot, d.stage.rect())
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

    private fun tapped(rotate: Int) {
        val s = scope
        // Nothing laid to turn yet: the command goes alone, as it always went.
        val bare = s == null || m.displayed == null || m.waiting != null
        if (bare && job == null) {
            // How the photo coming lies is not told here yet: the engine reads its mirror as it turns it.
            if (rotate == MIRROR) m.mirror() else m.turnRight(rotate)
            return
        }
        taps += rotate
        if (job == null) job = s!!.launch { burst() }
    }

    /** One command for one tap, on `pose` as the engine will hold it; the pose it leaves. */
    private fun send(rotate: Int, pose: TurnPose): TurnPose = if (rotate != MIRROR) {
        val q = pose.clockwise * rotate
        last = m.rotate(q)
        pose.turned(q)
    } else {
        last = m.mirror()
        pose.flipped()
    }

    private suspend fun burst() {
        var began = false
        val open = m.photo?.index to m.pictures
        try {
            angleZ.snapTo(0f)
            angleY.snapTo(0f)
            shown.snapTo(1f)
            val taken = take()
            if (taken == null) {
                // No snapshot to show: the commands go as they always went.
                var pose = m.displayed?.pose() ?: TurnPose(0, false)
                while (taps.isNotEmpty()) pose = send(taps.removeAt(0), pose)
                return
            }
            print = taken
            m.veiled = true
            m.turnBegan()
            began = true
            coroutineScope {
                // The photo opened elsewhere or shown otherwise mid-turn: the overlay goes at once.
                val watch = launch { snapshotFlow { m.photo?.index to m.pictures }.first { it != open }; drop() }
                // The pictures are told no geometry: their turn crossfades, from the pose the surface last told.
                var pose = m.displayed?.pose() ?: TurnPose(0, false)
                var turned = 0f
                var flipped = 0f
                var half = 0f
                while (true) {
                    while (taps.isNotEmpty()) {
                        val rotate = taps.removeAt(0)
                        pose = send(rotate, pose)
                        if (still || m.pictures) continue
                        if (rotate != MIRROR) {
                            // A quarter clockwise on the screen is a quarter back once the print is turned over.
                            turned += rotate * if (Math.floorMod((flipped / DS.TurnStyle.flip).roundToInt(), 2) == 1) -DS.TurnStyle.quarter else DS.TurnStyle.quarter
                            move(angleZ, turned) {}
                        } else {
                            flipped += DS.TurnStyle.flip
                            // Felt once as the print goes edge-on.
                            move(angleY, flipped) { v ->
                                val h = floor((v + DS.TurnStyle.quarter) / DS.TurnStyle.flip)
                                if (h != half) {
                                    half = h
                                    haptics.tick()
                                }
                            }
                        }
                    }
                    snapshotFlow { taps.isNotEmpty() || moving == 0 }.first { it }
                    if (taps.isNotEmpty()) continue
                    val target = pose
                    val late = launch {
                        kotlinx.coroutines.delay(DS.TurnStyle.lateMs)
                        appendLog(m.getApplication<android.app.Application>(), "turn: the frame came ${DS.TurnStyle.lateMs} ms past the settle and later")
                    }
                    val landed = withTimeoutOrNull(DS.TurnStyle.giveUpMs) {
                        last?.join()
                        if (m.pictures) {
                            m.repaint()
                            true
                        } else snapshotFlow { taps.isNotEmpty() || m.displayed?.let { it.fitted && it.pose() == target } == true }.first { it }
                    }
                    late.cancel()
                    if (taps.isNotEmpty()) continue
                    if (landed == null) appendLog(m.getApplication<android.app.Application>(), "turn: no frame in ${DS.TurnStyle.giveUpMs} ms, handed over without it")
                    break
                }
                watch.cancel()
                shown.easeTo(0f, DS.TurnStyle.handoverMs, still, Curve.DECELERATE)
            }
        } finally {
            print = null
            taps.clear()
            moving = 0
            m.veiled = false
            if (began) m.turnEnded()
            job = null
        }
    }

    /** `a` sprung to `to` on SETTLE, keeping its speed; counted while it moves, `each` told every frame. */
    private fun CoroutineScope.move(a: Share, to: Float, each: (Float) -> Unit) {
        moving++
        launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                a.settleOn(to, still, each)
            } finally {
                moving--
            }
        }
    }

    /** The photo as it stands, fitted first if zoomed; none where there is nothing to take. */
    private suspend fun take(): Print? {
        var d = m.displayed ?: return null
        if (!d.fitted) {
            fit(d)
            d = withTimeoutOrNull(DS.TurnStyle.giveUpMs) { snapshotFlow { m.displayed }.first { it?.fitted == true } } ?: return null
        }
        val from = d.photo.rect()
        val image = (if (m.pictures) null else copy(from)) ?: m.photo?.index?.toInt()?.let { m.tiles[it] } ?: return null
        return Print(image, from, d.stage.rect())
    }

    /** The view brought back to fit about the stage's centre on REVEAL, set every frame, then made sharp. */
    private suspend fun fit(d: Displayed) {
        val photo = d.photo.rect()
        val stage = d.stage.rect()
        val cx = ((stage.center.x - photo.left) / photo.width).toDouble()
        val cy = ((stage.center.y - photo.top) / photo.height).toDouble()
        motionShare(0f).settleOn(1f, still) { v ->
            val t = v.toDouble()
            m.view(d.scale + (d.fit - d.scale) * t, cx + (0.5 - cx) * t, cy + (0.5 - cy) * t)
        }
        m.fitView()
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

private fun Displayed.pose() = TurnPose(quarters.toInt(), mirrored)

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

/** The turn's overlay over the stage, while one runs. */
@Composable
internal fun TurnOverlay(t: Turning) {
    val p = t.print ?: return
    TurningPrint(p.image, p.from, p.stage, { t.angleZ.value }, { t.angleY.value }) { t.shown.value }
}

/**
 * The stage's ground with the print over it at `from`, turned `angleZ` and turned over `angleY`, scaled from its fit
 * toward the fit its turned shape takes in `stage`, shaded on its own bounds as it goes edge-on; `alpha` fades them.
 */
@Composable
internal fun TurningPrint(snapshot: ImageBitmap, from: Rect, stage: Rect, angleZ: () -> Float, angleY: () -> Float, alpha: () -> Float = { 1f }) {
    val local = LocalDensity.current
    val aspect = from.width / from.height
    val even = fitted(aspect, stage).width / from.width
    val odd = fitted(1f / aspect, stage).width / from.height
    val (w, h) = with(local) { from.width.toDp() to from.height.toDp() }
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha() }.background(ground(Ground.GROUND))) {
        Image(
            snapshot,
            null,
            Modifier
                .offset { IntOffset(from.left.roundToInt(), from.top.roundToInt()) }
                .size(w, h)
                .graphicsLayer {
                    val z = angleZ()
                    rotationZ = z
                    rotationY = angleY()
                    cameraDistance = DS.TurnStyle.camera * density
                    val s = scaleAt(z, even, odd)
                    scaleX = s
                    scaleY = s
                }
                .drawWithContent {
                    drawContent()
                    val k = shade(angleY())
                    if (k > 0f) drawRect(Color.Black.copy(alpha = k))
                },
            contentScale = ContentScale.FillBounds,
        )
    }
}

private const val RIGHT = 1
private const val MIRROR = 0
