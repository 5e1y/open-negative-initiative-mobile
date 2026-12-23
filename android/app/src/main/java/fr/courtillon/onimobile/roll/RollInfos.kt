package fr.courtillon.onimobile.roll

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** The marker a roll's folder carries, and what a photo's sidecar names itself. */
private const val MARKER = ".oni-roll.json"
private const val FORMAT = "oni-frame"

/** A sidecar's own fields left out: the prints that tell one file from another, no use to a reader. */
private val PRINTS = listOf("original")
/** The person's name, which a hand may have set for an export's EXIF. */
private val NAMES = listOf("artist", "copyright")

/** What is known of some rolls, whole, as one text to hand on, and how many photos it holds. */
class RollInfos(val text: String, val photos: Int)

/**
 * The rolls in `folders` as `version` of the app reads them: each one's marker, what every photo's sidecar says alike
 * said once, then each photo's own values, a photo a line. No path, no print and no person's name; none if no photo of
 * them has a sidecar.
 */
fun rollInfos(folders: List<File>, version: String): RollInfos? {
    val rolls = folders.mapNotNull(::rollInfo)
    if (rolls.isEmpty()) return null
    val text = rolls.joinToString(",\n", "{\"app\":${JSONObject.quote("ONI mobile $version")},\"rolls\":[\n", "\n]}\n") { it.first }
    return RollInfos(text, rolls.sumOf { it.second })
}

/** One roll's text and its count of photos; none for a folder out of reach or never prepared. */
private fun rollInfo(folder: File): Pair<String, Int>? {
    val sidecars = folder.list().orEmpty().filter { it.endsWith(".json") && !it.startsWith('.') }.sorted()
        .mapNotNull { name -> read(File(folder, name))?.takeIf { it.optString("format") == FORMAT }?.let { name.removeSuffix(".json") to bare(it) } }
    if (sidecars.isEmpty()) return null
    val (alike, own) = parted(sidecars.map { it.second })
    val photos = sidecars.indices.joinToString(",\n", "{\n", "\n}") { i -> "${JSONObject.quote(sidecars[i].first)}:${own[i]}" }
    val roll = read(File(folder, MARKER))?.let { "\"roll\":$it,\n" }.orEmpty()
    return "{\"name\":${JSONObject.quote(folder.name)},\n$roll\"alike\":$alike,\n\"photos\":$photos}" to sidecars.size
}

private fun read(file: File): JSONObject? = runCatching { JSONObject(file.readText()) }.getOrNull()

private fun bare(sidecar: JSONObject): JSONObject = sidecar.apply {
    PRINTS.forEach(::remove)
    optJSONObject("exifLine")?.let { line -> NAMES.forEach(line::remove) }
}

/** `all` parted into what they say alike and what is each one's own: laid over the first, the second gives each back. */
internal fun parted(all: List<JSONObject>): Pair<JSONObject, List<JSONObject>> {
    val alike = JSONObject()
    val own = all.map { JSONObject() }
    for (key in all.flatMap { it.keys().asSequence() }.distinct()) {
        val values = all.map { it.opt(key) }
        val first = values.first()
        if (first != null && values.all { it != null && same(it, first) }) {
            alike.put(key, first)
        } else if (values.all { it is JSONObject && it.length() > 0 }) {
            val (a, o) = parted(values.map { it as JSONObject })
            if (a.length() > 0) alike.put(key, a)
            o.forEachIndexed { i, v -> if (v.length() > 0) own[i].put(key, v) }
        } else {
            values.forEachIndexed { i, v -> if (v != null) own[i].put(key, v) }
        }
    }
    return alike to own
}

private fun same(a: Any, b: Any): Boolean = if (a is JSONObject || a is JSONArray) a.toString() == b.toString() else a == b
