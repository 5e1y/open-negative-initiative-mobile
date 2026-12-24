package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import android.content.SharedPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FilmFormat
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Stock
import uniffi.oni_mobile_ffi.Window

/** Prepare's reducers over preferences in memory: what each step reads, and what it writes when. */
@OptIn(ExperimentalCoroutinesApi::class)
class PrepareTest {
    private val prefs = Prefs()
    private val scope = TestScope()
    private val colour = listOf(Brand("Kodak", listOf(Stock("portra400", "Portra 400"), Stock("ektar100", "Ektar 100"))))
    private val mono = listOf(Brand("Ilford", listOf(Stock("hp5", "HP5 Plus"), Stock("delta100", "Delta 100"))))
    private val photos = listOf("A.CR3", "B.CR3", "C_flat.CR3")
    private val all: (String) -> Boolean = { true }

    private fun roll(film: Film? = null, stock: String? = null) = Roll("R", photos, photos.map { true }, null, film, stock, null)
    private fun prepare(path: String = "/r", session: MutableMap<Film, String> = mutableMapOf()) = Prepare(prefs, path, scope, session)
    private fun record(path: String = "/r") = Prepare.parse(prefs.getString("prep:$path", null))

    @Test
    fun aFirstVisitTakesTheRollsOwnThenTheEngines() = alone {
        val p = prepare()
        val c = p.start(roll(Film.COLOUR, "ektar100"), colour, "portra400", again = false, all)
        assertEquals(Film.COLOUR, c.film)
        assertEquals("ektar100", c.stock)
        assertEquals("/r/C_flat.CR3", c.flat)
        assertEquals(FlatSource.NAME, c.source)
        assertFalse(c.fromMemory)
        assertEquals("portra400", prepare("/s").start(roll(), colour, "portra400", false, all).stock)
        // Nothing is written by opening the step.
        assertNull(record())
    }

    @Test
    fun theRecordComesFirstThenTheRollThenMemoryThenTheDefault() = alone {
        prefs.edit().putString("stock:last:COLOUR", "ektar100").putString("film:last", "MONOCHROME").apply()
        // The memory names the type when neither the record nor the roll does.
        assertEquals(Film.MONOCHROME, prepare().film(roll()))
        assertEquals(Film.COLOUR, prepare().film(roll(Film.COLOUR)))
        val fromMemory = prepare().start(roll(Film.COLOUR), colour, "portra400", false, all)
        assertEquals("ektar100", fromMemory.stock)
        assertTrue(fromMemory.fromMemory)
        val own = prepare().start(roll(Film.COLOUR, "portra400"), colour, "portra400", false, all)
        assertEquals("portra400", own.stock)
        assertFalse(own.fromMemory)
        prefs.edit().putString("prep:/r", "COLOUR;ektar100;0;0.1,0.1,0.8,0.8,edge;FILM").apply()
        val saved = prepare().start(roll(Film.MONOCHROME, "hp5"), colour, "portra400", false, all)
        assertEquals(Film.COLOUR, saved.film)
        assertEquals("ektar100", saved.stock)
        // An older record named the flat-field by its place in the roll.
        assertEquals("/r/A.CR3", saved.flat)
        assertEquals(FlatSource.KEPT, saved.source)
    }

    @Test
    fun eachWritePointWritesTheRecord() = alone {
        val p = prepare()
        p.start(roll(Film.COLOUR), colour, "portra400", false, all)
        p.stock("ektar100")
        assertEquals("ektar100", record()!!.stock)
        assertEquals(Step.FILM, record()!!.step)
        p.flat(null)
        assertEquals("", record()!!.flat)
        // A file from anywhere on the phone, its name holding the record's own separator.
        p.flat("/storage/card/flats/lamp;1.NEF")
        assertEquals("/storage/card/flats/lamp;1.NEF", record()!!.flat)
        assertEquals("/storage/card/flats/lamp;1.NEF", prepare().start(roll(), colour, "portra400", false, all).flat)
        p.film(Film.MONOCHROME, mono, "hp5")
        assertEquals(Film.MONOCHROME, record()!!.film)
        assertEquals("hp5", record()!!.stock)
        assertNull(prefs.getString("film:last", null))
        p.toWindow()
        assertEquals(Step.WINDOW, record()!!.step)
        assertEquals("MONOCHROME", prefs.getString("film:last", null))
        assertEquals("hp5", prefs.getString("stock:last:MONOCHROME", null))
        assertEquals("HP5 Plus", Prepare.waitingOn(prefs, "/r"))
        p.backToFilm()
        assertEquals(Step.FILM, record()!!.step)
    }

