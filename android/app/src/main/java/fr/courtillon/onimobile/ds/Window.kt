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

/** The editor's side pane on its side, the stage's end to the window's when the photo is unknown: 320 on a phone, 400 from a
 *  medium short side. Knowing the `photo`'s width, `room` runs from its end: 280 to 400, covering at most its last 8 %. */
fun sidePaneOf(width: Dp, height: Dp, room: Dp = width, photo: Dp? = null): Dp {
    if (photo == null) return min(room, if (min(width, height) >= WindowClass.medium) DS.EditorStyle.sidePaneWide else DS.EditorStyle.sidePane)
    return min(min(room.coerceIn(paneLeast, paneMost), room + photo * PHOTO_COVERED), width)
}

private val paneLeast = 280.dp
private val paneMost = 400.dp
private const val PHOTO_COVERED = 0.08f
