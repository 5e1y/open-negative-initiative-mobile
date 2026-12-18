package fr.courtillon.onimobile.ds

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

/** The editor's side pane on its side: 320 on a phone, 400 from a medium short side, never past `room`, the stage's end to the window's. */
fun sidePaneOf(width: Dp, height: Dp, room: Dp = width): Dp =
    min(room, if (min(width, height) >= WindowClass.medium) DS.EditorStyle.sidePaneWide else DS.EditorStyle.sidePane)
