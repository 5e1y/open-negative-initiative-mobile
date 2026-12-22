package fr.courtillon.onimobile.roll

import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Home's two spaces: the rolls, each a pile, and the single photos, each a tile. */
enum class Space { ROLLS, PHOTOS }

/** The space Home opens on: the one stood on `last`, the rolls at first, unless it holds nothing and the other does. */
fun spaceAt(last: Space?, rolls: Int, photos: Int): Space {
    val own = last ?: Space.ROLLS
    val other = Space.entries.first { it != own }
    fun held(s: Space) = if (s == Space.ROLLS) rolls > 0 else photos > 0
    return if (!held(own) && held(other)) other else own
}

/** The single photos once `added` join them: the latest first, in the order they were picked, none twice. */
fun joined(added: List<String>, kept: List<String>): List<String> = (added + kept).distinct()

/** A single photo's tile's long side as the engine draws it, in pixels: a grid square reads sharp at three across. */
internal const val SINGLE_SIDE = 540

/** The tiles drawn ahead past either side of those in sight; twice as far, a tile is let go. */
internal const val SINGLE_REACH = 12

/** The places of `n` tiles as an eye reads the grid: those `seen` from the first, then `reach` after them, then before. */
internal fun readingOrder(n: Int, seen: IntRange, reach: Int): List<Int> =
    (seen + (seen.last + 1..seen.last + reach) + (seen.first - reach until seen.first).reversed()).filter { it in 0 until n }

/** The tiles read from the phone before the grid is ever laid: its first screen. */
private const val FIRST_SEEN = 24

private const val LISTED = "singles"
private const val TILE_QUALITY = 88

/**
 * The single photos as Home's grid shows them, each known by its file: their list, and their tiles, read at once as the
 * phone kept them, then drawn by the engine while it is `free`, whatever roll it holds. A photo's own file is never written.
 */
