package fr.courtillon.onimobile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import fr.courtillon.onimobile.roll.ExportJob
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.roll.coverOf
import fr.courtillon.onimobile.ui.chooser
import fr.courtillon.onimobile.ui.viewer
import java.io.File

/** What an export says outside the app: how far it stands while it runs, and its end when no screen of the app shows it. */
object ExportNotices {
    /** The extra of the intent a notification opens the app with: the export's roll, its sheet open. */
    const val EXTRA_EXPORT = "fr.courtillon.onimobile.EXPORT"
    const val ONGOING = 1
    private const val ENDED = 3
    private const val WORK = "work"
    private const val DONE = "done"
    /** The longest side the end's picture is decoded at: a notification shows it no larger. */
    private const val PICTURE_SIDE = 1024
    private val held = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /** Work under way stays quiet; an export done may sound as the person's settings have it. */
    fun channels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(WORK, context.getString(R.string.work_channel), NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(DONE, context.getString(R.string.done_channel), NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** The app brought back on the export's roll, its sheet open. */
    private fun open(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).putExtra(EXTRA_EXPORT, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        held,
    )

    /** The service's notification: export `job`'s photo in flight, its count and Stop, or work that tells no count. */
    fun ongoing(context: Context, job: ExportJob?): Notification {
        val builder = Notification.Builder(context, WORK).setSmallIcon(R.mipmap.ic_launcher).setOngoing(true).setOnlyAlertOnce(true)
        if (job == null) return builder.setContentTitle(context.getString(R.string.app_name)).setContentText(context.getString(R.string.working)).build()
        val done = (job.progress?.takeIf { it.running }?.done?.toInt() ?: 0).coerceIn(0, job.total)
        val at = done.coerceAtMost(job.total - 1)
        val stop = PendingIntent.getService(context, 0, Intent(context, WorkingService::class.java).setAction(WorkingService.ACTION_STOP), held)
        val photo = job.progress?.at?.toInt() ?: job.indices[at].toInt()
        return builder
            .setContentTitle(context.getString(R.string.exporting_photo, at + 1, job.total))
            .setContentText(job.roll)
            .setProgress(job.total, done, false)
            .setLargeIcon(Exports.tile(photo))
            .setContentIntent(open(context))
            .addAction(Notification.Action.Builder(null as Icon?, context.getString(R.string.stop), stop).build())
            .build()
    }

    /** Export `job`'s end told when no screen of the app is there to show it, off the main thread: it reads the disk. */
    fun ended(context: Context, job: ExportJob) {
        if (WorkingService.front) return
        channels(context)
        val files = job.ended?.files.orEmpty().map(::File).filter { it.isFile }
        val title = when {
            job.failed != null -> context.getString(R.string.export_failed_at, files.size, job.total)
            job.halted -> context.getString(R.string.export_stopped_at, files.size, job.total)
            job.sheet -> context.getString(R.string.sheet_developed)
            job.whole -> context.getString(R.string.roll_developed)
            else -> context.getString(R.string.photo_developed)
        }
        val text = if (job.halted || job.sheet) job.roll else context.resources.getQuantityString(R.plurals.photos_ready, files.size, files.size)
        val builder = Notification.Builder(context, DONE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(open(context))
        picture(context, job, files)?.let {
            builder.setLargeIcon(it).setStyle(Notification.BigPictureStyle().bigPicture(it).bigLargeIcon(null as Bitmap?))
        }
        // Each key opens its app straight from the notification: the chooser and the Gallery are activities themselves.
        chooser(context, files)?.let {
            builder.addAction(Notification.Action.Builder(null as Icon?, context.getString(R.string.share), PendingIntent.getActivity(context, 1, it, held)).build())
        }
        files.firstOrNull()?.let { viewer(context, it) }?.let {
            builder.addAction(Notification.Action.Builder(null as Icon?, context.getString(R.string.view), PendingIntent.getActivity(context, 2, it, held)).build())
        }
        context.getSystemService(NotificationManager::class.java).notify(ENDED, builder.build())
    }

    /** The picture an end shows: the lone photo or the contact sheet as it was written, else the roll's cover, else a strip tile. */
    private fun picture(context: Context, job: ExportJob, files: List<File>): Bitmap? {
        val lone = files.singleOrNull()?.takeIf { (!job.whole || job.sheet) && job.jpeg }
        val cover = File(coverOf(context, job.folder), "0.jpg")
        return listOfNotNull(lone, cover).firstNotNullOfOrNull(::decoded) ?: job.indices.firstNotNullOfOrNull { Exports.tile(it.toInt()) }
    }

    /** `file` decoded no larger than a notification shows it; none for a file missing or unread. */
    private fun decoded(file: File): Bitmap? {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > PICTURE_SIDE) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
