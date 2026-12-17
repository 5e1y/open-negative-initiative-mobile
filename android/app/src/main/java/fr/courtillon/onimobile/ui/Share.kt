package fr.courtillon.onimobile.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** A file of the app or of shared storage as another app may read it, through the app's own provider. */
private fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

private fun typeOf(file: File): String = when (file.extension.lowercase()) {
    "jpg", "jpeg" -> "image/jpeg"
    "tif", "tiff" -> "image/tiff"
    else -> "text/plain"
}

/** The system's share sheet on `files`, each readable by the app chosen for as long as it holds it. */
fun share(context: Context, files: List<File>) {
    if (files.isEmpty()) return
    val uris = files.map { uri(context, it) }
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
}

/** `file` opened in the app the phone shows such a file in, the Gallery for a photo. */
fun view(context: Context, file: File) {
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri(context, file), typeOf(file)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        share(context, listOf(file))
    }
}

/** The engine's log, which names no file or folder of the person's, handed on so a fault can be read where it began. */
fun shareLog(context: Context) {
    val log = File(context.filesDir, "support/Logs/oni.log")
    if (log.isFile) share(context, listOf(log))
}
