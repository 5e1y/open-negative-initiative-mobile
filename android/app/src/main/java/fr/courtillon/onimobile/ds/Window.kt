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

/**
 * The editor's column beside the stage: a phone on its side keeps its 320 or 360; a medium or expanded window (judged on
 * its short side, so a phone on its side stays a phone) takes a share of the width, capped.
 */
fun editorColumn(width: Dp, height: Dp): Dp {
    val e = DS.EditorStyle
    return when (WindowClass.of(min(width, height))) {
        WindowClass.COMPACT -> if (width < e.narrowWindow) e.columnNarrow else e.column
        WindowClass.MEDIUM -> e.columnMost
        WindowClass.EXPANDED -> (width * WIDE_SHARE).coerceIn(e.columnMost, WIDE_MOST)
    }
}

private const val WIDE_SHARE = 0.34f
private val WIDE_MOST = 480.dp
