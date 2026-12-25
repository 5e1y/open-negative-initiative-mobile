package fr.courtillon.onimobile.roll

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import fr.courtillon.onimobile.ds.DS
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Dust
import uniffi.oni_mobile_ffi.Spot
import uniffi.oni_mobile_ffi.Touched
import uniffi.oni_mobile_ffi.Window

/**
 * What a hand laid on the photo, held there until the photo is healed under it: a finger's places `points`, in fractions
 * of the photo, under a brush `brush` of its width in radius.
 */
@Stable
class Healing(val points: List<Offset>, val brush: Float) {
    /** Whether the photo is healed under it, or nothing stood there: it goes. */
    var done by mutableStateOf(false)
        internal set
}

/** A defect seen close, as it was scanned, and the part `at` of the photo it shows. */
class Close(val picture: ImageBitmap, val at: Window)

/** A defect the search had not told, taken where the finger stood, `from` in fractions of the photo: seen `before`, then `after`. */
@Stable
class Caught(val id: String, val from: Offset, val before: Close) {
    var after by mutableStateOf<ImageBitmap?>(null)
        internal set
    /** Whether the photo is healed there, its picture `after` in or not. */
    var healed by mutableStateOf(false)
        internal set
}

/** A stroke under the finger seen close: the finger at `finger` over the photo's point `at`, its `picture` centred on `seen`. */
data class Followed(val finger: Offset, val at: Offset, val seen: Offset = at, val picture: ImageBitmap? = null)

/** What the tool's key says awhile once its work is done. */
sealed interface DustSaid {
    data class Taken(val count: Int) : DustSaid
    data object Clean : DustSaid
}

/** The defects a hand agreed to going one after the other, `done` of `total` gone. */
data class Taking(val done: Int, val total: Int)

/** What the stage is asked to show close: the defect `id`, none for the photo whole, each asking told apart by `serial`. */
data class Near(val id: String?, val serial: Int)

/** What the key at the row's right does: closes a search, takes away what is agreed to, or ends. */
enum class DustKey { CLOSE, TAKE, DONE }

/** The engine and the photo as the dust's tool asks them; `edit` is one undo step and all that follows an edit. */
internal interface DustWork {
    fun open(): Int?
    suspend fun <T> ask(on: CoroutineDispatcher?, f: (Core) -> T): T?
    fun edit(f: (Core) -> Unit): Job
}

/**
 * The open photo's dust while its tool is `up`: searched as the tool comes, each defect found laid before the hand, which
 * leaves out what it wants kept, then agrees to the rest at once; a tap or a stroke on the photo takes one away by itself.
 */
@Stable
class Dusting internal constructor(private val scope: CoroutineScope, private val work: DustWork) {
    var up by mutableStateOf(false)
        private set
    /** Whether the photo is being searched, and the share of it that is; none while it is still read. */
    var searching by mutableStateOf(false)
        internal set
    var share by mutableStateOf<Float?>(null)
        internal set
    /** The photo's defects, there or gone: the engine's order, those the hand found first. */
    var spots by mutableStateOf<List<Spot>>(emptyList())
        private set
    /** Whether the photo was searched since the tool came. */
    var searched by mutableStateOf(false)
        internal set
    var widest = Double.MAX_VALUE
        private set
    /** The defects the hand wants left on the photo. */
    var kept by mutableStateOf<Set<String>>(emptySet())
        private set
    /** Those taken away the photo is not yet seen without. */
    var leaving by mutableStateOf<Set<String>>(emptySet())
        private set
    var taking by mutableStateOf<Taking?>(null)
        internal set
    var said by mutableStateOf<DustSaid?>(null)
        internal set
    var shown by mutableStateOf<Near?>(null)
        private set
    var caught by mutableStateOf<Caught?>(null)
        internal set
    var followed by mutableStateOf<Followed?>(null)
        internal set
    /** The photo held before its corrections, every defect ringed on it. */
    var before by mutableStateOf(false)
    /** Whether the open photo is corrected somewhere, the tool up or not. */
    var marked by mutableStateOf(false)
        internal set
    /** The defect the row brings in view, the last one a hand met. */
    var met by mutableStateOf<Near?>(null)
        private set
    /** What the hand laid and the photo is not yet healed under, the stroke still under the finger among them. */
    val laid = mutableStateListOf<Healing>()
    val pictures = mutableStateMapOf<String, Close>()

