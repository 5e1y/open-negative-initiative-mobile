package fr.courtillon.onimobile.roll

import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.viewModelScope
import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.held
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.slider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import fr.courtillon.onimobile.ds.Grip
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.CopiedSettings
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Extent
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Framed
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Readout
import uniffi.oni_mobile_ffi.ScanPoint
import uniffi.oni_mobile_ffi.View
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Zoom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** An engine holding a roll's photos, each with an Exposure of its own, which tells what it was asked and on which one. */
internal class Rolled(private val first: Photo) : Core(NoHandle) {
    val asked = CopyOnWriteArrayList<String>()
    val at = java.util.concurrent.ConcurrentHashMap<Int, Float>()
    @Volatile var open = first.index.toInt()
        private set
    /** What holds an open back, a key's reading, and whether a base refuses to be laid. */
    @Volatile var opening = CountDownLatch(0)
    @Volatile var reading = CountDownLatch(0)
    @Volatile var refuses = false
    @Volatile var mirrored = false
    @Volatile var notches = listOf(0.5f)

    private fun told(what: String) { asked += "$what@$open" }
    private fun exposure(): Control.Slider {
        val p = at[open] ?: 0.5f
        val said = "%.2f".format(java.util.Locale.ROOT, p)
        return slider("exposure", "Exposition", p, Readout(null, said, "", false, said, p == 0.5f)).copy(notches = notches)
    }

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun askPhoto(index: UInt) {}
    override fun compare(t: Double) {}
    override fun settle() {}
    override fun inset(bands: Bands, settled: Boolean) {}
    override fun stage(width: UInt, height: UInt) {}
    override fun rubber(reach: Double) {}
    override fun view() = View(null, 0.5, 0.5)
    override fun rest() = View(null, 0.5, 0.5)
    override fun askedFrame() = 1uL
    override fun paintedFrame() = 1uL
    override fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) {}
    override fun zoom() = Zoom(true, 0.17)
    override fun displayed(): Displayed? = null
    override fun placed(index: UInt): Displayed? = null
    override fun frameSizes(): List<Extent?> = emptyList()
    override fun frames(): List<FrameMark> = emptyList()
    override fun thumbnail(index: UInt, side: UInt) = Picture(1u, 1u, ByteArray(4))
    override fun render(side: UInt, compare: Boolean) = Picture(1u, 1u, ByteArray(4))
    override fun openPhoto(index: UInt): Photo {
        opening.await(10, TimeUnit.SECONDS)
        open = index.toInt()
        return photo()
    }
    override fun photo() = first.copy(index = open.toUInt(), mirrored = mirrored)
    override fun panel(): List<Block> = listOf(Block("Exposition", "Exposition", "EXPOSITION", listOf(exposure())))
    override fun rested() = false
    override fun beginGesture() = told("begin")
    override fun endGesture() = told("end")
    override fun setSlider(id: String, position: Float): Control {
        told("slider")
        at[open] = position
        return exposure()
    }
    override fun press(id: String) {
        reading.await(10, TimeUnit.SECONDS)
        told("press $id")
    }
    override fun cropping() = croppingOf()
    override fun wholePicture(index: UInt, side: UInt) = Picture(3u, 2u, ByteArray(24)).also { told("whole $index") }
    override fun crop(to: Framed): Photo {
        told("crop ${to.quarters} ${to.frame.width}")
        return photo()
    }
    override fun pasteSettings(settings: CopiedSettings, indices: List<UInt>?): UInt {
        told("paste on ${indices?.joinToString()}")
        return 1u
    }
    /** Where each photo holds the black laid, as the engine finds it. */
    val holds = java.util.concurrent.ConcurrentHashMap<Int, ScanPoint>()
    override fun findBase(): ScanPoint? = holds[open].also { told("find") }
    override fun pickBase(x: Double, y: Double): Photo {
        if (refuses) throw OniException.Failed("the disk is full")
        told("base")
        return photo()
    }
}

