package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A screen's content kept off the system's bars above and below: the root keeps only the sides, so grounds run under them. */
@Composable
fun Modifier.safeVertical(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))

/** A sheet's content kept above the navigation bar, its ground running on under the bar. */
@Composable
fun Modifier.safeBottom(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
