package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/**
 * A value read under the photo: a veil capsule of one height whatever it holds, `name` and `value` on its first line
 * (`trailing` between them), its `control` on the second, a `well` inset at its sides as at its foot, concentric with it.
 * One node says it, as `said`, its control's actions merged into it.
 */
@Composable
fun ReadoutCapsule(
    name: String,
    value: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    well: Boolean = false,
    said: String = name,
    control: @Composable BoxScope.() -> Unit,
) {
    val st = DS.ReadoutStyle
    Column(
        modifier
            .requiredHeight(st.height)
            .semantics(mergeDescendants = true) {
                contentDescription = said
                stateDescription = value
            }
            .veil(st.radius, over = true, float = true)
            .padding(top = st.padTop, bottom = st.padBottom),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = st.pad).requiredHeight(st.line).clearAndSetSemantics {},
            horizontalArrangement = Arranged.inline,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(name, Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.SECONDARY)
            trailing?.invoke(this)
            Label(value, role = TextRole.BODY)
        }
        Box(
            Modifier.fillMaxWidth().padding(horizontal = if (well) st.wellPad else st.pad).requiredHeight(st.control),
            contentAlignment = Alignment.Center,
            content = control,
        )
    }
}
