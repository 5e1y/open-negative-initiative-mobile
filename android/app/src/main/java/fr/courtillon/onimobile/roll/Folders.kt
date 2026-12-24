package fr.courtillon.onimobile.roll

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/** A disk by the `name` a person knows it by and its `root`: the phone's `own` storage, or one plugged in, `out` once it no longer is. */
data class Drive(val name: String, val root: String, val own: Boolean = false, val out: Boolean = false)

/** What a folder holds, told on its row: its photos counted, the first of them in the grid's order, its folders counted. */
data class Glance(val photos: Int, val first: List<String>, val folders: Int) {
    val empty: Boolean get() = photos == 0 && folders == 0
}

/** The folder on screen: its `folders`, then its `photos`, each a path in the order shown; `out` where its disk is unplugged. */
class FolderView(val path: String, val folders: List<String>, val photos: List<String>, val out: Boolean = false) {
    internal val places: Map<String, Int> by lazy { photos.withIndex().associate { (i, p) -> p to i } }
}

/** The prints fanned on a folder's row. */
internal const val FANNED = 3
/** A photo's long side as the chooser draws it, in pixels: a third of a phone's width. */
internal const val PRINT_SIDE = 360
/** The files read at once, the pictures kept, and how long the rows wait for their counts so they come whole. */
internal const val READERS = 3
private const val KEPT = 160
private const val GLANCE_MS = 250L
/** What the system keeps for the apps, at a disk's root: no photo of the person's. */
private const val SYSTEM = "Android"
/** The camera's folder on every phone, whose latest photo is the one looked for. */
private const val CAMERA = "DCIM"

/** The folders and the photos in `folder`, hidden ones left out; none where it can't be read. No photo is asked for more than its name. */
private fun entries(folder: File): Pair<List<Path>, List<String>>? = runCatching {
    val dirs = mutableListOf<Path>()
    val photos = mutableListOf<String>()
    Files.newDirectoryStream(folder.toPath()).use { all ->
        for (e in all) {
            val name = e.fileName.toString()
            when {
                name.startsWith(".") || name.endsWith(".json") -> {}
                readable(e) -> photos.add(e.toString())
                Files.isDirectory(e) -> dirs.add(e)
            }
        }
    }
    // A roll's own exports are beside its scans: what they came from is chosen, never them.
    (if (photos.isEmpty()) dirs else dirs.filterNot { it.fileName.toString().equals(EXPORTS, ignoreCase = true) }) to photos
}.getOrNull()

/** `photos` of `folder` in the order a person counts them; those of the phone's own camera, the latest first. */
private fun ordered(folder: File, on: Drive, photos: List<String>): List<String> =
    Natural.files(photos).let { if (on.own && folder.path.within("${on.root}/$CAMERA")) it.reversed() else it }

/** What the row of `folder`, `on` its disk, tells of it: nothing for one that can't be read. */
internal fun glanced(folder: File, on: Drive): Glance {
    val (dirs, photos) = entries(folder) ?: return Glance(0, emptyList(), 0)
    return Glance(photos.size, ordered(folder, on, photos).take(FANNED), dirs.size)
}

/** `folder`, `on` its disk, as it is laid; none where it can't be read. */
internal fun shelved(folder: File, on: Drive): FolderView? {
    val (dirs, photos) = entries(folder) ?: return null
    val shown = if (folder.path == on.root) dirs.filterNot { it.fileName.toString() == SYSTEM } else dirs
    return FolderView(folder.path, Natural.files(shown.map { it.toString() }), ordered(folder, on, photos))
}

/**
 * ONI's own way through the phone's folders: a tap goes into one, a photo opens alone, several are picked, or the folder
 * opens as a roll. Every file is read where it lies, by its name first, its picture once it is in sight.
 */
