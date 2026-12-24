package fr.courtillon.onimobile.roll

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FilmFormat
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Window
import fr.courtillon.onimobile.ds.WindowGeometry
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Where the flat-field on the step came from: found by its name, kept from the roll's last visit, or the person's pick;
 * none with NAME is none found.
 */
enum class FlatSource { NAME, KEPT, USER }

/**
 * Prepare's first step as chosen, whole: `flat` the flat-field's file, in the roll or anywhere on the phone;
 * `fromMemory` says the stock is the one this film type was last prepared on; `format` the frame's, none left to its scans to tell.
 */
data class Choice(val film: Film, val stock: String?, val flat: String?, val source: FlatSource, val fromMemory: Boolean, val format: FilmFormat? = null)

/**
 * A roll's record as read back, each field null where it is missing or malformed: `flat` the flat-field's file, empty
 * for none chosen; `flatAt` a record of an older build, which named it by its place in the roll.
 */
data class Record(val film: Film?, val stock: String?, val flat: String?, val window: Window?, val step: Step?, val flatAt: Int? = null, val format: FilmFormat? = null)

/** What the phone remembers across rolls: the film type last prepared and each type's stock. */
data class Memory(val film: Film?, val stocks: Map<Film, String>)

private fun Brand.has(key: String?) = key != null && stocks.any { it.key == key }
private fun List<Brand>.has(key: String?) = any { it.has(key) }

/**
 * Prepare's choices for the roll at `path`, as a state machine of pure reducers, each written to `prefs` at the moment
 * it changes: the record `prep:<path>` (`film;stock;flat;window;step;format`) is also the draft a Back leaves.
 */
