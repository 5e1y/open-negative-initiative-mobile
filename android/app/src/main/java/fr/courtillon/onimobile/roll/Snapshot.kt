package fr.courtillon.onimobile.roll

import org.json.JSONArray
import org.json.JSONObject
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Roll

/** The snapshot's file in a roll's cover folder, beside the tiles it names. */
const val SNAPSHOT = "roll.json"
const val STRIP_PREFIX = "strip-"

/** The file a strip's tile for photo `i` is kept in beside the cover. */
fun stripTile(i: Int) = "$STRIP_PREFIX$i.jpg"

/**
 * The open roll as last shown: its flat-field, the open photo and its place, the photo each cover tile `k.jpg` shows
 * and the strip's tiles kept round it. A cold launch lays the editor from it before the engine opens the roll.
 */
data class Snapshot(val roll: Roll, val flat: Int?, val index: Int, val pos: Int, val tiles: List<Int>, val strip: List<Int> = emptyList()) {
    fun json(): String = JSONObject()
        .put("name", roll.name)
        .put("photos", JSONArray(roll.photos))
        .put("prepared", JSONArray(roll.prepared))
        .put("film", roll.film?.name ?: JSONObject.NULL)
        .put("stock", roll.stock ?: JSONObject.NULL)
        .put("stockName", roll.stockName ?: JSONObject.NULL)
        .put("flat", flat ?: JSONObject.NULL)
        .put("index", index)
        .put("pos", pos)
        .put("tileIndices", JSONArray(tiles))
        .put("strip", JSONArray(strip))
        .toString()

    /** Whether the roll holds a photo ready to edit: else it opens on Prepare. */
    val ready: Boolean get() = roll.prepared.withIndex().any { (i, p) -> p && i != flat }

    companion object {
        /** The snapshot `text` holds, or none when it is not one whole: a partial or foreign file restores nothing. */
        fun of(text: String): Snapshot? = runCatching {
            val o = JSONObject(text)
            val photos = o.getJSONArray("photos").let { a -> List(a.length()) { a.getString(it) } }
            val prepared = o.getJSONArray("prepared").let { a -> List(a.length()) { a.getBoolean(it) } }
            require(photos.isNotEmpty() && prepared.size == photos.size)
            val film = if (o.isNull("film")) null else Film.valueOf(o.getString("film"))
            val stock = if (o.isNull("stock")) null else o.getString("stock")
            val stockName = if (o.isNull("stockName")) null else o.optString("stockName")
            val flat = if (o.isNull("flat")) null else o.getInt("flat")
            val index = o.getInt("index")
            require(index in photos.indices)
            fun indices(key: String) = (o.optJSONArray(key) ?: JSONArray()).let { a -> List(a.length()) { a.getInt(it) } }
            val (tiles, strip) = indices("tileIndices") to indices("strip")
            require((tiles + strip).all { it in photos.indices })
            Snapshot(Roll(o.getString("name"), photos, prepared, null, film, stock, stockName), flat, index, o.optInt("pos", 0), tiles, strip)
        }.getOrNull()
    }
}

/** A roll's photo count and prepared count as it was left, then its photo total, the open photo and its place. */
data class Meta(val count: Int, val ready: Int, val total: Int? = null, val index: Int? = null, val pos: Int? = null) {
    fun text() = listOfNotNull(count, ready, total, index, pos).joinToString(";")

    companion object {
        /** The two fields written before the open photo was kept, or all five; anything else is no meta. */
        fun of(text: String?): Meta? {
            val v = text?.split(';')?.map { it.toIntOrNull() ?: return null } ?: return null
            return when (v.size) {
                2 -> Meta(v[0], v[1])
                5 -> Meta(v[0], v[1], v[2], v[3], v[4])
                else -> null
            }
        }
    }
}

/** How the roll the engine opened meets the snapshot shown before it. */
sealed interface Meeting {
    /** The same photos: every restored tile stays until the engine draws it again. */
    data object Same : Meeting

    /** Other photos, the one left open now at `index` (none when no editor was shown): the strip is laid again. */
    data class Moved(val index: Int?) : Meeting

    /** No photo, or the one left open is gone: not the roll left. */
    data object Gone : Meeting
}

/** `opened` against the roll `shown` from a snapshot, its photo `at` open when the editor was shown; none is a plain open. */
fun meet(shown: Roll?, at: Int?, opened: Roll): Meeting {
    if (opened.photos.isEmpty()) return Meeting.Gone
    if (shown == null) return Meeting.Moved(null)
    if (shown.photos == opened.photos) return Meeting.Same
    if (at == null) return Meeting.Moved(null)
    val moved = shown.photos.getOrNull(at)?.let { opened.photos.indexOf(it) }?.takeIf { it >= 0 } ?: return Meeting.Gone
    return Meeting.Moved(moved)
}
