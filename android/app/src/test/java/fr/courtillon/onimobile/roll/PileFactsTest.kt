package fr.courtillon.onimobile.roll

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.oni_mobile_ffi.Film

class PileFactsTest {
    /** Prefs read from a map: only the getters pileFactsOf uses answer. */
    private class Prefs(val map: Map<String, Any>) : SharedPreferences {
        override fun getAll(): Map<String, *> = map
        override fun getString(key: String?, defValue: String?) = map[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: Set<String>?) = defValues
        override fun getInt(key: String?, defValue: Int) = map[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long) = map[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float) = defValue
        override fun getBoolean(key: String?, defValue: Boolean) = defValue
        override fun contains(key: String?) = key in map
        override fun edit(): SharedPreferences.Editor = throw UnsupportedOperationException()
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }

    @Test
    fun roundTrip() {
        val f = PileFacts(Film.MONOCHROME, "hp5", "HP5 Plus", listOf(false, true, true, false), 42L)
        assertEquals(f, PileFacts.parse(f.text(), 42L))
    }

    @Test
    fun emptyFieldsRoundTrip() {
        val f = PileFacts(null, null, null, emptyList(), null)
        assertEquals(f, PileFacts.parse(f.text(), null))
        assertNull(PileFacts.parse(null, 1L))
    }

    @Test
    fun malformedFieldsReadAsNone() {
        val f = PileFacts.parse("SEPIA", 3L)!!
        assertNull(f.film)
        assertNull(f.stock)
        assertEquals(emptyList<Boolean>(), f.negatives)
        assertEquals(false, f.negative(2))
    }

    @Test
    fun keptFactsComeFirst() {
        val kept = PileFacts(Film.COLOUR, "portra400", null, listOf(true), null).text()
        val p = Prefs(mapOf("pile:/r" to kept, "seen:/r" to 7L, "prep:/r" to "MONOCHROME;hp5;-1;;FILM"))
        assertEquals(PileFacts(Film.COLOUR, "portra400", null, listOf(true), 7L), pileFactsOf(p, "/r"))
    }

    @Test
    fun fallsBackToPrepareAndStockName() {
        val p = Prefs(mapOf("prep:/r" to "MONOCHROME;hp5;-1;;FILM", "stockName:hp5" to "HP5 Plus"))
        assertEquals(PileFacts(Film.MONOCHROME, "hp5", "HP5 Plus", emptyList(), null), pileFactsOf(p, "/r"))
    }

    @Test
    fun aPileKeptBeforeItsFilmTakesPreparesAndKeepsItsPhotos() {
        val kept = PileFacts(null, null, null, listOf(true, true), null).text()
        val p = Prefs(mapOf("pile:/r" to kept, "prep:/r" to "MONOCHROME;hp5;-1;;FILM", "stockName:hp5" to "HP5 Plus"))
        assertEquals(PileFacts(Film.MONOCHROME, "hp5", "HP5 Plus", listOf(true, true), null), pileFactsOf(p, "/r"))
        assertEquals(PileFacts(null, null, null, listOf(true, true), null), pileFactsOf(Prefs(mapOf("pile:/r" to kept)), "/r"))
    }

    @Test
    fun seenAloneOrNothing() {
        assertEquals(PileFacts(null, null, null, emptyList(), 5L), pileFactsOf(Prefs(mapOf("seen:/r" to 5L)), "/r"))
        assertNull(pileFactsOf(Prefs(emptyMap()), "/r"))
    }

    @Test
    fun depth() {
        assertEquals(listOf(1, 1, 2, 3, 5, 5, 5), listOf(0, 1, 2, 3, 11, 12, 36).map(::pileDepth))
    }
}
