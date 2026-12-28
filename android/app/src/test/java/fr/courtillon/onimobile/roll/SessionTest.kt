package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionTest {
    private val editing = record(Doing.EDITOR, "/r")

    @Test
    fun anAppLetGoOfInTheBackgroundIsNoNews() = alone {
        assertNull(classify(LOW_MEMORY, CACHED, editing, dirty = false))
        assertNull(classify(SIGNALED, CACHED, editing, dirty = false))
        // Twin: the same signal while seen is a crash.
        assertEquals(Ended.Crash, classify(SIGNALED, VISIBLE, editing, dirty = false))
    }

    @Test
    fun memoryTakenWhileSeenSaysWhatIsKept() = alone {
        assertEquals(Ended.Memory(kept = true), classify(LOW_MEMORY, VISIBLE, editing, dirty = false))
        assertEquals(Ended.Memory(kept = false), classify(LOW_MEMORY, VISIBLE, editing, dirty = true))
        assertEquals(Ended.Memory(kept = true), classify(MEMORY_LIMITER, FOREGROUND, editing, dirty = false))
    }

    @Test
    fun theMemoryLimitIsKnownByItsWordsWhereTheSystemGivesItNoReason() {
        assertEquals(MEMORY_LIMITER, endedBy(OTHER, "MemoryLimiter:AnonSwap"))
        // Twin: another end the system words is left as it is.
        assertEquals(OTHER, endedBy(OTHER, "isolated not needed"))
        assertEquals(OTHER, endedBy(OTHER, null))
        assertEquals(CRASH, endedBy(CRASH, "MemoryLimiter:AnonSwap"))
    }

    @Test
    fun aPrepareCutShortIsToldWhereverTheAppWas() = alone {
        val preparing = record(Doing.PREPARING, "/r")
        assertEquals(Ended.Prepare("/r", window = false), classify(LOW_MEMORY, CACHED, preparing, dirty = false))
        assertEquals(Ended.Prepare("/r", window = true), classify(LOW_MEMORY, CACHED, preparing, dirty = false) { true })
        // Twin: the person ending it is told nothing.
        assertNull(classify(USER_REQUESTED, CACHED, preparing, dirty = false))
    }

    @Test
    fun anExportCutShortIsAMemoryOrACrash() = alone {
        val exporting = record(Doing.EXPORTING, "/r")
        assertEquals(Ended.Memory(kept = true), classify(LOW_MEMORY, CACHED, exporting, dirty = false))
        assertEquals(Ended.Crash, classify(CRASH, CACHED, exporting, dirty = false))
    }

    @Test
    fun onlyARunLeftOnHomeOpensThere() {
        assertEquals(listOf(true, false, false, false), Doing.entries.map { leftOnHome(record(it, "/r")) })
        assertEquals(false, leftOnHome(null))
    }

    @Test
    fun noRecordAndAnOrdinaryEndSayNothing() = alone {
        assertNull(classify(OTHER, VISIBLE, null, dirty = false))
        assertEquals(Ended.Crash, classify(CRASH, VISIBLE, null, dirty = false))
    }

    private companion object {
        const val SIGNALED = 2
        const val LOW_MEMORY = 3
        const val CRASH = 4
        const val USER_REQUESTED = 10
        const val OTHER = 13
        const val MEMORY_LIMITER = 17
        const val FOREGROUND = 100
        const val VISIBLE = 200
        const val CACHED = 400
    }
}
