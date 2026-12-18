package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** Whether a dialog lies in place over its dimmed screen rather than in a window of its own: the shots draw one window. */
val LocalDialogInPlace = staticCompositionLocalOf { false }

/** A question's keys, stacked the card's width: each closes the card, then runs what it does. */
class DialogKeys internal constructor(column: ColumnScope, private val leave: (() -> Unit) -> Unit) : ColumnScope by column {
    /** A key of `text`: the safe way is the one ACCENT, laid first; the other a neutral KEYCAP under it. */
    @Composable
    fun Key(text: String, kind: ButtonKind = ButtonKind.NEUTRAL, clicked: () -> Unit) {
        Button(text, Modifier.fillMaxWidth().height(DS.TroubleStyle.key), kind = kind) { leave(clicked) }
    }
}

/**
 * `ask::sheet`: a question on the trouble card's chrome, anchored to the foot over ONI's scrim, its title, its message
 * under it, then its keys stacked the card's width.
 */
@Composable
fun Dialog(question: String, detail: String, dismissed: () -> Unit, keys: @Composable DialogKeys.() -> Unit) {
    CardWindow(dismissed) { leave ->
        CardTitle(question)
        if (detail.isNotEmpty()) CardWords(detail, Modifier.padding(top = DS.TroubleStyle.keptGap))
        Column(
            Modifier.fillMaxWidth().padding(top = DS.TroubleStyle.keyGap),
            verticalArrangement = Arrangement.spacedBy(DS.TroubleStyle.keysGap),
        ) { DialogKeys(this, leave).keys() }
    }
}
