package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.roll.Asks
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner's case: a swipe chained while the photo swiped to still opens is taken, and opens only where it rests. */
class SwipeChainTest {
    @Test
    fun anOpenQueuedForAPhotoLeftNeverReachesTheEngineNorDelaysTheNext() {
        val asks = Asks()
        val work = Executors.newSingleThreadExecutor()
        val opened = Collections.synchronizedList(mutableListOf<Int>())
        val decoding = CountDownLatch(1)
        val decoded = CountDownLatch(1)
        // Photo 1's open is under way on the one engine thread; the hand goes on to 2, then 3, meanwhile.
        val first = asks.ask()
        work.submit { asks.whileCurrent(first) { decoding.countDown(); decoded.await(); opened += 1 } }
        assertTrue(decoding.await(5, TimeUnit.SECONDS))
        val second = asks.ask()
        val two = work.submit<Int?> { asks.whileCurrent(second) { opened += 2; 2 } }
        val third = asks.ask()
        val three = work.submit<Int?> { asks.whileCurrent(third) { opened += 3; 3 } }
        decoded.countDown()
        assertEquals(null, two.get(5, TimeUnit.SECONDS))
        assertEquals(3, three.get(5, TimeUnit.SECONDS))
        // Photo 2, only passed, was never opened: the photo the hand rests on came right after the one in flight.
        assertEquals(listOf(1, 3), opened.toList())
        assertFalse(asks.current(first))
        assertTrue(asks.current(third))
        work.shutdown()
    }

    @Test
    fun theNeighbourHoldsTheStageWhileItsOwnAskIsPending() {
        // Swiped back from 5 to 4 while 5 still opened: photo 4 is still the one open, but its ask is not landed.
        assertFalse(handedOver(covered = false, asked = 4, waiting = 4, open = 4, pictured = true, next = 4))
        // Swiped on to 6 while 5 opened: 5's open landing says nothing of 6.
        assertFalse(handedOver(covered = false, asked = 6, waiting = 6, open = 5, pictured = true, next = 6))
        // Landed, its first frame awaited: still held; the frame in, let go.
        assertFalse(handedOver(covered = false, asked = null, waiting = 6, open = 6, pictured = true, next = 6))
        assertTrue(handedOver(covered = false, asked = null, waiting = null, open = 6, pictured = true, next = 6))
        // Its own stand-in covers the stage: let go at once.
        assertTrue(handedOver(covered = true, asked = 6, waiting = 6, open = 5, pictured = true, next = 6))
    }

    @Test
    fun anAskEndedWithoutItsPhotoLetsTheStageGo() {
        // Refused or unmeasured: nothing asked, nothing awaited, the photo open another.
        assertTrue(handedOver(covered = false, asked = null, waiting = null, open = 5, pictured = true, next = 6))
        // Overtaken by a newer ask from elsewhere.
        assertTrue(handedOver(covered = false, asked = 9, waiting = 9, open = 5, pictured = true, next = 6))
    }
}
