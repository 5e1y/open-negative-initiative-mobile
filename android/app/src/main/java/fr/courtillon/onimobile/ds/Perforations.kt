package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density

/** A strip of film as the phone draws it wherever no photo stands yet: its base and its sprocket holes. */
object Film {
    /**
     * The holes along both long edges of `size`, a whole number of them run at the film's pitch inside `clear` of
     * either end, centred there: a corner rounded `clear` never cuts one, and the first and last stand alike.
     */
    fun perforations(size: Size, clear: Float, density: Density): List<RoundRect> = with(density) {
        val (w, h) = DS.FilmStyle.holeWidth.toPx() to DS.FilmStyle.holeHeight.toPx()
        val pitch = DS.FilmStyle.holePitch.toPx()
        val rail = DS.FilmStyle.rail.toPx()
        val usable = size.width - 2 * clear
        if (usable < w || size.height < 2 * rail) return emptyList()
        val n = ((usable - w) / pitch).toInt() + 1
        val start = clear + (usable - (n - 1) * pitch - w) / 2
        val corner = CornerRadius(h * DS.FilmStyle.holeRound)
        val (top, foot) = (rail - h) / 2 to size.height - (rail + h) / 2
        (0 until n).flatMap { k ->
            val x = start + k * pitch
            listOf(RoundRect(x, top, x + w, top + h, corner), RoundRect(x, foot, x + w, foot + h, corner))
        }
    }
}
