package fr.courtillon.onimobile.roll

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.SharedPreferences
import android.os.Build

/** What the app was doing, as the record of a run keeps it: a kill is read against it at the next launch. */
enum class Doing { HOME, EDITOR, PREPARING, EXPORTING }

/**
 * What the last run's end costs the person, told by the screen that owns the moment: memory taken back (the edits
 * `kept`, or the last seconds' perhaps lost), a Prepare cut short on roll `path` (`window` when its choices reach the
 * window), or a crash.
 */
sealed interface Ended {
    data class Memory(val kept: Boolean) : Ended
    data class Prepare(val path: String, val window: Boolean) : Ended
    data object Crash : Ended
}

// `ApplicationExitInfo`'s reasons and `RunningAppProcessInfo`'s importance as plain numbers, so the rules run on the JVM.
private const val SIGNALED = 2
private const val LOW_MEMORY = 3
private const val CRASH = 4
private const val CRASH_NATIVE = 5
private const val ANR = 6
private const val INITIALIZATION_FAILURE = 7
private const val EXCESSIVE_RESOURCE_USAGE = 9
private const val USER_REQUESTED = 10
private const val USER_STOPPED = 11
private const val PACKAGE_STATE_CHANGE = 15
private const val PACKAGE_UPDATED = 16
private const val OTHER = 13
private const val MEMORY_LIMITER = 17
private const val VISIBLE = 200

private val asked = setOf(USER_REQUESTED, USER_STOPPED, PACKAGE_STATE_CHANGE, PACKAGE_UPDATED)
private val memory = setOf(LOW_MEMORY, MEMORY_LIMITER, EXCESSIVE_RESOURCE_USAGE)
private val crashed = setOf(CRASH, CRASH_NATIVE, ANR, SIGNALED, INITIALIZATION_FAILURE)

/** Why a run ended, by the system's `reason`: Android 17's first releases name their memory limit in the `description` alone. */
fun endedBy(reason: Int, description: String?): Int =
    if (reason == OTHER && description.orEmpty().startsWith("MemoryLimiter")) MEMORY_LIMITER else reason

/** The record of a run: what it was doing, on which roll. */
fun record(doing: Doing, path: String?): String = "${doing.name};${path ?: ""}"

/** Whether the run `record` tells of was left on Home: the next launch opens there. */
fun leftOnHome(record: String?): Boolean = record?.substringBefore(';') == Doing.HOME.name

/**
 * What a run that ended for `reason` at `importance`, while `record` said what it did and with edits still unwritten
 * when `dirty`, costs the person; none when nothing is to be told: the person or an update ended it, or the system let
 * go of an app in the background, which costs nothing. `window` says whether a roll's Prepare had reached its window.
 */
fun classify(reason: Int, importance: Int, record: String?, dirty: Boolean, window: (String) -> Boolean = { false }): Ended? {
    val doing = record?.substringBefore(';')?.let { runCatching { Doing.valueOf(it) }.getOrNull() }
    val path = record?.substringAfter(';', "")?.takeIf { it.isNotEmpty() }
    // A long work under way is cut short whatever the system thought of the app.
    if (reason !in asked) when (doing) {
        Doing.PREPARING -> if (path != null) return Ended.Prepare(path, window(path))
        Doing.EXPORTING -> return if (reason in crashed) Ended.Crash else Ended.Memory(!dirty)
        else -> {}
    }
    if (importance > VISIBLE) return null
    return when (reason) {
        in memory -> Ended.Memory(!dirty)
        in crashed -> Ended.Crash
        else -> null
    }
}

/** The word the log gives `reason`. */
private fun word(reason: Int): String = when (reason) {
    LOW_MEMORY -> "low memory"
    MEMORY_LIMITER -> "memory limit"
    EXCESSIVE_RESOURCE_USAGE -> "too many resources"
    CRASH -> "crash"
    CRASH_NATIVE -> "native crash"
    ANR -> "not responding"
    SIGNALED -> "signal"
    INITIALIZATION_FAILURE -> "start failed"
    else -> "reason $reason"
}

/**
 * The last run's end as the system recorded it, read once (`ended` keeps the last read): its technical words to the
 * shared log, what it costs the person handed back to be told.
 */
fun readEnded(app: Application, prefs: SharedPreferences): Ended? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    val manager = app.getSystemService(ActivityManager::class.java) ?: return null
    val last: ApplicationExitInfo = manager.getHistoricalProcessExitReasons(app.packageName, 0, 1).firstOrNull() ?: return null
    if (last.timestamp <= prefs.getLong("ended", 0L)) return null
    prefs.edit().putLong("ended", last.timestamp).apply()
    val record = prefs.getString("session", null)
    val dirty = prefs.getBoolean("dirty", false)
    val reason = endedBy(last.reason, last.description)
    val told = classify(reason, last.importance, record, dirty)
    // The roll's path stays on the phone: the log, which is shared, names only what the app was doing.
    val doing = record?.substringBefore(';') ?: "unknown"
    appendLog(app, "last run ended: ${word(reason)}, ${last.description ?: ""}, status ${last.status}, ${last.rss / 1024} MB, importance ${last.importance}, $doing, unwritten $dirty")
    return told
}
