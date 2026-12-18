package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

/** A window's width class (Material's breakpoints): a phone upright, a small tablet or unfolded book, a tablet. */
enum class WindowClass {
    COMPACT, MEDIUM, EXPANDED;

    companion object {
        val medium = 600.dp
        val expanded = 840.dp

        fun of(width: Dp) = when {
            width < medium -> COMPACT
            width < expanded -> MEDIUM
            else -> EXPANDED
        }
    }
}

/** Whether a screen lays its panes side by side: on its side, or wide enough to be a tablet whatever the way it is held. */
fun sideBySide(width: Dp, height: Dp) = width > height || WindowClass.of(width) == WindowClass.EXPANDED

/** The editor's side pane: the photo unknown, the stage's end to the window's, 320 on a phone, 400 from a medium short side;
 *  the `photo` known, the `room` from its end, 400 at most and never over it, even under 280 (owner, 2026-12-18). */
fun sidePaneOf(width: Dp, height: Dp, room: Dp = width, photo: Dp? = null): Dp {
    if (photo == null) return min(room, if (min(width, height) >= WindowClass.medium) DS.EditorStyle.sidePaneWide else DS.EditorStyle.sidePane)
    return min(min(room, paneMost), width)
}

private val paneMost = 400.dp

/** The window's width, for what only caps itself from a medium width on. */
@Composable
fun windowWidth(): Dp = LocalConfiguration.current.screenWidthDp.dp

/** From a medium `window` on, `most` wide at the middle of the full width; a compact window untouched. */
fun Modifier.capped(window: Dp, most: Dp): Modifier =
    if (WindowClass.of(window) == WindowClass.COMPACT) this else fillMaxWidth().wrapContentWidth().widthIn(max = most)
