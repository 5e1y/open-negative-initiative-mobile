package fr.courtillon.onimobile.roll

import android.os.Environment
import java.io.File

/** The folder of the phone's pictures the exports of read-only rolls are gathered in. */
const val EXPORTS_HOME = "ONI"

/**
 * Where roll `name` is exported: its own folder under the phone's `pictures` while its folder is `readOnly`, else
 * none, which is the roll's own `exports`.
 */
fun exportsFor(
    readOnly: String?,
    name: String,
    pictures: () -> File = { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES) },
): String? = if (readOnly == null) null else File(File(pictures(), EXPORTS_HOME), name).path
