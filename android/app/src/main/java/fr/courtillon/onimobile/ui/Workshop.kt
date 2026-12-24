package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketReel
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.ReelStyle
import fr.courtillon.onimobile.ds.Shown
import fr.courtillon.onimobile.ds.Swung
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.fadedPast
import kotlin.math.PI
import kotlin.math.sin

/** The pocket being dressed, held at the app's root: Home gives it up and takes it back. */
internal val LocalWorkshop = staticCompositionLocalOf<Workshop?> { null }

/**
 * A pocket taken from its place on Home to the middle of its own screen and back (owner, 2026-12-22). It is one pocket
 * all along: Home's is out of sight while this one is drawn, the others leave past the edge nearest to them, and Back
 * at any moment turns it round where it is.
 */
@Stable
internal class Workshop {
    /** Each roll's pocket as Home stands it now, none once out of sight. */
    private val homes = HashMap<String, () -> Pair<PocketFace, Rect>?>()
    /** The open roll's pocket as its grid's head stands it: dressed from there, it goes back there. */
    private var head: Pair<String, () -> Pair<PocketFace, Rect>?>? = null
    /** The roll whose pocket is out, until it is back in its place. */
    var path by mutableStateOf<String?>(null)
        private set
    /** How Home drew it as it left, and where: none, it came from no place in sight. */
    var face by mutableStateOf<PocketFace?>(null)
        private set
    private var from = Rect.Zero
    /** The place it stands in on its own screen, in the root: the screen's to say, for as long as it is laid. */
    private var stage by mutableStateOf(Rect.Zero)
    /** The frame last drawn, read by whatever moves as it is drawn. */
    private var frame by mutableIntStateOf(0)
    /** Whether anything moves: `run` lasts as long. */
    var moving by mutableStateOf(false)
        private set

    private val way = Swung(1f, ReelStyle.flySwings, ReelStyle.flyDamping)
    private val kick = Swung(0f, ReelStyle.kickSwings, 1f)
    private var tools by mutableFloatStateOf(1f)

    fun home(p: String, stands: () -> Pair<PocketFace, Rect>?) {
        homes[p] = stands
    }

    fun gone(p: String) {
        homes.remove(p)
    }

    fun heads(p: String, stands: () -> Pair<PocketFace, Rect>?) {
        head = p to stands
    }

    fun headGone(stands: () -> Pair<PocketFace, Rect>?) {
        if (head?.second === stands) head = null
    }

    /** Roll `p`'s pocket and its place on Home as they are now; none out of sight. */
    fun atHome(p: String): Pair<PocketFace, Rect>? = homes[p]?.invoke()?.takeIf { !it.second.isEmpty }

    private fun stands(p: String): Pair<PocketFace, Rect>? = (head?.takeIf { it.first == p }?.second ?: homes[p])?.invoke()?.takeIf { !it.second.isEmpty }

    /** Roll `p`'s pocket leaves its place, or turns back to its screen while on its way home; without motion it only appears. */
    fun open(p: String, reduced: Boolean) {
        if (path == p && face != null) way.to = 1f else {
            val home = if (reduced) null else stands(p)
            face = home?.first
            from = home?.second ?: Rect.Zero
            path = p
            way.set(1f)
            tools = 1f
            if (home == null) return
            way.at = 0f
            tools = 0f
        }
        kick.speed = ReelStyle.kick
        wake()
    }

    /** It goes back to its place, where Home now has it. */
    fun close() {
        val p = path ?: return
        if (face == null) {
            path = null
            return
        }
        home(p)
        way.to = 0f
        wake()
    }

    /** Left where it is, Home's own pocket back at once: something else takes it. */
    fun drop() {
        if (way.to == 1f) return
        path = null
        face = null
    }

    private fun home(p: String) {
        stands(p)?.let { (now, box) ->
            face = now
            from = box
        }
    }

    fun wake() {
        moving = true
    }

    fun laid(box: Rect) {
        if (box != stage) stage = box
    }

    /** Its screen is gone, its place with it. */
    fun left() {
        stage = Rect.Zero
    }

    /** Whether it stands in place of Home's pocket `p`, which is then out of sight. */
    fun holds(p: String) = path == p && face != null && !stage.isEmpty

    /** How far past the screen's edge Home's pocket `p`, laid at `y`, has gone, in heights of the window. */
    fun parted(p: String, y: Float): Float =
        if (face == null || path == null || path == p) 0f else gone() * if (y < from.center.y) -1f else 1f

    private fun gone() = frame.let { eased(way.at) }

    /** How much of Home its ground covers. */
    fun covers(): Float = if (face == null) 1f else frame.let { eased(way.at, ReelStyle.coverFrom, ReelStyle.coverTo) }

