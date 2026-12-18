package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle

/** How a change of figures is shown: switched plainly, or rolled the way the value went. */
enum class Roll { CUT, UP, DOWN }

private const val MS_PER_S = 1000f
private const val NS_PER_MS = 1_000_000L
private const val TABULAR = "tnum"

/** A sign in either minus, then digits with a point or a comma; spaces that group digits by three are dropped first. */
private val GROUPING = Regex("""(?<=\d)[ \u00A0\u202F](?=\d{3})""")
private val FIGURE = Regex("""([-\u2212]?)(\d+(?:[.,]\d+)?)""")

/** The number a readout's words hold, to tell which way it went; null where they hold none. */
internal fun figure(text: String): Double? {
    val found = FIGURE.find(text.replace(GROUPING, "")) ?: return null
    val size = found.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null
    return if (found.groupValues[1].isEmpty()) size else -size
}

/** A character's slot, counted from the string's end: a sign or a figure more at the head moves no other. */
internal fun slot(text: String, index: Int): Int = text.length - index

/** Whether each change of figures rolls: not the first shown, nor one come sooner than a `rate`th of a second after the last. */
class OdometerPace(private val rate: Float = OdometerStyle.rate) {
    private var last: String? = null
    private var at = 0L
    private var roll = Roll.CUT

    /** `text` shown at `now` milliseconds: how it comes in, the same answer for as long as it stands. */
    fun change(text: String, now: Long): Roll {
        val was = last
        if (text == was) return roll
        val slow = was != null && now - at >= MS_PER_S / rate
        val (from, to) = was?.let(::figure) to figure(text)
        roll = when {
            !slow || was == null -> Roll.CUT
            from != null && to != null && from != to -> if (to > from) Roll.UP else Roll.DOWN
            // No figure to weigh: the words themselves, as a counter's wheels would turn.
            else -> if (text > was) Roll.UP else Roll.DOWN
        }
        last = text
        at = now
        return roll
    }
}

/** A changed figure slides `travel` pixels and crossfades, up when the value grew; cut, it stands at once. */
private fun rolled(roll: Roll, travel: Int): ContentTransform {
    if (roll == Roll.CUT) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
    val by = if (roll == Roll.UP) travel else -travel
    val ms = MotionStandIn.rollMs
    return ContentTransform(
        slideInVertically(tween(ms, easing = FastOutSlowInEasing)) { by } + fadeIn(tween(ms, easing = FastOutSlowInEasing)),
        slideOutVertically(tween(ms, easing = FastOutSlowInEasing)) { -by } + fadeOut(tween(ms, easing = FastOutSlowInEasing)),
        sizeTransform = SizeTransform(clip = false),
    )
}

/**
 * A value's figures as a counter shows them: each character in its own slot, a changed one rolling the way the value
 * went, a fast sweep switching plainly. The words are the caller's, only styled: tabular figures, read as one.
 */
@Composable
fun Odometer(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val pace = remember { OdometerPace() }
    val roll = if (MotionStandIn.reduced) Roll.CUT else pace.change(text, System.nanoTime() / NS_PER_MS)
    val travel = with(LocalDensity.current) { OdometerStyle.travel.roundToPx() }
    val figures = style.copy(fontFeatureSettings = TABULAR)
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
        text.forEachIndexed { i, char ->
            key(slot(text, i)) {
                AnimatedContent(char, transitionSpec = { rolled(roll, travel) }, contentAlignment = Alignment.Center, label = "figure") {
                    BasicText(it.toString(), style = figures, maxLines = 1)
                }
            }
        }
    }
}
