package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.HeadStyle
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PocketArt
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.pocketKept
import fr.courtillon.onimobile.ds.windowed
import fr.courtillon.onimobile.roll.RollModel

/** The open roll's pocket on its way from its grid's head back to its place on Home; none in a screen drawn alone. */
internal val LocalHomeward = staticCompositionLocalOf<Homeward?> { null }

/**
 * The grid left for Home (owner, 2026-12-23): the pocket in its head goes back to its place there, its prints coming up in
 * it as the grid goes. No photo ever crosses its front. It has no clock of its own: the flight's progress, a held swipe's too, is its own.
 */
@Stable
internal class Homeward(private val m: RollModel, private val flight: Flight, private val arrival: Arrival, private val shop: Workshop) {
    private class Way(val face: PocketFace, val art: PocketArt, val from: PocketPose, val to: PocketPose, val cast: PocketCast, val up: () -> List<Up>, val gone: Float)

    private var cast: PocketCast? = null
    private var pictures: Pair<List<PilePrint>, List<Picture?>>? = null

    private fun progress(p: String): Float? = if (p == m.folder && m.grid && !arrival.active) flight.between(flightKey(p), out = false) else null

    private fun way(p: String): Way? {
        val gone = progress(p) ?: return null
        val seat = arrival.seat(p) ?: return null
        val (face, box) = shop.atHome(p) ?: return null
        val art = pocketKept(face.recipe) ?: return null
        val wide = face.recipe.wide.toFloat()
        val cast = cast?.takeIf { it.art === art && it.sticker === face.sticker } ?: PocketCast(art, face.sticker, wide).also { cast = it }
        val scale = box.width / wide
        val to = PocketPose(Offset(box.center.x, box.top + cast.tall * scale), scale, face.tilt)
        return Way(face, art, seat.pose.copy(scale = seat.pose.scale * seat.wide / wide), to, cast, seat.up, gone)
    }

    /** Whether the flight `key` is its way home, from before Home has laid the place it goes to. */
    fun flies(key: String): Boolean = m.folder.let { p -> p != null && flightKey(p) == key && progress(p) != null && arrival.seat(p) != null }

    /** Whether it draws roll `p`'s pocket itself, out of both the head and Home. */
    fun holds(p: String?): Boolean = p != null && way(p) != null

    fun DrawScope.draw(origin: Offset) {
        val w = way(m.folder ?: return) ?: return
        val k = eased(w.gone)
        val left = 1f - eased(w.gone, 0f, HeadStyle.empties)
        val come = eased(w.gone, HeadStyle.empties, 1f)
        val pose = w.from.toward(w.to, k)
        val prints = w.face.prints.take(PocketStyle.prints)
        val shown = pictures?.takeIf { it.first == prints }?.second ?: prints.map { p -> (p as? PilePrint.Photo)?.let { Picture(it.image) } }.also { pictures = prints to it }
        translate(-origin.x, -origin.y) {
            w.cast.run {
                val stand = stand(pose.tilt, lerp(1f, w.face.open, k))
                standing(pose) {
                    stand.run { behind(windowed(w.face.prints)) }
                    if (left > 0f) raised(this@run, stand, w.up().map { (r, picture) -> r.copy(share = r.share * left) to picture })
                    raised(this@run, stand, shown.indices.reversed().map { Risen(it, it.toFloat(), come) to shown[it] }, shown.size)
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
    var origin by remember { mutableStateOf(Offset.Zero) }
    Spacer(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.drawBehind { home.run { draw(origin) } })
}
