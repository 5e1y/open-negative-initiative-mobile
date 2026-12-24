package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.ContactStyle
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PrintedStyle
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.sprung
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * The export as it is seen, a frame at a time and free of what is written around it: the open photo steps back into the
 * sheet of its roll, the roll's pocket rises open under it, each photo leaves for it once its file is written, and the
 * pocket shuts on the last. Written as one contact sheet, the photos gather on its paper, each comes to light as it is
 * printed, and the paper goes in whole. `photos` are the roll's, `open` the one the editor shows.
 */
@Stable
internal class ExportScene(val photos: List<Int>, val open: Int, private val reduced: Boolean) {
    private val s = ContactStyle
    /** The frame last drawn: what draws reads it, so it draws anew each frame. */
    private var frame by mutableIntStateOf(0)
    private var sheet: ContactSheet? = null
    private var gathering: Gathering? = null
    private var printed: PrintedSheet? = null
    /** What is printed around the photos, made as the sheet is first asked. */
    private var inks: ImageBitmap? = null
    private var made: (PrintedSheet) -> ImageBitmap? = { null }
    private var density = Density(1f)
    private var cast: PocketCast? = null
    private var window = Size.Zero
    private var foot = 0f
    private var fallen = 0f
    /** Where the editor shows the open photo, in the scene's own pixels. */
    var from: Rect? = null
    private var picture: (Int) -> ImageBitmap? = { null }
    private var shape: (Int) -> Float = { s.aspect }

    private var shown = false
    private var opening = 0f
    private var rising = 0f
    private var all = true
    private var spread = 1f
    private var goes: (Int) -> Boolean = { true }
    /** The photos on one contact sheet, how far they have gathered on it, and when each printed came to light. */
    private var onPaper = false
    private var gathered = 0f
    private val lit = HashMap<Int, Float>()
    private var printing = false
    private var clock = 0f
    private var held = false
    private var run = 0f
    private var pull = 0f
    private val waiting = ArrayDeque<Int>()
    private var asked = 0
    private var ending = false

    /** The pocket shut on every photo asked, told to the words around. */
    var shut by mutableStateOf(false)
        private set
    /** How many photos are in the pocket. */
    val stowed: Int get() = gathering?.stowed ?: 0
    /** Whether it has its place and its pocket. */
    val laid: Boolean get() = frame.let { gathering != null }
    /** The pocket shut and where it stands, for the one that takes it from here; it is drawn here no more. */
    fun handOver(): Pair<PocketCast, PocketPose>? = cast?.let { c -> gathering?.let { c to it.pose() } }?.also { handed = true }
    private var handed = false
    /** How far it has opened over the editor, 0 to 1. */
    val share: Float get() = frame.let { eased(opening) }
    /** Nothing of it is on screen. */
    val gone: Boolean get() = frame.let { !shown && opening <= 0f }

    /** Laid in `window` from `top` down to the pocket's foot at `foot`, its keys under it: `cast` the roll's own pocket. */
    fun lay(cast: PocketCast, window: Size, top: Float, foot: Float, density: Density, picture: (Int) -> ImageBitmap?, inks: (PrintedSheet) -> ImageBitmap? = { null }, shape: (Int) -> Float) {
        this.picture = picture
        this.shape = shape
        made = inks
        this.density = density
        val g = gathering
        if (window != this.window || foot != this.foot || cast !== this.cast || g == null) with(density) {
            val rest = Offset(window.width / 2, top + (foot - top + cast.front) / 2)
            val made = Gathering(cast, window, density.density, Offset(window.width / 2, foot), null, reduced, rest)
            // A turn of the phone or a taller foot lays the same photos where they were: in, or still on the sheet.
            val inside = photos.filter { g?.taken(it) == true }
            this@ExportScene.cast = cast
            this@ExportScene.window = window
            this@ExportScene.foot = foot
            fallen = window.height - foot + cast.tall
            val room = Rect(s.aside.toPx(), top, window.width - s.aside.toPx(), max(top + s.least.toPx(), foot - made.stands - s.over.toPx()))
            val upright = photos.count { shape(it) < 1f } * 2 > photos.size
            sheet = contactSheet(photos.size, room, if (upright) s.upright else s.aspect)
            gathering = made
            if (g?.taken(WHOLE) == true) put(photos) else put(inside)
        }
        // The photos' shapes are read as their tiles come: the paper is laid on those it has.
        sheet?.let { s ->
            val aspects = photos.map(shape)
            if (aspects != laidOn?.first || s.room != laidOn?.second) {
                printed = printedSheet(aspects, s.room)
                laidOn = aspects to s.room
                this.inks = null
            }
        }
        if (onPaper && this.inks == null) this.inks = printed?.let(made)
        frame++
    }

