package fr.courtillon.onimobile.ds

/** A photo developing in: how long the one left is held, and how its preview gives way to the frame landed. */
object DevelopStyle {
    /** The photo left stays this long while its successor's preview is read, so a quick open shows nothing between. */
    const val holdMs = 120L
    /** The preview dissolving over the frame landed, linear as the desktop's canvas dissolves it; a cut when reduced. */
    const val surfaceMs = 240
    /** A photo nothing stood in for, its conversion just done: it comes up behind the bath's front, never a fade. */
    const val bathMs = DarkroomStyle.bathMs
}
