package fr.courtillon.onimobile.shots

import androidx.compose.runtime.snapshots.Snapshot
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.NoticeKind
import fr.courtillon.onimobile.roll.Whisper
import fr.courtillon.onimobile.ui.Hand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Control

/** What the photo's lessons count as learnt: the real hand driven move by move over a model whose prefs are in memory. */
class LessonsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context, learnt = 0) }
    private val hand by lazy { Hand(m, recording()).apply { width = WIDTH } }
    private val row get() = DS.DialStyle.step.value * hand.density

    @After
    fun after() = done()

    /** `body` in a snapshot of its own, dropped once it ends, so its writes never stall a later shot's effects. */
    private fun alone(body: () -> Unit) {
        val own = Snapshot.takeMutableSnapshot()
        try {
            own.enter(body)
        } finally {
            own.dispose()
        }
    }

    /** A sideways drag on `id` by `share` of the slider's track, at a speed that takes the finger's travel whole. */
    private fun slide(id: String, share: Float) {
        m.pick(id)
        hand.grab()
        val dx = share * WIDTH * DS.DialStyle.reach
        hand.turn(dx, 1, dx)
        hand.lift()
    }

    @Test
    fun aWalkRestingOnItsStartRowSetsNothing() = alone {
        hand.list()
        hand.walk(-row * 0.3f)
        hand.chosen(0f)
        assertFalse(m.walked)
        assertFalse(m.turned)
    }

    @Test
    fun aWalkToAnotherRowSetsWalkedAlone() = alone {
        hand.list()
        hand.walk(-row * 2)
        hand.chosen(0f)
        assertTrue(m.walked)
        assertFalse(m.turned)
    }

    @Test
    fun aSliderMovedHalfAPercentSetsNothing() = alone {
        slide("temperature", 0.005f)
        assertFalse(m.turned)
        // Twin: the same slide, a percent of the track, is a turn.
        slide("temperature", DS.LessonStyle.turnShare)
        assertTrue(m.turned)
        assertFalse(m.walked)
    }

    @Test
    fun aChoicesDetentSetsTurned() = alone {
        m.pick("profile")
        hand.grab()
        val detent = DS.DialStyle.detent.value * hand.density
        hand.turn(detent, 16, detent)
        hand.lift()
        assertTrue(m.turned)
    }

    @Test
    fun anIdleDialNeverDoes() = alone {
        val first = m.blocks.first()
        val slider = first.controls.filterIsInstance<Control.Slider>().first { it.keys.isEmpty() }
        m.blocks = listOf(first.copy(controls = first.controls.map { if (it === slider) slider.copy(idle = true) else it })) + m.blocks.drop(1)
        slide(slider.id, 0.2f)
        assertFalse(m.turned)
        assertEquals(0, m.editsOn)
    }

    /** Three edits on one frame of a photo never held whisper Before, once a run. */
    @Test
    fun theThirdEditWhispersBeforeOnce() = alone {
        slide("temperature", 0.02f)
        slide("tint", 0.02f)
        assertNull(m.notice)
        slide("saturation", 0.02f)
        val said = m.notice!!
        assertEquals(NoticeKind.WHISPER_BEFORE, said.kind)
        m.noticeGone(said)
        m.whisper(Whisper.FULL)
        assertNull(m.notice)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun theOldTaughtMigratesToWalkedAlone() = alone {
        Dispatchers.setMain(StandardTestDispatcher())
        val app = FakeApp(paparazzi.context)
        val prefs = app.getSharedPreferences("roll", 0)
        prefs.edit().putBoolean("taught", true).apply()
        val m = RollModel(app)
        assertTrue(m.walked)
        assertFalse(m.turned)
        assertFalse(prefs.contains("taught"))
        // Twin: a run that never learnt the old hint starts with neither.
        val fresh = RollModel(FakeApp(paparazzi.context))
        assertFalse(fresh.walked)
    }

    private companion object {
        const val WIDTH = 1000f
    }
}