    @Test
    fun theFormatIsTheRollsOwnAndAutoElsewhere() = alone {
        // A record of an older build names no format.
        prefs.edit().putString("prep:/r", "MONOCHROME;hp5;-1;0.2,0.2,0.6,0.6,edge;FILM").apply()
        val p = prepare()
        assertNull(p.start(roll(), mono, "hp5", again = true, all).format)
        assertTrue(p.windowLaid)
        p.format(FilmFormat.HALF)
        assertEquals(FilmFormat.HALF, record()!!.format)
        // The window laid for another format is no longer in hand; once on its step it is again.
        assertFalse(p.windowLaid)
        assertTrue(p.reframed)
        assertNull(record()!!.window)
        p.film(Film.COLOUR, colour, "portra400")
        assertEquals(FilmFormat.HALF, p.choice.format)
        assertEquals(FilmFormat.HALF, prepare().apply { open(roll(), all) }.choice.format)
        assertNull(prepare("/s").start(roll(), colour, "portra400", false, all).format)
        // Back gives the roll what it came with.
        p.leave()
        assertNull(record()!!.format)
        assertTrue(p.windowLaid)
        assertEquals(0.2, record()!!.window!!.x, 1e-9)
    }

    @Test
    fun aMovingWindowIsWrittenOnceItRests() = alone {
        val p = prepare()
        p.start(roll(Film.COLOUR), colour, "portra400", false, all)
        p.toWindow()
        val before = prefs.writes
        for (i in 1..5) {
            p.moved(Window(0.1 * i / 5, 0.1, 0.5, 0.5))
            scope.advanceTimeBy(Prepare.DEBOUNCE_MS / 2)
        }
        assertEquals(before, prefs.writes)
        scope.advanceTimeBy(Prepare.DEBOUNCE_MS)
        scope.runCurrent()
        assertEquals(before + 1, prefs.writes)
        assertEquals(0.1, record()!!.window!!.x, 1e-9)
    }

    @Test
    fun aRecordLeftOnTheWindowOpensItAgain() = alone {
        prefs.edit().putString("prep:/r", "MONOCHROME;delta100;1;0.2,0.2,0.6,0.6,edge;WINDOW").apply()
        val p = prepare()
        val c = p.start(roll(), mono, "hp5", false, all)
        assertTrue(p.resume)
        assertEquals(Step.FILM, p.step)
        assertEquals("delta100", c.stock)
        assertEquals("/r/B.CR3", c.flat)
        assertEquals(0.2, p.window.x, 1e-9)
        // Opened again from the roll's photo, the step starts at the film.
        assertFalse(prepare().apply { start(roll(), mono, "hp5", true, all) }.resume)
        // Twin: a colour roll, laid on its film with no window, is never sent to one.
        prefs.edit().putString("prep:/r", "COLOUR;ektar100;1;0.2,0.2,0.6,0.6,edge;WINDOW").apply()
        assertFalse(prepare().apply { start(roll(), colour, "portra400", false, all) }.resume)
    }

    @Test
    fun backFromARollPreparedBeforeRevertsAndReturnsToItsPhoto() = alone {
        val p = prepare()
        p.start(roll(Film.COLOUR, "portra400"), colour, "portra400", again = true, all)
        p.stock("ektar100")
        p.flat(null)
        assertEquals(Step.EDITOR, p.leave())
        assertEquals("portra400", p.choice.stock)
        assertEquals("/r/C_flat.CR3", p.choice.flat)
        assertEquals("portra400", record()!!.stock)
        val first = prepare("/n")
        first.start(roll(), colour, "portra400", again = false, all)
        first.stock("ektar100")
        assertEquals(Step.HOME, first.leave())
        // The draft stays for the next visit.
        assertEquals("ektar100", record("/n")!!.stock)
    }