/** What the hand does as one photo gives way to another lands on the one it goes to, from that one's own values. */
@OptIn(ExperimentalCoroutinesApi::class)
class RightPhotoTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private lateinit var core: Rolled
    private lateinit var clock: TestCoroutineScheduler
    private lateinit var m: RollModel

    @After
    fun after() {
        core.opening.countDown()
        core.reading.countDown()
        Engines.core = null
        done()
    }

    /** Photo 3 open at 0.9 of its Exposure, photo 4 at 0.2; the engine's threads and the model's run by `until`. */
    private fun roll(body: () -> Unit) = alone {
        val made = model(paparazzi.context)
        core = Rolled(made.photo!!)
        core.at[3] = 0.9f
        core.at[4] = 0.2f
        Engines.core = core
        m = made
        m.waiting = null
        m.blocks = core.panel()
        val main = StandardTestDispatcher()
        Dispatchers.setMain(main)
        clock = main.scheduler
        body()
    }

    private fun until(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!what() && System.currentTimeMillis() < end) {
            clock.advanceTimeBy(20)
            clock.runCurrent()
            Thread.sleep(2)
        }
        assertTrue("timed out: ${core.asked}", what())
    }

    /** Photo 4 asked while the engine is still at it, `hand` moving meanwhile, then landed. */
    private fun opening(hand: () -> Unit) {
        core.opening = CountDownLatch(1)
        m.open(4)
        until { m.askedPhoto == 4 }
        hand()
        clock.runCurrent()
        core.opening.countDown()
        until { m.askedPhoto == null }
    }

    private fun read(): Float = (m.blocks.single().controls.single() as Control.Slider).position

    @Test
    fun aStepIsTakenFromTheNextPhotosOwnValue() = roll {
        opening { m.step("exposure", 1, held = false) }
        until { "end@4" in core.asked }
        assertEquals("photo 3 keeps its own", 0.9f, core.at[3])
        assertEquals("one step from its own", 0.21f, core.at[4]!!, 0.006f)
        // Twin: with nothing opening, the photo open takes it.
        core.asked.clear()
        m.step("exposure", -1, held = false)
        until { "end@4" in core.asked }
        assertEquals(0.2f, core.at[4]!!, 0.006f)
    }

    @Test
    fun aStepOnNotchesWalksFromTheNextPhotosOwn() = roll {
        core.notches = listOf(0f, 0.2f, 0.4f, 0.6f, 0.9f)
        opening { m.step("exposure", 1, held = false) }
        until { core.asked.any { it == "slider@4" } }
        assertEquals(0.4f, core.at[4])
    }

    @Test
    fun aDragBegunOnTheLastPhotosValueCarriesItsTravelAlone() = roll {
        opening {
            m.grab(Slide.One("exposure", 0.9f))
            m.slide("exposure", 0.8f)
            m.release()
        }
        until { "end@4" in core.asked }
        assertEquals(0.9f, core.at[3])
        assertEquals(0.1f, core.at[4]!!, 0.001f)
        // Twin: a drag from the value the photo holds lays the finger's own place.
        until { read() == core.at[4] }
        m.grab(Slide.One("exposure", read()))
        m.slide("exposure", 0.6f)
        m.release()
        until { core.at[4] == 0.6f }
    }

    /** A photo asked then left before it opened takes nothing, nor does the one still open under it. */
    @Test
    fun aStepForAPhotoLeftBeforeItOpenedIsLaidOnNone() = roll {
        core.opening = CountDownLatch(1)
        m.open(5)
        until { m.askedPhoto == 5 }
        m.open(6)
        m.step("exposure", 1, held = false)
        m.open(4)
        clock.runCurrent()
        core.opening.countDown()
        until { m.askedPhoto == null }
        clock.runCurrent()
        assertEquals(4, core.open)
        assertEquals(emptyList<String>(), core.asked.filter { it.startsWith("slider") })
    }

    @Test
    fun aPhotoNeverMeasuredLeavesTheLastOneAlone() = roll {
        m.open(2)
        until { m.unmeasured == 2 }
        m.step("exposure", 1, held = false)
        m.grab(Slide.One("exposure", 0.9f))
        m.slide("exposure", 0.4f)
        m.release()
        until { core.asked.any { it.startsWith("end") } }
        assertEquals(0.9f, core.at[3])
        assertNull("no look to lay on it", held(m, 5).lookOffer)
    }

    @Test
    fun aLookIsLaidOnThePhotoComing() = roll {
        held(m, 3)
        opening {
            assertEquals(LookOffer.PASTE, m.lookOffer)
            m.pasteHere()
        }
        until { core.asked.any { it.startsWith("paste") } }
        assertEquals("paste on 4@4", core.asked.first { it.startsWith("paste") })
    }

    /** The crop's tool lays its frame on the photo it was opened on, once, as it is done with. */
    @Test
    fun aCropIsLaidOnceOnItsOwnPhoto() = roll {
        m.cropping.start()
        until { m.cropping.picture != null }
        assertTrue(core.asked.contains("whole 3@3"))
        m.cropping.draw(m.cropping.cut, Grip.B, 0.0, -2000.0)
        m.cropping.quarter()
        assertTrue("nothing laid under the hand", core.asked.none { it.startsWith("crop") })
        m.cropping.done()
        until { core.asked.any { it.startsWith("crop") } }
        assertEquals(listOf("crop 1 0.5@3"), core.asked.filter { it.startsWith("crop") })
        // Twin: left as it was, it says nothing to the engine.
        m.cropping.gone()
        m.cropping.start()
        until { m.cropping.picture != null }
        m.cropping.done()
        assertNull(m.cropping.left!!.laying)
    }

    @Test
    fun aPhotoLeftForOneNeverMeasuredIsNoLongerAwaited() = roll {
        m.pictures = false
        core.opening = CountDownLatch(1)
        m.open(4)
        until { m.waiting == 4 }
        m.open(2)
        core.opening.countDown()
        until { m.unmeasured == 2 }
        assertNull(m.waiting)
    }

    /** A sweep across the keys is one step: the last one crossed lands before the hand is let go. */
    @Test
    fun theLastKeyCrossedLandsInItsGesture() = roll {
        core.reading = CountDownLatch(1)
        m.grab()
        m.turnTo("soft")
        m.turnTo("warm")
        clock.runCurrent()
        m.release()
        clock.runCurrent()
        core.reading.countDown()
        until { core.asked.size == 4 }
        assertEquals(listOf("begin@3", "press soft@3", "press warm@3", "end@3"), core.asked.toList())
    }

    @Test
    fun aBlackRefusedIsNotSaidLaid() = roll {
        core.refuses = true
        m.pickAt(0.2, 0.3)
        until { !m.basing }
        assertNotNull(m.trouble)
        assertNull(m.aside)
        core.refuses = false
        m.pickAt(0.2, 0.3)
        until { m.aside != null }
    }

    /** The point comes back on the same place of the scan, whichever way the photo lies since. */
    @Test
    fun theBlacksPointTurnsWithItsPhoto() = roll {
        val back = { turns: Int, mirrored: Boolean ->
            m.photo = m.photo!!.copy(baseShown = ScanPoint(0.1, 0.2), quarterTurns = turns.toUInt(), mirrored = mirrored)
            runBlocking { m.placePoint() }
            m.basePoint!!
        }
        val near = { a: Offset, b: Offset -> assertEquals("$a, $b", 0f, (a - b).getDistance(), 0.001f) }
        near(Offset(0.1f, 0.2f), back(0, false))
        // A quarter counter-clockwise takes the left edge to the foot.
        near(Offset(0.2f, 0.9f), back(1, false))
        near(Offset(0.9f, 0.8f), back(2, false))
        near(Offset(0.9f, 0.2f), back(0, true))
        near(Offset(0.8f, 0.9f), back(1, true))
    }

    /** Never the last photo's place on another: each is asked where it holds the black, and one that shows none has it at its centre. */
    @Test
    fun eachPhotoHasTheBlacksPointOnItsOwnFilm() = roll {
        val here = m.photo!!.index.toInt()
        core.holds[here] = ScanPoint(0.25, 0.5)
        val placed = { m.basePoint = null; m.viewModelScope.launch { m.placePoint() }; until { m.basePoint != null }; m.basePoint }
        m.photo = m.photo!!.copy(baseShown = null, quarterTurns = 0u, mirrored = false)
        assertEquals(Offset(0.25f, 0.5f), placed())
        core.holds.clear()
        assertEquals(Offset(0.5f, 0.5f), placed())
    }
}