    /** Whether the hand has agreed to something on this photo: what it checks from then on goes at once. */
    private var agreed by mutableStateOf(false)
    private var order: List<String> = emptyList()
    private var on: Int? = null
    private var asked = 0
    private var search: Job? = null
    private var left: Job? = null
    private var speech: Job? = null
    private var looking: Job? = null
    private var aim: Aim? = null
    private val drawing = Mutex()

    private data class Aim(val at: Offset, val magnify: Double, val side: UInt)

    /** What going agrees to: the defects still there the hand did not leave out. */
    val pending: List<Spot> get() = spots.filter { !it.gone && it.id !in kept }

    val key: DustKey get() = when {
        searching -> DustKey.CLOSE
        taking != null -> DustKey.DONE
        !searched || spots.isEmpty() -> DustKey.DONE
        pending.isNotEmpty() || (!agreed && spots.none { it.gone }) -> DustKey.TAKE
        else -> DustKey.DONE
    }

    /** Whether the row's key asks the hand for its word: the screen's next step, and so its one accent. */
    val asks: Boolean get() = up && key == DustKey.TAKE && pending.isNotEmpty()

    /** Whether `s` is agreed to, or already gone. */
    fun checked(s: Spot): Boolean = s.gone || s.id !in kept

    /** Whether `s` is ringed on the photo: there and agreed to, or gone and still seen on it. */
    fun ringed(s: Spot): Boolean = if (s.gone) s.id in leaving else s.id !in kept

    /** The tool taken up on the open photo, which is searched behind the hand. */
    fun start() {
        val here = work.open()
        if (here != on) clear()
        on = here
        up = true
        seek()
    }

    fun stop() {
        up = false
        search?.cancel()
        // Nothing goes on for a tool put down; the next search waits for it, or it would be the one ended.
        left = scope.launch { work.ask(Dispatchers.IO) { it.leaveDust() } }
        clear()
        on = null
    }

    private fun clear() {
        if (shown?.id != null) show(null)
        spots = emptyList()
        kept = emptySet()
        leaving = emptySet()
        order = emptyList()
        searching = false
        searched = false
        agreed = false
        share = null
        taking = null
        said = null
        caught = null
        before = false
        unfollow()
        laid.clear()
        pictures.clear()
        speech?.cancel()
    }

    private fun seek() {
        search?.cancel()
        search = scope.launch {
            left?.join()
            read()
            if (searched) return@launch
            share = null
            searching = true
            val telling = launch {
                var few = 0
                while (true) {
                    // Read past the engine's lock, which the search itself never holds.
                    work.ask(Dispatchers.IO) { it.dustSearch() }?.let { s ->
                        share = s.share
                        // One at a time, so each is seen to come.
                        few = minOf(few + 1, s.spots.size)
                        spots = s.spots.take(few)
                    }
                    delay(DS.DustStyle.pollMs)
                }
            }
            val found = work.ask(Dispatchers.IO) { it.findDust() }
            telling.cancel()
            order = emptyList()
            told(found)
            // A photo the search could not read is left to the finger.
            searched = true
            searching = false
            share = null
            if (found != null && spots.isEmpty()) say(DustSaid.Clean, DS.DustStyle.cleanMs)
        }
    }

    /** The photo edited, by the hand here or an undo: its dust is read again. */
    internal suspend fun read() {
        val here = on ?: return
        val now = work.ask(null) { it.dust() } ?: return
        if (!up || on != here || work.open() != here) return
        if (!searching) told(now)
        // A turn of the settings its search was read through: searched again.
        if (searched && !now.searched && !searching) {
            searched = false
            seek()
        } else if (now.searched) searched = true
    }

