package fr.courtillon.onimobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.CropStyle
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Grip
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Share
import fr.courtillon.onimobile.ds.WindowGeometry
import fr.courtillon.onimobile.ds.WindowGrips
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.rememberWindowGrips
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.ds.windowFrame
import fr.courtillon.onimobile.ds.windowReach
import fr.courtillon.onimobile.roll.CropGeometry
import fr.courtillon.onimobile.roll.Cropping
import fr.courtillon.onimobile.roll.Cut
import fr.courtillon.onimobile.roll.Left
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.across
import fr.courtillon.onimobile.roll.down
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/** Where a frame is held on the screen: its middle, and the screen's pixels to one of the photo's. */
internal data class CropPose(val at: Offset, val scale: Double)

/** What is drawn at one instant: the frame `cut` of the photo leaning by `angle`, held at `pose`, all of it turned by `spin` degrees, the photo `over` degrees turned over like a print. */
internal data class CropSight(val cut: Cut, val angle: Double, val spin: Double, val pose: CropPose, val over: Double = 0.0) {
    /** How wide the photo shows as it turns over: whole face on, nothing edge-on, the other way round past it. */
    val face: Float get() = cos(Math.toRadians(over)).toFloat()

    val frame: Rect get() {
        val half = Size((cut.w * pose.scale / 2).toFloat(), (cut.h * pose.scale / 2).toFloat())
        return Rect(pose.at.x - half.width, pose.at.y - half.height, pose.at.x + half.width, pose.at.y + half.height)
    }

    /** A point of the screen in the photo's pixels, from the photo's own middle along the frame's axes. */
    fun photo(p: Offset) = Pair(cut.x + (p.x - pose.at.x) / pose.scale, cut.y + (p.y - pose.at.y) / pose.scale)

    /** The very same picture, told of the photo once `turns` quarters clockwise. */
    fun turned(turns: Int): CropSight {
        var c = cut
        repeat(Math.floorMod(turns, 4)) { c = CropGeometry.turned(c) }
        return copy(cut = c, spin = spin - turns * DS.TurnStyle.quarter * sign(face))
    }

    /** The very same picture, told of the photo once mirrored. */
    fun mirrored(): CropSight = copy(cut = cut.mirrored(), angle = -angle, over = over + DS.TurnStyle.flip)

    fun toward(to: CropSight, t: Double): CropSight {
        val mix = { a: Double, b: Double -> a + (b - a) * t }
        val at = Offset(mix(pose.at.x.toDouble(), to.pose.at.x.toDouble()).toFloat(), mix(pose.at.y.toDouble(), to.pose.at.y.toDouble()).toFloat())
        return CropSight(cut.toward(to.cut, t), mix(angle, to.angle), mix(spin, to.spin), CropPose(at, mix(pose.scale, to.pose.scale)), mix(over, to.over))
    }
}

/** A glide under way: from what was seen as it began, by the share it has come. */
private class Crossing(val from: CropSight, val share: Share = motionShare(0f))

/**
 * How the crop is looked at: its frame fills `zone` upright, the photo moving and growing under it. While a handle is drawn
 * the photo holds still and the frame follows the finger; let go, both glide to fill the zone again.
 */
@Stable
internal class CropEye(private val c: Cropping, private val scope: CoroutineScope, private val reduced: Boolean, private val haptics: Grammar, val grips: WindowGrips) {
    /** The room a frame at rest fills. */
    var zone by mutableStateOf(Rect.Zero)
    /** Where the frame is laid instead of its rest: on the photo the editor shows, as the tool comes and goes. */
    var aim by mutableStateOf<CropPose?>(null)
    /** The photo's place while a handle is drawn: its middle on the screen, and its scale. */
    private var held by mutableStateOf<CropPose?>(null)
    private var glide by mutableStateOf<Crossing?>(null)
    private var gliding: Job? = null
    /** A finger is on the frame or on the photo. */
    var touched by mutableStateOf(false)

    private fun fits(w: Double, h: Double): Double = if (w <= 0 || h <= 0 || zone.isEmpty) 1.0 else min(zone.width / w, zone.height / h)

