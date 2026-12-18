package fr.courtillon.onimobile.ui

import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Readout

/** The engine's readout in words, for accessibility: its lean, then its figure and unit as the engine spaces them. */
internal fun Readout.text(): String = listOfNotNull(lean, value + (if (spaced) "\u202F" else "") + unit).joinToString(" ")

internal fun Control.label(): String = when (this) {
    is Control.Slider -> label
    is Control.Choice -> label
    is Control.Switch -> label
    is Control.Keys -> label
}
