package fr.courtillon.onimobile.roll

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import fr.courtillon.onimobile.ds.PocketLook
import kotlin.random.Random

/**
 * The pocket each roll wears wherever it is shown, kept in prefs `pocket:$path`: drawn at random the first time a roll is
 * seen and kept from then on (owner, 2026-12-22), so it changes by the person's hand alone.
 */
class PocketLooks(private val prefs: SharedPreferences, private val by: Random = Random) {
    /** Counted up as a look is changed, so the pockets on screen follow. */
    private var changes by mutableIntStateOf(0)

    fun of(path: String): PocketLook {
        changes
        return PocketLook.parse(prefs.getString(key(path), null)) ?: PocketLook.drawn(by).also { keep(path, it) }
    }

    fun set(path: String, look: PocketLook) {
        keep(path, look)
        changes++
    }

    private fun keep(path: String, look: PocketLook) = prefs.edit().putString(key(path), look.text()).apply()
    private fun key(path: String) = "pocket:$path"
}