    private val target: CropSight get() {
        val cut = c.cut
        val h = held
        val pose = aim ?: if (h == null) CropPose(zone.center, fits(cut.w, cut.h)) else CropPose(h.at + Offset((cut.x * h.scale).toFloat(), (cut.y * h.scale).toFloat()), h.scale)
        return CropSight(cut, c.angle, 0.0, pose)
    }

    val sight: CropSight get() = glide?.let { it.from.toward(target, it.share.value.toDouble()) } ?: target

    /** How large the photo stands once at rest, its long side in the screen's pixels. */
    val wants: Int get() = c.opened?.let { (max(it.width, it.height) * fits(c.cut.w, c.cut.h)).roundToInt() } ?: 0

    /** What is seen now, kept as what the next place is glided to from; told before that place changes. */
    fun glide(over: Boolean = false, turns: Int = 0) {
        if (c.picture == null) return
        val from = Crossing((if (over) sight.mirrored() else sight).turned(turns))
        gliding?.cancel()
        glide = from
        gliding = scope.launch {
            from.share.settleOn(1f, reduced)
            if (glide === from) glide = null
        }
    }

    suspend fun settled() {
        gliding?.join()
    }

    // The hand

    private var grip: Grip? = null
    private var from = Cut(0.0, 0.0, 0.0, 0.0)
    private var took = Pair(0.0, 0.0)
    private var finger = Offset.Zero
    private var pushing: Job? = null
    private var armed = true

    /** What a finger at `at` takes: a handle in reach, else the photo; well inside the frame, always the photo. */
    fun pick(at: Offset, density: Density): Grip {
        val f = sight.frame
        val middle = abs(at.x - f.center.x) < f.width * CropStyle.middle / 2 && abs(at.y - f.center.y) < f.height * CropStyle.middle / 2
        return if (middle) Grip.MOVE else WindowGeometry.pick(at, f, density.windowReach())
    }

    /** Handle `grip` taken by a finger at `at`; `beyond` is how far past the zone it draws the photo back at its fastest. */
    fun grab(grip: Grip, at: Offset, beyond: Float) {
        armed = true
        grips.take(grip, WindowGeometry.default, at)
        if (grip == Grip.MOVE) return
        val seen = sight
        gliding?.cancel()
        glide = null
        this.grip = grip
        from = c.cut
        held = CropPose(seen.pose.at - Offset((seen.cut.x * seen.pose.scale).toFloat(), (seen.cut.y * seen.pose.scale).toFloat()), seen.pose.scale)
        took = seen.photo(at)
        finger = at
        pushing = scope.launch {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                push(beyond, (now - last) / 1e9)
                last = now
            }
        }
    }

    fun draw(at: Offset) {
        finger = at
        drawn()
    }

    /** The photo as `p`, in its pixels along the frame's axes, is held now. */
    private fun photo(p: Offset, h: CropPose) = Pair((p.x - h.at.x) / h.scale, (p.y - h.at.y) / h.scale)

    private fun drawn() {
        val g = grip ?: return
        val h = held ?: return
        val (x, y) = photo(finger, h)
        felt(c.draw(from, g, x - took.first, y - took.second))
    }

    /** The photo drawn back while its handle is held past the zone, what lies opposite staying where it is. */
    private fun push(beyond: Float, seconds: Double) {
        val g = grip ?: return
        val h = held ?: return
        val x = when (g.across) { 1 -> finger.x - zone.right; -1 -> zone.left - finger.x; else -> 0f }
        val y = when (g.down) { 1 -> finger.y - zone.bottom; -1 -> zone.top - finger.y; else -> 0f }
        val pull = (max(x, y) / beyond).coerceIn(0f, 1f)
        val whole = c.leaning
        val least = min(h.scale, fits(whole.w, whole.h))
        val scale = max(least, h.scale * (1 - CropStyle.recedes * pull * seconds))
        if (pull <= 0f || scale == h.scale) return
        val ax = from.x - g.across * from.w / 2
        val ay = from.y - g.down * from.h / 2
        held = CropPose(h.at + Offset((ax * (h.scale - scale)).toFloat(), (ay * (h.scale - scale)).toFloat()), scale)
        drawn()
    }

    /** The photo carried by a finger that moved by `by`. */
    fun slide(by: Offset) {
        val s = target.pose.scale
        felt(c.slide(-by.x / s, -by.y / s))
    }

    /** The photo framed by two fingers whose middle was at `at` and moved by `pan`. */
    fun pinch(zoom: Float, at: Offset, pan: Offset) {
        val t = target.pose
        val d = (at - t.at)
        if (zoom > 0f) c.pinch(zoom.toDouble(), Pair(d.x / t.scale, d.y / t.scale), Pair(pan.x / t.scale, pan.y / t.scale))
    }

    /** An edge met is felt once, until it is left. */
    private fun felt(stopped: Boolean) {
        if (stopped && armed) haptics.edge()
        armed = !stopped
    }

    /** The handle let go: the frame glides to fill its zone. */
    fun loose() {
        pushing?.cancel()
        if (grips.grip != null) grips.release()
        if (grip == null) return
        grip = null
        glide()
        held = null
    }
}