class Prepare(
    private val prefs: SharedPreferences,
    val path: String,
    private val scope: CoroutineScope,
    /** Each film type's stock last set while the app runs, so a switch back finds it. */
    private val session: MutableMap<Film, String> = mutableMapOf(),
) {
    var choice by mutableStateOf(Choice(Film.COLOUR, null, null, FlatSource.NAME, false))
        private set
    var window by mutableStateOf(WindowGeometry.default)
        private set
    /** Whether this roll's window was laid on its step, by the hand or kept from its last visit, and so is in hand. */
    var windowLaid = false
        private set
    private var laidAtStart = false
    /** Whether another format was chosen since a window was laid: the one found on the scans then comes before any kept. */
    var reframed = false
        private set
    var step by mutableStateOf(Step.FILM)
        private set
    /** Whether the record left the window's step open: it opens again once the film's step is laid. A colour roll has none. */
    var resume = false
        private set
    /** A roll prepared before, whose Back returns to its photo with the choices it came with. */
    var again = false
        internal set
    private var brands = listOf<Brand>()
    private var snapshot: Pair<Choice, Window>? = null
    private var debounce: Job? = null

    /** The choices laid by hand, never written: a picture of a state, not a step taken. */
    fun lay(c: Choice = choice, w: Window = window) {
        choice = c
        window = w
    }

    /** The window the step opens on, from the windows remembered: laid, but not yet the hand's. */
    fun opened(w: Window) {
        window = w
    }

    /** The film the step opens on, before its stocks are asked of the engine. */
    fun film(roll: Roll): Film = startFilm(roll, record(), memory())

    /** The step opened on `roll`, `brands` its film's stocks and `default` the engine's; `again` from the roll's photo. */
    fun start(roll: Roll, brands: List<Brand>, default: String?, again: Boolean, exists: (String) -> Boolean): Choice {
        val saved = record()
        this.brands = brands
        this.again = again
        choice = start(roll, path, saved, memory(), brands, default, exists)
        window = saved?.window ?: WindowGeometry.default
        windowLaid = saved?.window != null
        laidAtStart = windowLaid
        step = Step.FILM
        resume = !again && saved?.step == Step.WINDOW && choice.film != Film.COLOUR
        snapshot = choice to window
        choice.stock?.let { session[choice.film] = it }
        return choice
    }

    /** Of a roll opened on its photo, the flat-field, which the strip and the export leave out, and the frames' format. */
    fun open(roll: Roll, exists: (String) -> Boolean) {
        val saved = record()
        val (flat, source) = flatOf(roll, path, saved, exists)
        choice = choice.copy(flat = flat, source = source, format = saved?.format)
    }

    /** Another film type, `brands` its stocks: the stock this type had last, here or on a roll before, else the engine's. */
    fun film(f: Film, brands: List<Brand>, default: String?) {
        this.brands = brands
        choice = film(choice, f, brands, default, session, memory())
        choice.stock?.let { session[f] = it }
        write()
    }

    fun stock(key: String) {
        choice = choice.copy(stock = key, fromMemory = false)
        session[choice.film] = key
        write()
    }

    /** The frame's format, `null` for the one its scans tell: a window laid for another one is no longer in hand. */
    fun format(f: FilmFormat?) {
        if (f == choice.format) return
        choice = choice.copy(format = f)
        windowLaid = false
        reframed = true
        write()
    }

    /** The flat-field's file taken, `null` for none. */
    fun flat(file: String?) {
        choice = choice.copy(flat = file, source = FlatSource.USER)
        write()
    }

    /** On to the window: the record says so, and this type's stock and the type are remembered for the next roll. */
    fun toWindow() {
        step = Step.WINDOW
        windowLaid = true
        reframed = false
        write()
        remember()
    }

    /** This type's stock and the type, which the next roll starts from. */
    private fun remember() {
        prefs.edit().apply {
            choice.stock?.let {
                RecentStocks.took(prefs, this, choice.film, it)
                putString("stock:last:${choice.film.name}", it)
            }
            putString("film:last", choice.film.name)
        }.apply()
    }

    /** Written with no window, on the generic film: the type and its stock are remembered for the next roll, as `toWindow` does. */
    fun prepared() {
        step = Step.FILM
        write()
        remember()
    }

    /** The window moved: written once the hand rests `DEBOUNCE_MS`. */
    fun moved(w: Window) {
        window = w
        windowLaid = true
        debounce?.cancel()
        debounce = scope.launch {
            delay(DEBOUNCE_MS)
            write()
        }
    }

    fun backToFilm() {
        step = Step.FILM
        write()
    }

    /** Back from the film's step: a roll prepared before has its choices back and returns to its photo, else home. */
    fun leave(): Step {
        if (!again) return Step.HOME
        snapshot?.let { (c, w) ->
            choice = c
            window = w
        }
        windowLaid = laidAtStart
        reframed = false
        step = Step.FILM
        write()
        return Step.EDITOR
    }

    private fun record(): Record? = parse(prefs.getString("prep:$path", null))

    private fun memory() = Memory(
        Film.values().firstOrNull { it.name == prefs.getString("film:last", null) },
        Film.values().mapNotNull { f -> prefs.getString("stock:last:${f.name}", null)?.let { f to it } }.toMap(),
    )

    private fun write() {
        debounce?.cancel()
        val c = choice
        val w = window
        prefs.edit().apply {
            // The window field stays empty until a window is laid, so the windows remembered can offer theirs.
            val laid = if (windowLaid) WindowMemory.format(w) else ""
            putString("prep:$path", "${c.film.name};${c.stock.orEmpty()};${c.flat?.let(::encoded) ?: -1};$laid;${step.name};${c.format?.name.orEmpty()}")
            // The home screen names the stock a roll waits on without asking the engine.
            brands.flatMap { it.stocks }.firstOrNull { it.key == c.stock }?.let { putString("stockName:${it.key}", it.name) }
        }.apply()
    }

    companion object {
        const val DEBOUNCE_MS = 300L

        /** A record read field by field: a field missing or malformed is null, the others kept. */
        fun parse(text: String?): Record? {
            val f = text?.split(';') ?: return null
            val flat = f.getOrNull(2)?.takeIf { it.isNotEmpty() }
            val at = flat?.toIntOrNull()
            return Record(
                Film.values().firstOrNull { it.name == f.getOrNull(0) },
                f.getOrNull(1)?.takeIf { it.isNotEmpty() },
                when {
                    at == -1 -> ""
                    at != null -> null
                    else -> flat?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
                },
                WindowMemory.parse(f.getOrNull(3)),
                listOf(Step.FILM, Step.WINDOW).firstOrNull { it.name == f.getOrNull(4) },
                at?.takeIf { it >= 0 },
                FilmFormat.values().firstOrNull { it.name == f.getOrNull(5) },
            )
        }

        /** A file's path inside a record, whose fields `;` parts. */
        private fun encoded(file: String): String = URLEncoder.encode(file, "UTF-8")

        /** The film the step opens on: the record's, the roll's own, the type last prepared, colour. */
        fun startFilm(roll: Roll, saved: Record?, memory: Memory): Film = saved?.film ?: roll.film ?: memory.film ?: Film.COLOUR

        /** The roll's first file named as a flat-field, if any, by its path in `folder`. */
        fun byName(roll: Roll, folder: String): String? = roll.photos.firstOrNull { it.lowercase().contains("flat") }?.let { "$folder/$it" }

        /** The flat-field: the record's while its file is still there, else the one the roll names so, else none. */
        fun flatOf(roll: Roll, folder: String, saved: Record?, exists: (String) -> Boolean): Pair<String?, FlatSource> {
            val named = byName(roll, folder)
            val kept = saved?.flat ?: saved?.flatAt?.let { roll.photos.getOrNull(it) }?.let { "$folder/$it" }
            return when (kept) {
                "" -> null to FlatSource.KEPT
                null -> named to FlatSource.NAME
                else -> if (exists(kept)) kept to (if (kept == named) FlatSource.NAME else FlatSource.KEPT) else named to FlatSource.NAME
            }
        }

        /** The step's choices on entry: the record, then the roll's own, then the type's memory, then the engine's default. */
        fun start(roll: Roll, folder: String, saved: Record?, memory: Memory, brands: List<Brand>, default: String?, exists: (String) -> Boolean): Choice {
            val film = startFilm(roll, saved, memory)
            val remembered = memory.stocks[film]?.takeIf { brands.has(it) }
            val stock = saved?.stock?.takeIf { brands.has(it) } ?: roll.stock?.takeIf { brands.has(it) }
            val (flat, source) = flatOf(roll, folder, saved, exists)
            return Choice(film, stock ?: remembered ?: default, flat, source, stock == null && remembered != null, saved?.format)
        }

        /** Another film type: its stock set this run, else on a roll before, else the engine's default. */
        fun film(c: Choice, f: Film, brands: List<Brand>, default: String?, session: Map<Film, String>, memory: Memory): Choice {
            val set = session[f]?.takeIf { brands.has(it) }
            val remembered = memory.stocks[f]?.takeIf { brands.has(it) }
            return c.copy(film = f, stock = set ?: remembered ?: default, fromMemory = set == null && remembered != null)
        }

        /** The stock name a roll waits to be prepared on, as its record left it. */
        fun waitingOn(prefs: SharedPreferences, path: String): String? =
            parse(prefs.getString("prep:$path", null))?.stock?.let { prefs.getString("stockName:$it", null) }

        /** A roll gone from the home screen leaves nothing behind. */
        fun forget(prefs: SharedPreferences, path: String) = prefs.edit().remove("prep:$path").apply()
    }
}
