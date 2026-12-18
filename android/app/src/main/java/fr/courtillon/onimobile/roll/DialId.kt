package fr.courtillon.onimobile.roll

/** The mark a kept dial bears where it was a slider's keys, as a row of their own. */
private const val KEYS = "#keys"

/** A kept dial read as a control's id: a slider's keys ride its row, so theirs is the slider's. */
internal fun dialOf(kept: String?): String? = kept?.removeSuffix(KEYS)
