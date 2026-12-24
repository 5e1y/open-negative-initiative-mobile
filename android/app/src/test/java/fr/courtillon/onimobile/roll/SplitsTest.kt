package fr.courtillon.onimobile.roll

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.shots.Memory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Strip
import uniffi.oni_mobile_ffi.Window

/** What the hand does to the photos of a scan, and when scans are looked at, asked for and answered. */
@OptIn(ExperimentalCoroutinesApi::class)
class SplitsTest {
    private val three = listOf(Rect(0.02f, 0.1f, 0.3f, 0.9f), Rect(0.34f, 0.1f, 0.62f, 0.9f), Rect(0.66f, 0.1f, 0.94f, 0.9f))
    private fun scan(places: List<Rect> = three) = SplitScan("/r/a.tif", 4f, places)

    @Test
    fun aSideStopsAtItsNeighbourAtItsLeastAndAtTheScan() {
        val views = three.map { SplitView(it) }
        assertEquals(0.31f, drawn(views, 0, SplitSide.RIGHT, 0.31f, 0.05f), 1e-5f)
        assertEquals("the next photo", 0.34f, drawn(views, 0, SplitSide.RIGHT, 0.5f, 0.05f), 1e-5f)
        assertEquals("the one before", 0.3f, drawn(views, 1, SplitSide.LEFT, 0.1f, 0.05f), 1e-5f)
        assertEquals("no thinner", 0.39f, drawn(views, 1, SplitSide.RIGHT, 0.2f, 0.05f), 1e-5f)
        assertEquals("the scan's own edge", 0f, drawn(views, 0, SplitSide.TOP, -0.3f, 0.05f), 1e-5f)
        // Twin: the photo beside taken out stops nothing.
        val out = views.mapIndexed { i, v -> if (i == 1) v.copy(out = true) else v }
        assertEquals(0.5f, drawn(out, 0, SplitSide.RIGHT, 0.5f, 0.05f), 1e-5f)
    }

    @Test
    fun aPhotoIsAddedWhereOneFitsAndNowhereElse() {
        val s = scan(listOf(three[0], three[2]))
        assertEquals("between the two", 1, s.add(Offset(0.48f, 0.5f)))
        val new = s.views[1].place
        assertTrue("in line with them, over neither: $new", new.top == 0.1f && new.left >= 0.3f && new.right <= 0.66f && new.width > 0.2f)
        // Twin: the same touch where a photo lies, or on the hair of film between two, adds none.
        assertNull(scan().add(Offset(0.48f, 0.5f)))
        assertNull(scan().add(Offset(0.32f, 0.5f)))
    }

    @Test
    fun whatIsTakenOutComesBackUntilItIsPutDown() {
        val s = scan()
        s.takeOut(1, true)
        assertEquals(2, s.count)
        s.takeOut(1, false)
        assertEquals(3, s.count)
        s.takeOut(1, true)
        s.settle()
        assertEquals(listOf(three[0], three[2]), s.views.map { it.place })
        // Every photo out, it is one whole scan, its photos kept to be cut again.
        s.takeOut(0, true)
        s.takeOut(1, true)
        s.settle()
        assertTrue(s.whole && s.count == 1 && s.kept.isEmpty() && s.views.size == 3)
    }

    /** An engine that finds two photos on every scan of `strips`, counting what it is asked. */
    private class Fake(val strips: Set<String>) {
        val looked = mutableListOf<List<String>>()
        val cut = mutableListOf<Pair<String, List<Strip>>>()
        private fun strip(path: String) = Strip(path, 200u, 100u, listOf(Window(0.0, 0.0, 0.48, 1.0), Window(0.52, 0.0, 0.48, 1.0)))
        val engine = Splits.Engine(
            among = { p -> looked += p; p.filter { it in strips }.map(::strip) },
            of = { _, p -> strip(p.substringBefore("·") + if ("·" in p) ".tif" else "") },
            picture = { _, _ -> null },
            cut = { f, c -> cut += f to c },
        )
    }

    private fun TestScope.splits(fake: Fake, prefs: Memory = Memory()) = Splits(prefs, this, StandardTestDispatcher(testScheduler), fake.engine)

    @Test
    fun aRollIsLookedAtOnceAndAsksOnlyForItsStrips() = runTest {
        val fake = Fake(setOf("/r/b.tif"))
        val s = splits(fake)
        s.seek("/r", listOf("/r/a.tif", "/r/b.tif")) { true }
        assertTrue(s.busy)
        advanceUntilIdle()
        val open = assertNotNull(s.open).let { s.open!! }
        assertEquals(listOf("/r/b.tif"), open.scans.map { it.path })
        assertEquals(2, open.count)
        s.done(open, whole = true)
        assertNull(s.open)
        assertEquals("kept in mind to be parted another day", listOf("/r/b.tif"), s.leftWhole("/r"))
        s.seek("/r", listOf("/r/b.tif")) { true }
        advanceUntilIdle()
        assertNull("answered once", s.open)
        // Twin: a scan come since is looked at, alone.
        s.seek("/r", listOf("/r/b.tif", "/r/c.tif")) { true }
        advanceUntilIdle()
        assertEquals(listOf("/r/c.tif"), fake.looked.last())
    }

    @Test
    fun stripsFoundTooLateAreNotShownAndAreLookedForAgain() = runTest {
        val fake = Fake(setOf("/r/b.tif"))
        val s = splits(fake)
        s.seek("/r", listOf("/r/b.tif")) { false }
        advanceUntilIdle()
        assertNull(s.open)
        s.seek("/r", listOf("/r/b.tif")) { true }
        advanceUntilIdle()
        assertNotNull(s.open)
    }

    @Test
    fun theCutsHandedOverAreThoseLeftOnTheScreen() = runTest {
        val fake = Fake(setOf("/r/a.tif", "/r/b.tif"))
        val s = splits(fake)
        s.seek("/r", listOf("/r/a.tif", "/r/b.tif")) { true }
        advanceUntilIdle()
        val open = s.open!!
        open.scans[0].takeOut(0, true)
        open.scans[1].leaveWhole(true)
        assertTrue(s.cut(open).isSuccess)
        val (folder, cuts) = fake.cut.single()
        assertEquals("/r", folder)
        assertEquals(listOf(1, 0), cuts.map { it.frames.size })
        assertEquals(0.52, cuts[0].frames[0].x, 1e-6)
        s.done(open, whole = false)
        assertEquals("only the one left whole", listOf("/r/b.tif"), s.leftWhole("/r"))
    }

    @Test
    fun aCutsFileIsToldFromAPhotos() {
        assertTrue(isCut("scan · 2.oniframe"))
        assertFalse(isCut("oniframe.tif"))
    }
}
