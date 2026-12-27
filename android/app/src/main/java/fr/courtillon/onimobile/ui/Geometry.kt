package fr.courtillon.onimobile.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** The editor's turns, so Miroir in the zone moves the photo as the editor's turn does. */
internal val LocalTurning = staticCompositionLocalOf<Turning?> { null }
