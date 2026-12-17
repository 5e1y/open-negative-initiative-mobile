package fr.courtillon.onimobile.roll

import android.view.Surface

/** The one call UniFFI cannot carry: a Java `Surface` turned into the native window the engine draws on. */
object Native {
    init {
        System.loadLibrary("oni_mobile_ffi")
    }

    /** The window behind `surface`, one reference taken that the engine releases once it lets the window go. */
    @JvmStatic
    external fun window(surface: Surface): Long
}
