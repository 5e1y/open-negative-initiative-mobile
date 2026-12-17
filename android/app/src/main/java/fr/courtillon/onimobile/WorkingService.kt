package fr.courtillon.onimobile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

/** Holds the process in the foreground while a Prepare or an export runs, so the system neither caches nor freezes it. */
class WorkingService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW))
        val notice = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.working))
            .setOngoing(true)
            .build()
        // The system asks for the foreground before anything else; work already over then ends it at once.
        startForeground(1, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (wanted) running = this else end(this)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (running === this) running = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "work"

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
            service.stopForeground(STOP_FOREGROUND_REMOVE)
            service.stopSelf()
        }
    }
}
