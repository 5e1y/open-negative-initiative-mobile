package fr.courtillon.onimobile.roll

import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Change
import uniffi.oni_mobile_ffi.Control

/**
 * What an undo or a redo took back, as the readout says it: the panel's control it moved first (`more` others with
 * it), or, when it moved none the panel lays (a turn, a mirror), the engine's own name for it.
 */
sealed interface Told {
    val redo: Boolean
    val more: Int

    /** Control `id` moved, its keys alone when `keys`; `before` is how it stood before the step. */
    data class Moved(val id: String, val keys: Boolean, val before: Control, override val redo: Boolean, override val more: Int) : Told {
        /** The dial the hand takes back: the control, or its slider's keys. */
        val dial: String get() = id + if (keys) KEYED else ""
    }

    data class Named(val label: String, override val redo: Boolean, override val more: Int) : Told
}

/**
 * The step `changes` told against the panel as it stood (`was`) and stands now (`now`), each in the panel's order;
 * none when the step changed nothing.
 */
fun told(changes: List<Change>, was: List<Block>, now: List<Block>, redo: Boolean): Told? {
    if (changes.isEmpty()) return null
    val more = changes.size - 1
    val order = now.flatMap { it.controls }
    val moved = changes.mapNotNull { it.id }.toSet()
    val first = order.firstOrNull { it.id() in moved } ?: return Told.Named(changes.first().label, redo, more)
    val before = was.flatMap { it.controls }.firstOrNull { it.id() == first.id() } ?: first
    return Told.Moved(first.id(), keysAlone(before, first), before, redo, more)
}

/** A slider whose keys changed and whose place did not: the step was its keys'. */
private fun keysAlone(before: Control, after: Control): Boolean {
    if (before !is Control.Slider || after !is Control.Slider) return false
    val pressed = { c: Control.Slider -> c.keys.filter { it.pressed }.map { it.id }.toSet() }
    return before.position == after.position && pressed(before) != pressed(after)
}
