package fr.courtillon.onimobile.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.ground
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.appendLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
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
    /** The surface the engine draws on, its snapshot's source; the pictures' framing when the surface is refused. */
    var surface: SurfaceView? = null
    var framing: Framing? = null

    var print by mutableStateOf<Print?>(null)
        private set
    /** The print's turn and its flip, in degrees; the Rotate glyph may turn with `angleZ`. */
    val angleZ = Animatable(0f)
    val angleY = Animatable(0f)
    val shown = Animatable(1f)

    /** Taps not yet sent, Rotate true and Mirror false, and the springs moving. */
    private val taps = mutableStateListOf<Boolean>()
    private var moving by mutableIntStateOf(0)
    private var job: Job? = null
    private var last: Job? = null
    private var kept: Bitmap? = null

    fun rotate() = tapped(true)

    fun mirror() = tapped(false)

    /** The overlay dropped at once: the open photo changed or the surface went, the stand-in covering the photo. */
    fun drop() {
        job?.cancel()
    }

    private fun tapped(rotate: Boolean) {
        val s = scope
        // Nothing laid to turn yet: the command goes alone, as it always went.
        val bare = s == null || if (m.pictures) m.picture == null else m.displayed == null || m.waiting != null
        if (bare && job == null) {
            send(rotate, m.displayed?.pose() ?: Pose(0, false))
            return
        }
        taps += rotate
        if (job == null) job = s!!.launch { burst() }
    }

    /** One command for one tap, on `pose` as the engine will hold it; the pose it leaves. */
    private fun send(rotate: Boolean, pose: Pose): Pose = if (rotate) {
        val q = pose.clockwise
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
                var pose = m.displayed?.pose() ?: Pose(0, false)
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
                var pose = m.displayed?.pose() ?: Pose(0, false)
                var turned = 0f
                var flipped = 0f
                var half = 0f
                while (true) {
                    while (taps.isNotEmpty()) {
                        val rotate = taps.removeAt(0)
                        pose = send(rotate, pose)
                        if (still || m.pictures) continue
                        if (rotate) {
                            // A quarter clockwise on the screen is a quarter back once the print is turned over.
                            turned += if (Math.floorMod((flipped / DS.TurnStyle.flip).roundToInt(), 2) == 1) -DS.TurnStyle.quarter else DS.TurnStyle.quarter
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
                shown.animateTo(0f, tween(DS.TurnStyle.handoverMs, easing = LinearOutSlowInEasing))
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
    private fun CoroutineScope.move(a: Animatable<Float, *>, to: Float, each: (Float) -> Unit) {
        moving++
        launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                a.animateTo(to, spring(DS.Motion.settleDamping, DS.Motion.settleStiffness)) { each(value) }
            } finally {
                moving--
            }
        }
    }

    /** The photo as it stands, fitted first if zoomed; none where there is nothing to take. */
    private suspend fun take(): Print? {
        if (m.pictures) {
            val f = framing ?: return null
            if (f.zoom != 1f || f.pan != Offset.Zero) {
                val (z, p) = f.zoom to f.pan
                Animatable(0f).animateTo(1f, spring(DS.Motion.revealDamping, DS.Motion.revealStiffness)) {
                    f.zoom = z + (1f - z) * value
                    f.pan = p * (1f - value)
                }
            }
            val image = m.picture ?: return null
            if (f.fitted.width <= 0f || f.box.width <= 0f) return null
            val at = Offset((f.box.width - f.fitted.width) / 2, (f.box.height - f.fitted.height) / 2)
            return Print(image, Rect(at, f.fitted), Rect(Offset.Zero, f.box))
        }
        var d = m.displayed ?: return null
        if (!d.fitted) {
            fit(d)
            d = withTimeoutOrNull(DS.TurnStyle.giveUpMs) { snapshotFlow { m.displayed }.first { it?.fitted == true } } ?: return null
        }
        val from = d.photo.rect()
        val image = copy(from) ?: m.photo?.index?.toInt()?.let { m.tiles[it] } ?: return null
        return Print(image, from, d.stage.rect())
    }

    /** The view brought back to fit about the stage's centre on REVEAL, set every frame, then made sharp. */
    private suspend fun fit(d: Displayed) {
        val photo = d.photo.rect()
        val stage = d.stage.rect()
        val cx = ((stage.center.x - photo.left) / photo.width).toDouble()
        val cy = ((stage.center.y - photo.top) / photo.height).toDouble()
        Animatable(0f).animateTo(1f, spring(DS.Motion.revealDamping, DS.Motion.revealStiffness)) {
            val t = value.toDouble()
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
        val bitmap = kept?.takeIf { it.width == src.width() && it.height == src.height() }
            ?: Bitmap.createBitmap(src.width(), src.height(), Bitmap.Config.ARGB_8888).also { kept = it }
        return suspendCancellableCoroutine { k ->
            val request = runCatching {
                PixelCopy.request(view, src, bitmap, { result -> if (k.isActive) k.resume(if (result == PixelCopy.SUCCESS) bitmap.asImageBitmap() else null) }, Handler(Looper.getMainLooper()))
            }
            if (request.isFailure && k.isActive) k.resume(null)
        }
    }
}

private fun uniffi.oni_mobile_ffi.Bounds.rect() = Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

private fun Displayed.pose() = Pose(quarters.toInt(), mirrored)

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
