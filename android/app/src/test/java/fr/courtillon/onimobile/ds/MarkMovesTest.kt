package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.inset
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.paparazzi
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Each movement of the mark, a line of its cycle's frames, then the same while it counts. */
class MarkMovesTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun frames() = paparazzi.snapshot("mark_moves") {
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                drawRect(DS.Colour.ground)
                val pen = MarkPen()
                val cell = size.width / ACROSS
                for ((row, count) in listOf(null, 0.45f).withIndex()) for ((j, move) in MarkMove.entries.withIndex()) for (i in 0 until ACROSS) {
                    val (x, y) = i * cell + cell * ROOM to (row * MarkMove.entries.size + j) * cell + cell * ROOM
                    inset(x, y, size.width - x - cell * (1 - 2 * ROOM), size.height - y - cell * (1 - 2 * ROOM)) {
                        with(pen) { mark(move, move.seconds * i / ACROSS, count, DS.Colour.ink, 1f) }
                    }
                }
            },
        )
    }

    private companion object {
        const val ACROSS = 18
        const val ROOM = 0.2f
    }
}
