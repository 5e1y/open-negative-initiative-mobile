package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization

/** A sheet's head: its `title` under the search. */
@Composable
internal fun RowScope.SeekHead(title: String, help: String, seeking: Boolean, query: String, seek: () -> Unit, done: () -> Unit, edited: (String) -> Unit) =
    SeekHead(help, seeking, query, seek, done, edited) { Label(title, Modifier.weight(1f), role = TextRole.TITLE, wrap = true) }

/**
 * A head with a search in it: `lead` and a magnifier, which give their place to the field and its keyboard
 * while `seeking`, so a search takes no room until it is asked. `done` is the keyboard's own key.
 */
@Composable
internal fun RowScope.SeekHead(help: String, seeking: Boolean, query: String, seek: () -> Unit, done: () -> Unit, edited: (String) -> Unit, lead: @Composable RowScope.() -> Unit) {
    val s = SeekStyle
    val share = animateChrome(if (seeking) 1f else 0f)
    val titled by remember(share) { derivedStateOf { share.value < 1f } }
    val field by remember(share) { derivedStateOf { share.value > 0f } }
    val focus = remember { FocusRequester() }
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (titled || !seeking) Row(
            Modifier.fillMaxWidth().heightIn(min = DS.SheetStyle.head).graphicsLayer {
                alpha = 1f - share.value
                translationX = -s.slide.toPx() * share.value
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            lead()
            GlyphKey(Icons.search, help, clicked = seek)
        }
        if (field || seeking) {
            TextField(
                query,
                help,
                Modifier
                    .layout { measurable, constraints ->
                        val out = s.out.roundToPx()
                        val wide = constraints.maxWidth + out
                        val placed = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
                        layout(constraints.maxWidth, placed.height) { placed.placeRelative(-out, 0) }
                    }
                    .graphicsLayer {
                        alpha = share.value
                        translationX = s.slide.toPx() * (1f - share.value)
                    }
                    .focusRequester(focus),
                enabled = seeking,
                leading = Icons.search,
                round = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { done() }),
                edited = edited,
            )
            LaunchedEffect(seeking) { if (seeking) focus.requestFocus() }
        }
    }
}
