package fr.courtillon.onimobile.shots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import fr.courtillon.onimobile.roll.Close
import fr.courtillon.onimobile.roll.DustKey
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.Engines
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Dust
import uniffi.oni_mobile_ffi.DustSearch
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Spot
import uniffi.oni_mobile_ffi.SpotPicture
import uniffi.oni_mobile_ffi.Touched
import uniffi.oni_mobile_ffi.View
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Window
import uniffi.oni_mobile_ffi.Zoom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch

/** An engine whose photo holds `specks`, keeping what the hand asked of them; `hidden` one the search never tells. */
internal open class Dusty(private val photo: Photo, private val specks: List<Window>, private val hidden: Window? = null, protected val slow: CountDownLatch? = null) : Core(NoHandle) {
    val touches = CopyOnWriteArrayList<Offset>()
    val strokes = CopyOnWriteArrayList<List<Double>>()
    val removed = CopyOnWriteArrayList<List<String>>()
    val restored = CopyOnWriteArrayList<String>()
    val views = CopyOnWriteArrayList<Double>()
    @Volatile var searched = 0
    @Volatile var ended = 0
    @Volatile var gone = emptySet<String>()
    @Volatile private var known = specks.withIndex().associate { (i, w) -> "$i" to w }

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun panel(): List<Block> = emptyList()
    override fun rested() = false
    override fun settle() {}
    override fun nears() {}
    override fun inset(bands: Bands, settled: Boolean) {}
    override fun stage(width: UInt, height: UInt) {}
    override fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) {
        scale?.let(views::add)
        at = View(scale, cx, cy)
    }
    override fun glide(to: View) = 0uL
    @Volatile private var at = View(null, 0.5, 0.5)
    override fun zoom() = Zoom(at.scale == null, at.scale ?: 0.17)
    override fun rubber(reach: Double) {}
    override fun compare(t: Double) {}
    override fun askPhoto(index: UInt) {}
    override fun view() = at
    override fun rest() = View(null, 0.5, 0.5)
    override fun photo() = photo
    override fun frames(): List<FrameMark> = emptyList()
    override fun askedFrame() = 1uL
    override fun paintedFrame() = 1uL
    override fun displayed() = DustGestureTest.LAID
    protected fun spots() = known.map { (id, w) -> Spot(id, w, id in gone, id in gone) }
    override fun dust() = Dust(searched > 0 && slow?.count != 1L, if (searched > 0) spots() else emptyList(), 0.02)
    override fun findDust(): Dust {
        searched++
        slow?.await()
        return dust()
    }
    override fun dustSearch() = DustSearch(0.5f, spots().take(2))
    override fun leaveDust() {
        ended++
    }
    override fun removeDust(ids: List<String>): Photo {
        removed += ids
        gone = gone + ids
        return photo
    }
    override fun restoreDust(id: String): Photo {
        restored += id
        gone = gone - id
        return photo
    }
    private fun taken(id: String): Touched {
        gone = gone + id
        return Touched(photo, Spot(id, known.getValue(id), true, true), true)
    }
    override fun touchDust(x: Double, y: Double, reach: Double): Touched {
        touches += Offset(x.toFloat(), y.toFloat())
        val met = known.entries.firstOrNull { (_, w) -> x in w.x - reach..w.x + w.width + reach && y in w.y - reach..w.y + w.height + reach }
        if (met != null) return if (met.key in gone) Touched(photo, Spot(met.key, met.value, true, true), false) else taken(met.key)
        val more = hidden ?: return Touched(photo, null, false)
        known = known + ("hidden" to more)
        return taken("hidden")
    }
    override fun paintDust(points: List<Double>, brush: Double): Touched {
        strokes += points
        known = known + ("stroke" to Window(points[0], points[1], 0.1, 0.1))
        return taken("stroke")
    }
    override fun spotPicture(id: String, side: UInt): SpotPicture? = null
    override fun loupe(x: Double, y: Double, magnify: Double, side: UInt): Picture = throw IllegalStateException("no picture here")
    override fun compareWithout(id: String?) = true
}