@Stable
class Folders internal constructor(
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val disks: () -> List<Drive>,
    private val draw: suspend (String) -> ImageBitmap?,
) {
    /** Whether the chooser is up; `whole`, it may open a folder as a roll, else photos alone. */
    var open by mutableStateOf(false)
        private set
    var whole by mutableStateOf(true)
        private set
    /** The disks, the unplugged one the chooser stood on kept among them. */
    var drives by mutableStateOf<List<Drive>>(emptyList())
        private set
    var shelf by mutableStateOf<FolderView?>(null)
        private set
    /** The folder asked for, still being read. */
    var asked by mutableStateOf<String?>(null)
        private set
    val glances = mutableStateMapOf<String, Glance>()
    val pictures = mutableStateMapOf<String, ImageBitmap>()
    /** The photos picked, whatever the order of the taps: they open in the grid's. */
    var picked by mutableStateOf(emptySet<String>())
        private set
    /** The files that hold no picture, and those being read. */
    private val blank = mutableStateMapOf<String, Unit>()
    private val taken = mutableStateMapOf<String, Unit>()
    /** The pictures in the order they came, the first let go first. */
    private val order = ArrayDeque<String>()
    private val seen = mutableStateListOf<String>()
    private var going: Job? = null
    private var reading: Job? = null

    /** The disk the shelf lies on. */
    val drive: Drive? get() = shelf?.let { on(it.path) }

    /** Whether a folder lies over this one, on its disk; none does while that is unplugged. */
    val deep: Boolean get() = shelf?.let { s -> !s.out && drive?.let { s.path != it.root } == true } == true

    /** The files whose pictures are due, the first in sight first: the rows' prints, the tiles, then the tiles round them. */
    private val due: List<String> by derivedStateOf {
        val s = shelf ?: return@derivedStateOf emptyList()
        val at = seen.mapNotNull { s.places[it] }
        val rows = seen.filter { it !in s.places }.flatMap { glances[it]?.first.orEmpty() }
        rows + if (at.isEmpty()) emptyList() else readingOrder(s.photos.size, at.min()..at.max(), SINGLE_REACH).map(s.photos::get)
    }

    /** The chooser raised at `at`, or the nearest folder over it still there. */
    fun ask(at: String?, whole: Boolean) {
        this.whole = whole
        open = true
        glances.clear()
        blank.clear()
        seen.clear()
        shelf = null
        reading?.cancel()
        reading = scope.launch { repeat(READERS) { launch { read() } } }
        go(at)
    }

    /** Put away; its pictures stay until it is out of sight. */
    fun close() {
        open = false
        asked = null
        going?.cancel()
        reading?.cancel()
        taken.clear()
    }

    /** What it held let go, once it is out of sight. */
    fun forget() {
        if (open) return
        pictures.clear()
        order.clear()
        shelf = null
        picked = emptySet()
    }

    /** To the folder `path`; the last one stays in sight until this one is read. */
    fun go(path: String?) {
        going?.cancel()
        asked = path
        going = scope.launch {
            val now = withContext(io) { disks() }
            val at = path ?: now.firstOrNull()?.root ?: return@launch
            val on = now.firstOrNull { at.within(it.root) }
            drives = if (on == null) listOf(lost(at)) + now else now
            val next = if (on == null) FolderView(at, emptyList(), emptyList(), out = true) else withContext(io) { nearest(at, on) }
            // The rows wait a moment for their counts, so those that hold nothing never show.
            val counting = scope.launch {
                on ?: return@launch
                next.folders.filter { it !in glances }.chunked((next.folders.size / READERS).coerceAtLeast(1)).forEach { some ->
                    launch { for (f in some) glances[f] = withContext(io) { glanced(File(f), on) } }
                }
            }
            withTimeoutOrNull(GLANCE_MS) { counting.join() }
            // The same folder looked at again, a disk come or gone, keeps the picks still in it.
            picked = if (next.path == shelf?.path) picked intersect next.photos.toSet() else emptySet()
            seen.clear()
            shelf = FolderView(next.path, next.folders.filterNot { glances[it]?.empty == true }, next.photos, next.out)
            asked = null
        }
    }

    /** What Back does here: the picks let go, else the folder over this one; false at a disk's root. */
    fun up(): Boolean {
        when {
            picked.isNotEmpty() -> picked = emptySet()
            deep -> go(File(shelf!!.path).parent)
            else -> return false
        }
        return true
    }

    /** Another disk's root. */
    fun turnTo(d: Drive) {
        if (d.root != drive?.root) go(d.root)
    }

    /** A disk plugged in or taken out: the folder in sight looked at again. */
    fun look() {
        val s = shelf?.takeIf { open } ?: return
        scope.launch {
            val now = withContext(io) { disks() }
            if (now == drives.filterNot { it.out } && s.out == now.none { s.path.within(it.root) }) return@launch
            glances.clear()
            blank.clear()
            go(s.path)
        }
    }

    fun pick(path: String) {
        picked = if (path in picked) picked - path else picked + path
    }

    /** The photos to open: those picked, in the grid's order. */
    fun chosen(): List<String> = shelf?.photos.orEmpty().filter { it in picked }

    /** What stands in sight, folders and photos by their paths. */
    fun sight(paths: List<String>) {
        if (paths == seen.toList()) return
        seen.clear()
        seen.addAll(paths)
    }

    /** Whether the photo at `path` is being read. */
    fun reads(path: String): Boolean = path in taken

    private fun on(path: String): Drive? = drives.firstOrNull { path.within(it.root) }

    /** The disk `path` lay on, no longer there: by the name it had, if it was seen. */
    private fun lost(path: String): Drive =
        on(path)?.copy(out = true) ?: Drive("", path.split('/').take(ROOT_DEPTH).joinToString("/"), out = true)

    /** `path` or the first folder over it that can be read, its disk's root at last, even unread. */
    private fun nearest(path: String, on: Drive): FolderView =
        generateSequence(File(path)) { it.parentFile }.takeWhile { it.path.within(on.root) }.firstNotNullOfOrNull { shelved(it, on) }
            ?: FolderView(on.root, emptyList(), emptyList())

    /** One reader: the next picture due, one at a time. */
    private suspend fun read() {
        while (scope.isActive) {
            val path = snapshotFlow { due.firstOrNull { it !in pictures && it !in blank && it !in taken } }.filterNotNull().first()
            // Another reader told of the same file took it first.
            if (path in taken) continue
            taken[path] = Unit
            val picture = draw(path)
            taken.remove(path)
            if (picture == null) blank[path] = Unit else keep(path, picture)
        }
    }

    private fun keep(path: String, picture: ImageBitmap) {
        if (pictures.put(path, picture) == null) order += path
        if (order.size <= KEPT) return
        val wanted = due.toSet()
        order.firstOrNull { it !in wanted }?.let {
            order -= it
            pictures.remove(it)
        }
    }

    private companion object {
        /** A disk's root as Android mounts it: `/storage/` and its name. */
        const val ROOT_DEPTH = 3
    }
}

/** Whether this path is `root` or lies in it. */
private fun String.within(root: String): Boolean = this == root || startsWith("$root/")
