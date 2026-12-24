package fr.courtillon.onimobile.roll

import android.app.Application
import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.exportJob
import fr.courtillon.onimobile.shots.exportShot
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.placeholder
import fr.courtillon.onimobile.shots.roll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Measured
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.PrepareFailure
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Stage
import uniffi.oni_mobile_ffi.Stock
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Window
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** An engine that notes what Prepare asks of it, its read of a flat-field held at `flat`, its Prepares refused where `refuses`. */
private class PathCore(private val flat: CountDownLatch = CountDownLatch(0), var refuses: Boolean = false, private val search: CountDownLatch? = null) : Core(NoHandle) {
    @Volatile private var searching = false
    /** What was asked, in turn. */
    val asked = CopyOnWriteArrayList<String>()

    override fun watch(watcher: Watcher) {}
    override fun flush(): String? = null
    override fun displayed(): uniffi.oni_mobile_ffi.Displayed? = null
    override fun progress() = Progress(0u, 24u, searching, false, Stage.RENDERING, null)
    override fun measured(since: UInt): List<Measured> = emptyList()
    override fun preparePicture(index: UInt, film: Film, side: UInt) = Picture(2u, 2u, ByteArray(16)).also { asked += "frame" }
    override fun photoPreview(index: UInt, side: UInt): Picture? = null
    override fun prepareAhead(film: Film) {}
    override fun prepareFailure(): PrepareFailure? = null
    override fun foundWindow(): Window? = null
    override fun stocks(film: Film): List<Brand> = listOf(Brand("Kodak", listOf(Stock("kodak-portra400", "Portra 400"))))
    override fun defaultStock(film: Film): String = "kodak-portra400"
    override fun setFlat(path: String?) {
        asked += "flat"
        flat.await(10, TimeUnit.SECONDS)
        asked += "flat read"
    }

    override fun stop() { asked += "stop"; search?.countDown() }
    override fun prepareGeneric(stock: String): UInt {
        if (search == null) return prepared()
        searching = true
        search.await(10, TimeUnit.SECONDS)
        searching = false
        throw OniException.Failed("stopped")
    }
    override fun prepare(film: Film, stock: String, window: Window): UInt = prepared()
    private fun prepared(): UInt {
        asked += "prepare"
        if (refuses) throw OniException.Failed("disk full")
        return 24u
    }

    override fun openRoll(folder: String): Roll = roll()
    override fun frames(): List<FrameMark> = emptyList()
    override fun askPhoto(index: UInt) {}
    override fun heal(): String? = null
    override fun readTogether(with: List<UInt>): Photo = throw OniException.Failed("asked").also { asked += "together" }
    override fun compare(t: Double) {}
    override fun openPhoto(index: UInt): Photo {
        asked += "open $index"
        throw OniException.Failed("not read here")
    }
}

