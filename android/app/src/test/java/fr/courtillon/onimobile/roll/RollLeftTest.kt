package fr.courtillon.onimobile.roll

import android.app.Application
import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.roll
import fr.courtillon.onimobile.shots.rollFolders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.ExportRecord
import uniffi.oni_mobile_ffi.Extent
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Watcher
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/** An engine that draws a tile of the roll it holds each time `turns` lets one through, noting whose it was. */
private class TileCore(private val turns: Semaphore) : Core(NoHandle) {
    /** The roll held, and each tile asked with the roll that answered. */
    @Volatile var holds = "left"
    val drawn = CopyOnWriteArrayList<Pair<String, Int>>()
    @Volatile var waiting = 0

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun displayed(): uniffi.oni_mobile_ffi.Displayed? = null
    override fun frames(): List<FrameMark> = emptyList()
    override fun frameSizes(): List<Extent?> = emptyList()
    override fun orientRoll(): UInt = 23u
    lateinit var open: Photo
    override fun photo(): Photo = open
    override fun askPhoto(index: UInt) {}
    override fun compare(t: Double) {}
    override fun openPhoto(index: UInt): Photo = throw OniException.Failed("not read here")
    /** Held, the open photo's drawing waits for it. */
    @Volatile var render = Semaphore(1)
    @Volatile var rendering = false
    override fun render(side: UInt, compare: Boolean): Picture {
        rendering = true
        render.tryAcquire(10, TimeUnit.SECONDS)
        throw OniException.Failed("not drawn here")
    }
    override fun exportRecord(): ExportRecord? = if (holds == "left") ExportRecord(1000L, 2u, 3u) else null
    override fun stocks(film: Film): List<Brand> = emptyList()
    override fun defaultStock(film: Film): String = "kodak-portra400"
    override fun photoPreview(index: UInt, side: UInt): Picture? = null
    override fun prepareAhead(film: Film) {}
    override fun thumbnail(index: UInt, side: UInt): Picture {
        waiting++
        turns.tryAcquire(10, TimeUnit.SECONDS)
        waiting--
        drawn += holds to index.toInt()
        if (holds != "left" && index >= 4u && side < PILE_SIDE.toUInt()) throw OniException.Failed("No such photo.")
        return Picture(2u, 2u, ByteArray(16))
    }
}

/** A roll left with work of its own still asked: none of it is done on the next, nor kept as if it were its own. */
@OptIn(ExperimentalCoroutinesApi::class)
class RollLeftTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() {
        Engines.core = null
        done()
    }

    private val turns = Semaphore(0)
    private val core = TileCore(turns)

    private fun left(): Pair<RollModel, TestCoroutineScheduler> {
        Engines.core = core
        val m = model(paparazzi.context, step = Step.EDITOR)
        val main = StandardTestDispatcher()
        Dispatchers.setMain(main)
        core.open = m.photo!!
        m.reader = {
            core.holds = "next"
            roll().copy(photos = roll().photos.take(4), prepared = List(4) { true })
        }
        return m to main.scheduler
    }

    private fun TestCoroutineScheduler.until(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!what() && System.currentTimeMillis() < end) {
            advanceTimeBy(50)
            runCurrent()
            Thread.sleep(5)
        }
        assertTrue("timed out", what())
    }

    private fun TestCoroutineScheduler.settle() = repeat(40) {
        advanceTimeBy(50)
        runCurrent()
        Thread.sleep(5)
    }

    @Test
    fun theTilesOfARollTurnedAndLeftAreNoLongerDrawn() = alone {
        val (m, clock) = left()
        m.orientRoll()
        clock.until { core.waiting == 1 }
        clock.until { !m.busy }
        val next = m.openRoll(rollFolders()[1], From.HERO)
        clock.until { next.isCompleted }
        turns.release(100)
        clock.settle()
        assertTrue("the tile under way at most: ${core.drawn}", core.drawn.count { it.second >= 4 } <= 1)
        assertTrue(m.trouble?.reason != "No such photo.")
    }

    @Test
    fun aRollTurnedDrawsAllItsTiles() = alone {
        val (m, clock) = left()
        val before = m.tiles.toMap()
        val asked = before.keys - setOf(3, m.flat)
        turns.release(100)
        m.orientRoll()
        clock.until { asked.all { m.tiles[it] !== before[it] } }
        assertTrue(core.drawn.all { it.first == "left" })
    }

    @Test
    fun aCoverTakesNoPhotoOfTheRollOpenedNext() = alone {
        val (m, clock) = left()
        val path = m.folder!!
        val own = m.tiles.keys.toSet()
        m.home()
        clock.until { core.waiting == 1 }
        val was = m.covered
        val next = m.openRoll(rollFolders()[1], From.HERO)
        clock.until { core.holds == "next" }
        turns.release(100)
        clock.until { m.covered > was && next.isCompleted }
        clock.settle()
        val foreign = core.drawn.filter { it.first == "next" }.map { it.second } - own
        assertTrue("one was drawn of the next roll", foreign.isNotEmpty())
        assertEquals(emptyList<Int>(), m.piled(path).filter { it in foreign })
    }

    @Test
    fun aRollsExportRecordIsReadBeforeAnotherIsHeld() = alone {
        val (m, clock) = left()
        val path = m.folder!!
        // The roll's first photo is open, drawn anew for its cover.
        core.render = Semaphore(0)
        m.photo = m.photo!!.copy(index = m.pileTop()!!.toUInt())
        turns.release(100)
        m.home()
        clock.until { core.rendering }
        m.openRoll(rollFolders()[1], From.HERO)
        clock.settle()
        core.render.release()
        clock.until { core.holds == "next" }
        clock.settle()
        assertEquals("1000;2", m.getApplication<Application>().getSharedPreferences("roll", 0).getString("exported:$path", null))
    }

    /** The photos roll `path`'s snapshot says its cover holds. */
    private fun RollModel.piled(path: String): List<Int> =
        Snapshot.of(java.io.File(coverOf(getApplication(), path), SNAPSHOT).readText())!!.tiles
}
