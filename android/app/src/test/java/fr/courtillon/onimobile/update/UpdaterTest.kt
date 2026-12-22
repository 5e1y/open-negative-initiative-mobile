package fr.courtillon.onimobile.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdaterTest {
    @Test
    fun aReleaseTagNamesItsVersionCode() {
        assertEquals(1019L, codeOf("android-1019"))
        // The releases made by hand before the workflow published carry no version code.
        assertNull(codeOf("android-debug-3b85add"))
        assertNull(codeOf("v1019"))
    }
}