    /** Whether the open photo holds corrections, for the tool's key while it is down. */
    internal suspend fun mark() {
        val here = work.open()
        val some = work.ask(null) { c -> c.dust().spots.any { it.gone } } ?: false
        if (here == work.open()) marked = some
    }

    /** The photo's dust as the engine reads it. */
    internal fun told(now: Dust?) {
        val all = now?.spots.orEmpty()
        widest = now?.widest ?: widest
        val fresh = all.map { it.id }.filter { it !in order }
        order = fresh + order
        val at = order.withIndex().associate { (i, id) -> id to i }
        spots = all.sortedBy { at[it.id] }
        val gone = all.filter { it.gone }.map { it.id }.toSet()
        kept = kept - gone
        leaving = leaving intersect gone
        marked = gone.isNotEmpty()
    }

    /** All that is agreed to taken away, one undo step, `after` ms: the photo back whole, each ring closes in its turn. */
    fun take(after: Long) {
        val go = pending.map { it.id }
        if (go.isEmpty() || taking != null || searching) return
        val here = on
        agreed = true
        taking = Taking(0, go.size)
        leaving = leaving + go
        show(null)
        scope.launch {
            val edit = work.edit { it.removeDust(go) }
            delay(after)
            edit.join()
            val pace = minOf(DS.DustStyle.paceMs, DS.DustStyle.runMs / go.size)
            leave(go, pace) { n -> if (on == here) taking = Taking(n, go.size) }
            if (on != here) return@launch
            taking = null
            if (spots.any { it.gone && it.id in go }) say(DustSaid.Taken(go.size), DS.DustStyle.saidMs)
        }
    }

    /** The rings of `ids` off, each as the photo is seen healed under it, no closer than `pace` ms. */
    private suspend fun leave(ids: List<String>, pace: Long, told: (Int) -> Unit = {}) {
        val here = on
        var left = ids
        var tries = DS.DustStyle.healTries
        while (left.isNotEmpty() && on == here) {
            val now = work.ask(null) { c -> c.dust().spots.filter { !it.gone || it.healed }.map { it.id }.toSet() }.orEmpty()
            var some = false
            for (id in left) {
                if (tries > 0 && id !in now) continue
                if (on != here) return
                some = true
                leaving = leaving - id
                left = left - id
                told(ids.size - left.size)
                delay(pace)
            }
            if (some) continue
            tries--
            delay(DS.DustStyle.pollMs)
        }
    }

    /** A defect's check under the finger: left out or agreed to; once the rest is gone, it is given back or goes at once. */
    fun check(s: Spot) {
        if (searching || taking != null) return
        when {
            s.gone -> {
                agreed = true
                kept = kept + s.id
                leaving = leaving - s.id
                // Read before the engine gives it back, a check still told as gone leaves the ones kept.
                scope.launch {
                    work.edit { it.restoreDust(s.id) }.join()
                    if (spots.any { it.id == s.id && !it.gone }) kept = kept + s.id
                }
            }
            key == DustKey.DONE -> goes(listOf(s.id)) { it.removeDust(listOf(s.id)) }
            else -> kept = if (s.id in kept) kept - s.id else kept + s.id
        }
    }

    private fun goes(ids: List<String>, f: (Core) -> Unit) = scope.launch {
        leaving = leaving + ids
        kept = kept - ids.toSet()
        work.edit(f).join()
        leave(ids, 0)
    }

    /** Defect `s` brought close on the photo, or the photo back whole when it is there already. */
    fun look(s: Spot) {
        if (searching || taking != null) return
        show(s.id.takeIf { shown?.id != it })
        if (shown?.id != null) met = shown
    }

    /** The photo no longer close on a defect, the hand having framed it. */
    fun unlook() {
        if (shown?.id != null) shown = null
    }