    private var laidOn: Pair<List<Float>, Rect>? = null

    /** Photos `which` already in the pocket as it is laid, and the pocket shut where the export is over. */
    fun put(which: List<Int>) {
        val g = gathering ?: return
        if (onPaper) {
            for (i in which) lit[i] = Float.NEGATIVE_INFINITY
            if (ending && which.isNotEmpty()) takeWhole(g)
        } else for (i in which) take(g, i)
        if (ending) g.shut()
        // Run ahead unseen: the way in is a second's, the shutting a few.
        if (which.isNotEmpty() || ending) while (g.flying || ending && !g.done) g.step(1f / FRAMES)
        shut = ending && g.done
        frame++
    }

    fun show(on: Boolean) {
        if (on && !shown && opening <= 0f) rising = 0f
        shown = on
        frame++
    }

    /** The whole roll chosen, or its open photo alone, `onPaper` as one contact sheet; `goes` says which the key would write. */
    fun choose(all: Boolean, onPaper: Boolean = false, goes: (Int) -> Boolean) {
        this.all = all
        this.onPaper = onPaper && all
        if (this.onPaper && inks == null) inks = printed?.let(made)
        this.goes = goes
        frame++
    }

    /** A run of `n` photos has begun; one resumed goes on with the pocket as it stands. */
    fun begin(n: Int) {
        asked = n
        ending = false
        lit.clear()
        printing = onPaper
        pull = 0f
        held = false
        frame++
    }

    /** Photo `i`'s file is written: it leaves in its turn. */
    fun written(i: Int) {
        if (onPaper) {
            if (i !in lit) lit[i] = max(clock, (lit.values.maxOrNull() ?: 0f) + PrintedStyle.turn)
        } else if (gathering?.taken(i) != true && i !in waiting && i in photos) waiting += i
        frame++
    }

    /** Every photo asked is written: the pocket shuts once the last is in. */
    fun finish() {
        ending = true
        frame++
    }

    /** The choices again: the photos back on their sheet, the pocket up again, open and empty. */
    fun again() {
        waiting.clear()
        lit.clear()
        printing = false
        ending = false
        shut = false
        gathering?.open()
        rising = 0f
        frame++
    }

    /** The finger `down` pixels from where it took the sheet. */
    fun pulled(down: Float, density: Density) {
        held = true
        run = max(0f, down) / with(density) { s.pull.toPx() }
        pull = s.pullMost * tanh(run / s.pullMost)
        frame++
    }

    /** The finger let go: whether far enough to export. */
    fun letGo(): Boolean = (held && pull > s.pullGoes).also {
        held = false
        frame++
    }

    /** Whether it moves by itself: the clock runs only then. */
    val moving: Boolean
        get() = frame.let {
            val g = gathering
            opening != (if (shown) 1f else 0f) || shown && rising < s.settles || spread != (if (all) 1f else 0f) || gathered != (if (onPaper) 1f else 0f) || !dry || !held && pull > 0f ||
                waiting.isNotEmpty() || g != null && (g.flying || ending && !g.done || g.settling)
        }

    /** Every photo printed so far has come to its full light. */
    private val dry: Boolean get() = lit.values.all { clock >= it + PrintedStyle.prints }

