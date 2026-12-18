package fr.courtillon.onimobile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import fr.courtillon.onimobile.roll.Clock
import fr.courtillon.onimobile.roll.Estimate
import fr.courtillon.onimobile.roll.FrameRun
import fr.courtillon.onimobile.roll.noticeText
import fr.courtillon.onimobile.roll.words
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * Holds the process in the foreground while a Prepare or an export runs, so the system neither caches nor freezes it;
 * its notification says the Prepare's count and finish as the screen says them, from the same run.
 */
class WorkingService : Service() {
    private val scope = MainScope()
    private var following: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        channels(this)
        val s = source
        // The system asks for the foreground before anything else; work already over then ends it at once.
        startForeground(ONGOING, notice(s?.run?.value, s?.readyBy?.value ?: Estimate.Idle), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (wanted) {
            running = this
            if (s != null && following == null) following = follow(s)
        } else end(this)
        return START_NOT_STICKY
    }

    /** The notification kept to the run, at most once in `noticeMs`; its end told at once, never throttled. */
    private fun follow(s: Source) = scope.launch {
        val manager = getSystemService(NotificationManager::class.java)
        launch {
            combine(s.run, s.readyBy) { r, e -> r to e }.conflate().collect { (r, e) ->
                manager.notify(ONGOING, notice(r, e))
                delay(NOTICE_MS)
            }
        }
        seen = s.run.value
        s.run.collect(::told)
    }

    /** The run as last seen: its end is told once, and a run already over when the service began is not told again. */
    private var seen: FrameRun? = null

    private fun told(r: FrameRun?) {
        val last = seen
        seen = r
        if (r != null && r.over && r !== last && last?.over != true) ended(r, source?.name().orEmpty())
    }

    /** The ongoing notice: the roll's name, its count and finish, the bar, and a key that asks before it stops. */
    private fun notice(r: FrameRun?, e: Estimate): Notification {
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_oni)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(opening(this, OPEN, false))
            .setContentTitle(source?.name()?.takeIf { it.isNotEmpty() } ?: getString(R.string.app_name))
        if (r == null || r.over) return b.setContentText(getString(R.string.working)).build()
        val text = noticeText(r, e.readAt(SystemClock.elapsedRealtime()), words(), Clock.of(this), System.currentTimeMillis())
        return b.setContentText(text)
            .setProgress(r.total, r.done, !r.begun)
            .addAction(0, getString(R.string.notif_stop_action), opening(this, ASK, true))
            .build()
    }

    /** A run ended while the app was away: a roll ready or a Prepare failed is said; a stop the person asked is not. */
    private fun ended(r: FrameRun, name: String) {
        if (visible || r.stopped) return
        val b = NotificationCompat.Builder(this, DONE)
            .setSmallIcon(R.drawable.ic_oni)
            .setAutoCancel(true)
            .setContentIntent(opening(this, OPEN, false))
        if (r.finished) b.setContentTitle(name).setContentText(resources.getQuantityString(R.plurals.notif_ready, r.total, r.total))
        else b.setContentTitle(getString(R.string.notif_failed)).setContentText(name)
        getSystemService(NotificationManager::class.java).notify(ENDED, b.build())
    }

    override fun onDestroy() {
        if (running === this) running = null
        scope.cancel()
        super.onDestroy()
    }

    /** The run a notification follows, and the roll's name it is titled with. */
    class Source(val run: StateFlow<FrameRun?>, val readyBy: StateFlow<Estimate>, val name: () -> String)

    companion object {
        private const val CHANNEL = "work"
        private const val DONE = "done"
        private const val ONGOING = 1
        const val ENDED = 2
        private const val NOTICE_MS = 2_000L
        private const val OPEN = 0
        private const val ASK = 1

        /** The extra that opens the app on the stop's question, never stopping by itself. */
        const val ASK_STOP = "fr.courtillon.onimobile.ASK_STOP"

        /** The run the notification follows, set by the activity. */
        var source: Source? = null

        /** Whether the app is on screen: a run ending while it is away is told by a notification. */
        var visible = false

        /** Whether work still runs, read as the service starts; set and read on the main thread alone. */
        var wanted = false
            set(value) {
                field = value
                if (!value) running?.let(::end)
            }

        /** The service once in the foreground: only then may it be stopped without the system ending the app. */
        private var running: WorkingService? = null

        private fun end(service: WorkingService) {
            if (running === service) running = null
            // An end the collector has not reached yet is told before the service goes.
            if (service.following != null) source?.run?.value?.let(service::told)
            service.following?.cancel()
            service.following = null
            service.stopForeground(STOP_FOREGROUND_REMOVE)
            service.stopSelf()
        }

        private fun channels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW))
            manager.createNotificationChannel(NotificationChannel(DONE, context.getString(R.string.notif_done_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }

        /** The app brought back as it was left, asking before a stop where `ask`. */
        private fun opening(context: Context, code: Int, ask: Boolean): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (ask) intent.putExtra(ASK_STOP, true)
            return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}
