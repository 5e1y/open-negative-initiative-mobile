package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.Airborne
import fr.courtillon.onimobile.ds.ArrivalStyle
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Pace
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.Shown
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.TripStyle
import fr.courtillon.onimobile.ds.airborne
import fr.courtillon.onimobile.ds.breathed
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.flown
import fr.courtillon.onimobile.ds.knocked
import fr.courtillon.onimobile.ds.spreadBy
import fr.courtillon.onimobile.ds.sprung
import kotlin.math.exp

/** Photo `photo` at place `k` of the grid, its tile's square in the window. */
internal class Place(val k: Int, val photo: Int, val cell: Rect)

/** A print still in the pocket: photo `photo`, none known yet, at `slot` from the front. */
private class Held(val photo: Int?, var picture: Picture?, var slot: Float)

/** A print on its way since `at`; once clear of the pocket, `clear` says from where it flies. */
private class Taken(val place: Place, val picture: Picture, val at: Float, val slot: Float) {
    var clear: Pair<Airborne, Float>? = null
}

/**
 * The pour itself, a frame at a time and free of the screens around it: the pocket's place, the prints in it and in the
 * air, what has landed. Its pace is `Pace.opening`'s when every photo is ready, each photo's own when not.
 */
internal class Pouring(
    private val cast: PocketCast,
    from: Rect,
    private val window: Size,
    private val density: Float,
    private val opened: Float,
    tilt: Tilt,
    pictures: List<Picture?>,
    /** The photo behind a windowed pocket's film. */
    private val behind: Shown?,
    private val reduced: Boolean,
    /** Whether the ground comes over the screen it leaves: not when the grid already lies there. */
    private val veils: Boolean = true,
) {
    private val s = ArrivalStyle
    private val home = (from.width / cast.wide).let { PocketPose(Offset(from.center.x, from.top + cast.tall * it), it, tilt) }
    private val dock = PocketPose(Offset(window.width / 2, window.height * s.dockAt), minOf(s.dockScale, s.dockTall * window.height / cast.tall), Tilt(s.dockRise))

    private var t = 0f
    private var held = pictures.mapIndexed { k, p -> Held(null, p, k.toFloat()) }
    private val fan = pictures.size.coerceIn(1, PocketStyle.prints)
    private val air = ArrayList<Taken>()
    private val down = HashSet<Int>()
    /** The grid's photos in sight, none until it is laid. */
    var places: List<Place> = emptyList()
        private set
    private var laidAt = 0f
    /** The last moment photos were still being read. */
    private var heldBack = 0f
    private var turn = s.turnMost
    private var last = Float.NEGATIVE_INFINITY
    private var above = 0
    private var sunk = 0f
    private var ground = 0f
    /** Its place in the grid's head, none where it has none and only sinks; since when it goes there, and from where. */
    private var head: PocketPose? = null
    private var roseAt: Float? = null
    private var roseFrom = home
    private var returnedAt: Float? = null
    private var leaving = false
    private var alpha = 1f
    /** How far the roll's reading has opened the fan, none before it is waited for. */
    private var readTo: Float? = null

    val began: Boolean get() = air.isNotEmpty() || down.isNotEmpty()
    /** Whether it stands in the grid's head, whose own pocket takes its place. */
    var headed = false
        private set
    /** Whether every photo is on its way and the pocket on its own: the grid is the hand's again. */
    val rising: Boolean get() = roseAt != null
    /** How much of the head's own pocket shows, then of its keys. */
    val pocketShown: Float get() = if (leaving) 1f - alpha.coerceIn(0f, 1f) else if (headed) 1f else 0f
    val keysShown: Float get() = maxOf(pocketShown, roseAt?.let { eased(t - it, s.keysFrom, s.keysBy) } ?: 0f)
    var over = false
        private set

    fun landed(k: Int) = k in down || leaving

    /** How far Home's other pockets have gone. */
    val parting: Float get() = if (reduced) 0f else eased(t, 0f, s.partBy) * returning()

    /** Whether the roll is still waited for, no tile of its grid laid yet. */
    val waits: Boolean get() = places.isEmpty() && returnedAt == null && !leaving

    /** How far past its waiting place the pocket's foot has swung, none while it is still on its way down. */
    val swing: Float get() = (pose().foot.y - dock.foot.y).coerceAtLeast(0f)

    /** The pocket goes back to where it lay on Home. */
    fun back() {
        if (returnedAt == null && !began) returnedAt = t
    }

    /** Whatever is left shows where it lies, the pocket fading. */
    fun leave() {
        leaving = true
    }

    /** The grid laid: the photos on the pocket's front leave first if they are in sight, then the rest in their order. */
    fun laid(places: List<Place>, pile: List<Int>) {
        if (returnedAt != null) return
        this.places = places
        laidAt = t
        val seen = places.map { it.photo }.toSet()
        val shown = held
        val piled = pile.take(shown.size).mapIndexed { k, i -> Held(i, shown[k].picture, shown[k].slot) }
        val (first, away) = piled.partition { it.photo in seen }
        val rest = places.filter { p -> piled.none { it.photo == p.photo } }.map { Held(it.photo, null, TripStyle.deep) }
        held = first + rest + away
        above = places.count { it.cell.bottom <= dock.foot.y - cast.front * dock.scale }
        turn = Pace.turn(places.size, Pace.opening - maxOf(t, s.firstLeaves) - TripStyle.slide - TripStyle.fly, s.turnMost)
    }

    /**
     * One frame later by `dt` seconds: `picture` gives a photo's tile once it is there, `failed` that it never will be.
     * `read`, the share of the roll the disk has given, none while no wait shows. `patient`, the photos are still being read and are waited for however long they take.
     */
    fun step(dt: Float, picture: (Int) -> ImageBitmap?, failed: (Int) -> Boolean, head: PocketPose?, patient: Boolean = false, read: Float? = null) {
        t += dt.coerceAtMost(LATE)
        this.head = head
        val grid = places.isNotEmpty() || leaving
        val veiled = if (grid) -dt / s.groundOut else if (t > s.groundFrom) dt / s.groundBy else 0f
        if (veils) ground = (ground + if (returnedAt != null) -dt / s.groundBy else veiled).coerceIn(0f, 1f)
        returnedAt?.let { if (t - it > RETURN) over = true }
        if (leaving) {
            alpha -= dt / s.groundOut
            if (alpha <= 0f) over = true
        }
        if (patient) heldBack = t
        val spreads = if (grid) 1f else read?.let(::spreadBy)
        if (spreads != null && (read != null || readTo != null) && !reduced) (readTo ?: spread()).let { readTo = it + (spreads - it) * (1f - exp(-dt * s.reads)) }
        if (!leaving && grid) depart(picture, failed)
        air.removeAll { l -> (t - l.at >= if (reduced) 0f else TripStyle.slide + TripStyle.fly).also { if (it) down += l.place.k } }
        held.forEachIndexed { k, h -> h.slot += (k - h.slot) * (1f - exp(-dt * TripStyle.steps)) }
        sink(dt)
        if (!leaving && grid && done() && headed && (sunk > SUNK || head != null && !reduced)) over = true
    }

    /** The next print that has its picture, once its turn has come. */
    private fun depart(picture: (Int) -> ImageBitmap?, failed: (Int) -> Boolean) {
        for (h in held) if (h.picture == null && h.photo != null) h.picture = picture(h.photo)?.let(::Picture)
        for (p in places) if (p.k !in down && failed(p.photo)) down += p.k
        if (t - maxOf(laidAt, heldBack, last) > s.loadMost) for (p in places) if (air.none { it.place === p }) down += p.k
        held = held.filter { h -> places.none { it.photo == h.photo && it.k in down } }
        while (t >= maxOf(s.firstLeaves, last + turn)) {
            val h = held.firstOrNull { h -> h.photo != null && places.any { it.photo == h.photo } && picture(h.photo) != null } ?: return
            val place = places.first { it.photo == h.photo }
            // The print's own tile, not the pile's older copy of it: it lands as what the grid shows there.
            air += Taken(place, picture(place.photo)?.let(::Picture) ?: return, maxOf(s.firstLeaves, last + turn).coerceAtLeast(t - LATE), h.slot)
            held = held - h
            last = air.last().at
            if (turn <= 0f) last = t
        }
    }

    /** The photos clear of the pocket: it never sinks under one still in it. */
    private fun gone() = places.count { p -> p.k in down || air.any { it.place === p && t - it.at >= TripStyle.slide } }
    private fun done() = places.isNotEmpty() && places.all { it.k in down }

    /** The pocket sinks as the photos left to lay are those of the rows it stands on, and once they are all gone comes up in the head. */
    private fun sink(dt: Float) {
        val n = places.size
        val gone = gone()
        val to = when {
            n == 0 || head != null && !reduced && above == n -> 0f
            gone == n -> 1f
            gone < above -> 0f
            else -> (gone - above + 1f) / (n - above + 1f)
        }
        sunk += (to - sunk) * (1f - exp(-dt * s.sinks))
        if (n == 0 || gone < n || headed) return
        if (head == null || reduced) headed = true
        // Out of sight under the last rows, or clear of them all: it is never seen to pass from over the photos to under them.
        else if (roseAt == null && (to == 0f || sunk > SUNK)) {
            roseFrom = pose()
            roseAt = t
        }
        if (t - (roseAt ?: t) >= s.riseLasts) headed = true
    }

    private fun returning(): Float = returnedAt?.let { 1f - eased(t - it, 0f, RETURN) } ?: 1f

    private fun pose(at: Float = t): PocketPose {
        if (reduced) return dock
        val (since, to) = roseAt to head
        if (since != null && to != null) return roseFrom.toward(to, sprung(at - since, s.riseSwings, s.riseDamping))
        val led = home.toward(dock, sprung(at - s.dropFrom, s.dropSwings, s.dropDamping) * returning())
        val knock = air.sumOf { knocked(at - it.at).toDouble() }.toFloat() * TripStyle.knock.value * density
        return led.copy(foot = led.foot + Offset(0f, sunk * cast.tall * dock.scale * s.gone - knock))
    }

    private fun stand(pose: PocketPose) = cast.stand(pose.tilt, lerp(opened, 1f, eased(t, 0f, s.firstLeaves)))

    /** How far the fan is spread: with the roll's reading once that is waited for, else breathing while nothing is ready to leave. */
    private fun spread(): Float {
        readTo?.let { return lerp(1f, it, returning()) }
        val shut = lerp(1f, s.fanned, eased(t, 0f, 2 * s.firstLeaves) * returning())
        val rests = t - maxOf(last, s.firstLeaves) - s.restsAfter
        if (reduced || rests <= 0f || done()) return shut
        return shut * breathed(rests)
    }

    /** The whole of it, laid in a layer whose corner is at `origin` in the root. */
    fun DrawScope.draw(origin: Offset) = translate(-origin.x, -origin.y) {
        if (ground > 0f) drawRect(DS.Colour.ground, origin, size, alpha = ground)
        val pose = pose()
        val seen = if (reduced) alpha * (1f - eased(sunk)) * if (places.isEmpty()) ground else 1f else alpha
        if ((sunk < 1f || rising) && seen > 0f) faded(seen) { if (rising) clipPath(under(), ClipOp.Difference) { pocket(pose) } else pocket(pose) }
        if (leaving) return@translate
        // The first gone lands on top, as it lies under no other by then.
        for (l in air.asReversed()) flying(l, pose)
    }

    /** The photos laid, which it slides under. */
    private fun under() = Path().apply { for (p in places) if (p.k in down) addRect(p.cell) }

    private inline fun DrawScope.faded(alpha: Float, crossinline draw: DrawScope.() -> Unit) {
        if (alpha >= 1f) return draw()
        drawContext.canvas.saveLayer(Rect(Offset.Zero, window), Paint().apply { this.alpha = alpha })
        draw()
        drawContext.canvas.restore()
    }

    private fun DrawScope.pocket(pose: PocketPose) = cast.run {
        val stand = stand(pose)
        val fanned = spread()
        standing(pose) {
            stand.run { behind(behind) }
            for (h in held.asReversed()) if (h.slot < TripStyle.deep && (h.picture != null || h.photo == null)) print(h.picture, stand, h.slot, fan, fanned)
            for (l in air.asReversed()) if (t - l.at < TripStyle.slide) print(l.picture, stand, l.slot, fan, fanned, climbed(t - l.at))
            stand.run { front() }
        }
    }

    private fun climbed(since: Float) = (since / TripStyle.slide).let { it * it }

    private fun DrawScope.flying(l: Taken, pose: PocketPose) {
        val since = t - l.at - TripStyle.slide
        if (since < 0f) return
        val (from, climb) = l.clear ?: cast.clear(stand(pose), pose, l.slot, fan, spread()).also { l.clear = it }
        val side = (l.place.cell.center.x / window.width * 2 - 1f).coerceIn(-1f, 1f)
        val a = flown(from, climb, l.place.cell, side, since / TripStyle.fly, cast.unit, TripStyle.leaves.value * density, TripStyle.lands.value * density)
        airborne(l.picture, a, cast.unit)
    }

    private companion object {
        /** A frame later than this moves nothing further. */
        const val LATE = 0.05f
        /** Sunk far enough to be all under the screen's foot. */
        const val SUNK = 0.97f
        /** The way back to Home. */
        const val RETURN = 0.45f
    }
}