    /** How far the `i`th tool has come, 0 to 1: quick, then settling. */
    fun tool(i: Int): Float {
        if (tools == 1f) return 1f
        val s = ReelStyle
        val t = (tools * (s.toolsAfter + s.toolStep * s.toolsMost + s.toolLast) - s.toolsAfter - s.toolStep * i.coerceIn(0, s.toolsMost)) / s.toolLast
        return 1f - t.coerceIn(0f, 1f).let { (1f - it) * (1f - it) * (1f - it) }
    }

    /** Every frame until nothing moves; `fold` is how far the pocket is shut, `felt` told as its prints land. */
    suspend fun run(reel: PocketReel, fold: () -> Float, felt: () -> Unit) {
        val s = ReelStyle
        var was = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - was) / 1e9f).coerceIn(0f, s.longest)
            was = now
            // Its own screen is laid before or after it is asked for, as the frame falls: the pocket leaves once both are.
            val flies = face != null && !stage.isEmpty
            if (flies) {
                var left = dt
                while (left > 0f) {
                    val by = minOf(left, s.step)
                    way.step(by)
                    kick.step(by)
                    left -= by
                }
                tools = if (way.to == 1f) (tools + dt / (s.toolsAfter + s.toolStep * s.toolsMost + s.toolLast)).coerceAtMost(1f) else (tools - dt / s.toolsLeave).coerceAtLeast(0f)
            }
            val flown = flies && if (way.to == 1f) way.at < s.flyOpens else way.at > s.flyLands
            if (reel.step(dt, fold(), flown)) felt()
            frame++
            if (flies && way.to == 0f && way.still()) {
                path = null
                face = null
            }
            if (reel.still && (face == null || way.still() && kick.still(100f) && tools == way.to)) break
        }
        moving = false
    }

    /** How far past its place the pockets may pass, in the root: up to the tools, where they stand beside it. */
    var room by mutableStateOf<Rect?>(null)

    /** The pocket drawn where it is on its way, `origin` where its canvas lies in the root. */
    fun DrawScope.draw(origin: Offset, reel: PocketReel, hand: Tilt, shut: Float, prints: List<PilePrint>, pictures: List<Shown?>, behind: Shown?) {
        frame
        if (stage.isEmpty) return
        val edge = room?.takeIf { reel.passes }?.let { it.right - origin.x } ?: return pocket(origin, reel, hand, shut, prints, pictures, behind)
        fadedPast(edge) { pocket(origin, reel, hand, shut, prints, pictures, behind) }
    }

    private fun DrawScope.pocket(origin: Offset, reel: PocketReel, hand: Tilt, shut: Float, prints: List<PilePrint>, pictures: List<Shown?>, behind: Shown?) {
        val s = ReelStyle
        val there = pose(stage, stage, hand)
        val at = face
        val k = way.at
        if (at == null) return reel.run { draw(there.moved(-origin), 1f, shut, prints, pictures, behind) }
        val half = sin(PI * k.coerceIn(0f, 1f)).toFloat()
        val on = pose(from, stage, at.tilt).toward(there, k)
        val tilt = on.tilt.copy(rise = on.tilt.rise - s.flyTips * half, turn = on.tilt.turn + kick.at)
        val open = at.open + (1f - at.open) * k.coerceIn(0f, 1f)
        reel.run { draw(on.copy(scale = on.scale * (1f + s.flyNear * half), tilt = tilt).moved(-origin), open, shut, prints, pictures, behind) }
    }

    private fun PocketPose.moved(by: Offset) = copy(foot = foot + by)

    /** A pocket standing in `box`, against the size it has in `whole`. */
    private fun pose(box: Rect, whole: Rect, tilt: Tilt) =
        PocketPose(Offset(box.center.x, box.bottom - PocketStyle.foot * box.width / PocketStyle.wide), box.width / whole.width, tilt)
}

/** Roll `path`'s pocket told to the workshop and to the app's opening as `stands` has it, for as long as it is on Home. */
@Composable
internal fun StandsOnHome(path: String, stands: () -> Pair<PocketFace, Rect>?) {
    val shop = LocalWorkshop.current
    val overture = LocalOverture.current
    val now by rememberUpdatedState(stands)
    DisposableEffect(shop, overture, path) {
        shop?.home(path) { now() }
        overture?.home(path) { now() }
        onDispose {
            shop?.gone(path)
            overture?.gone(path)
        }
    }
}

/** Roll `path`'s pocket told to the workshop as its grid's head stands it, for as long as that is laid. */
@Composable
internal fun StandsInHead(path: String?, stands: () -> Pair<PocketFace, Rect>?) {
    val shop = LocalWorkshop.current ?: return
    val now by rememberUpdatedState(stands)
    if (path != null) DisposableEffect(shop, path) {
        val told = { now() }
        shop.heads(path, told)
        onDispose { shop.headGone(told) }
    }
}

/** The `i`th of the workshop's tools, coming in from `from` under its place, or over it. */
internal fun Modifier.tool(shop: Workshop, from: Dp, i: () -> Int) = graphicsLayer {
    val come = shop.tool(i())
    translationY = (1f - come) * from.toPx()
    alpha = come
}
