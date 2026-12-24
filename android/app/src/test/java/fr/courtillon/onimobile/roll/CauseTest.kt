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
        // A photo the engine could not write whole: its own sentence, in the phone's language, then the system's words.
        assertEquals(Cause.ROOM, causeOf("P1.NEF: Le disque est plein : le fichier n’a pas pu être écrit. [Write(StorageFull)] no space left on device"))
    }

    @Test
    fun anythingElseIsUnknown() {
        assertEquals(Cause.UNKNOWN, causeOf(null))
        assertEquals(Cause.UNKNOWN, causeOf("The encoder refused the frame"))
        assertEquals(Cause.UNKNOWN, causeOf("Broken pipe (os error 32)"))
    }
}