    private fun show(id: String?) {
        if (id == null && shown?.id == null) return
        shown = Near(id, ++asked)
    }

    /** A finger's stroke so far, or its tap, shown at once. */
    fun lay(h: Healing) {
        laid += h
    }

    /** `h` off the photo: healed and gone, or a stroke that ends in a swipe or a pinch. */
    fun drop(h: Healing) {
        laid -= h
    }

    /** The defect under a tap within `reach` taken away; one already gone is looked at, and `none` is told where nothing stands. */
    fun touch(h: Healing, reach: Float, magnified: (Window) -> Double, none: () -> Unit) {
        val at = h.points.first()
        meet(h, magnified, none) { it.touchDust(at.x.toDouble(), at.y.toDouble(), reach.toDouble()) }
    }

    /** What lies under the finger's stroke healed. */
    fun paint(h: Healing, magnified: (Window) -> Double) {
        val points = h.points.flatMap { listOf(it.x.toDouble(), it.y.toDouble()) }
        meet(h, magnified, {}) { it.paintDust(points, h.brush.toDouble()) }
    }

    private fun meet(h: Healing, magnified: (Window) -> Double, none: () -> Unit, f: (Core) -> Touched) = scope.launch {
        val here = on
        // Off the engine's own thread: a speck the search had not told is looked for with the photo free.
        val met = work.ask(Dispatchers.IO, f)
        val s = met?.spot
        if (on != here || s == null) {
            h.done = true
            if (on == here && met != null) none()
            return@launch
        }
        if (!met.taken) {
            h.done = true
            if (shown?.id != s.id) look(s)
            return@launch
        }
        val known = spots.any { it.id == s.id }
        leaving = leaving + s.id
        // Seen before it goes, from where the finger met it.
        val close = if (known) null else close(s.id)
        if (close != null) caught = Caught(s.id, h.points.last(), close)
        work.edit { }.join()
        this@Dusting.met = Near(s.id, ++asked)
        leave(listOf(s.id), 0)
        h.done = true
        val c = caught?.takeIf { it.id == s.id } ?: return@launch
        val (x, y) = c.before.at.run { (x + width / 2) to (y + height / 2) }
        c.after = work.ask(Dispatchers.IO) { it.loupe(x, y, magnified(c.before.at), DS.DustStyle.pictureSide) }?.image()
        c.healed = true
    }

    /** The bubble of `c` has come into the row. */
    fun landed(c: Caught) {
        if (caught === c) caught = null
    }

    /** Defect `id` seen close, read once; none once the photo no longer holds it. */
    suspend fun close(id: String): Close? {
        pictures[id]?.let { return it }
        val here = on
        return drawing.withLock {
            pictures[id] ?: work.ask(Dispatchers.IO) { it.spotPicture(id, DS.DustStyle.pictureSide) }?.let { p ->
                Close(p.picture.image(), p.at).also { if (on == here) pictures[id] = it }
            }
        }
    }

    /** The stroke's finger at `finger` over the photo's point `at`: seen `magnify` times larger, `side` pixels across, the latest asked alone read. */
    fun follow(finger: Offset, at: Offset, magnify: Double, side: UInt) {
        followed = followed?.copy(finger = finger, at = at) ?: Followed(finger, at)
        aim = Aim(at, magnify, side)
        if (looking?.isActive == true) return
        looking = scope.launch {
            while (true) {
                val a = aim ?: break
                aim = null
                val p = work.ask(Dispatchers.IO) { it.loupe(a.at.x.toDouble(), a.at.y.toDouble(), a.magnify, a.side) }?.image() ?: continue
                followed = followed?.copy(seen = a.at, picture = p)
            }
        }
    }

    fun unfollow() {
        aim = null
        looking?.cancel()
        looking = null
        followed = null
    }

    private fun say(what: DustSaid, ms: Long) {
        speech?.cancel()
        said = what
        speech = scope.launch {
            delay(ms)
            said = null
        }
    }
}
