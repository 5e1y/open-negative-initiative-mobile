package fr.courtillon.onimobile.roll

import android.content.Context
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Where the JPEG copies of TIFFs being shared lie: the one folder of the app's cache another app is lent. */
fun shareDir(context: Context): File = File(context.cacheDir, "share")

private val swept = AtomicBoolean(false)

/** The last run's copies deleted, once a process and off the main thread: no app handed one still reads it. */
fun sweepShared(context: Context) {
    if (!swept.compareAndSet(false, true)) return
    val dir = shareDir(context)
    Thread { dir.deleteRecursively() }.start()
}
