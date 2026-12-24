package fr.courtillon.onimobile.roll

import android.os.Environment
import java.io.File

/** The folder of the phone's pictures the exports of read-only rolls are gathered in. */
const val EXPORTS_HOME = "ONI"

/**
 * Where roll `name` is exported: its own folder under the phone's `pictures` while its folder is `readOnly`, else none,
 * which is the roll's own `exports`. Single photos (`loose`) lie in the app's own folder, which no other app reads.
 */
fun exportsFor(
    readOnly: String?,
    name: String,
    loose: Boolean = false,
    pictures: () -> File = { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES) },
): String? = when {
    loose -> File(pictures(), EXPORTS_HOME).path
    readOnly != null -> File(File(pictures(), EXPORTS_HOME), name).path
    else -> null
}

/** The nearest standing folder of `path`, whose disk a file written there would fill: an exports folder may not be made yet. */
fun standing(path: String): File? = generateSequence(File(path)) { it.parentFile }.firstOrNull { it.exists() }
