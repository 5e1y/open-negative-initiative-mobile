package fr.courtillon.onimobile.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.Opening
import kotlinx.coroutines.delay

/** How far a wait has come: nothing yet, the pressed thing working, a Stop offered, then words. */
enum class WaitPhase(val at: Long) {
    NONE(0),
    SHOWN(DS.Motion.waitMs),
    STOP(DS.Motion.stopAfterMs),
    WORDS(DS.Motion.wordsAfterMs),
}

/** The phase a wait is in `elapsedMs` after it began. */
fun waitPhase(elapsedMs: Long): WaitPhase = WaitPhase.entries.lastOrNull { elapsedMs >= it.at } ?: WaitPhase.NONE

/** An open as Home shows it: the roll, how far its wait has come, and whether it runs still or its signs linger. */
class Wait(val opening: Opening, val phase: WaitPhase, val live: Boolean) {
    val shown get() = phase >= WaitPhase.SHOWN

    /** Whether `path`'s cover is the one held: the hero or a card, pressed. */
    fun holds(path: String) = opening.from.let { it == From.HERO || it == From.CARD } && opening.path == path

    /** Whether the key is the one working. */
    val keyed get() = opening.from == From.KEY && shown

    /** Whether a Stop is offered now. */
    val stoppable get() = live && phase >= WaitPhase.STOP
}

/** The clock a wait's phases are read on, and the open whose signs stay their least time once it has ended. */
class Waits {
    var now by mutableLongStateOf(SystemClock.uptimeMillis())
    var kept by mutableStateOf<Opening?>(null)

    /** `opening` as shown, its clock ticking at each phase; once it ends, its signs kept `holdMs` at least. */
    @Composable
    fun of(opening: Opening?): Wait? {
        LaunchedEffect(opening) {
            if (opening != null) {
                kept = opening
                while (true) {
                    now = SystemClock.uptimeMillis()
                    val next = WaitPhase.entries.firstOrNull { it.at > now - opening.since } ?: break
                    delay(opening.since + next.at - now)
                }
            } else {
                val ended = kept ?: return@LaunchedEffect
                val phase = waitPhase(now - ended.since)
                if (phase != WaitPhase.NONE) delay(ended.since + phase.at + DS.Motion.holdMs - SystemClock.uptimeMillis())
                kept = null
            }
        }
        val shown = opening ?: kept ?: return null
        return Wait(shown, waitPhase(now - shown.since), opening != null)
    }
}
