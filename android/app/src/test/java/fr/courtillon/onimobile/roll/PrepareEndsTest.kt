package fr.courtillon.onimobile.roll

import androidx.lifecycle.viewModelScope
import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.exportJob
import fr.courtillon.onimobile.shots.exportShot
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.rollFolders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FilmFormat
import uniffi.oni_mobile_ffi.Measured
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.PrepareFailure
import uniffi.oni_mobile_ffi.PrepareFault
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage
import uniffi.oni_mobile_ffi.Stock
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Whites
import uniffi.oni_mobile_ffi.Window
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** An engine whose Prepare measures `photos`, then fails as `fault`, or waits for a stop when `stopped` is given. */
private class FakeCore(
    private val photos: List<Int>,
    private val stopped: CountDownLatch? = null,
    private val fault: PrepareFault = PrepareFault.UNMEASURED,
) : Core(NoHandle) {
    private val landed = java.util.Collections.synchronizedList(mutableListOf<Measured>())
    @Volatile private var running = false
    @Volatile private var failure: PrepareFailure? = null

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun progress() = Progress(landed.size.toUInt(), 23u, running, running, Stage.RENDERING, null)
    override fun measured(since: UInt): List<Measured> = synchronized(landed) { landed.drop(since.toInt()) }
    override fun stop() { stopped?.countDown() }
    override fun preparePicture(index: UInt, film: Film, side: UInt) = Picture(2u, 2u, ByteArray(16)).also { pictures++ }
    override fun photoPreview(index: UInt, side: UInt): Picture? = null
    override fun prepareAhead(film: Film) { ahead = film }

    /** The film the roll was last read ahead for, and the window step's pictures read. */
    @Volatile var ahead: Film? = null
        private set
    @Volatile var pictures = 0
        private set
    override fun prepareFailure(): PrepareFailure? = failure
    override fun stocks(film: Film): List<Brand> = listOf(Brand("Kodak", listOf(Stock("kodak-portra400", "Portra 400"))))
    override fun defaultStock(film: Film): String = "kodak-portra400"
    override fun setFlat(path: String?) {}

    /** The frames' formats the engine was told, in turn, `null` for the one the scans tell. */
    val formats: MutableList<FilmFormat?> = java.util.Collections.synchronizedList(mutableListOf())
    override fun setFormat(format: FilmFormat?) { formats += format }

    override fun prepare(film: Film, stock: String, window: Window): UInt = run("prepare")
    override fun measureRoll(whites: Whites): Photo {
        asked = whites.name
        throw OniException.Failed("nothing read")
    }

    /** The open photo as the engine holds it. */
    lateinit var open: Photo
    override fun photo(): Photo = open
    override fun panel(): List<uniffi.oni_mobile_ffi.Block> = emptyList()
    override fun rested(): Boolean = false
    override fun displayed(): uniffi.oni_mobile_ffi.Displayed? = null
    override fun setLinked(linked: Boolean): Photo = open.copy(linked = linked).also { open = it }
    override fun setWhites(whites: Whites): Photo = open.copy(whites = whites).also { open = it }

    /** The conversions the open photo was drawn on, in turn. */
    val drawn = CopyOnWriteArrayList<Whites>()
    override fun whitesPicture(index: UInt, whites: Whites, side: UInt): Picture? =
        if (index != open.index) null else Picture(1u, 1u, ByteArray(4)).also { drawn += whites }

    /** The last run asked, by its name. */
    @Volatile var asked: String? = null
        private set

    private fun run(by: String): UInt {
        asked = by
        running = true
        failure = null
        for (p in photos) landed.add(Measured(p.toUInt(), null, true))
        if (stopped != null) {
            stopped.await(10, TimeUnit.SECONDS)
            running = false
            throw OniException.Failed("Prepare the Roll was stopped.")
        }
        running = false
        failure = PrepareFailure(fault, "The files could not be read.")
        throw OniException.Failed("Prepare the Roll failed.")
    }
}

