package fr.courtillon.onimobile.roll

import android.content.SharedPreferences
import uniffi.oni_mobile_ffi.Film

/**
 * What Home draws a roll's pile from beside its cover tiles (home.md §6.3): its film and stock, which of its tiles are
 * negatives, and its last visit. Kept in prefs `pile:$path` (fields split by U+001F) and `seen:$path` (epoch ms).
 */
data class PileFacts(
    val film: Film?,
    val stock: String?,
    val stockName: String?,
    /** Tile k (0 = top) is a negative, a frame not yet prepared; missing entries read as prepared. */
    val negatives: List<Boolean>,
    val seenAt: Long?,
) {
    fun negative(k: Int) = negatives.getOrElse(k) { false }

    fun text(): String = listOf(film?.name.orEmpty(), stock.orEmpty(), stockName.orEmpty(), negatives.joinToString("") { if (it) "1" else "0" })
        .joinToString(SEP)

    companion object {
        const val SEP = "\u001F"

        /** A kept text read field by field: a field missing or malformed is null or empty, the others kept. */
        fun parse(text: String?, seenAt: Long?): PileFacts? {
            val f = text?.split(SEP) ?: return null
            return PileFacts(
                Film.values().firstOrNull { it.name == f.getOrNull(0) },
                f.getOrNull(1)?.takeIf { it.isNotEmpty() },
                f.getOrNull(2)?.takeIf { it.isNotEmpty() },
                f.getOrNull(3).orEmpty().map { it == '1' },
                seenAt,
            )
        }
    }
}

/** How many prints a roll of `count` photos (flat-field excluded) shows: every one it has, up to a pocket's fan. */
fun pileDepth(count: Int): Int = count.coerceIn(1, COVER_TILES)

/**
 * Roll `path`'s pile facts: as kept, its film and stock from Prepare's record while it has none of its own (step 1
 * chose them, nothing developed yet); none when neither exists.
 */
fun pileFactsOf(prefs: SharedPreferences, path: String): PileFacts? {
    val seen = prefs.getLong("seen:$path", -1L).takeIf { it >= 0 }
    val kept = PileFacts.parse(prefs.getString("pile:$path", null), seen)
    if (kept?.stock != null) return kept
    val prep = Prepare.parse(prefs.getString("prep:$path", null)) ?: return kept ?: seen?.let { PileFacts(null, null, null, emptyList(), it) }
    return PileFacts(prep.film, prep.stock, prep.stock?.let { prefs.getString("stockName:$it", null) }, kept?.negatives.orEmpty(), seen)
}
