package fr.courtillon.onimobile.roll

import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.ds.WindowGeometry
import fr.courtillon.onimobile.shots.Memory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Window

/** The window kept with each roll and the last of all, read back whole or not at all. */
class WindowMemoryTest {
    private val prefs = Memory()
    private val memory = WindowMemory(prefs)

    @Test
    fun aWindowComesBackToFourDecimals() = alone {
        memory.write("/roll", Window(0.123456, 0.0789, 0.5, 0.61234))
        val (w, from) = memory.read("/roll")
        assertEquals(WindowSource.ROLL, from)
        assertEquals(Window(0.1235, 0.0789, 0.5, 0.6123), w)
        // Twin: in a locale with a decimal comma, the text is the same.
        val french = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.FRANCE)
        try {
            assertEquals("0.1235,0.0789,0.5000,0.6123,edge", WindowMemory.format(Window(0.123456, 0.0789, 0.5, 0.61234)))
        } finally {
            java.util.Locale.setDefault(french)
        }
    }

    @Test
    fun aCorruptWindowIsNoWindow() = alone {
        for (bad in listOf(null, "", "0.1,0.1,0.5", "a,b,c,d", "0.1,0.1,0.5,0.5,0.5", "0.1,0.1,0.5,edge", "-0.1,0.1,0.5,0.5", "0.1,0.1,1.2,0.5", "0.6,0.1,0.5,0.5", "0.1,0.1,0.04,0.5", "NaN,0,0.5,0.5")) {
            assertNull(bad, WindowMemory.parse(bad))
        }
        // Twin: the least size itself, and a window flush with the frame, are windows.
        assertEquals(Window(0.0, 0.95, 1.0, 0.05), WindowMemory.parse("0.0000,0.9500,1.0000,0.0500,edge"))
    }

    /** A window an older build wrote was read whole: it comes back as the one whose reading, clear of the margin, is that film. */
    @Test
    fun anOlderBuildsWindowComesBackReadingTheSameFilm() = alone {
        val read = { w: Window -> WindowGeometry.read(Rect(w.x.toFloat(), w.y.toFloat(), (w.x + w.width).toFloat(), (w.y + w.height).toFloat())) }
        prefs.putString("window:/a", "0.1000,0.2000,0.8000,0.5000")
        val (w, from) = memory.read("/a")
        assertEquals(WindowSource.ROLL, from)
        val r = read(w)
        for ((got, was) in listOf(r.left to 0.1f, r.top to 0.2f, r.right to 0.9f, r.bottom to 0.7f)) assertEquals(was, got, 1e-5f)
        // Written again, it is this build's and widens no more.
        memory.write("/a", w)
        assertEquals(w.width, memory.read("/a").first.width, 1e-4)
        // Twin: taken as it was written, it would read less.
        assertTrue(read(Window(0.1, 0.2, 0.8, 0.5)).width < 0.7f)
        // Past the frame's edge there is no film to widen on.
        assertEquals(WindowGeometry.default, WindowMemory.parse("0.0000,0.0000,1.0000,1.0000"))
    }

    @Test
    fun theRollsOwnThenThePreviousThenTheDefault() = alone {
        assertEquals(WindowGeometry.default to WindowSource.DEFAULT, memory.read("/a"))
        memory.write("/a", Window(0.1, 0.1, 0.8, 0.8))
        assertEquals(Window(0.1, 0.1, 0.8, 0.8) to WindowSource.PREVIOUS, memory.read("/b"))
        memory.write("/b", Window(0.2, 0.2, 0.6, 0.6))
        assertEquals(Window(0.1, 0.1, 0.8, 0.8) to WindowSource.ROLL, memory.read("/a"))
        // A roll's own window corrupt falls through to the last of all.
        prefs.putString("window:/a", "0.1,0.1")
        assertEquals(Window(0.2, 0.2, 0.6, 0.6) to WindowSource.PREVIOUS, memory.read("/a"))
        // Twin: with the last corrupt too, the default.
        prefs.putString("window:last", "x")
        assertEquals(WindowGeometry.default to WindowSource.DEFAULT, memory.read("/a"))
    }

    @Test
    fun theOneItsPhotosHoldComesBeforeAnotherRollsAndAfterItsOwn() = alone {
        val found = Window(0.04, 0.06, 0.92, 0.88)
        memory.write("/a", Window(0.1, 0.1, 0.8, 0.8))
        assertEquals(found to WindowSource.FOUND, memory.read("/b", found))
        assertEquals(Window(0.1, 0.1, 0.8, 0.8) to WindowSource.ROLL, memory.read("/a", found))
        // Twin: no edge found, the last roll's.
        assertEquals(Window(0.1, 0.1, 0.8, 0.8) to WindowSource.PREVIOUS, memory.read("/b", null))
    }
}