    fun step(dt: Float) {
        // Nothing comes before the roll's pocket is made.
        val g = gathering ?: return
        val by = if (shown) dt / (if (reduced) DS.Motion.fadeInMs / 1000f else s.opens) else -dt / (if (reduced) DS.Motion.fadeOutMs / 1000f else s.closes)
        opening = (opening + by).coerceIn(0f, 1f)
        if (shown) rising += dt
        val to = if (all) 1f else 0f
        val step = if (reduced) 1f else dt / s.spreads
        spread = if (to > spread) (spread + step).coerceAtMost(to) else (spread - step).coerceAtLeast(to)
        clock += dt
        val paper = if (onPaper) 1f else 0f
        val near = if (reduced) 1f else dt / PrintedStyle.gathers
        gathered = if (paper > gathered) (gathered + near).coerceAtMost(paper) else (gathered - near).coerceAtLeast(paper)
        if (!held && pull > 0f) pull = (pull * exp(-s.pullBack * dt) - PULL_LEAST).coerceAtLeast(0f)
        while (waiting.isNotEmpty() && g.turn(asked)) take(g, waiting.removeFirst())
        if (ending && waiting.isEmpty() && (!onPaper || dry)) {
            if (onPaper && gathered == 1f) takeWhole(g)
            if (!onPaper || g.taken(WHOLE)) g.shut()
        }
        g.step(dt)
        if (ending && g.done) shut = true
        frame++
    }

    /** As it stands once everything has come: for a picture taken of it. */
    fun settle() {
        var left = FRAMES * SETTLED
        while (moving && gathering != null && left-- > 0) step(1f / FRAMES)
    }

    private fun take(g: Gathering, i: Int) {
        val at = photos.indexOf(i).takeIf { it >= 0 } ?: return
        val place = placed(at, 1f, eased(spread)) ?: return
        g.take(i, picture(i) ?: blank, place.first)
    }

    /** The contact sheet leaves for the pocket whole, as one print. */
    private fun takeWhole(g: Gathering) {
        val sheet = printed ?: return
        if (g.taken(WHOLE)) return
        g.take(WHOLE, sheet.whole(inks, density) { i, cell -> print(picture(photos[i]), cell, 1f) }, sheet.paper, bare = true)
    }

    /** How much of its light photo `i` has: whole but on a sheet being printed, until it is. */
    private fun light(i: Int): Float {
        if (!onPaper || !printing) return 1f
        val since = lit[i] ?: return s.stays
        return lerp(s.stays, 1f, eased(((clock - since) / PrintedStyle.prints).coerceIn(0f, 1f)))
    }

    /** Photo `at`'s own place: on the screen's sheet, or on its way to the paper. */
    private fun cell(at: Int): Rect {
        val own = framed(sheet?.cells?.get(at) ?: Rect.Zero, shape(photos[at]))
        return printed?.takeIf { gathered > 0f }?.let { between(own, it.cells[at], eased(gathered)) } ?: own
    }

    /** Where photo `at` of the sheet stands with the screen `p` open and the roll spread by `b`, and how much of it shows. */
    private fun placed(at: Int, p: Float, b: Float): Pair<Rect, Float>? {
        val sheet = sheet ?: return null
        val mine = photos.indexOf(open).coerceAtLeast(0)
        val i = photos[at]
        val held = between(framed(sheet.alone, shape(photos[mine])), cell(mine), b)
        if (at == mine) return pulled(held, at) to 1f
        // From behind the open photo wherever it is on its way from the editor.
        val before = from?.let { between(framed(it, shape(open)), held, eased(p)) } ?: held
        val late = s.later * sheet.apart(at, mine)
        val out = eased(if (reduced) b else minOf(b, p), late, late + s.comes)
        if (out <= 0f) return null
        val near = framed(Rect(before.center, before.minDimension / 2), shape(i)).let { Rect(it.center - Offset(it.width, it.height) * (s.behind / 2), it.size * s.behind) }
        return pulled(between(near, cell(at), out), at) to (out * SHOWS).coerceAtMost(1f)
    }

    private fun pulled(r: Rect, at: Int): Rect {
        if (pull <= 0f) return r
        // Paper comes whole; loose photos follow by their row.
        val k = pull * if (onPaper) 1f else lerp(s.pullFar, 1f, sheet?.down(at) ?: 1f)
        return r.translate(if (onPaper) 0f else (window.width / 2 - r.center.x) * s.pullNears * k, s.pullDrop.value * (gathering?.density ?: 1f) * k)
    }

