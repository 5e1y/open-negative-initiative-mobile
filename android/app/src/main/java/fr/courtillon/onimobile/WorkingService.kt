package fr.courtillon.onimobile

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import fr.courtillon.onimobile.roll.Exports
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Holds the process in the foreground while a Prepare or an export runs, so the system neither caches nor freezes it.
 * An export's notification is its own: how far it stands and Stop, the processor held awake under a sleeping screen.
 */
class WorkingService : Service() {
    private val scope = MainScope()
    private var awake: PowerManager.WakeLock? = null
    /** What the notification last said and when, so it is posted again only once that changes, never in a flurry. */
    private var said: Any? = null
    private var posted = 0L
    private var pending: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Exports.stop()
            // The notification's Stop reaches a service already up; one started by it alone has nothing to hold.
            if (running !== this) stopSelf()
            return START_NOT_STICKY
        }
        ExportNotices.channels(this)
        // The system asks for the foreground before anything else; work already over then ends it at once.
        said = state()
        posted = SystemClock.elapsedRealtime()
        startForeground(ExportNotices.ONGOING, ExportNotices.ongoing(this, exporting()), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (wanted.isNotEmpty()) {
            running = this
            hold()
        } else end(this)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (running === this) running = null
        scope.cancel()
        awake?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    /** The export the notification tells, when one is why the service runs. */
    private fun exporting() = Exports.job?.takeIf { it.running && Reason.EXPORT in wanted }

    /** What the notification shows of the work: an export's photo in flight and its count, else nothing that moves. */
    private fun state(): Any? = exporting()?.let { Triple(it.began, it.progress?.done, it.progress?.at) }

    /** The processor kept awake while an export runs, for a while each time it moves: one that hangs lets go by itself. */
    private fun hold() {
        if (exporting() != null) {
            val lock = awake ?: getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "oni:export")
                .apply { setReferenceCounted(false) }.also { awake = it }
            lock.acquire(AWAKE_MS)
        } else awake?.takeIf { it.isHeld }?.release()
    }

    /** The notification brought up to the work, at most once every `THROTTLE_MS`: the system drops faster updates. */
    private fun refresh() {
        hold()
        if (state() == said || pending?.isActive == true) return
        val wait = THROTTLE_MS - (SystemClock.elapsedRealtime() - posted)
        if (wait <= 0) post() else pending = scope.launch {
            delay(wait)
            post()
        }
    }

    private fun post() {
        if (running !== this) return
        said = state()
        posted = SystemClock.elapsedRealtime()
        getSystemService(NotificationManager::class.java).notify(ExportNotices.ONGOING, ExportNotices.ongoing(this, exporting()))
    }

    /** Why the process is held: a Prepare the screen runs, an export that outlives the screen. */
    enum class Reason { PREPARE, EXPORT }

    companion object {
        const val ACTION_STOP = "fr.courtillon.onimobile.STOP_EXPORT"
        private const val THROTTLE_MS = 500L
        private const val AWAKE_MS = 10 * 60_000L

        /** The work still running, read as the service starts; set and read on the main thread alone. */
        var wanted: Set<Reason> = emptySet()
            private set

        /** Whether the app's screen is up and in the hand: an export's end is then seen on it, not notified. */
        var front = false

        /** The service once in the foreground: only then may it be stopped without the system ending the app. */
        private var running: WorkingService? = null

        /** `reason` holds the process from now; its owner then starts the service in the foreground. */
        fun want(reason: Reason) {
            wanted = wanted + reason
            running?.refresh()
        }

        /** `reason` is over: the service ends with the last one, else tells what is left. */
        fun release(reason: Reason) {
            wanted = wanted - reason
            if (wanted.isEmpty()) running?.let(::end) else running?.refresh()
        }

        /** The export moved: its notification follows. */
        fun told() {
            running?.refresh()
        }

        private fun end(service: WorkingService) {
            if (running === service) running = null
            service.stopForeground(STOP_FOREGROUND_REMOVE)
            service.stopSelf()
        }
    }
}