/** The eye on the open photo's crop, one as long as the editor stands. */
@Composable
internal fun rememberCropEye(m: RollModel): CropEye {
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val reduced = reducedMotion()
    val grips = rememberWindowGrips()
    val eye = remember(m, scope, haptics, reduced, grips) { CropEye(m.cropping, scope, reduced, haptics, grips) }
    DisposableEffect(eye) {
        m.cropping.glided = eye::glide
        onDispose { m.cropping.glided = { _, _ -> } }
    }
    return eye
}

/**
 * The crop's tool over the photo the editor shows, in the editor's whole box: the photo whole with no film round it, faint
 * outside its frame. It comes in over the engine's photo where that lies and glides to its zone; it goes back the same way, onto the new frame once
 * the engine has drawn it. `by` shifts the engine's rects.
 */
@Composable
internal fun CropOver(m: RollModel, staged: Staged, eye: CropEye, by: () -> Offset) {
    val c = m.cropping
    val density = LocalDensity.current
    val reduced = reducedMotion()
    val shift by rememberUpdatedState(by)
    val (side, ends) = with(density) { CropStyle.side.toPx() to CropStyle.ends.toPx() }
    val stage = staged.stage
    SideEffect { if (!stage.isEmpty) eye.zone = Rect(stage.left + side, stage.top + ends, stage.right - side, stage.bottom - ends) }
    val come = remember(eye) { motionShare(0f) }
    val stand = remember(eye) { motionShare(0f) }
    val ready = c.up && c.picture != null && !stage.isEmpty
    LaunchedEffect(eye, ready, c.left) {
        val left = c.left
        if (ready) {
            m.veiled = true
            eye.aim = shown(m, shift())
            come.easeTo(1f, CropStyle.comesMs, reduced)
            // Under it the photo is fitted again, so it is found whole where the tool leaves it.
            if (m.zoom?.fitted == false) m.fitView()
            eye.glide()
            eye.aim = null
            stand.settleOn(1f, reduced)
        } else if (left != null) {
            if (c.picture != null) leave(m, eye, left, stage, stand, reduced) { shift() }
            come.easeTo(0f, DS.TurnStyle.handoverMs, reduced, Curve.DECELERATE)
            m.veiled = false
            stand.snapTo(0f)
            eye.aim = null
            c.gone()
        }
    }
    // Gone with the editor, it leaves the photo free.
    DisposableEffect(eye) { onDispose { if (c.up || c.left != null) m.veiled = false } }
    LaunchedEffect(eye, c.up) { if (c.up) snapshotFlow { eye.wants }.collect { if (it > CropStyle.first && c.picture != null) c.sharper(it) } }
    val picture = c.picture ?: return
    val lines = guides(eye.touched || c.straightening)
    val fine = fade(c.straightening)
    val paths = remember { WindowPaths() }
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = come.value }) {
        val s = eye.sight
        val frame = s.frame
        val up = stand.value.coerceIn(0f, 1f)
        drawRect(DS.Colour.ground)
        val dark = shade(s.over.toFloat())
        val lay = { alpha: Float -> photo(c, picture, s, alpha, dark) }
        // What is left out never runs under the formats, whose words lie on the bare ground.
        if (up > 0f) clipRect(bottom = stage.bottom) { rotate(s.spin.toFloat(), s.pose.at) { lay(CropStyle.outside * up) } }
        rotate(s.spin.toFloat(), s.pose.at) {
            clipRect(frame.left, frame.top, frame.right, frame.bottom) { lay(1f) }
            if (lines.value > 0f) grid(frame, lines.value * up, fine.value)
            if (up > 0f) windowFrame(frame, paths, eye.grips.look, strength = up)
        }
    }
}

