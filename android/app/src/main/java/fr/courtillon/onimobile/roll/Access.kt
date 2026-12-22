package fr.courtillon.onimobile.roll

/** What an access asked for runs once it is given: the folder picker, or where photos come from, unlike any path. */
const val PICK = ""
const val PICK_PHOTOS = "photos"

/**
 * Where all-files access stands: never asked, asked and the person away in the system's page, refused (they came back
 * without it, set it aside, or it was taken back), or given.
 */
enum class Phase { UNASKED, AWAY, REFUSED, GRANTED }

/**
 * Access as Home shows it: its `phase`; what to run once it is given, a roll's or a photo's path or a `PICK`; whether the system
 * showed its list of every app rather than ONI's own page; the roll or photo a tap could not open while it was missing, raising
 * the sheet; and whether it was given just now, its check still being drawn.
 */
data class AccessState(
    val phase: Phase = Phase.UNASKED,
    val pending: String? = null,
    val listed: Boolean = false,
    val lost: String? = null,
    val justGranted: Boolean = false,
)

/** Access asked, the person sent to the system's page: `target` runs once they come back with it, none for none. */
fun asked(s: AccessState, target: String?, listed: Boolean = s.listed): AccessState =
    s.copy(phase = Phase.AWAY, pending = target, listed = listed, lost = null, justGranted = false)

/**
 * The app back in front, access `granted` or not: given now, the target asked runs, handed back this once; still
 * missing after asking, refused with its target kept; gone while given, refused.
 */
fun resumed(s: AccessState, granted: Boolean): Pair<AccessState, String?> = when {
    granted && s.phase == Phase.GRANTED -> s to null
    granted -> {
        val asked = s.phase == Phase.AWAY || s.phase == Phase.REFUSED
        s.copy(phase = Phase.GRANTED, pending = null, lost = null, justGranted = asked) to s.pending
    }
    s.phase == Phase.AWAY || s.phase == Phase.GRANTED -> s.copy(phase = Phase.REFUSED, justGranted = false) to null
    else -> s to null
}

/** A roll tapped while access is missing: the sheet rises for it. */
fun lost(s: AccessState, path: String): AccessState = s.copy(lost = path)

/** The sheet set aside: refused for now, what was asked kept for when access comes. */
fun dismissed(s: AccessState): AccessState = s.copy(phase = Phase.REFUSED, lost = null)

/** Access taken back while given. */
fun revoked(s: AccessState): AccessState = s.copy(phase = Phase.REFUSED, justGranted = false)

/** The check drawn and its target run: access is simply given from now. */
fun settled(s: AccessState): AccessState = s.copy(justGranted = false)
