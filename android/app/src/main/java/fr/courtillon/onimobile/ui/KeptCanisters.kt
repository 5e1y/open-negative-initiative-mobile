package fr.courtillon.onimobile.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.security.MessageDigest

/**
 * The canisters drawn, kept as PNG files in `folder` from one launch to the next: a can read back costs a few
 * milliseconds, its art drawn again several dozen. `version` names the app that drew them; another's are dropped.
 */
class KeptCanisters(private val folder: File, version: Long) {
    private val own = File(folder, version.toString())

    /** The can kept under these words, else the one `draw` makes, kept in turn. */
    fun of(stock: String?, film: String?, side: Int, draw: () -> Bitmap?): Bitmap? {
        val file = File(own, "${"$stock|$film|$side".hashed()}.png")
        // A file that no longer decodes is drawn again over.
        BitmapFactory.decodeFile(file.path)?.let { return it }
        return draw()?.also { keep(it, file) }
    }

    /** Written aside then renamed, so a can is never read half written; a full disk only costs the next drawing. */
    private fun keep(can: Bitmap, file: File) {
        runCatching {
            // This version's first can: what the last one drew leaves the cache.
            if (own.mkdirs()) folder.listFiles()?.filter { it != own }?.forEach { it.deleteRecursively() }
            val aside = File.createTempFile("can", null, own)
            val whole = aside.outputStream().use { can.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!whole || !aside.renameTo(file)) aside.delete()
        }
    }

    private fun String.hashed() = MessageDigest.getInstance("SHA-256").digest(toByteArray()).take(12).joinToString("") { "%02x".format(it) }
}