/** Where the photo the editor shows stands, `by` off the engine's own rects; none before it told. */
private fun shown(m: RollModel, by: Offset): CropPose? = m.displayed?.let { CropPose(it.photo.rect().translate(by).center, it.scale) }

/**
 * The tool leaving: back over the photo it came from, or over its new frame. Where that will stand is known but for the film
 * round it, so the glide sets off at once and ends on the engine's own word.
 */
private suspend fun leave(m: RollModel, eye: CropEye, left: Left, stage: Rect, stand: Share, reduced: Boolean, by: () -> Offset) = coroutineScope {
    launch { stand.settleOn(0f, reduced) }
    val laying = left.laying
    eye.glide()
    eye.aim = if (laying == null) shown(m, by()) else foreseen(m, stage)
    if (laying != null) {
        withTimeoutOrNull(DS.TurnStyle.giveUpMs) {
            laying.join()
            if (m.pictures) m.repaint()
            else {
                val asked = m.askedFrame()
                while (m.paintedFrame() < asked) withFrameNanos {}
            }
        }
        val at = shown(m, by())
        if (at != null && eye.aim?.near(at) != true) {
            eye.settled()
            eye.glide()
            eye.aim = at
        }
    }
    eye.settled()
}

private fun CropPose.near(to: CropPose): Boolean = (at - to.at).getDistance() < 1f && abs(scale / to.scale - 1) < DS.EditorStyle.pageFitSlack

/** Where the new frame will stand in `stage`, the film round the photo as wide against its short side as it was. */
private fun foreseen(m: RollModel, stage: Rect): CropPose? {
    val c = m.cropping
    val o = c.opened ?: return null
    val was = CropGeometry.cut(o.framed.frame, c.leaning.copy(w = o.width, h = o.height))
    val d = m.displayed
    val k = min(c.cut.w, c.cut.h) / min(was.w, was.h)
    val more = if (d == null) Pair(0.0, 0.0) else Pair(max(0.0, d.fullWidth - was.w) * k, max(0.0, d.fullHeight - was.h) * k)
    val (mw, mh) = if (c.quarters % 2 == 0) more else Pair(more.second, more.first)
    return CropPose(stage.center, min(stage.width / (c.cut.w + mw), stage.height / (c.cut.h + mh)))
}

/** The guides' opacity: there while `on`, kept a moment after it to check the line. */
@Composable
private fun guides(on: Boolean): State<Float> {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(on) {
        if (!on) delay(DS.EditorStyle.guideLingerMs)
        shown = on
    }
    return fade(shown)
}

/** The photo `picture`, as it stood when the tool came, laid under the frame as `s` has it, darkened by `dark`. */
private fun DrawScope.photo(c: Cropping, picture: ImageBitmap, s: CropSight, alpha: Float, dark: Float) {
    val o = c.opened ?: return
    val k = s.pose.scale
    withTransform({
        scale(s.face, 1f, s.pose.at)
        translate((s.pose.at.x - s.cut.x * k).toFloat(), (s.pose.at.y - s.cut.y * k).toFloat())
        rotate((-s.angle).toFloat() + c.quarters * DS.TurnStyle.quarter, Offset.Zero)
        scale((o.width * k / picture.width).toFloat(), (o.height * k / picture.height).toFloat(), Offset.Zero)
        if (c.mirrored) scale(-1f, 1f, Offset.Zero)
    }) {
        val corner = Offset(-picture.width / 2f, -picture.height / 2f)
        drawImage(picture, corner, alpha)
        if (dark > 0f) drawRect(DS.Colour.ground, corner, Size(picture.width.toFloat(), picture.height.toFloat()), dark * alpha)
    }
}

