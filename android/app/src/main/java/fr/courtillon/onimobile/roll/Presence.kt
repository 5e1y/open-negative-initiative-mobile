package fr.courtillon.onimobile.roll

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import android.os.storage.StorageManager
import java.io.File

/** Where a roll's folder stands: there, on a card taken out, or moved, renamed or deleted. */
enum class Presence { LIVE, CARD_OUT, MOVED }

/**
 * Roll `path`'s presence: a folder `isDir` finds is there; one under a card's `/storage/<id>` whose volume is not
 * among the `mounted` roots, or is gone, waits for its card; any other was moved.
 */
fun presenceOf(path: String, isDir: (String) -> Boolean, mounted: Set<String>): Presence {
    if (isDir(path)) return Presence.LIVE
    val id = path.removePrefix("/storage/").takeIf { it != path }?.substringBefore('/')
    // The phone's own storage is never taken out.
    if (id.isNullOrEmpty() || id == "emulated" || id == "self") return Presence.MOVED
    val root = "/storage/$id"
    return if (root !in mounted || !isDir(root)) Presence.CARD_OUT else Presence.MOVED
}

/** The roots of the volumes mounted now, the phone's own and its cards'; a binder call, so asked off the main thread. */
fun mountedRoots(context: Context): Set<String> {
    val volumes = context.getSystemService(StorageManager::class.java)?.storageVolumes ?: return emptySet()
    return volumes.filter { it.state == Environment.MEDIA_MOUNTED }.mapNotNull { it.directory?.path }.toSet()
}

/** The least share of a roll's photos a folder must hold to be taken for it without asking. */
const val LIKE = 0.5f

/** The share of a roll's photo `names` that `found`, a folder's listing, holds; a roll whose names were never kept is like any. */
fun likeness(names: List<String>, found: Array<String>?): Float {
    if (names.isEmpty()) return 1f
    val there = found.orEmpty().toSet()
    return names.count { it in there }.toFloat() / names.size
}

/** A roll's photo names as its last opening kept them, for the folder it is looked for in. */
fun namesOf(prefs: SharedPreferences, path: String): List<String> =
    prefs.getString("names:$path", null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()

/** What the phone keeps of a roll under its path: its counts, the photo left and its place, its prepare, its photos' names. */
private val KEPT = listOf("meta:", "photo:", "pos:", "prep:", "names:", "pocket:")

/** `rolls` with roll `old` now at `new`, in its place; `new` listed once. */
fun rehomed(rolls: List<String>, old: String, new: String): List<String> = rolls.filter { it != new || old == new }.map { if (it == old) new else it }

/** Roll `path` forgotten: `rolls`, the list without it, is written, with nothing kept under its path; never its folder. */
fun forget(prefs: SharedPreferences, path: String, rolls: List<String>) {
    val edit = prefs.edit().putString("rolls", rolls.joinToString("\n"))
    // A cold start then goes back to no roll.
    if (prefs.getString("folder", null) == path) edit.remove("folder")
    KEPT.forEach { edit.remove(it + path) }
    edit.apply()
}

/** What is kept under `old` moved under `new`, with `rolls` as it now lists them: the roll is the same, found elsewhere. */
fun rehome(prefs: SharedPreferences, old: String, new: String, rolls: List<String>) {
    val edit = prefs.edit().putString("rolls", rolls.joinToString("\n"))
    if (prefs.getString("folder", null) == old) edit.putString("folder", new)
    val all = prefs.all
    for (key in KEPT) {
        val value = all[key + old] ?: continue
        edit.remove(key + old)
        when (value) {
            is String -> edit.putString(key + new, value)
            is Int -> edit.putInt(key + new, value)
            is Long -> edit.putLong(key + new, value)
            is Float -> edit.putFloat(key + new, value)
            is Boolean -> edit.putBoolean(key + new, value)
        }
    }
    edit.apply()
}

/** A roll's cover, the folder `from`, kept as `to`: its tiles follow a roll found again. */
fun recover(from: File, to: File) {
    if (!from.isDirectory || from == to) return
    to.deleteRecursively()
    to.parentFile?.mkdirs()
    from.renameTo(to)
}
