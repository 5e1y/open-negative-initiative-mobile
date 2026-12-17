package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog as Window

/**
 * `ask::sheet`: a question on a raised card over the window's veil, its title, its message as a note, then its keys at
 * the card's right, the confirm last.
 */
@Composable
fun Dialog(question: String, detail: String, dismissed: () -> Unit, keys: @Composable RowScope.() -> Unit) {
    Window(onDismissRequest = dismissed) {
        Column(
            Modifier
                .fillMaxWidth()
                .outward(DS.Colour.ground, DS.SheetStyle.radius)
                .padding(DS.SheetStyle.padding),
            verticalArrangement = Arrangement.spacedBy(DS.SheetStyle.gap),
        ) {
            Label(question, role = TextRole.SECTION, wrap = true)
            if (detail.isNotEmpty()) Note(detail)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.Space.s, Alignment.End), content = keys)
        }
    }
}
