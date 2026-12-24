package fr.courtillon.onimobile.shots

import androidx.compose.ui.geometry.Offset
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.Engines
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Dust
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Touched
import uniffi.oni_mobile_ffi.View
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Window
import uniffi.oni_mobile_ffi.Zoom
import java.util.concurrent.CopyOnWriteArrayList

/** An engine whose photo holds `specks`, and which keeps what the hand asked of them. */
internal class Dusty(private val photo: Photo, private val specks: List<Window>, private val restores: Boolean = false) : Core(NoHandle) {
    val touches = CopyOnWriteArrayList<Offset>()
    val strokes = CopyOnWriteArrayList<List<Double>>()
    @Volatile var searched = 0
    @Volatile var cleaned = 0
    @Volatile var healed = 0
    @Volatile private var laid = emptyList<Window>()

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun panel(): List<Block> = emptyList()
    override fun rested() = false
    override fun settle() {}
    override fun nears() {}
    override fun inset(bands: Bands, settled: Boolean) {}
    override fun stage(width: UInt, height: UInt) {}
    override fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) {}
    override fun zoom() = Zoom(true, 0.17)
    override fun rubber(reach: Double) {}
    override fun compare(t: Double) {}
    override fun askPhoto(index: UInt) {}
    override fun view() = View(null, 0.5, 0.5)
    override fun rest() = View(null, 0.5, 0.5)
    override fun displayed() = DustGestureTest.LAID
    override fun photo() = photo
    override fun frames(): List<FrameMark> = emptyList()
    override fun askedFrame() = 1uL
    override fun paintedFrame() = 1uL
    override fun dust() = Dust(if (searched > 0) specks - laid.toSet() else null, laid, 0.02)
    override fun findDust(): Dust {
        searched++
        return dust()
    }
    override fun removeDust(): Photo {
        cleaned++
        laid = specks
        return photo
    }
    override fun touchDust(x: Double, y: Double, reach: Double, brush: Double): Touched {
        touches += Offset(x.toFloat(), y.toFloat())
        return Touched(photo, restores)
    }
    override fun paintDust(points: List<Double>, brush: Double): Photo {
        strokes += points
        return photo
    }
    override fun awaitHealed() {
        healed++
    }
}

/** The dust's tool taken up on `m`'s photo, its search done and one place healed. */
internal fun dusted(m: RollModel) {
    m.dusting.start()
    m.dusting.dust = Dust(DustGestureTest.SPECKS, listOf(Window(0.3, 0.5, 0.008, 0.012)), 0.02)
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

    private fun touched(tool: Effect? = Effect.Dust, restores: Boolean = false, until: () -> Boolean = { true }, touches: suspend Finger.() -> Unit) {
        core = Dusty(m.photo!!, SPECKS, restores)
        Engines.core = core
        paparazzi.fingered(m, 1500, until, touches) { EditorScreen(m, tool = tool, raised = tool != null) }
    }

    @Test
    fun aTapTakesTheDefectUnderIt() {
        touched(until = { core.healed > 0 }) { tap(AT) }
        val at = core.touches.single()
        assertTrue("on the photo, in shares of it: $at", at.x in 0.3f..0.7f && at.y in 0f..1f)
        assertTrue(core.strokes.isEmpty())
        assertEquals("the photo stays", 0, m.photoAsks)
    }

    @Test
    fun aTapOnAPlaceHealedSaysItIsBack() {
        touched(restores = true, until = { m.aside != null }) { tap(AT) }
        assertEquals("Défaut remis", m.aside?.words)
    }

    @Test
    fun aSlowDragHealsWhatItFollows() {
        touched(until = { core.healed > 0 }) { drag(AT, listOf(Offset(300f, 0f), Offset(0f, 200f)), steps = 12, gap = 40) }
        val stroke = core.strokes.single()
        assertTrue("from where the finger came down: $stroke", stroke.size > 20)
        assertEquals("along, then down", 300f / WIDE, (stroke[stroke.size - 2] - stroke[0]).toFloat(), 0.02f)
        assertTrue(core.touches.isEmpty())
        assertEquals("the photo stays", 0, m.photoAsks)
    }

    @Test
    fun aFlickTurnsThePhotoAndHealsNothing() {
        touched { drag(AT + Offset(300f, 0f), listOf(Offset(-500f, 0f)), steps = 6, gap = 10) }
        assertTrue(core.strokes.isEmpty() && core.touches.isEmpty())
        assertEquals(1, m.photoAsks)
        assertTrue("nothing left on the photo", m.dusting.healing.isEmpty())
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
