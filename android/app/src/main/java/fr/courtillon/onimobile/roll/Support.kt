package fr.courtillon.onimobile.roll

import android.content.Context
import android.util.Log
import java.io.File
import java.util.concurrent.Executors

/** The engine's support folder: its log, its stocks' data, what it keeps between runs. */
fun supportDir(context: Context): File = File(context.filesDir, "support")

/** The engine's log, which the app adds to and the error dialog shares: one file tells a fault whole. */
fun logFile(context: Context): File = File(supportDir(context), "Logs/oni.log")

// The app's lines written in their order on a thread of their own: the caller, the screen's often, never waits on the disk.
private val writer = Executors.newSingleThreadExecutor { Thread(it, "oni-log").apply { isDaemon = true } }

/** `line` added to the log, its folder made first if the engine has not written yet; a failure goes to Logcat. */
fun appendLog(context: Context, line: String) {
    val log = logFile(context)
    writer.execute {
        runCatching {
            log.parentFile?.mkdirs()
            log.appendText(line + "\n")
        }.onFailure { Log.w("ONI", "log not written", it) }
    }
}
