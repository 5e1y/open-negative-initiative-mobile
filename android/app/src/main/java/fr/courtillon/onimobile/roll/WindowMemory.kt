package fr.courtillon.onimobile.roll

import android.content.SharedPreferences
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.WindowGeometry
import uniffi.oni_mobile_ffi.Window
import java.util.Locale

/** Where the window a step opens on came from: this roll's last Prepare, its photos' own edges, the roll prepared before it, or the default. */
enum class WindowSource { ROLL, FOUND, PREVIOUS, DEFAULT }

/** The measuring window each roll was last prepared with, and the last of all, so a Prepare again costs no drag. */
class WindowMemory(private val prefs: SharedPreferences) {
    /** The window to open the step on for the roll at `path`: its own, else the one `found` on its photos, else the last roll's, else the default. */
    fun read(path: String?, found: Window? = null): Pair<Window, WindowSource> {
        path?.let { parse(prefs.getString(key(it), null)) }?.let { return it to WindowSource.ROLL }
        if (found != null) return found to WindowSource.FOUND
        parse(prefs.getString(LAST, null))?.let { return it to WindowSource.PREVIOUS }
        return WindowGeometry.default to WindowSource.DEFAULT
    }

    /** `w` kept as the roll at `path`'s window and as the last of all. */
    fun write(path: String, w: Window) {
        val text = format(w)
        prefs.edit().putString(key(path), text).putString(LAST, text).apply()
    }

    companion object {
        private const val LAST = "window:last"
        // Its sides may pass the frame by this much once rounded to four decimals.
        private const val ROUNDING = 1e-4

        // Ends a window that stands on the picture's edge; one without it is an older build's, all of it read.
        private const val EDGE = "edge"

        private fun key(path: String) = "window:$path"

        /** `w` as four decimals, the same in every locale, said to stand on the picture's edge. */
        fun format(w: Window): String = listOf(w.x, w.y, w.width, w.height).joinToString(",", postfix = ",$EDGE") { String.format(Locale.ROOT, "%.4f", it) }

        /**
         * The window `text` holds if it is whole and inside the frame, each side at least the least, else null; an older
         * build's comes back widened to the one that reads the same film.
         */
        fun parse(text: String?): Window? {
            val sides = text?.removeSuffix(",$EDGE") ?: return null
            val v = sides.split(',').map { it.trim().toDoubleOrNull() ?: return null }.takeIf { it.size == 4 } ?: return null
            val (x, y, w, h) = v
            val least = DS.WindowStyle.least - ROUNDING
            if (v.any { it.isNaN() || it < 0.0 || it > 1.0 } || w < least || h < least) return null
            if (x + w > 1 + ROUNDING || y + h > 1 + ROUNDING) return null
            val window = Window(x, y, w.coerceAtMost(1 - x), h.coerceAtMost(1 - y))
            return if (sides.length < text.length) window else WindowGeometry.reading(window)
        }
    }
}
