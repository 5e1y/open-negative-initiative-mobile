package fr.courtillon.onimobile.shots

import android.app.Application
import androidx.compose.runtime.snapshots.Snapshot
import fr.courtillon.onimobile.roll.Step
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A roll taken off the home screen: undone it stands where it stood, kept it is forgotten with all the phone held of it. */
class RemoveTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context, step = Step.HOME) }
    private val prefs get() = m.getApplication<Application>().getSharedPreferences("roll", 0)

    @After
    fun after() = done()

    /** `body` in a snapshot of its own, dropped once it ends: the model's states then post no news to a session that draws no frame. */
    private fun alone(body: () -> Unit) {
        val own = Snapshot.takeMutableSnapshot()
        try {
            own.enter(body)
        } finally {
            own.dispose()
        }
    }

    @Test
    fun undoneTheRollStandsWhereItStood() = alone {
        val rolls = m.rolls
        m.remove(rolls[1])
        assertEquals(rolls[1], m.removed)
        // Still listed until the removal is kept, so its place is its own.
        assertEquals(rolls, m.rolls)
        m.undoRemove()
        assertNull(m.removed)
        assertEquals(rolls, m.rolls)
        assertEquals(1, m.rolls.indexOf(rolls[1]))
        assertNotNull(m.meta(rolls[1]))
    }

    @Test
    fun keptTheRollIsForgotten() = alone {
        val (first, next) = m.rolls[0] to m.rolls[1]
        prefs.edit().putString("folder", first).putInt("photo:$first", 3).putString("names:$first", "a\nb").apply()
        m.remove(first)
        m.keepRemoval()
        assertNull(m.removed)
        assertFalse(first in m.rolls)
        assertEquals(m.rolls.joinToString("\n"), prefs.getString("rolls", null))
        // The roll forgotten was the one open and the one a cold start goes back to: neither any more.
        assertNull(m.folder)
        assertNull(m.roll)
        assertNull(m.photo)
        assertFalse(prefs.contains("folder"))
        for (key in listOf("meta:$first", "photo:$first", "names:$first")) assertFalse(key, prefs.contains(key))
        // Twin: the roll beside it keeps what was kept of it.
        assertTrue(next in m.rolls)
        assertNotNull(m.meta(next))
    }

    @Test
    fun aSecondRemovalKeepsTheFirst() = alone {
        val (first, next) = m.rolls[0] to m.rolls[1]
        m.remove(first)
        m.remove(next)
        assertEquals(next, m.removed)
        assertFalse(first in m.rolls)
        assertNull(m.meta(first))
        // The second is still listed, and still undone.
        assertTrue(next in m.rolls)
        m.undoRemove()
        assertTrue(next in m.rolls)
    }

    @Test
    fun aRollNotListedIsNotTakenOff() = alone {
        m.remove("/nowhere")
        assertNull(m.removed)
    }
}