/** The dust's tool taken up on `m`'s photo: its defects found, `gone` of them taken away and `kept` left out; `share` of the search done, while it runs. */
internal fun dusted(m: RollModel, gone: Set<Int> = emptySet(), kept: Set<Int> = emptySet(), share: Float? = null, found: Int = DustGestureTest.SPECKS.size) {
    val d = m.dusting
    d.start()
    val spots = DustGestureTest.SPECKS.take(found).mapIndexed { i, w -> Spot("$i", w, i in gone, i in gone) }
    d.told(Dust(true, spots, 0.02))
    d.searched = share == null
    d.searching = share != null
    d.share = share
    kept.forEach { d.check(spots[it]) }
    spots.forEachIndexed { i, s -> d.pictures[s.id] = Close(speck(i, s.at), s.at) }
}

/** A defect seen close, as the engine draws it: a light speck or a hair on a photo's own grey. */
private fun speck(i: Int, at: Window): ImageBitmap {
    val side = 288
    val b = android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    val v = 70 + 36 * i
    c.drawColor(android.graphics.Color.rgb(v, v - 8, v - 20))
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEFEBE2.toInt(); strokeWidth = 7f; style = android.graphics.Paint.Style.STROKE; strokeCap = android.graphics.Paint.Cap.ROUND }
    if (maxOf(at.width, at.height) > 0.02) c.drawPath(android.graphics.Path().apply { moveTo(70f, 190f); cubicTo(120f, 60f, 170f, 230f, 220f, 110f) }, paint)
    else c.drawCircle(144f, 144f, 34f, paint.apply { style = android.graphics.Paint.Style.FILL })
    return b.asImageBitmap()
}

