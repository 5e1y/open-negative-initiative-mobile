package fr.courtillon.onimobile.ds

import android.content.res.Configuration
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.ui.unit.max
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp

/** A screen's content kept off the system's bars above and below: the root keeps only the sides, so grounds run under them. */
@Composable
fun Modifier.safeVertical(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))

/** A screen's top kept: the safe area's, and the status bar's room even while it is hidden, so nothing jumps as it comes back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun steadyTop(): Dp =
    max(WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding(), WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding())

/** A sheet's content kept above the navigation bar, its ground running on under the bar. */
@Composable
fun Modifier.safeBottom(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))

/** Keys kept off the system's bottom gesture band too, past the navigation bar a parent has already kept. */
@Composable
fun Modifier.clearsGestures(): Modifier = windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Bottom))

/** The display's cutout, the window's own unless a specimen lays one of its own. */
val LocalCutout = staticCompositionLocalOf<WindowInsets?> { null }

/** The gutter a screen keeps from its sides: the wide one on a phone on its side, where the cutout adds its own. */
@Composable
@ReadOnlyComposable
fun gutter(): Dp =
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) DS.Rhythm.gutterWide else DS.Rhythm.gutter

/**
 * The screen's sides kept by its gutter, past the cutout on the side it lies (an inset a parent has already kept is
 * not kept twice).
 */
@Composable
fun Modifier.gutters(): Modifier = clearsCutout().padding(horizontal = gutter())

/** The display's cutout, the window's own unless a specimen lays one of its own. */
@Composable
fun cutout(): WindowInsets = LocalCutout.current ?: WindowInsets.displayCutout

/** Kept off the cutout on whichever side it lies, unless a parent has already kept it or lies away from it. */
@Composable
fun Modifier.clearsCutout(): Modifier = windowInsetsPadding(cutout().only(WindowInsetsSides.Horizontal))

/** How far a row laid at the gutters runs past them to each side of the screen: the gutter, and the cutout there. */
@Immutable
data class Bleed(val start: Dp, val end: Dp)

/** The run past the gutters on either side, as `gutters` keeps them where this is composed. */
@Composable
fun bleed(): Bleed {
    val cut = cutout()
    val side = gutter()
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return with(density) {
        val (left, right) = cut.getLeft(density, direction).toDp() to cut.getRight(density, direction).toDp()
        if (direction == LayoutDirection.Ltr) Bleed(side + left, side + right) else Bleed(side + right, side + left)
    }
}

/** Laid wider than its parent by `run` on either side, so it reaches the screen's edges past the gutters. */
fun Modifier.bleeding(run: Bleed): Modifier = layout { row, c ->
    val (start, end) = run.start.roundToPx() to run.end.roundToPx()
    val wide = c.maxWidth + start + end
    val p = row.measure(c.copy(minWidth = wide, maxWidth = wide))
    layout(c.maxWidth, p.height) { p.placeRelative(-start, 0) }
}

/**
 * Keys at a screen's foot, as far above it as the larger of `Rhythm.keyFoot` and the system's gestures' inset; with
 * `under`, they follow content and keep a control's foot of air above them.
 */
@Composable
fun Modifier.footKeys(under: Boolean = false): Modifier =
    (if (under) padding(top = DS.Rhythm.content) else this).noticeFloor(DS.NoticeStyle.aboveKey)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).union(WindowInsets(bottom = DS.Rhythm.keyFoot)))