/** A Prepare that ends short of the editor lands on the window step with every choice and the photo shown kept. */
@OptIn(ExperimentalCoroutinesApi::class)
class PrepareEndsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() {
        Engines.core = null
        done()
    }

    /** A model on `core`, its flat-field the second photo, its coroutines run by the returned scheduler. */
    private fun on(core: Core): Pair<RollModel, TestCoroutineScheduler> {
        Engines.core = core
        val m = model(paparazzi.context, step = Step.WINDOW)
        m.flat = 1
        val main = StandardTestDispatcher()
        Dispatchers.setMain(main)
        return m to main.scheduler
    }

    /** The model's coroutines run, the engine's threads let through, until `what` holds. */
    private fun TestCoroutineScheduler.until(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!what() && System.currentTimeMillis() < end) {
            advanceTimeBy(150)
            runCurrent()
            Thread.sleep(5)
        }
        assertTrue("timed out", what())
    }

    /** The roll held open is prepared again from Home with nothing opened again, and read ahead while its film is chosen. */
    @Test
    fun theRollHeldIsPreparedAgainAtOnceAndReadAhead() = alone {
        val core = FakeCore(listOf(0))
        val (m, clock) = on(core)
        var read = 0
        m.reader = { read++; throw OniException.Failed("not there") }
        m.step = Step.HOME
        m.openRoll(m.folder!!, From.CARD, prepare = true)
        clock.until { m.step == Step.FILM && core.ahead != null }
        assertEquals(0, read)
        assertEquals(Film.COLOUR, core.ahead)
        assertEquals("a colour roll has no window to read a photo for", 0, core.pictures)
        assertEquals(From.CARD, m.filmFrom)
        m.leaveFilm()
        assertEquals(Step.HOME, m.step)
        // Twin: another roll is read from its folder.
        val other = m.openRoll(rollFolders()[1], From.CARD, prepare = true)
        clock.until { other.isCompleted }
        assertEquals(1, read)
    }

    /** The engine is told the frame's format as it is chosen, and the former one again on the way back to the photo. */
    @Test
    fun theFormatChosenReachesTheEngineAndABackGivesTheFormerOneBack() = alone {
        val core = FakeCore(listOf(0))
        val (m, clock) = on(core)
        m.startPrepare()
        clock.until { core.ahead != null }
        assertEquals(emptyList<FilmFormat?>(), core.formats.toList())
        m.chooseFormat(FilmFormat.HALF)
        clock.until { core.formats.isNotEmpty() }
        assertEquals(listOf<FilmFormat?>(FilmFormat.HALF), core.formats.toList())
        m.chooseFormat(FilmFormat.HALF)
        m.leaveFilm()
        clock.until { core.formats.size > 1 }
        assertEquals(listOf(FilmFormat.HALF, null), core.formats.toList())
        assertNull(m.prep.choice.format)
    }

    /** A roll small enough to stand whole in its pocket is read ahead as any other. */
    @Test
    fun aRollWholeInItsPocketIsReadAhead() = alone {
        val core = FakeCore(listOf(0))
        val (m, clock) = on(core)
        m.flat = null
        m.roll = m.roll!!.let { it.copy(photos = it.photos.take(2), prepared = it.prepared.take(2)) }
        assertEquals(2, m.pile().size)
        m.startPrepare()
        clock.until { core.ahead != null }
        assertEquals(Film.COLOUR, core.ahead)
    }

    @Test
    fun aFailureLandsOnTheWindowOnThePhotoShownAndNamesNone() = alone {
        val (m, clock) = on(FakeCore(listOf(0, 2, 3)))
        val window = Window(0.1, 0.12, 0.7, 0.66)
        m.adjust(window)
        m.shown = 2
        m.prepare()
        clock.until { m.prepEnd != null }
        assertEquals(Step.WINDOW, m.step)
        assertEquals(PrepEnd.FAILED, m.prepEnd)
        assertEquals(PrepareFault.UNMEASURED, m.prepFault)
        assertEquals(2, m.shown)
        assertEquals(Film.COLOUR, m.film)
        assertEquals("kodak-portra400", m.stock)
        assertEquals(window, m.window)
        assertEquals(1, m.flat)
        assertNull(m.trouble)
        assertEquals(NoticeKind.PREP_FAILED, m.notice?.kind)
        assertTrue(m.retrying)
        assertEquals("The files could not be read.", m.prepWhy)
    }

    @Test
    fun aRollNotWrittenIsToldAsSuch() = alone {
        val (m, clock) = on(FakeCore(listOf(0, 2, 3), fault = PrepareFault.UNWRITTEN))
        m.prepare()
        clock.until { m.prepEnd != null }
        assertEquals(PrepareFault.UNWRITTEN, m.prepFault)
        assertNull(m.trouble)
    }

    @Test
    fun aStopLandsOnTheWindowOnThePhotoShown() = alone {
        val latch = CountDownLatch(1)
        val (m, clock) = on(FakeCore(listOf(0, 2), latch))
        m.shown = 7
        m.prepare()
        clock.until { m.step == Step.PREPARING && m.measured.size == 2 }
        m.stop()
        clock.until { m.prepEnd != null }
        assertEquals(Step.WINDOW, m.step)
        assertEquals(PrepEnd.STOPPED, m.prepEnd)
        assertNull(m.prepFault)
        assertEquals(7, m.shown)
        assertNull(m.trouble)
        assertFalse(m.retrying)
    }

    @Test
    fun touchingTheWindowForgetsTheFailure() = alone {
        val (m, clock) = on(FakeCore(listOf(0, 2, 3)))
        m.prepare()
        clock.until { m.prepEnd != null }
        assertTrue(m.retrying)
        m.adjust(Window(0.2, 0.2, 0.5, 0.5))
        assertNull(m.prepEnd)
        assertNull(m.notice)
        assertFalse(m.retrying)
    }

    @Test
    fun aFrameSteppedSendsTheNoticeAndKeepsTheRetry() = alone {
        val (m, clock) = on(FakeCore(listOf(0, 2, 3)))
        m.shown = 0
        m.prepare()
        clock.until { m.prepEnd != null }
        m.showFrame(1)
        assertNull(m.notice)
        assertEquals(2, m.shown)
        assertTrue(m.retrying)
    }

    /** Asked while an export runs, the measure is refused and leaves nothing behind: the next Prepare is a whole one. */
    @Test
    fun aMeasureRefusedForAnExportIsForgotten() = alone {
        val (m, clock) = on(FakeCore(listOf(0, 2, 3)))
        m.step = Step.EDITOR
        m.photo = m.photo!!.copy(whites = Whites.CAMPS, linked = null)
        exportShot(exportJob(m))
        try {
            m.improveAccuracy()
            clock.until { m.notice?.kind == NoticeKind.PREPARE_WAITS }
        } finally {
            exportShot(null)
        }
        assertEquals(Step.EDITOR, m.step)
        assertFalse(m.measuringRoll)
    }

    /** A roll read together is, there and then, on the conversion it stands on: its photo stays, no step opens. */
    @Test
    fun theChainOfARollNeverReadTogetherReadsIt() = alone {
        val core = FakeCore(listOf(0, 2, 3))
        val (m, clock) = on(core)
        m.step = Step.EDITOR
        m.photo = m.photo!!.copy(whites = Whites.CAMPS, linked = null)
        assertEquals(Tie.OFFERED, m.tie)
        m.retie()
        assertTrue(m.measuringRoll)
        clock.until { !m.measuringRoll }
        assertEquals("CAMPS", core.asked)
        assertEquals(Step.EDITOR, m.step)
        // Twin: a roll prepared anew is laid on the film chosen.
        m.chooseStock("kodak-portra400")
        m.prepare()
        clock.until { core.asked == "prepare" }
        assertEquals("prepare", core.asked)
    }

    /** The chain parts a linked photo from its roll, then ties it again; another conversion reads no roll. */
    @Test
    fun theChainPartsAPhotoFromItsRollAndTiesItAgain() = alone {
        val core = FakeCore(listOf(0, 2, 3))
        val (m, clock) = on(core)
        m.step = Step.EDITOR
        m.photo = m.photo!!.copy(whites = Whites.CAMPS, linked = true)
        core.open = m.photo!!
        assertEquals(Tie.LINKED, m.tie)
        m.retie()
        clock.until { m.tie == Tie.ALONE }
        m.retie()
        clock.until { m.tie == Tie.LINKED }
        // Twin: a conversion chosen leaves the chain as it stands.
        m.convert(Whites.JURY)
        clock.until { m.photo?.whites == Whites.JURY }
        assertEquals(Tie.LINKED, m.tie)
        assertNull(core.asked)
    }

    /** The open photo is drawn on every conversion it offers, its own first, and again only once an edit changed what they show. */
    @Test
    fun eachConversionIsDrawnTheOneInHandFirst() = alone {
        val core = FakeCore(listOf(0, 2, 3))
        val (m, clock) = on(core)
        m.step = Step.EDITOR
        m.waiting = null
        val offered = listOf(Whites.CAMPS, Whites.REGARDS, Whites.JURY)
        m.photo = m.photo!!.copy(whites = Whites.JURY, conversions = offered, linked = true)
        core.open = m.photo!!
        m.viewModelScope.launch { m.pictureConversions() }
        clock.until { offered.all { m.picturedOn(it) != null } }
        assertEquals(listOf(Whites.JURY, Whites.CAMPS, Whites.REGARDS), core.drawn.toList())
        // A conversion chosen leaves every picture as it is.
        val before = m.repictured
        m.convert(Whites.CAMPS)
        clock.until { m.photo?.whites == Whites.CAMPS }
        assertEquals(before, m.repictured)
        // Twin: the photo parted from its roll reads otherwise on each.
        m.retie()
        clock.until { m.tie == Tie.ALONE }
        assertTrue(m.repictured > before)
    }
}