/** Prepare left, refused or prepared again: what the hand gave up never runs, and what it goes back to answers. */
@OptIn(ExperimentalCoroutinesApi::class)
class PreparePathsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() {
        Engines.core = null
        done()
    }

    private fun on(core: Core): Pair<RollModel, TestCoroutineScheduler> {
        Engines.core = core
        val m = model(paparazzi.context, step = Step.EDITOR)
        val main = StandardTestDispatcher()
        Dispatchers.setMain(main)
        return m to main.scheduler
    }

    private fun TestCoroutineScheduler.until(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!what() && System.currentTimeMillis() < end) {
            advanceTimeBy(150)
            runCurrent()
            Thread.sleep(5)
        }
        assertTrue("timed out", what())
    }

    /** The queues run on a while, for what must not come. */
    private fun TestCoroutineScheduler.settle() = repeat(40) {
        advanceTimeBy(150)
        runCurrent()
        Thread.sleep(5)
    }

    private fun prepareLeft(film: Film, back: Boolean): Pair<RollModel, PathCore> {
        val gate = CountDownLatch(1)
        val core = PathCore(gate)
        val (m, clock) = on(core)
        m.startPrepare()
        clock.until { m.step == Step.FILM }
        if (film != Film.COLOUR) m.chooseStock("kodak-portra400", film)
        m.filmNext()
        clock.until { "flat" in core.asked }
        if (back) m.leaveFilm()
        gate.countDown()
        clock.until { "flat read" in core.asked }
        // Stayed on, what the key asked comes; left, a while shows it does not.
        if (back) clock.settle() else clock.until { m.step == Step.WINDOW || "prepare" in core.asked }
        return m to core
    }

    @Test
    fun aPrepareLeftWhileItsFlatIsReadNeverRuns() = alone {
        val (m, core) = prepareLeft(Film.COLOUR, back = true)
        assertEquals(Step.EDITOR, m.step)
        assertTrue("prepare" !in core.asked)
        // Twin: waited for, it runs.
        assertTrue("prepare" in prepareLeft(Film.COLOUR, back = false).second.asked)
    }

    @Test
    fun aWindowLeftWhileItsFlatIsReadNeverOpens() = alone {
        assertEquals(Step.EDITOR, prepareLeft(Film.MONOCHROME, back = true).first.step)
        assertEquals(Step.WINDOW, prepareLeft(Film.MONOCHROME, back = false).first.step)
    }

    @Test
    fun aPrepareRefusedOpensThePhotoItGoesBackTo() = alone {
        for (film in listOf(Film.COLOUR, Film.MONOCHROME)) {
            val core = PathCore(refuses = true)
            val (m, clock) = on(core)
            m.startPrepare()
            clock.until { m.step == Step.FILM }
            if (film != Film.COLOUR) m.chooseStock("kodak-portra400", film)
            m.filmNext()
            if (film != Film.COLOUR) {
                clock.until { m.step == Step.WINDOW }
                m.prepare()
                clock.until { m.prepEnd != null }
                m.backToFilm()
            } else clock.until { m.notice?.kind == NoticeKind.PREP_FAILED }
            val open = m.photo!!.index
            m.leaveFilm()
            assertEquals(Step.EDITOR, m.step)
            clock.until { "open $open" in core.asked }
        }
    }

    /** A colour roll's black is looked for as its Prepare runs: no roll opens under it, and Stop goes back to its film. */
    @Test
    fun aColourPrepareHoldsTheEngineAndStops() = alone {
        val core = PathCore(search = CountDownLatch(1))
        val (m, clock) = on(core)
        m.startPrepare()
        clock.until { m.step == Step.FILM }
        m.filmNext()
        clock.until { m.prepRunning }
        m.leavePrepare()
        m.openRoll("another")
        assertEquals(NoticeKind.PREPARE_WAITS, m.notice?.kind)
        m.openRoll(m.folder!!)
        assertEquals(Step.PREPARING, m.step)
        m.stop()
        clock.until { !m.prepRunning && m.step == Step.FILM }
        assertTrue("stop" in core.asked)
        assertEquals(NoticeKind.PREP_STOPPED, m.notice?.kind)
    }

    @Test
    fun aPhotoLeftForItsFilmAloneIsNotOpenedAgain() = alone {
        val core = PathCore()
        val (m, clock) = on(core)
        m.startPrepare()
        clock.until { m.step == Step.FILM }
        m.leaveFilm()
        clock.settle()
        assertTrue(core.asked.none { it.startsWith("open") })
    }

    @Test
    fun aPrepareWaitsForTheExportUnderWay() = alone {
        for (step in listOf(Step.FILM, Step.WINDOW)) {
            val core = PathCore()
            val (m, clock) = on(core)
            m.startPrepare()
            clock.until { m.step == Step.FILM }
            m.step = step
            exportShot(exportJob(m))
            try {
                if (step == Step.FILM) m.filmNext() else m.prepare()
                clock.settle()
                assertEquals(step, m.step)
                assertEquals(NoticeKind.PREPARE_WAITS, m.notice?.kind)
                assertTrue("prepare" !in core.asked)
                assertNull(m.prepEnd)
            } finally {
                exportShot(null)
            }
        }
    }

    @Test
    fun aRollPreparedAgainShowsItsFrameThroughTheFlatGivenAgain() = alone {
        val core = PathCore()
        val (m, clock) = on(core)
        repeat(2) {
            m.startPrepare()
            clock.until { m.step == Step.FILM && m.photo == null || m.step == Step.FILM && !m.busy }
            m.chooseStock("kodak-portra400", Film.MONOCHROME)
            m.filmNext()
            clock.until { m.step == Step.WINDOW }
            // The engine read again as a roll holds no flat-field: the frame is read behind the one just given.
            clock.until { core.asked.lastIndexOf("frame") > core.asked.lastIndexOf("flat read") }
            m.prepare()
            clock.until { m.finale != null }
            m.finale = null
        }
    }

    @Test
    fun aWindowKeptOnItsRollIsSaidItsOwn() = alone {
        val (m, clock) = on(PathCore())
        m.kept().edit().putString("prep:${m.folder}", "MONOCHROME;kodak-portra400;-1;0.1,0.1,0.8,0.8,edge;FILM").apply()
        // The roll before was measured in the window of the one before it.
        m.windowSource = WindowSource.PREVIOUS
        m.startPrepare()
        clock.until { m.step == Step.FILM }
        m.filmNext()
        clock.until { m.step == Step.WINDOW }
        assertEquals(Window(0.1, 0.1, 0.8, 0.8), m.window)
        assertEquals(WindowSource.ROLL, m.windowSource)
    }

    @Test
    fun aPrepareEndedBehindHomeIsNoLongerWhatTheAppDoes() = alone {
        val (m, _) = on(PathCore())
        fun told() = classify(LOW_MEMORY, CACHED, m.kept().getString("session", null), false)
        m.prepRunning = true
        m.step = Step.HOME
        assertEquals(Ended.Prepare(m.folder!!, false), told())
        m.prepRunning = false
        assertNull(told())
        // On its own screen, ready and waiting for the hand, it is over too.
        m.step = Step.PREPARING
        assertEquals(Ended.Prepare(m.folder!!, false), told())
        m.finale = Finale(0, 24, 24, 60, false)
        assertNull(told())
    }

    @Test
    fun anExportOfAnyRollIsWorkTheAppMayNotEndUnder() = alone {
        val (m, _) = on(PathCore())
        assertFalse(m.working)
        exportShot(exportJob(m))
        m.folder = m.rolls[1]
        assertFalse(m.exporting)
        assertTrue(m.working)
        exportShot(null)
        m.prepRunning = true
        assertTrue(m.working)
    }

    @Test
    fun aFolderHealedTellsItsNextRefusal() = alone {
        val (m, clock) = on(PathCore())
        m.kept().edit().putBoolean("readOnly:${m.folder}", true).apply()
        m.readOnly = "read-only"
        m.heal()
        clock.until { m.readOnly == null }
        assertFalse(m.kept().contains("readOnly:${m.folder}"))
    }

    @Test
    fun nothingPickedIsReadWithNothing() = alone {
        val core = PathCore()
        val (m, clock) = on(core)
        m.gathering = true
        m.readTogether()
        clock.settle()
        assertTrue("together" !in core.asked)
        assertTrue(m.gathering)
    }

    @Test
    fun theNegativesGoWithThePreparesScreen() = alone {
        val (m, _) = on(PathCore())
        fun lay() {
            m.negatives[0] = placeholder(3, 2)
            m.measured.add(Shown(0, null, true))
        }
        lay()
        m.prepRunning = true
        m.step = Step.HOME
        m.preparingGone()
        assertEquals("running behind Home, they are to be seen again", 1, m.negatives.size)
        m.prepRunning = false
        m.step = Step.EDITOR
        m.preparingGone()
        assertTrue(m.negatives.isEmpty() && m.measured.isEmpty())
    }

    private fun RollModel.kept() = getApplication<Application>().getSharedPreferences("roll", 0)

    private companion object {
        /** `ApplicationExitInfo`'s low memory, and the importance of an app cached. */
        const val LOW_MEMORY = 3
        const val CACHED = 400
    }
}
