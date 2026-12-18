// SCAFFOLD (r11/home): F's flight hooks (home.md §11.3 S3), wired to today's flight; the integrator deletes this file.
package fr.courtillon.onimobile.ds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/** How a pile's top print lies: what the flight leaves from and lands as (home.md §8). */
@Immutable data class PrintLook(val corners: Corners, val lean: Float, val border: Dp, val edge: Color)

/** The canister lying over a pile's top print, drawn by the flight over the print near the pile. */
@Immutable data class CoverLook(val image: ImageBitmap, val shadow: ImageBitmap?, val shadowOffset: IntOffset, val lean: Float)

/** The top print of a pile under `key`; here only today's source, its look's corners told. Apply OUTERMOST. */
@Composable
fun Modifier.flightSource(key: String, look: PrintLook): Modifier = flightSource(key, look.corners)

/** The canister over that print; a no-op until the flight draws it. Apply OUTERMOST. */
@Suppress("UNUSED_PARAMETER")
fun Modifier.flightCover(key: String, look: CoverLook): Modifier = this
