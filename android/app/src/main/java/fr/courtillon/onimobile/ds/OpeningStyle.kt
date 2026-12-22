package fr.courtillon.onimobile.ds

/**
 * The app's opening: the desktop's mark drawn in by the system's splash (`splash_mark.xml`), then opened over the first
 * screen. The first screen is ready under it meanwhile; the mark is let finish, never waited for past `mostMs`.
 */
object OpeningStyle {
    const val mostMs = 600L
    const val outMs = 260L
    /** The mark grows to this as it goes, as an iris opened on what lies under it. */
    const val grow = 1.7f
}
