package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R

/** The editor's turns, so Pivoter and Miroir in the zone move the photo as the editor's turn does. */
internal val LocalTurning = staticCompositionLocalOf<Turning?> { null }

/** Pivoter's or Miroir's name, as the row and the zone say it. */
@Composable
internal fun geometryName(mirror: Boolean): String = stringResource(if (mirror) R.string.mirror else R.string.menu_rotate)
