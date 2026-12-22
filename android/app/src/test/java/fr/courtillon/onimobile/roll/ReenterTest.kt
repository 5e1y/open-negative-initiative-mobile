package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.scratch
import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.rollFolders
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Going back into the roll still open changes the step alone: nothing is read, cleared or waited for again. */
class ReenterTest {
    // Layoutlib's context, which the model's resources and preferences are read through.
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context, step = Step.HOME) }

    @After
    fun after() = done()

    @Test
    fun reenterSetsOnlyTheStep() = alone {
        val (tiles, waiting, generation) = Triple(m.tiles.toMap(), m.waiting, m.generation)
        val (roll, photo, picture, blocks) = listOf(m.roll, m.photo, m.picture, m.blocks)
        m.reenter()
        assertEquals(Step.EDITOR, m.step)
        assertEquals(tiles, m.tiles.toMap())
        assertEquals(waiting, m.waiting)
        assertEquals(generation, m.generation)
        assertSame(roll, m.roll)
        assertSame(photo, m.photo)
        assertSame(picture, m.picture)
        assertSame(blocks, m.blocks)
        assertFalse(m.busy)
    }

    @Test
    fun holdsTheOpenRoll() = alone { assertTrue(m.holds(m.folder!!)) }

    @Test
    fun holdsNoOtherRoll() = alone { assertFalse(m.holds(rollFolders()[1])) }

    @Test
    fun holdsNoRollNotRead() = alone {
        m.roll = null
        assertFalse(m.holds(m.folder!!))
    }

    @Test
    fun holdsNoFolderGone() = alone {
        val gone = File(scratch, "rolls/gone").absolutePath
        m.folder = gone
        assertFalse(m.holds(gone))
    }

    /** A roll restored from its snapshot, the engine not yet behind it, is never gone back into: Back abandons it. */
    @Test
    fun aRestoredRollIsNotHeld() = alone {
        m.live = false
        m.step = Step.HOME
        assertFalse(m.holds(m.folder!!))
        m.reenter()
        assertEquals(Step.HOME, m.step)
    }
}
