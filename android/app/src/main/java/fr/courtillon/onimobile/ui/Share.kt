package fr.courtillon.onimobile.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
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

/** The system's share sheet on `files`, each readable by the app chosen for as long as it holds it; false if one cannot be lent. */
fun share(context: Context, files: List<File>): Boolean {
    if (files.isEmpty()) return true
    val uris = files.map { uriOrNone(context, it) ?: return false }
    val types = files.map(::typeOf).distinct()
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    intent.type = types.singleOrNull() ?: "image/*"
    // The chooser shows the files it hands over and lends them only to the app picked.
    intent.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return true
}

/** `file` opened in the app the phone shows such a file in, the Gallery for a photo; false if it cannot be lent. */
fun view(context: Context, file: File): Boolean {
    val u = uriOrNone(context, file) ?: return false
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(u, typeOf(file)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        share(context, listOf(file))
    }
}

/** The engine's log, which names no file or folder of the person's, handed on so a fault can be read where it began. */
fun shareLog(context: Context) {
    val log = logFile(context)
    if (log.isFile) share(context, listOf(log))
}

/** A folder of the phone's shared storage opened in the Files app; false where there is none to open it. */
fun openFolder(context: Context, folder: String): Boolean {
    val inside = folder.removePrefix(SHARED).trimEnd('/')
    if (inside == folder) return false
    val uri = android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$inside")
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, android.provider.DocumentsContract.Document.MIME_TYPE_DIR)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

/** A folder as the person finds it in their files: from the phone's shared storage, not the system's mount. */
fun shownFolder(folder: String): String = folder.removePrefix(SHARED)

private const val SHARED = "/storage/emulated/0/"
