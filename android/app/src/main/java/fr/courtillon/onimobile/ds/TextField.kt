package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization

/**
 * `DSTextField`: the field on the canvas's dark, its edge lit while it holds the focus (`interaction`'s), at the
 * disabled share of its ink while not `enabled`; `keyboardOptions` and `keyboardActions` pick its keyboard and Done.
 */
@Composable
fun TextField(
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    keyboardOptions: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    edited: (String) -> Unit,
) {
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(DS.FieldStyle.radius)
    BasicTextField(
        value = value,
        onValueChange = edited,
        enabled = enabled,
        singleLine = true,
        textStyle = textStyle(TextRole.BODY, figures = true),
        cursorBrush = SolidColor(DS.Colour.ink),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else DS.State.disabled),
        decorationBox = { field ->
            Box(
                Modifier
                    .heightIn(min = DS.FieldStyle.height)
                    .background(DS.Colour.ground, shape)
                    .border(
                        DS.Stroke.hairline,
                        if (focused) DS.Colour.ink else DS.Colour.hairline,
                        shape,
                    )
                    .padding(horizontal = DS.FieldStyle.padding),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty() && !focused) Label(placeholder, tone = Tone.INK2)
                field()
            }
        },
    )
}
