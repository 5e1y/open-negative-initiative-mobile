package fr.courtillon.onimobile.roll

import android.content.SharedPreferences
import java.text.Normalizer
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Stock

/** One run of the stock list: a maker's stocks under its name, or with no `brand` the ones used last. */
data class Shelf(val brand: String?, val stocks: List<Stock>)

/**
 * The stock list as `query` leaves it: with none, the stocks used last (`recent`, the newest first) then every maker's;
 * else each maker's stocks holding every word typed, spaces, dashes and accents aside.
 */
fun shelves(brands: List<Brand>, recent: List<String>, query: String): List<Shelf> {
    val words = query.split(' ').map(::tight).filter { it.isNotEmpty() }
    if (words.isEmpty()) {
        val all = brands.flatMap { it.stocks }.associateBy { it.key }
        val last = recent.mapNotNull { all[it] }
        return listOfNotNull(Shelf(null, last).takeIf { last.isNotEmpty() }) + brands.map { Shelf(it.name, it.stocks) }
    }
    // "port400" names no stock as typed: its letters and its figures are then looked for apart.
    return holding(brands, words).ifEmpty { holding(brands, words.flatMap { w -> RUNS.findAll(w).map { it.value } }) }
}

private fun holding(brands: List<Brand>, words: List<String>): List<Shelf> = brands.mapNotNull { b ->
    val kept = b.stocks.filter { s -> tight(b.name + s.name).let { hay -> words.all { it in hay } } }
    Shelf(b.name, kept).takeIf { kept.isNotEmpty() }
}

/** A stock's name under its maker's: the maker's own word left out, at its start or its end, whole where nothing else is left. */
fun shortName(brand: String, name: String): String {
    val rest = when {
        name.startsWith("$brand ", ignoreCase = true) -> name.drop(brand.length)
        name.endsWith(" $brand", ignoreCase = true) -> name.dropLast(brand.length)
        else -> name
    }
    return rest.trim().ifEmpty { name }
}

/** A text as a search reads it: letters and figures alone, no case, no accent. */
private fun tight(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).lowercase().filter { it.isLetterOrDigit() }

private val RUNS = Regex("\\d+|\\D+")

/** The stocks each film type was last laid on, the newest first, kept across rolls. */
object RecentStocks {
    /** A row of the list on a phone; six for a digital photo's films, which are tried one after another (owner's call). */
    fun most(film: Film): Int = if (film == Film.DIGITAL) 6 else 4

    private fun key(film: Film) = "stock:recent:${film.name}"

    /** With none kept yet, the stock the type was last prepared on. */
    fun of(prefs: SharedPreferences, film: Film): List<String> =
        (prefs.getString(key(film), null) ?: prefs.getString("stock:last:${film.name}", null))?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()

    /** `stock` laid on a roll or a photo of `film`: first from now on, written with whatever else `e` holds. */
    fun took(prefs: SharedPreferences, e: SharedPreferences.Editor, film: Film, stock: String) {
        val now = (listOf(stock) + of(prefs, film).filter { it != stock }).take(most(film))
        e.putString(key(film), now.joinToString("\n"))
    }
}
