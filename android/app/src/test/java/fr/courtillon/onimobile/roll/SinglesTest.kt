package fr.courtillon.onimobile.roll

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import fr.courtillon.onimobile.shots.Memory
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.placeholder
import fr.courtillon.onimobile.ui.photoColumns
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.nio.file.Files

/** Which space Home opens on, the grid's order and columns, and a single photo's tile from its file to the engine's. */
@OptIn(ExperimentalCoroutinesApi::class)
class SinglesTest {
    // Only for layoutlib's bitmaps: nothing is rendered.
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val prefs = Memory()
    private val folder = Files.createTempDirectory("singles").toFile().apply { deleteOnExit() }
    private val asked = mutableListOf<String>()
    private var free = true
    private var drawn: (String) -> ImageBitmap? = { placeholder(54, 36) }

    private fun TestScope.singles() = Singles(prefs, folder, StandardTestDispatcher(testScheduler), { free }, { asked += it; drawn(it) }, { _, _, _ -> })

    /** The state written now seen by the workers, which then run until they wait. */
    private fun TestScope.settle() {
        Snapshot.sendApplyNotifications()
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun homeOpensOnTheSpaceLeftUnlessItIsEmptyAndTheOtherIsNot() {
        assertEquals(Space.ROLLS, spaceAt(null, 3, 40))
        assertEquals(Space.PHOTOS, spaceAt(null, 0, 1))
        assertEquals(Space.ROLLS, spaceAt(null, 0, 0))
        assertEquals(Space.PHOTOS, spaceAt(Space.PHOTOS, 3, 40))
        assertEquals(Space.ROLLS, spaceAt(Space.PHOTOS, 3, 0))
        assertEquals(Space.PHOTOS, spaceAt(Space.PHOTOS, 0, 0))
        // Twin: the space left holding something is kept, however full the other.
        assertEquals(Space.ROLLS, spaceAt(Space.ROLLS, 1, 40))
    }

    @Test
    fun thePhotosAddedLeadAndAreNeverTwice() {
        assertEquals(listOf("c", "a", "b"), joined(listOf("c"), listOf("a", "b")))
        assertEquals(listOf("b", "a"), joined(listOf("b"), listOf("a", "b")))
        assertEquals(listOf("d", "c", "a"), joined(listOf("d", "c", "d"), listOf("a")))
    }

    @Test
    fun aFewPhotosAreLaidLarger() {
        // Upright: three across, two larger ones; on its side six, and four.
        assertEquals(listOf(1, 1, 2, 2, 2, 3, 3), listOf(0, 1, 2, 3, 4, 5, 40).map { photoColumns(it, 3, 2) })
        assertEquals(listOf(1, 3, 4, 4, 6, 6), listOf(1, 3, 4, 8, 9, 40).map { photoColumns(it, 6, 4) })
    }

    @Test
    fun theTilesInSightComeFirstFromTheTop() {
        assertEquals(listOf(4, 5, 6, 7, 8, 3, 2), readingOrder(20, 4..6, 2))
        assertEquals(listOf(0, 1, 2), readingOrder(3, 0 until 24, 12))
        assertEquals(emptyList<Int>(), readingOrder(0, 0 until 24, 12))
    }

    @Test
    fun aPhotoWithNothingToShowIsDrawnBeforeThoseThereAlready() = runTest {
        val s = singles()
        s.list(listOf("a", "b", "c"))
        s.tiles["a"] = placeholder(54, 36)
        s.tiles["b"] = placeholder(54, 36)
        s.start(this)
        settle()
        assertEquals(listOf("c", "a", "b"), asked)
        coroutineContext.cancelChildren()
    }

    @Test
    fun aPhotoTakenOutIsKeptUntilItsUndoIsGone() = runTest {
        val s = singles()
        s.list(listOf("a", "b", "c", "b"))
        assertEquals(listOf("a", "b", "c"), s.paths)
        s.takeOut(setOf("c", "a"))
        assertEquals(listOf("b"), s.shown)
        s.undo()
        assertEquals(listOf("a", "b", "c"), s.shown)
        assertEquals(emptyList<String>(), s.settle())
        s.takeOut(setOf("a"))
        assertEquals(listOf("a"), s.settle())
        assertEquals(listOf("b", "c"), s.shown)
        // The next launch reads the list as it was left.
        assertEquals(listOf("b", "c"), singles().paths)
    }

    @Test
    fun aListNeverReadIsNotSaidEmpty() = runTest {
        assertFalse(singles().known)
        singles().list(emptyList())
        assertTrue(singles().known)
    }

    @Test
    fun aTileIsDrawnOnceAndAgainOnceItsPhotoChanged() = runTest {
        val s = singles()
        s.list(listOf("a", "b"))
        s.start(this)
        settle()
        assertEquals(listOf("a", "b"), asked)
        assertTrue(s.current("a") && s.fileOf("a").isFile)
        s.changed("a")
        // It stays on show while it is drawn again.
        assertTrue("a" in s.tiles)
        settle()
        assertEquals(listOf("a", "b", "a"), asked)
        // Twin: nothing changed, nothing is drawn.
        settle()
        assertEquals(3, asked.size)
        coroutineContext.cancelChildren()
    }

    @Test
    fun noTileIsDrawnWhileTheEngineIsNotFree() = runTest {
        free = false
        val s = singles()
        s.list(listOf("a"))
        s.start(this)
        settle()
        assertEquals(emptyList<String>(), asked)
        coroutineContext.cancelChildren()
    }

    @Test
    fun aTileThePhoneKeptShowsAtOnce() = runTest {
        val s = singles()
        s.list(listOf("a"))
        s.start(this)
        settle()
        coroutineContext.cancelChildren()
        // The next launch, the engine still busy with a roll.
        free = false
        asked.clear()
        val next = singles()
        next.start(this)
        settle()
        assertTrue("a" in next.tiles)
        assertFalse(next.current("a"))
        assertEquals(emptyList<String>(), asked)
        coroutineContext.cancelChildren()
    }

    @Test
    fun aPhotoTheEngineCannotReadIsAskedAgainOnlyOnReturn() = runTest {
        drawn = { null }
        val s = singles()
        s.list(listOf("a"))
        s.start(this)
        settle()
        assertTrue("a" in s.unread)
        assertEquals(listOf("a"), asked)
        s.retry()
        settle()
        assertEquals(listOf("a", "a"), asked)
        coroutineContext.cancelChildren()
    }

    @Test
    fun theEditorsSmallerTileShowsOnlyWhereThePhotoWasEdited() = runTest {
        val s = singles()
        s.list(listOf("a"))
        val (kept, strip) = placeholder(54, 36) to placeholder(32, 20)
        s.tiles["a"] = kept
        s.passed("a", strip)
        assertSame(kept, s.tiles["a"])
        s.changed("a")
        s.passed("a", strip)
        assertSame(strip, s.tiles["a"])
    }

    @Test
    fun aPhotoTakenOutLeavesNothingOfItsTile() = runTest {
        val s = singles()
        s.list(listOf("a", "b"))
        s.start(this)
        settle()
        s.takeOut(listOf("a"))
        s.sweep(s.settle())
        assertFalse("a" in s.tiles || s.fileOf("a").exists())
        assertTrue("b" in s.tiles && s.fileOf("b").isFile)
        coroutineContext.cancelChildren()
    }
}
