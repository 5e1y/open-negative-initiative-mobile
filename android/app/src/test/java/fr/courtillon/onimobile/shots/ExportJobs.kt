package fr.courtillon.onimobile.shots

import android.os.SystemClock
import fr.courtillon.onimobile.roll.ExportJob
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Progress
import java.io.File

/** An export of `m`'s whole roll but its flat-field, begun 47 s ago, as far as `progress` or ended as told. */
fun exportJob(m: RollModel, progress: Progress? = null, ended: Exported? = null, failed: String? = null, seen: Boolean = false): ExportJob {
    val photos = frames.dropLast(1)
    return ExportJob(
        folder = m.folder!!, roll = File(m.folder!!).name, indices = photos.indices.map { it.toUInt() }, names = photos, jpeg = true,
        whole = true, began = SystemClock.elapsedRealtime() - 47_000, progress = progress, ended = ended, failed = failed, seen = seen,
    )
}

/** The process's export as a shot lays it, none once the shot is over. */
fun exportShot(job: ExportJob?) {
    Exports.job = job
}
