package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import fr.courtillon.onimobile.ds.ContactStyle
import fr.courtillon.onimobile.ds.fitted
import kotlin.math.max
import kotlin.math.min

/** Photos laid as one sheet in a room, all in sight at once: photo `i`'s place, its row's share down it, and one alone's. */
internal class ContactSheet(val cells: List<Rect>, private val columns: Int, val alone: Rect, val room: Rect) {
    private val rows = max(1, (cells.size + columns - 1) / columns)

    /** How far down the sheet photo `i` lies, 0 at its first row, 1 at its last, nearest the pocket. */
    fun down(i: Int): Float = if (rows < 2) 1f else (i / columns).toFloat() / (rows - 1)

    /** How far apart photos `i` and `j` lie, as a share of the sheet's diagonal. */
    fun apart(i: Int, j: Int): Float {
        val step = Offset(((i % columns) - (j % columns)).toFloat(), ((i / columns) - (j / columns)).toFloat())
        return step.getDistance() / Offset(columns.toFloat(), rows.toFloat()).getDistance()
    }
}

/** The sheet of `n` photos of `aspect` in `room`: the columns that lay them largest, a full last row and a full width liked. */
internal fun Density.contactSheet(n: Int, room: Rect, aspect: Float): ContactSheet {
    val s = ContactStyle
    val gap = s.gap.toPx()
    fun wide(columns: Int): Float {
        val rows = (n + columns - 1) / columns
        return min((room.width - (columns - 1) * gap) / columns, (room.height - (rows - 1) * gap) / rows * aspect)
    }
    fun worth(columns: Int): Float {
        val rows = (n + columns - 1) / columns
        val w = wide(columns)
        val full = (columns * w + (columns - 1) * gap) / room.width
        return w * (1f - s.holes * (rows * columns - n) / columns) * (1f - s.wide + s.wide * full)
    }
    val columns = (1..min(max(n, 1), s.columnsMost)).reduce { best, c -> if (worth(c) > worth(best) * s.gains) c else best }
    val w = wide(columns)
    val h = w / aspect
    val rows = (n + columns - 1) / columns
    val left = room.left + (room.width - columns * w - (columns - 1) * gap) / 2
    val top = room.top + (room.height - rows * h - (rows - 1) * gap) * s.rests
    val cells = List(n) { i -> Rect(Offset(left + (i % columns) * (w + gap), top + (i / columns) * (h + gap)), Size(w, h)) }
    val tall = room.height * s.aloneTall
    val side = min(min(s.alone.toPx(), room.width), tall * max(aspect, 1f))
    return ContactSheet(cells, columns, Rect(room.center, side / 2).let { Rect(it.left, room.center.y - tall / 2, it.right, room.center.y + tall / 2) }, room)
}

/** A photo of `aspect` whole in the middle of `place`. */
internal fun framed(place: Rect, aspect: Float): Rect = fitted(place, aspect)
