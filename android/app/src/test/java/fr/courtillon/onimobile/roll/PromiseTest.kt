package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a roll's cover promises, from every meta a visit can leave, an older version's included. */
class PromiseTest {
    private fun at(count: Int, ready: Int, pos: Int?) = Meta(count, ready, count + 1, 0, pos)

    @Test
    fun everyStateSaysItsPromise() = alone {
        assertEquals(Promise.AT, promise(at(24, 24, 14)))
        assertEquals(Promise.AT, promise(at(24, 24, 24)))
        assertEquals(Promise.PARTIAL, promise(at(36, 12, 5)))
        assertEquals(Promise.PREPARE, promise(Meta(36, 0)))
        assertEquals(Promise.COUNT, promise(Meta(24, 24)))
        // Frames gone from the folder since: the place is past the count, so the count alone is said.
        assertEquals(Promise.COUNT, promise(at(20, 20, 24)))
        assertEquals(Promise.COUNT, promise(at(20, 20, 0)))
        assertEquals(Promise.OPEN, promise(null))
        assertEquals(Promise.OPEN, promise(Meta(0, 0)))
    }

    @Test
    fun metasAreReadAsKept() = alone {
        assertEquals(Meta(24, 24, 25, 13, 14), Meta.of("24;24;25;13;14"))
        // An older version kept two counts and no place.
        assertEquals(Meta(24, 24), Meta.of("24;24"))
        assertEquals(Promise.COUNT, promise(Meta.of("24;24")))
        assertEquals(Promise.PREPARE, promise(Meta.of("36;0")))
        assertNull(Meta.of(null))
        assertNull(Meta.of("24"))
        assertNull(Meta.of("a;b"))
    }
}
