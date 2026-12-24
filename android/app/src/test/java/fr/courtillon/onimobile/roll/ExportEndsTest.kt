package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.asked
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.doneRoll
import fr.courtillon.onimobile.shots.exportJob
import fr.courtillon.onimobile.shots.exportedRoll
import fr.courtillon.onimobile.shots.exports
import fr.courtillon.onimobile.shots.failedRoll
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.skippedRoll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.ExportFailure
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage

/** What the model makes of an export's end: whose roll it is, what a refusal offers, a photo passed over. */
class ExportEndsTest {
    // Only for layoutlib's context: nothing is rendered.
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** The model's session writing what it is asked on nothing, each run's photos kept in `runs`. */
    private fun runs(kept: String): List<List<Int>> {
        val runs = mutableListOf<List<Int>>()
        val idle = object : Exporter {
            override fun export(indices: List<UInt>, jpeg: Boolean, to: String?): Exported = error("the process writes")
            override fun sheet(indices: List<UInt>, to: String?): Exported = error("the process writes")
            override fun progress() = Progress(0u, 0u, false, false, Stage.WAITING, null)
            override fun stop() {}
        }
        m.export = ExportSession(
            path = m.folder!!, photos = m.roll!!.photos.size, flat = m.flat, engine = { idle },
            memory = fr.courtillon.onimobile.shots.Kept("export:${m.folder}" to kept),
            scope = CoroutineScope(Dispatchers.Unconfined + Job()), work = Dispatchers.Unconfined, poll = Dispatchers.Unconfined,
            now = { 0L }, runner = { which, _ -> runs += which; null },
        )
        return runs
    }

    @Test
    fun theExportOfARollLeftEndsOnNoOther() = alone {
        val job = exportJob(m, ended = exportedRoll())
        val a = m.folder
        m.folder = m.rolls[1]
        runBlocking { m.landed(job) }
        assertNull(m.ending)
        assertNull(m.reward)
        // Twin: ended while its own roll is open, it is told there.
        m.folder = a
        runBlocking { m.landed(job) }
        assertNotNull(m.ending)
        assertNotNull(m.reward)
    }

    @Test
    fun aRefusalOfARollLeftIsSaidButResumesNothingOfTheOpenOne() = alone {
        val runs = runs("roll;jpeg")
        val e = exportedRoll().copy(files = listOf("a.jpg"), photos = listOf(0u), failure = ExportFailure(1u, true, "no space left"))
        val a = m.folder
        m.refused(e, a, asked, 0, asked.size)
        val here = m.trouble!!.recover!!
        // Its own roll left since, the card still up: its key writes none of the open roll's photos.
        m.folder = m.rolls[1]
        here()
        assertEquals(emptyList<List<Int>>(), runs)
        // The export screen open on another roll says nothing of it: the card does.
        m.closeTrouble()
        m.exportShown = true
        m.refused(e.copy(failure = ExportFailure(1u, true, "gone")), a, asked, 0, asked.size)
        assertNotNull(m.trouble)
        assertNull(m.trouble!!.recover)
        // Twin: back on its roll, the key resumes with what is left.
        m.folder = a
        here()
        assertEquals(listOf(asked - 0), runs)
    }

    @Test
    fun theLastPhotoPassedOverEndsTheExport() = alone {
        val runs = runs("roll;jpeg")
        val last = asked.last()
        val twice = failedRoll(asked.size - 1).let { it.copy(tries = mapOf(last to 2)) }
        assertEquals(last, twice.failedAt)
        m.ending = twice
        m.marks = asked.map { uniffi.oni_mobile_ffi.FrameMark(false, uniffi.oni_mobile_ffi.Mark.CURRENT, true, 1uL) }
        m.skip()
        assertEquals(How.DONE, m.ending!!.how)
        assertEquals(setOf(last), m.ending!!.skipped)
        assertFalse(m.ending!!.whole)
        assertEquals(emptyList<List<Int>>(), runs)
        // Twin: photos left to write are written, the end not told yet.
        m.ending = failedRoll(3).copy(tries = mapOf(3 to 2))
        m.skip()
        assertEquals(1, runs.size)
        assertEquals(How.FAILED, m.ending!!.how)
        // Nothing written at all: no end to tell, the choices.
        m.ending = failedRoll(0).copy(asked = listOf(0), tries = mapOf(0 to 2))
        m.skip()
        assertNull(m.ending)
        assertTrue(m.export.again)
    }

    @Test
    fun aPhotoOnceMissingFromTheSheetIsPrintedWithAllTheOthers() = alone {
        val runs = runs("sheet;jpeg")
        val sheet = skippedRoll().copy(sheet = true)
        m.ending = sheet
        m.retrySkipped(12)
        // The sheet is one file, written over: the photo alone would leave the others off it.
        assertEquals(listOf(asked), runs)
        // Twin: a file of its own is written alone.
        val own = runs("roll;jpeg")
        m.ending = skippedRoll()
        m.retrySkipped(12)
        assertEquals(listOf(listOf(12)), own)
    }

    @Test
    fun anExportIsARollsWhileItsPhotosStandWhereTheyWere() {
        val job = exportJob(m)
        val photos = m.roll!!.photos
        assertTrue(job.isOf(m.folder, photos))
        assertFalse(job.isOf(m.rolls[1], photos))
        // A photo added ahead of the others moves every index.
        assertFalse(job.isOf(m.folder, listOf("new.CR3") + photos))
    }

    @Test
    fun noExportBeginsWhileTheRollIsMeasured() = alone {
        m.ending = doneRoll()
        m.measureRoll(uniffi.oni_mobile_ffi.Whites.entries.first())
        assertTrue(m.measuringRoll)
        assertNull(runBlocking { m.runOnProcess(asked, true) })
        // The two would share the engine's one count and its one stop: it is said, and what stood on screen stays.
        assertEquals(paparazzi.context.getString(fr.courtillon.onimobile.R.string.export_measuring), m.notice?.words)
        assertNotNull(m.ending)
    }
}