/** The frame's thirds, over a finer grid by `fine`. */
private fun DrawScope.grid(r: Rect, alpha: Float, fine: Float) {
    val e = DS.EditorStyle
    val line = DS.Stroke.hairline.toPx()
    fun lines(count: Int, ink: Color, alpha: Float) {
        for (k in 1 until count) {
            val x = r.left + r.width * k / count
            val y = r.top + r.height * k / count
            drawLine(ink, Offset(x, r.top), Offset(x, r.bottom), line, alpha = alpha)
            drawLine(ink, Offset(r.left, y), Offset(r.right, y), line, alpha = alpha)
        }
    }
    if (fine > 0f) lines(e.guideFineCount, e.guideFine, alpha * fine)
    lines(e.guideCount, e.guide, alpha)
}

/** The hand on the crop, in the stage's box, `origin` off the editor's: a handle draws the frame, a finger carries the photo, two frame it. */
internal fun Modifier.cropHand(m: RollModel, eye: CropEye, origin: () -> Offset): Modifier = pointerInput(m, eye) { cropping(m, eye, origin) }

private suspend fun PointerInputScope.cropping(m: RollModel, eye: CropEye, origin: () -> Offset) = awaitEachGesture {
    val c = m.cropping
    val first = awaitFirstDown(requireUnconsumed = false)
    if (!c.up || c.picture == null || eye.aim != null) return@awaitEachGesture
    first.consume()
    val by = origin()
    val grip = eye.pick(first.position + by, this)
    var one: PointerId? = first.id
    var taken = false
    var run = Offset.Zero
    eye.touched = true
    try {
        while (true) {
            val event = awaitPointerEvent()
            val down = event.changes.filter { it.pressed }
            if (down.isEmpty()) break
            if (down.size > 1) {
                // A second finger takes the photo from whatever the first one held.
                eye.loose()
                one = null
                val was = event.calculateCentroid(useCurrent = false)
                if (was != Offset.Unspecified) eye.pinch(event.calculateZoom(), was + by, event.calculatePan())
            } else {
                val f = down[0]
                run += f.positionChange()
                if (one == f.id) {
                    if (!taken && run.getDistance() > viewConfiguration.touchSlop) {
                        taken = true
                        eye.grab(grip, first.position + by, CropStyle.beyond.toPx())
                    }
                    if (taken && grip != Grip.MOVE) eye.draw(f.position + by) else if (taken) eye.slide(f.positionChange())
                } else if (one == null) eye.slide(f.positionChange())
            }
            event.changes.forEach { if (!it.changedToUpIgnoreConsumed() || taken) it.consume() }
        }
    } finally {
        eye.loose()
        eye.touched = false
    }
}

/** The frame as a screen reader is told it, and its ways round the drag. */
@Composable
internal fun Modifier.cropSaid(m: RollModel, eye: CropEye): Modifier {
    val c = m.cropping
    val on = c.leaning
    val said = stringResource(R.string.crop_desc, (c.cut.w / on.w * 100).roundToInt(), (c.cut.h / on.h * 100).roundToInt())
    val enlarge = stringResource(R.string.window_enlarge)
    val shrink = stringResource(R.string.window_shrink)
    val sized = { zoom: Double ->
        eye.glide()
        c.pinch(zoom, Pair(0.0, 0.0), Pair(0.0, 0.0))
        true
    }
    return semantics {
        contentDescription = said
        customActions = listOf(
            CustomAccessibilityAction(enlarge) { sized(1 / (1 + CropStyle.nudge.toDouble())) },
            CustomAccessibilityAction(shrink) { sized(1 + CropStyle.nudge.toDouble()) },
        )
    }
}
