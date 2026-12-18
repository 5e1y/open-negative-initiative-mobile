package fr.courtillon.onimobile.roll

/**
 * Why a write failed, read from the engine's words: ROOM the phone is full, GONE the folder is no longer there,
 * REFUSED the phone denies ONI the folder, READ_ONLY the folder takes no writes, UNKNOWN anything else.
 */
enum class Cause { ROOM, GONE, REFUSED, READ_ONLY, UNKNOWN }

/** The errno the engine's io error carries in its words, as Rust prints it: "(os error 28)". */
private val osError = Regex("""\(os error (\d+)\)""")

/** The cause of a write the engine refused with `reason`: its errno first, else its words as the system says them. */
fun causeOf(reason: String?): Cause {
    reason ?: return Cause.UNKNOWN
    when (osError.find(reason)?.groupValues?.get(1)?.toIntOrNull()) {
        ENOSPC, EDQUOT -> return Cause.ROOM
        ENOENT, ENOTDIR -> return Cause.GONE
        EACCES, EPERM -> return Cause.REFUSED
        EROFS -> return Cause.READ_ONLY
    }
    val words = reason.lowercase()
    return when {
        "no space left" in words || "quota exceeded" in words -> Cause.ROOM
        "read-only file system" in words -> Cause.READ_ONLY
        "permission denied" in words || "operation not permitted" in words -> Cause.REFUSED
        "no such file or directory" in words -> Cause.GONE
        else -> Cause.UNKNOWN
    }
}

/** The system's own line in `reason`, "No space left on device (os error 28)", without the engine's prose before it. */
fun osLine(reason: String): String {
    val at = osError.find(reason)?.range?.first ?: return reason
    return reason.substring(reason.lastIndexOf(": ", at).let { if (it < 0) 0 else it + 2 })
}

/** The bytes a full phone lacked, from the engine's "18874368 of 24117248 bytes"; none where it gives no count. */
fun shortfall(reason: String?): Long? {
    val (had, wanted) = Regex("""(\d+) of (\d+) bytes""").find(reason ?: return null)?.destructured ?: return null
    return (wanted.toLongOrNull() ?: return null).minus(had.toLongOrNull() ?: return null).takeIf { it > 0 }
}

private const val EPERM = 1
private const val ENOENT = 2
private const val EACCES = 13
private const val ENOTDIR = 20
private const val ENOSPC = 28
private const val EROFS = 30
private const val EDQUOT = 122
