package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.RingState
import fr.courtillon.onimobile.roll.ExportJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage

/** The export key's ring: how full it is for a roll and for one photo, and what it tells at each end. */
class RingTest {
    private fun at(done: Int, total: Int, stage: Stage) = Progress(done.toUInt(), total.toUInt(), true, true, stage, done.toUInt())

    private fun job(total: Int, progress: Progress? = null, ended: Exported? = null, failed: String? = null, seen: Boolean = false) = ExportJob(
        "/roll", "roll", (0 until total).map { it.toUInt() }, (0 until total).map { "$it.CR3" }, jpeg = true, whole = total > 1, began = 0L,
        progress = progress, ended = ended, failed = failed, seen = seen,
    )

    private fun wrote(n: Int, stopped: Boolean) =
        Exported("/roll/exports", (0 until n).map { "$it.jpg" }, (0 until n).map { it.toUInt() }, stopped, null, emptyList(), 0.0)

    @Test
    fun aRollFillsByItsPhotosWrittenAndTheOneInFlight() {
        assertEquals(0f, fraction(null, 10), 0f)
        assertEquals(0.4f, fraction(at(4, 10, Stage.WAITING), 10), 1e-6f)
        assertEquals(0.44f, fraction(at(4, 10, Stage.RENDERING), 10), 1e-6f)
        // Twin: the stage moves the ring, so two stages of one photo are two fractions.
        assertEquals(0.48f, fraction(at(4, 10, Stage.ENCODING), 10), 1e-6f)
        assertEquals(1f, fraction(at(10, 10, Stage.WRITING), 10), 0f)
    }

    @Test
    fun onePhotoFillsByItsOwnStages() {
        assertEquals(0.1f, fraction(at(0, 1, Stage.DECODING), 1), 1e-6f)
        assertEquals(0.4f, fraction(at(0, 1, Stage.RENDERING), 1), 1e-6f)
        assertEquals(0.95f, fraction(at(0, 1, Stage.WRITING), 1), 1e-6f)
    }

    @Test
    fun aCountNotYetTheExportsOwnFillsNothing() {
        // Before the engine has begun, its count is the last step's.
        assertEquals(0f, fraction(Progress(23u, 23u, false, false, Stage.WAITING, null), 10), 0f)
    }

    private fun told(fraction: Float, state: RingState, ring: Ring?) {
        assertEquals(state, ring?.state)
        assertEquals(fraction, ring!!.fraction, 1e-6f)
    }

    @Test
    fun theRingTellsTheJobsState() {
        assertNull(ringOf(null))
        told(0.44f, RingState.RUNNING, ringOf(job(10, at(4, 10, Stage.RENDERING))))
        told(1f, RingState.DONE, ringOf(job(10, ended = wrote(10, false))))
        // Halted, it freezes at what was written, by a stop or by a refusal.
        told(0.3f, RingState.HALTED, ringOf(job(10, ended = wrote(3, true))))
        told(0f, RingState.HALTED, ringOf(job(10, failed = "refused")))
        // Once its end was shown, the key lets go of it.
        assertNull(ringOf(job(10, ended = wrote(10, false), seen = true)))
        assertNull(ringOf(job(10, ended = wrote(3, true), seen = true)))
    }

    @Test
    fun eachQuarterIsSaidOnce() {
        assertEquals(listOf(0, 25, 25, 50, 75, 75), listOf(0.1f, 0.25f, 0.49f, 0.5f, 0.75f, 1f).map(::quarter))
    }
}
