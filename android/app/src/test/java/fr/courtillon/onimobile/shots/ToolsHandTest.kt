package fr.courtillon.onimobile.shots

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.Engines
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Rolled
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Whites
import uniffi.oni_mobile_ffi.Window
import java.util.concurrent.CountDownLatch

/** The tools under a real finger, on the editor's own screen. */
abstract class ToolsHand(device: DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi("fr", device)

    protected val m: RollModel by lazy { model(paparazzi.context).apply { displayed = DustGestureTest.LAID; waiting = null } }

    @After
    fun after() {
        Engines.core = null
        done()
    }

    internal fun touched(ms: Long = 4000, tool: Effect? = null, touches: suspend Finger.() -> Unit) {
        // What the hand finds wrong is thrown among the screen's own coroutines: kept, it fails the test.
        var ended: Result<Unit>? = null
        paparazzi.fingered(m, ms, { true }, { ended = runCatching { touches() } }, live = true) { EditorScreen(m, tool = tool, raised = tool != null) }
        checkNotNull(ended) { "the hand did not run to its end" }.getOrThrow()
    }

    /** The black's why, two paragraphs whole over the tools. */
    @Test
    fun theBlacksWhyOpens() = touched(tool = Effect.Base) {
        press("Pourquoi")
        assertNotNull(named("Le film nu"))
    }
}

class ToolsHandSideTest : ToolsHand(phoneOnItsSide("fr"))

class ToolsHandTest : ToolsHand(phone("fr")) {
    /** Every tool's key takes the finger while an effect is open under it, the square alone standing over them. */
    @Test
    fun theToolsKeysAnswerOverAnOpenEffect() {
        m.photo = m.photo!!.copy(window = Window(0.05, 0.07, 0.9, 0.86), whites = Whites.CAMPS)
        m.blocks = blocks(true) + laboratoryBlock(true, null)
        touched(ms = 12_000) {
            press("Exposition")
            press("Cadre de mesure")
            assertTrue("the window shown", m.windowShown)
            press("Cadre de mesure")
            assertTrue("and put down again", !m.windowShown)
            press("Exposition")
            press("Poser le noir")
            assertNotNull("the point stands", m.basePoint)
            // Twin: its own key again leaves the black as it was.
            press("Poser le noir")
            assertNull(m.basePoint)
            assertEquals(0, m.basePicked)
            press("Poser le noir")
            press("Poser le noir ici")
            assertNull("the check lays it and puts its tool away", m.basePoint)
            assertEquals(1, m.basePicked)
            press("Exposition")
            press("Poussières et rayures")
            assertTrue(m.dusting.up)
            press("Terminé")
            press("Exposition")
            press("Labo")
            assertNotNull("its letters", named("A"))
        }
    }

    @Test
    fun aPhotoNeverMeasuredOffersNoEffect() {
        Engines.core = Rolled(m.photo!!)
        touched {
            assertNotNull(named("Exposition"))
            m.open(STRIP_UNMEASURED)
            pause(5)
            assertEquals(STRIP_UNMEASURED, m.unmeasured)
            assertNull(named("Exposition"))
        }
    }

    /** The finger on the slider while the page still slides in: the photo coming is opened first, and is the one it moves. */
    @Test
    fun aSliderTakenAsThePageSettlesIsTheNextPhotos() {
        val core = Rolled(m.photo!!)
        core.at[3] = 0.9f
        core.at[4] = 0.2f
        core.opening = CountDownLatch(1)
        Engines.core = core
        m.blocks = core.panel()
        paparazzi.fingered(m, 3000, { core.opening.countDown(); "end@4" in core.asked }, {
            press("Exposition")
            val track = named("Exposition")!!.center
            drag(Offset(900f, 900f), listOf(Offset(-500f, 0f)), steps = 6, gap = 10)
            drag(track, listOf(Offset(120f, 0f)), steps = 6)
        }, live = true) { EditorScreen(m, tool = null, raised = false) }
        assertEquals("the photo left keeps its own", 0.9f, core.at[3])
        assertTrue("${core.asked}", core.asked.none { it.endsWith("@3") })
    }
}

/** The narrowest phone, its type at twice its size: the bar's keys stand clear of one another, Back whole. */
class NarrowBarTest : ToolsHand(phone("fr").copy(screenWidth = 840, screenHeight = 1493, fontScale = 2f)) {
    @Test
    fun theBarsKeysStandClear() = touched {
        // The capsule's own three keep their targets closer than they are wide.
        val (back, undo, more, export) = listOf("Retour", "Annuler", "Plus d", "Exporter").map { checkNotNull(named(it)) { it } }
        assertTrue("$back, $undo", back.right <= undo.left)
        assertTrue("$more, $export", more.right <= export.left && export.right <= 840f)
    }
}
