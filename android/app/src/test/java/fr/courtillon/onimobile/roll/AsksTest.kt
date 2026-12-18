package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** An open's completion after the person has asked for another photo never takes the selection back. */
class AsksTest {
    @Test
    fun aStaleCompletionIsNotTheLatest() {
        val asks = Asks()
        val first = asks.ask()
        val second = asks.ask()
        // The first decode ends after the second was asked: it is stale, the second still current.
        assertFalse(asks.current(first))
        assertTrue(asks.current(second))
    }

    @Test
    fun aLoneAskIsCurrent() {
        val asks = Asks()
        assertTrue(asks.current(asks.ask()))
    }

    @Test
    fun recentLetsTheLeastLatelyUsedGo() {
        val r = Recent<String>(2)
        r[1] = "a"
        r[2] = "b"
        r[1]
        r[3] = "c"
        assertNull(r[2])
        assertEquals("a", r[1])
        assertEquals("c", r[3])
    }
}
