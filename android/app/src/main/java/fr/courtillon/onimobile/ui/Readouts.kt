package fr.courtillon.onimobile.ui

import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Readout

/** The engine's readout as shown and said: its signed figure and unit as the engine spaces them, never its lean. */
internal fun Readout.text(): String = value + (if (spaced) "\u202F" else "") + unit

internal fun Control.label(): String = when (this) {
    is Control.Slider -> label
    is Control.Choice -> label
    is Control.Switch -> label
    is Control.Keys -> label
}
