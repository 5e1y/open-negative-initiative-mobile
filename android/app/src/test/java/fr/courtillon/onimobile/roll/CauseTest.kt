package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Test

/** A write's failure read for its cause, by errno first, then by the system's words. */
class CauseTest {
    @Test
    fun theErrnoSaysTheCause() {
        assertEquals(Cause.ROOM, causeOf("IMG_0424.jpg: No space left on device (os error 28)"))
        assertEquals(Cause.GONE, causeOf("exports/IMG_0424.jpg: No such file or directory (os error 2)"))
        assertEquals(Cause.REFUSED, causeOf("Permission denied (os error 13)"))
        assertEquals(Cause.READ_ONLY, causeOf("Read-only file system (os error 30)"))
        // The number wins over words that would say otherwise.
        assertEquals(Cause.ROOM, causeOf("Permission denied? no: (os error 122)"))
    }

    @Test
    fun withoutAnErrnoTheWordsSayIt() {
        assertEquals(Cause.ROOM, causeOf("No space left on device"))
        assertEquals(Cause.READ_ONLY, causeOf("Read-only file system"))
    }

    @Test
    fun anythingElseIsUnknown() {
        assertEquals(Cause.UNKNOWN, causeOf(null))
        assertEquals(Cause.UNKNOWN, causeOf("The encoder refused the frame"))
        assertEquals(Cause.UNKNOWN, causeOf("Broken pipe (os error 32)"))
    }
}
