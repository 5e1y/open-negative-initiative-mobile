package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The troubles said one card at a time, a reason said again within the window dropped. */
class TroubleQueueTest {
    private var clock = 0L
    private val queue = TroubleQueue(10_000L) { clock }

    private fun trouble(reason: String) = Trouble(Trouble.Kind.OTHER, reason, fault = true, recover = null)

    @Test
    fun aRepeatWithinTheWindowIsDropped() = alone {
        val first = trouble("The disk is full.")
        assertTrue(queue.offer(first))
        queue.close()
        clock = 9_999L
        assertFalse(queue.offer(trouble("The disk is full.")))
        assertNull(queue.shown)
        // Twin: another reason at the same moment is said.
        assertTrue(queue.offer(trouble("The file is gone.")))
    }

    @Test
    fun aRepeatAfterTheWindowIsShown() = alone {
        assertTrue(queue.offer(trouble("The disk is full.")))
        queue.close()
        clock = 10_000L
        val again = trouble("The disk is full.")
        assertTrue(queue.offer(again))
        assertSame(again, queue.shown)
    }

    @Test
    fun aRepeatThePersonAskedForIsShown() = alone {
        assertTrue(queue.offer(trouble("The disk is full.")))
        queue.close()
        clock = 1_000L
        assertTrue(queue.offer(trouble("The disk is full."), again = true))
    }

    @Test
    fun theSecondCardWaitsForTheFirstToClose() = alone {
        val first = trouble("The disk is full.")
        val second = trouble("The file is gone.")
        queue.offer(first)
        queue.offer(second)
        assertSame(first, queue.shown)
        assertSame(second, queue.close())
        assertSame(second, queue.shown)
        assertNull(queue.close())
        assertEquals(null, queue.shown)
    }

    @Test
    fun aRetryOfTheSamePhotoMovesOnAndIsShown() = alone {
        // The photo refused once, then again when the person asked within the window: the card offers the next one.
        val reason = "IMG_0424.CR3: unsupported compression"
        assertTrue(queue.offer(Trouble(Trouble.Kind.OPEN_PHOTO, reason, fault = true, recover = {}, onward = onwardAfter(1, 5))))
        assertFalse(queue.shown!!.onward)
        queue.close()
        clock = 3_000L
        val second = Trouble(Trouble.Kind.OPEN_PHOTO, reason, fault = true, recover = {}, onward = onwardAfter(2, 5))
        assertTrue(queue.offer(second, again = true))
        assertTrue(queue.shown!!.onward)
        // Twin: with no photo after it, it tries itself again.
        assertFalse(onwardAfter(2, null))
    }

    @Test
    fun aResumedExportKeepsItsCountAcrossTwoFailures() = alone {
        val all = (0u until 23u).toList()
        // The first run writes twelve, then fails on the thirteenth.
        val (rest, before) = resumed(all, all.take(12), 0)
        assertEquals(12, before)
        assertEquals(all.drop(12), rest)
        // The resumed run writes five more, then fails: the card says 18 of 23, never 6 of 11.
        val (left, done) = resumed(rest, rest.take(5), before)
        assertEquals(17, done)
        assertEquals(all.drop(17), left)
        assertEquals(23, done + left.size)
    }

    @Test
    fun aRunWrittenFromItsLastPhotoResumesOnThoseLeft() = alone {
        val all = (0u until 23u).toList()
        val written = all.takeLast(12).reversed()
        val (rest, before) = resumed(all, written, 0)
        assertEquals(12, before)
        assertEquals(all.take(11), rest)
        // Twin: dropping as many from the head would write again photos already written.
        assertTrue(all.drop(written.size).any { it in written })
    }
}