@Stable
class Singles internal constructor(
    private val prefs: SharedPreferences,
    private val folder: File,
    private val io: CoroutineDispatcher,
    private val free: () -> Boolean,
    private val draw: suspend (String) -> ImageBitmap?,
    private val landed: (path: String, tile: ImageBitmap, now: Boolean) -> Unit,
) {
    /** Every single photo, the latest added first, those being taken out included. */
    var paths by mutableStateOf(prefs.getString(LISTED, null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty())
        private set
    /** Whether the list is known: until then the grid shows nothing, never that there is no photo. */
    var known by mutableStateOf(prefs.contains(LISTED))
        private set
    /** The photos just taken out, listed again if it is undone. */
    var leaving by mutableStateOf<List<String>>(emptyList())
        private set
    /** The photos the grid shows. */
    val shown: List<String> by derivedStateOf { if (leaving.isEmpty()) paths else paths - leaving.toSet() }
    val tiles = mutableStateMapOf<String, ImageBitmap>()
    /** The photos the engine could not read. */
    val unread = mutableStateMapOf<String, Unit>()
    /** The tiles as the engine draws them now, and those the phone keeps none of. */
    private val fresh = mutableStateMapOf<String, Unit>()
    private val unkept = mutableStateMapOf<String, Unit>()
    /** The photos edited since their tile was drawn, and how many times each: a tile drawn meanwhile is drawn again. */
    private val changes = HashMap<String, Int>()
    private var seen by mutableStateOf(0 until FIRST_SEEN)

    /** The two workers: the phone's own tiles, read at once, and the engine's, one at a time, those in sight first. */
    internal fun start(scope: CoroutineScope) {
        scope.launch {
            while (isActive) {
                val path = snapshotFlow { next { it in tiles || it in unkept } }.filterNotNull().first()
                val tile = withContext(io) { runCatching { decoded(fileOf(path), SINGLE_SIDE) }.getOrNull() }
                if (tile == null) unkept[path] = Unit
                else if (path !in tiles && path in paths) {
                    tiles[path] = tile
                    landed(path, tile, false)
                }
            }
        }
        scope.launch {
            while (isActive) {
                val path = snapshotFlow { if (free()) next { it in fresh || it in unread } else null }.filterNotNull().first()
                val was = changes[path]
                val tile = draw(path)
                if (path !in paths || changes[path] != was) continue
                if (tile == null) unread[path] = Unit
                else {
                    tiles[path] = tile
                    fresh[path] = Unit
                    changes.remove(path)
                    landed(path, tile, true)
                    withContext(io) { keep(path, tile.asAndroidBitmap()) }
                }
            }
        }
    }

    /** The next tile to make: one with nothing to show first, so a photo just added never waits on those already there. */
    private fun next(done: (String) -> Boolean): String? {
        val all = shown
        val left = readingOrder(all.size, seen, SINGLE_REACH).map(all::get).filterNot(done)
        return left.firstOrNull { it !in tiles } ?: left.firstOrNull()
    }

    /** The tiles in sight, kept once the grid is away: those are drawn first, then those round them. */
    fun want(now: IntRange) {
        seen = now
        letGo(SINGLE_REACH)
    }

    /** The tiles far from those in sight let go: read again from the phone if come back to. */
    fun letGo(reach: Int) {
        val all = shown
        val held = all.indices.filter { all[it] in tiles }
        for (i in farTiles(held, seen, reach)) {
            tiles.remove(all[i])
            fresh.remove(all[i])
            unkept.remove(all[i])
        }
    }

    /** Whether photo `path`'s tile is the one the engine draws now. */
    fun current(path: String) = path in fresh

    /** Photo `path` as the editor left it, shown until its tile is drawn again. */
    fun show(path: String, picture: ImageBitmap) {
        changed(path)
        tiles[path] = picture
        unread.remove(path)
    }

    /** `tile`, the editor's own of photo `path`: shown here only where it was edited since, being smaller. */
    fun passed(path: String, tile: ImageBitmap) {
        if (path in changes) tiles[path] = tile
    }

    /** Photo `path` edited: its tile stays until it is drawn again. */
    fun changed(path: String) {
        changes[path] = (changes[path] ?: 0) + 1
        fresh.remove(path)
    }

    /** What could not be read asked again: a card may be back. */
    fun retry() {
        unread.clear()
    }

    /** `added` at the head of the grid at once, their tiles still to come. */
    fun join(added: List<String>) = list(joined(added, paths))

    /** The list as the engine holds it. */
    fun list(listed: List<String>) {
        val now = listed.distinct()
        known = true
        if (now == paths && prefs.contains(LISTED)) return
        val gone = paths - now.toSet()
        paths = now
        leaving = leaving.filter { it in now }
        gone.forEach { p ->
            tiles.remove(p)
            fresh.remove(p)
            unread.remove(p)
            unkept.remove(p)
            changes.remove(p)
        }
        prefs.edit().putString(LISTED, now.joinToString("\n")).apply()
    }

    /** `out` leave the grid, their files untouched. */
    fun takeOut(out: Collection<String>) {
        leaving = paths.filter { it in out }
    }

    fun undo() {
        leaving = emptyList()
    }

    /** The photos taken out leave the list for good: what the phone kept of them, for the engine to forget too. */
    internal fun settle(): List<String> {
        val out = leaving
        if (out.isEmpty()) return out
        list(paths - out.toSet())
        leaving = emptyList()
        return out
    }

    /** The file photo `path`'s tile is kept in. */
    fun fileOf(path: String) = File(folder, "${UUID.nameUUIDFromBytes(path.toByteArray())}.jpg")

    /** `picture` kept as photo `path`'s tile, written whole then renamed; off the main thread. */
    fun keep(path: String, picture: Bitmap) {
        folder.mkdirs()
        val (at, part) = fileOf(path).let { it to File(it.path + ".tmp") }
        runCatching {
            part.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, TILE_QUALITY, it) }
            part.renameTo(at)
        }
    }

    /** The tiles kept of photos no longer listed, deleted; off the main thread. */
    fun sweep(out: List<String>) = out.forEach { fileOf(it).delete() }
}
