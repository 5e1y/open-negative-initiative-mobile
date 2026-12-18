package fr.courtillon.onimobile.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.roll.Cause

/** A failed write's cause in plain words: its headline, and the way on that fits it (`way` its key, `go` its act). */
internal class CauseWords(val head: String, val way: String?, val go: (() -> Unit)?)

/** What the person reads for `cause`; none when the cause is unknown and the photo's own words are said instead. */
@Composable
internal fun causeWords(cause: Cause): CauseWords? {
    val context = LocalContext.current
    return when (cause) {
        Cause.ROOM -> CauseWords(stringResource(R.string.cause_room), stringResource(R.string.free_space)) {
            open(context, Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
        }
        Cause.REFUSED -> CauseWords(stringResource(R.string.ending_failed_folder), stringResource(R.string.open_settings)) {
            val own = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            if (!open(context, own)) open(context, Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
        Cause.GONE -> CauseWords(stringResource(R.string.roll_moved), null, null)
        Cause.READ_ONLY -> CauseWords(stringResource(R.string.ending_read_only), null, null)
        Cause.UNKNOWN -> null
    }
}

/** `intent` started as a task of its own; false where no app takes it. */
private fun open(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}