/** A finger on the editor's own stage while the dust's tool is up: what it heals, and what it leaves alone. */
class DustGestureTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context).apply { displayed = LAID; waiting = null } }
    private lateinit var core: Dusty

    @After
    fun after() {
        Engines.core = null
        done()
    }

    private fun touched(tool: Effect? = Effect.Dust, hidden: Window? = null, slow: CountDownLatch? = null, ms: Long = 4000, until: () -> Boolean = { true }, touches: suspend Finger.() -> Unit) {
        core = Dusty(m.photo!!, SPECKS, hidden, slow)
        Engines.core = core
        // What the hand finds wrong is thrown among the screen's own coroutines: kept, it fails the test.
        var ended: Result<Unit>? = null
        paparazzi.fingered(m, ms, until, { ended = runCatching { touches() } }, live = true, timed = true) { EditorScreen(m, tool = tool, raised = tool != null) }
        checkNotNull(ended) { "the hand did not run to its end" }.getOrThrow()
    }

    /** Where defect `i` lies on the screen, from what a tap at `AT`, on nothing, told of the photo's place. */
    private suspend fun Finger.on(i: Int): Offset {
        tap(AT)
        pause(5)
        val told = core.touches.first()
        val (wide, tall) = LAID.photo.run { (right - left).toFloat() to (bottom - top).toFloat() }
        return SPECKS[i].let { w -> AT + Offset(((w.x + w.width / 2).toFloat() - told.x) * wide, ((w.y + w.height / 2).toFloat() - told.y) * tall) }
    }

    @Test
    fun theKeyTakesWhatIsLeftCheckedInOneStep() = touched(ms = 6000, until = { m.dusting.taking == null }) {
        pause(20)
        assertEquals(DustKey.TAKE, m.dusting.key)
        assertNotNull(named("Retirer 4 poussières"))
        press("Retirer le défaut 2")
        assertTrue("nothing goes before the key", core.removed.isEmpty())
        press("Retirer 3 poussières")
        assertEquals(listOf("0", "2", "3"), core.removed.single())
        pause(60)
        assertEquals(DustKey.DONE, m.dusting.key)
        // Once agreed to, a check acts at once, either way.
        press("Retirer le défaut 1")
        pause(10)
        assertEquals(listOf("0"), core.restored.toList())
        assertTrue("given back, it is left out", !m.dusting.checked(m.dusting.spots.first()))
        press("Retirer le défaut 1")
        pause(10)
        assertEquals(listOf("0"), core.removed.last())
        press("Terminé")
        assertTrue(!m.dusting.up)
    }

    @Test
    fun aTapTakesTheDefectUnderIt() = touched(until = { m.dusting.laid.isEmpty() }) {
        pause(20)
        tap(on(2))
        pause(20)
        assertEquals(setOf("2"), core.gone)
        assertEquals("the photo stays", 0, m.photoAsks)
        assertNotNull("the others are still asked", named("Retirer 3 poussières"))
    }

    @Test
    fun aTapWhereNothingStandsHealsNothing() = touched(until = { m.dusting.laid.isEmpty() }) {
        pause(20)
        tap(AT)
        pause(10)
        assertTrue(core.gone.isEmpty())
        assertEquals("Rien à retirer ici", m.aside?.words)
    }

    /** Twin: a speck there the search had not told goes, first in the row. */
    @Test
    fun aTapOnASpeckNotFoundTakesIt() = touched(hidden = Window(0.48, 0.4, 0.01, 0.01), until = { m.dusting.laid.isEmpty() }) {
        pause(20)
        tap(AT)
        pause(20)
        assertEquals("hidden", m.dusting.spots.first().id)
        assertEquals(setOf("hidden"), core.gone)
    }

    @Test
    fun aSlowDragHealsWhatItFollows() = touched(until = { m.dusting.laid.isEmpty() }) {
        pause(20)
        drag(AT, listOf(Offset(300f, 0f), Offset(0f, 200f)), steps = 12, gap = 40)
        pause(20)
        val stroke = core.strokes.single()
        assertTrue("from where the finger came down: $stroke", stroke.size > 20)
        assertEquals("along, then down", 300f / WIDE, (stroke[stroke.size - 2] - stroke[0]).toFloat(), 0.02f)
        assertTrue(core.touches.isEmpty())
        assertEquals("the photo stays", 0, m.photoAsks)
    }

    @Test
    fun aFlickTurnsThePhotoAndHealsNothing() {
        touched {
            pause(20)
            drag(AT + Offset(300f, 0f), listOf(Offset(-500f, 0f)), steps = 6, gap = 10)
        }
        assertTrue(core.strokes.isEmpty() && core.touches.isEmpty())
        assertEquals(1, m.photoAsks)
        assertTrue("nothing left on the photo", m.dusting.laid.isEmpty())
    }

    /** The search under way: its defects come one by one, a cross ends it and nothing is taken away. */
    @Test
    fun theSearchIsLeftByItsCross() {
        val slow = CountDownLatch(1)
        touched(slow = slow, until = { slow.countDown(); core.ended > 0 }) {
            pause(30)
            assertTrue(m.dusting.searching)
            assertEquals("those told so far", 2, m.dusting.spots.size)
            assertEquals(DustKey.CLOSE, m.dusting.key)
            press("Fermer sans rien retirer")
            assertTrue(!m.dusting.up)
        }
        assertTrue(core.removed.isEmpty())
    }

    /** A case brings its defect close, and a second tap the photo back whole. */
    @Test
    fun aCaseBringsItsDefectClose() = touched {
        pause(20)
        press("Défaut 2")
        pause(30)
        assertEquals("1", m.dusting.shown?.id)
        assertTrue("closer than fitted: ${core.views}", core.views.last() > 0.17 * 2.9)
        press("Défaut 2")
        assertEquals(null, m.dusting.shown?.id)
        assertTrue("looking takes nothing away", core.gone.isEmpty())
    }

    /** Twin: the tool down, the same finger asks nothing of the dust. */
    @Test
    fun withItsToolDownTheDustIsLeftAlone() {
        touched(tool = null) { tap(AT) }
        assertTrue(core.touches.isEmpty())
        assertEquals("nor is the photo searched", 0, core.searched)
    }

    internal companion object {
        const val WIDE = 1036f
        val LAID = Displayed(Bounds(0.0, 443.0, 1036.0, 1134.0), Bounds(0.0, 0.0, 1036.0, 1577.0), 0.17, 0.17, true, 6000.0, 4000.0, 0u, false, 4.0)
        val AT = Offset(500f, 900f)
        val SPECKS = listOf(Window(0.18, 0.22, 0.006, 0.01), Window(0.42, 0.61, 0.05, 0.012), Window(0.63, 0.3, 0.004, 0.006), Window(0.8, 0.74, 0.012, 0.06))
    }
}
