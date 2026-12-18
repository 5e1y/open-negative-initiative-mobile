package fr.courtillon.onimobile.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import fr.courtillon.onimobile.roll.logFile
import java.io.File

/** A file of the app or of shared storage as another app may read it, through the app's own provider. */
private fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

private fun typeOf(file: File): String = when (file.extension.lowercase()) {
    "jpg", "jpeg" -> "image/jpeg"
    "tif", "tiff" -> "image/tiff"
    else -> "text/plain"
}

/** A file's uri, none for one outside every folder the provider names, which no other app may then be lent. */
private fun uriOrNone(context: Context, file: File): Uri? =
    try { uri(context, file) } catch (_: IllegalArgumentException) { null }

/**
 * The system's share sheet on `files`, each lent to the app chosen for as long as it holds it, under `subject` with
 * `text` if given; none if one cannot be lent.
 */
fun chooser(context: Context, files: List<File>, subject: String? = null, text: String? = null): Intent? {
    if (files.isEmpty() && text == null) return null
    val uris = files.map { uriOrNone(context, it) ?: return null }
    val types = files.map(::typeOf).distinct()
    val intent = if (uris.size > 1) {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    } else {
        Intent(Intent.ACTION_SEND).apply { uris.firstOrNull()?.let { putExtra(Intent.EXTRA_STREAM, it) } }
    }
    intent.type = types.singleOrNull() ?: if (uris.isEmpty()) "text/plain" else "image/*"
    subject?.let { intent.putExtra(Intent.EXTRA_SUBJECT, it) }
    text?.let { intent.putExtra(Intent.EXTRA_TEXT, it) }
    // The chooser shows the files it hands over and lends them only to the app picked.
    if (uris.isNotEmpty()) {
        intent.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/** `file` in the app the phone shows such a file in, the Gallery for a photo; none if it cannot be lent. */
fun viewer(context: Context, file: File): Intent? {
    val u = uriOrNone(context, file) ?: return null
    return Intent(Intent.ACTION_VIEW).setDataAndType(u, typeOf(file)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
}

/** The system's share sheet on `files` (and `text`), opened; false if one cannot be lent. */
fun share(context: Context, files: List<File>, subject: String? = null, text: String? = null): Boolean {
    if (files.isEmpty() && text == null) return true
    context.startActivity(chooser(context, files, subject, text) ?: return false)
    return true
}

/** `file` opened in the app the phone shows such a file in, the Gallery for a photo; false if it cannot be lent. */
fun view(context: Context, file: File): Boolean {
    val intent = viewer(context, file) ?: return false
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        share(context, listOf(file))
    }
}

/** The reason a log share carries at most, in characters. */
private const val REASON_KEPT = 200

/**
 * What a log share says in its body, five lines: the app's `version`, the phone (`device`), the `step` it failed at,
 * the `film` and `stock`, and the `reason` cut short, any word holding a path (a '/') hidden, so no name of theirs goes.
 */
fun logText(step: String, film: String, stock: String, reason: String, version: String, device: String = "Android ${Build.VERSION.RELEASE} · ${Build.MODEL}"): String {
    val bare = reason.trim().split(Regex("\\s+")).joinToString(" ") { if ('/' in it) "…" else it }
    return listOf("ONI mobile $version", device, step, "$film · $stock", bare.take(REASON_KEPT)).joinToString("\n")
}

/** The app's version as the phone lists it. */
fun versionOf(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

/** The engine's log, which names no file or folder of the person's, handed on under `title` with `text` in its body. */
fun shareLog(context: Context, title: String, text: String) {
    val log = logFile(context)
    share(context, listOfNotNull(log.takeIf { it.isFile }), "ONI mobile ${versionOf(context)} · $title", text)
}

/** A folder as the person finds it in their files: from the phone's shared storage, not the system's mount. */
fun shownFolder(folder: String): String = folder.removePrefix(SHARED)

private const val SHARED = "/storage/emulated/0/"