    @Test
    fun staleOrMalformedFieldsFallBackOneByOne() = alone {
        prefs.edit().putString("prep:/r", "SEPIA;gone;9;0.5,0.5,0.9,0.9,edge;LATER").apply()
        val r = record()!!
        assertNull(r.film)
        assertEquals("gone", r.stock)
        assertNull(r.window)
        assertNull(r.step)
        val c = prepare().start(roll(Film.COLOUR, "ektar100"), colour, "portra400", false, all)
        assertEquals(Film.COLOUR, c.film)
        assertEquals("ektar100", c.stock)
        // Photo 9 is not on the roll: the one named so is found again.
        assertEquals("/r/C_flat.CR3", c.flat)
        assertEquals(FlatSource.NAME, c.source)
        // A kept flat-field whose file went is not kept.
        prefs.edit().putString("prep:/r", "COLOUR;ektar100;0;;FILM").apply()
        assertEquals("/r/C_flat.CR3", prepare().start(roll(), colour, null, false) { it != "/r/A.CR3" }.flat)
        assertNull(Prepare.parse(null))
        assertNull(Prepare.parse("COLOUR")!!.stock)
    }

    @Test
    fun aTypeSwitchedAwayAndBackFindsItsStock() = alone {
        val session = mutableMapOf<Film, String>()
        val p = prepare(session = session)
        p.start(roll(Film.COLOUR), colour, "portra400", false, all)
        p.stock("ektar100")
        p.film(Film.MONOCHROME, mono, "hp5")
        assertEquals("hp5", p.choice.stock)
        p.stock("delta100")
        p.film(Film.COLOUR, colour, "portra400")
        assertEquals("ektar100", p.choice.stock)
        assertFalse(p.choice.fromMemory)
        p.film(Film.MONOCHROME, mono, "hp5")
        assertEquals("delta100", p.choice.stock)
        // Another roll, the same run: the type is remembered for it too.
        assertEquals("ektar100", Prepare.film(p.choice, Film.COLOUR, colour, null, session, Memory(null, emptyMap())).stock)
    }

    @Test
    fun aTypeSwitchedToFindsItsStockFromARollBefore() = alone {
        prefs.edit().putString("stock:last:MONOCHROME", "delta100").apply()
        val p = prepare()
        p.start(roll(Film.COLOUR), colour, "portra400", false, all)
        p.film(Film.MONOCHROME, mono, "hp5")
        assertEquals("delta100", p.choice.stock)
        assertTrue(p.choice.fromMemory)
    }

    @Test
    fun aRollForgottenLeavesNothing() = alone {
        val p = prepare()
        p.start(roll(), colour, "portra400", false, all)
        p.stock("ektar100")
        Prepare.forget(prefs, "/r")
        assertNull(record())
    }

    @Test
    fun noFlatFieldNamedIsNoneFound() = alone {
        val bare = Roll("R", listOf("A.CR3", "B.CR3"), listOf(true, true), null, null, null, null)
        val c = prepare().start(bare, colour, "portra400", false, all)
        assertNull(c.flat)
        assertEquals(FlatSource.NAME, c.source)
    }
}

/** Preferences in memory, counting the times they were written. */
internal class Prefs : SharedPreferences, SharedPreferences.Editor {
    private val values = mutableMapOf<String, Any?>()
    var writes = 0
        private set
    override fun getAll(): MutableMap<String, *> = values
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?) = values[key] as MutableSet<String>? ?: defValues
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun contains(key: String) = key in values
    override fun edit(): SharedPreferences.Editor = this
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun putString(key: String, value: String?) = apply { values[key] = value }
    override fun putStringSet(key: String, values: MutableSet<String>?) = apply { this.values[key] = values }
    override fun putInt(key: String, value: Int) = apply { values[key] = value }
    override fun putLong(key: String, value: Long) = apply { values[key] = value }
    override fun putFloat(key: String, value: Float) = apply { values[key] = value }
    override fun putBoolean(key: String, value: Boolean) = apply { values[key] = value }
    override fun remove(key: String) = apply { values.remove(key) }
    override fun clear() = apply { values.clear() }
    override fun commit() = true.also { writes++ }
    override fun apply() {
        writes++
    }
}