    /** The whole of it in the scene's own pixels, the ground under it. */
    fun DrawScope.draw() {
        frame
        val g = gathering ?: return
        val p = if (reduced) 1f else eased(opening)
        val seen = if (reduced) opening else 1f
        if (opening <= 0f) return
        drawRect(DS.Colour.ground, alpha = if (reduced) opening else (opening / s.covers).coerceAtMost(1f))
        val mine = photos.indexOf(open).coerceAtLeast(0)
        val b = eased(spread)
        // What stays behind as the pocket shuts goes with the sheet.
        val left = seen * (1f - g.closing)
        val whole = g.taken(WHOLE)
        printed?.takeIf { gathered > 0f && !whole }?.let { paper(it, left * p * (gathered / PrintedStyle.laid).coerceAtMost(1f) * b) }
        for (at in photos.indices) {
            val i = photos[at]
            if (whole) break
            if (at == mine || g.taken(i)) continue
            val (r, shows) = placed(at, opening, b) ?: continue
            print(picture(i), r, shows * left * (if (goes(i)) light(i) else s.stays) * (if (shown) 1f else p))
        }
        val up = if (reduced) 1f else if (shown) sprung(rising - s.rises, s.risesSwings, s.risesDamping) else p
        if (seen > SEEN && !handed) translate(top = (1f - up) * fallen) { g.run { draw() } }
        // The open photo itself, from the editor to its place: over the others until it has landed.
        if (!g.taken(open) && !whole) placed(mine, 1f, b)?.let { (r, _) ->
            val way = from?.let { framed(it, shape(open)) }
            print(picture(open), if (way == null) r else between(way, r, p), left * if (goes(open)) lerp(1f, light(open), p) else lerp(1f, s.stays, p))
        }
    }

    /** The contact sheet's paper, its numbers and its signature, under the photos. */
    private fun DrawScope.paper(sheet: PrintedSheet, alpha: Float) {
        val r = pulled(sheet.paper, 0)
        drawRect(PrintedStyle.paper, r.topLeft, r.size, alpha)
        val line = DS.Stroke.hairline.toPx()
        drawRect(PrintedStyle.edge, r.topLeft - Offset(line / 2, line / 2), Size(r.width + line, r.height + line), alpha, Stroke(line))
        inks?.let { drawImage(it, r.topLeft, alpha * eased(gathered)) }
    }

    private fun DrawScope.print(image: ImageBitmap?, r: Rect, alpha: Float) {
        if (alpha <= 0f) return
        if (image == null) return drawRect(DS.Colour.control, r.topLeft, r.size, alpha)
        // Cut to its place's shape, whose own it is but for a tile still turned.
        val aspect = r.width / r.height
        val (w, h) = image.width to image.height
        val cut = if (w > h * aspect) IntSize((h * aspect).roundToInt().coerceIn(1, w), h) else IntSize(w, (w / aspect).roundToInt().coerceIn(1, h))
        translate(r.left, r.top) {
            val size = IntSize(r.width.roundToInt().coerceAtLeast(1), r.height.roundToInt().coerceAtLeast(1))
            drawImage(image, IntOffset((w - cut.width) / 2, (h - cut.height) / 2), cut, IntOffset.Zero, size, alpha, filterQuality = FilterQuality.Medium)
        }
    }

    private val blank by lazy { ImageBitmap(1, 1) }

    private companion object {
        const val FRAMES = 30
        /** The contact sheet among the photos put away, whose indices start at 0. */
        const val WHOLE = -1
        const val SETTLED = 20
        /** With motion off the pocket shows once the ground has mostly come. */
        const val SEEN = 0.5f
        const val PULL_LEAST = 0.002f
        /** A photo coming out from behind the open one is whole after a third of its way. */
        const val SHOWS = 3f
    }
}

private fun between(a: Rect, b: Rect, t: Float) = Rect(lerp(a.left, b.left, t), lerp(a.top, b.top, t), lerp(a.right, b.right, t), lerp(a.bottom, b.bottom, t))
