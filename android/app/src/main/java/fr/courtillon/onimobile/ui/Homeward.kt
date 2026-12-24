package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.GatherStyle
import fr.courtillon.onimobile.ds.HeadStyle
import fr.courtillon.onimobile.ds.HomewardStyle
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PocketArt
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.SpineStyle
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.pocketKept
import fr.courtillon.onimobile.ds.springTo
import fr.courtillon.onimobile.ds.windowed
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** The open roll's pocket on its way from its grid's head back to its place on Home; none in a screen drawn alone. */
internal val LocalHomeward = staticCompositionLocalOf<Homeward?> { null }

/**
 * The grid left for Home (owner, 2026-12-23): the pocket in its head goes back to its place there, its prints coming up in
 * it as the grid goes. No photo ever crosses its front. It has no clock of its own: the flight's progress, a held swipe's too, is its own.
 * An export done with (owner, 2026-12-24), its pocket, shut on its photos, lies back as it goes home, showing its spine, and opens there.
 */
@Stable
internal class Homeward(private val m: RollModel, private val flight: Flight, private val arrival: Arrival, private val shop: Workshop) {
    private class Way(val face: PocketFace, val art: PocketArt, val from: PocketPose, val to: PocketPose, val cast: PocketCast, val gone: Float)

    /** A pocket on its way from its export: as it stood there, and how far it has come. */
    private class Put(val path: String, val cast: PocketCast, val from: PocketPose) {
        val share = motionShare(0f)
    }

    private var put by mutableStateOf<Put?>(null)

    /** Roll `p`'s pocket leaves its export for its place on Home, from where it stands in the root. */
    fun shelve(p: String, cast: PocketCast, from: PocketPose) {
        put = Put(p, cast, from)
    }

    /** The way of the pocket put away, once Home has laid its place. */
    suspend fun run() {
        val s = HomewardStyle
        while (true) {
            val now = snapshotFlow { put }.filterNotNull().first()
            withTimeoutOrNull(s.waitsMs) { while (way(now.path) == null) withFrameNanos {} }
            now.share.springTo(1f, s.damping, (2 * PI.toFloat() * s.swings).pow(2), reduced = false)
            if (put === now) put = null
        }
    }

    private var cast: PocketCast? = null
    private var pictures: Pair<List<PilePrint>, List<Picture?>>? = null

    private fun progress(p: String): Float? = put?.takeIf { it.path == p }?.share?.value ?: if (p == m.folder && m.grid && !arrival.active) flight.between(flightKey(p), out = false) else null

    private fun way(p: String): Way? {
        val gone = progress(p) ?: return null
        val seat = put?.takeIf { it.path == p }?.let { HeadSeat(p, it.from, it.cast.wide) } ?: arrival.seat(p) ?: return null
        val (face, box) = shop.atHome(p) ?: return null
        val art = pocketKept(face.recipe) ?: return null
        val wide = face.recipe.wide.toFloat()
        val cast = cast?.takeIf { it.art === art && it.sticker === face.sticker } ?: PocketCast(art, face.sticker, wide).also { cast = it }
        val scale = box.width / wide
        val to = PocketPose(Offset(box.center.x, box.top + cast.tall * scale), scale, face.tilt)
        return Way(face, art, seat.pose.copy(scale = seat.pose.scale * seat.wide / wide), to, cast, gone)
    }

    /** Whether the flight `key` is its way home, from before Home has laid the place it goes to. */
    fun flies(key: String): Boolean = m.folder.let { p -> p != null && flightKey(p) == key && progress(p) != null && arrival.seat(p) != null }

    /** Whether it draws roll `p`'s pocket itself, out of both the head and Home. */
    fun holds(p: String?): Boolean = p != null && (put?.path == p || way(p) != null)

    fun DrawScope.draw(origin: Offset) {
        val put = put
        val w = way(put?.path ?: m.folder ?: return)
        if (w == null) {
            put?.run { translate(-origin.x, -origin.y) { cast.run { standing(from) { stand(from.tilt, GatherStyle.mouth, 1f).run { behind(null); front() } } } } }
            return
        }
        val k = if (put == null) eased(w.gone) else w.gone
        val come = eased(w.gone, HeadStyle.empties, 1f)
        val s = HomewardStyle
        val opens = if (put == null) 1f else eased(k, s.opens, 1f)
        val pose = w.from.toward(w.to, k).let { if (put == null) it else it.copy(tilt = it.tilt.copy(rise = it.tilt.rise + s.leans * sin(PI.toFloat() * k.coerceIn(0f, 1f)), deep = SpineStyle.deep * eased(k, 0f, s.thick))) }
        val prints = w.face.prints.take(PocketStyle.prints)
        val shown = pictures?.takeIf { it.first == prints }?.second ?: prints.map { p -> (p as? PilePrint.Photo)?.let { Picture(it.image) } }.also { pictures = prints to it }
        translate(-origin.x, -origin.y) {
            w.cast.run {
                val stand = if (put == null) stand(pose.tilt, lerp(1f, w.face.open, k)) else stand(pose.tilt, lerp(GatherStyle.mouth, w.face.open, opens), 1f - opens)
                standing(pose) {
                    stand.run { behind(windowed(w.face.prints)) }
                    raised(this@run, stand, shown.indices.reversed().map { Risen(it.toFloat(), come, shown[it]) }, shown.size)
                    stand.run { front() }
                }
            }
        }
    }
}

/** What moves the open roll's pocket from one screen to another, held at the app's root over them all. */
@Composable
internal fun ProvidePockets(m: RollModel, content: @Composable () -> Unit) {
    val flight = LocalFlight.current
    val arrival = remember { Arrival() }
    val shop = remember { Workshop() }
    val home = remember(m, flight) { Homeward(m, flight, arrival, shop) }
    SideEffect { flight.carried = home::flies }
    CompositionLocalProvider(LocalArrival provides arrival, LocalWorkshop provides shop, LocalHomeward provides home, content = content)
}

/** The pocket drawn on its way home, over both screens. */
@Composable
internal fun HomewardLayer() {
    val home = LocalHomeward.current ?: return
    LaunchedEffect(home) { home.run() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Spacer(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.drawBehind { home.run { draw(origin) } })
}
