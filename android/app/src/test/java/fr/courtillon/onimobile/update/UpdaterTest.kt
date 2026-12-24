package fr.courtillon.onimobile.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun aReleaseTagNamesItsVersionCode() {
        assertEquals(1019L, codeOf("android-1019"))
        // The releases made by hand before the workflow published carry no version code.
        assertNull(codeOf("android-debug-3b85add"))
        assertNull(codeOf("v1019"))
    }

    @Test
    fun aQuestionComeOutOfSightIsRaisedOnceBackThenAtTheKey() {
        var raised = 0
        val q = Question()
        q.inView = true
        q.inView = false
        q.ask { raised++ }
        assertEquals(0, raised)
        q.inView = true
        q.inView = false
        q.inView = true
        assertEquals(1, raised)
        assertTrue(q.again())
        assertEquals(2, raised)
        q.answered()
        assertFalse(q.again())
        // Twin: in sight, it is raised as it comes.
        q.ask { raised++ }
        assertEquals(3, raised)
    }
}
