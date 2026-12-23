package fr.courtillon.onimobile.roll

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.nio.file.Files
import java.nio.file.Path

/**
 * The extensions the engine reads a photo from, lower case: a mirror of `IMAGE_EXTENSIONS` in
 * `crates/oni-library/src/library.rs` of the Rust repository, which lists a roll's photos.
 */
val READABLE = setOf(
    "jpg", "jpeg", "jpe", "jfif", "png", "tif", "tiff", "gif", "bmp", "ico", "icns", "heic", "heics", "heif", "hif",
    "avif", "webp", "jp2", "j2k", "jpf", "jpx", "jpm", "psd", "tga", "exr", "hdr", "pbm", "pgm", "ppm", "pnm", "pict",
    "pct", "pic", "sgi", "svg", "dds", "ktx", "astc", "xbm", "dng", "cr2", "cr3", "crw", "nef", "nrw", "arw", "srf",
    "sr2", "rw2", "raw", "rwl", "orf", "raf", "pef", "srw", "3fr", "fff", "iiq", "mos", "mrw", "x3f", "erf", "kdc",
    "dcr", "mef", "dcs", "gpr",
)

/** The folder the engine's export writes in, inside the roll's own. */
const val EXPORTS = "exports"

/** How long a look may take and how many entries it reads, so a huge or slow folder never holds an open. */
private const val LOOK_MS = 200L
private const val LOOK_ENTRIES = 400
/** The extensions a look counts, the commonest first. */
private const val FOUND = 3

/**
 * What a folder picked holds, one level deep: whether it is a roll's `exports` beside its scans, its direct subfolders
 * holding a readable scan in natural order, and its three commonest kinds by their names (PDF, XMP); `read` false when
 * the look failed.
 */
data class Look(
    val exportsParent: Boolean,
    val inner: List<String>,
    val found: Map<String, Int>,
    val read: Boolean = true,
)

/** A look at `path` off the main thread, given up after `LOOK_MS` as unread. */
suspend fun look(path: String): Look =
    withTimeoutOrNull(LOOK_MS) { runInterruptible(Dispatchers.IO) { runCatching { looked(File(path)) }.getOrNull() } }
        ?: Look(exportsParent = false, inner = emptyList(), found = emptyMap(), read = false)

/** The look itself, at most `LOOK_ENTRIES` entries read across the folder, its subfolders and its parent. */
internal fun looked(folder: File): Look {
    var left = LOOK_ENTRIES
    // Each entry of `dir` in turn while the budget lasts, `stop` ending the walk early.
    fun walk(dir: Path, each: (Path) -> Boolean) {
        runCatching {
            Files.newDirectoryStream(dir).use { entries ->
                for (entry in entries) {
                    if (left <= 0) return@use
                    left--
                    if (!each(entry)) return@use
                }
            }
        }
    }
    fun holdsScan(dir: Path): Boolean {
        var found = false
        walk(dir) { e ->
            found = Files.isRegularFile(e) && readable(e)
            !found
        }
        return found
    }
    val counts = mutableMapOf<String, Int>()
    val dirs = mutableListOf<Path>()
    walk(folder.toPath()) { e ->
        val name = e.fileName.toString()
        when {
            name.startsWith(".") -> {}
            Files.isDirectory(e) -> dirs.add(e)
            // A kind is named as people write it, in capitals, whatever case the file was given.
            else -> name.substringAfterLast('.', "").takeIf { it.isNotEmpty() }?.let { counts.merge(it.uppercase(Locale.ROOT), 1, Int::plus) }
        }
        true
    }
    val parent = folder.parentFile
    val exportsParent = folder.name.equals(EXPORTS, ignoreCase = true) && parent != null && holdsScan(parent.toPath())
    val inner = dirs.filter { holdsScan(it) }.map { it.fileName.toString() }.sortedWith(Natural)
    val found = counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(FOUND).associate { it.key to it.value }
    return Look(exportsParent, inner, found)
}

/** A scan by its name; a hidden file is none, as a Mac's `._` twin of a photo, which holds no picture. */
internal fun readable(file: Path): Boolean =
    file.fileName.toString().let { !it.startsWith(".") && it.substringAfterLast('.', "").lowercase() in READABLE }

/** Names in the order a person counts them: "Roll 2" before "Roll 10", case aside. */
object Natural : Comparator<String> {
    private val parts = Regex("\\d+|\\D+")

    override fun compare(a: String, b: String): Int = compare(a, split(a), b, split(b))

    /** `paths` in that order of their names, each name split once: a camera's folder holds thousands. */
    fun files(paths: List<String>): List<String> =
        paths.map { p -> p.substringAfterLast('/').let { Triple(p, it, split(it)) } }.sortedWith { a, b -> compare(a.second, a.third, b.second, b.third) }.map { it.first }

    private fun split(name: String): List<String> = parts.findAll(name.lowercase()).map { it.value }.toList()

    private fun compare(a: String, x: List<String>, b: String, y: List<String>): Int {
        for (i in 0 until minOf(x.size, y.size)) {
            val (p, q) = x[i] to y[i]
            val c = if (p[0].isDigit() && q[0].isDigit()) {
                p.trimStart('0').length.compareTo(q.trimStart('0').length).takeIf { it != 0 } ?: p.trimStart('0').compareTo(q.trimStart('0'))
            } else p.compareTo(q)
            if (c != 0) return c
        }
        return x.size.compareTo(y.size).takeIf { it != 0 } ?: a.compareTo(b)
    }
}

/** A fix an open made on its own, which the notice capsule says: the roll beside its exports, or the one roll inside. */
sealed interface Fix {
    object Exports : Fix
    data class Inner(val name: String) : Fix
}

/** Where an open of a folder went: a roll opened, a folder of rolls, nothing readable, or the engine refused. */
sealed interface Route<out R> {
    data class Open<R>(val path: String, val roll: R, val fix: Fix?) : Route<R>
    data class Rolls(val count: Int) : Route<Nothing>
    data class Empty(val look: Look) : Route<Nothing>
    object Refused : Route<Nothing>
}

/**
 * Where an open of `path` goes. An `exports` folder opens its roll before the engine sees it, since it would take the
 * exported JPEGs for a roll; then the folder's own photos; then its one roll inside; else a slip. `open` is the engine's.
 */
suspend fun <R> route(path: String, look: suspend (String) -> Look, open: suspend (String) -> R?, photos: (R) -> Int): Route<R> {
    val seen = look(path)
    val parent = File(path).parent
    if (seen.exportsParent && parent != null) {
        val r = open(parent) ?: return Route.Refused
        if (photos(r) > 0) return Route.Open(parent, r, Fix.Exports)
    }
    val r = open(path) ?: return Route.Refused
    if (photos(r) > 0) return Route.Open(path, r, null)
    return when {
        seen.inner.size == 1 -> {
            val inside = File(path, seen.inner[0]).path
            val i = open(inside) ?: return Route.Refused
            if (photos(i) > 0) Route.Open(inside, i, Fix.Inner(seen.inner[0])) else Route.Empty(seen)
        }
        seen.inner.size >= 2 -> Route.Rolls(seen.inner.size)
        else -> Route.Empty(seen)
    }
}
