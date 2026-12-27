package github.qwenz.vexel.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioAlertFieldGroup
import io.github.neoruaa.glasmio.ui.GlasmioAlertTextField
import io.github.neoruaa.glasmio.ui.GlasmioEditableText
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioTextField

/** true внутри алерта Glasmio: там поля берутся из набора самого алерта. */
internal val LocalGlasmioInAlert = compositionLocalOf { false }

/**
 * Поле ввода из компонентов Glasmio: в алерте - GlasmioAlertTextField в его группе полей, на экране -
 * GlasmioTextField в сгруппированном списке, многострочное - его редактор текста в такой же группе.
 * Подпись стоит над полем, как заголовок раздела в iOS.
 */
@Composable
internal fun GlasmioField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val colors = GlasmioTheme.colors
    val inAlert = LocalGlasmioInAlert.current
    val secondary = colors.content.copy(alpha = 0.6f)
    val header = label ?: if (singleLine) placeholder else null
    Column(modifier) {
        if (header != null) Box(Modifier.padding(start = 16.dp, bottom = 4.dp)) {
            CompositionLocalProvider(
                LocalContentColor provides if (isError) colors.destructive else secondary,
                LocalTextStyle provides MaterialTheme.typography.labelMedium,
            ) { header() }
        }
        if (!singleLine) {
            val editor: @Composable () -> Unit = {
                GlasmioEditableText(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth().heightIn(min = (28 + 22 * minLines).dp, max = 280.dp)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    enabled = enabled,
                    textStyle = textStyle.copy(color = colors.content),
                    singleLine = false,
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    decorationBox = { inner ->
                        Box {
                            if (value.text.isEmpty() && placeholder != null) CompositionLocalProvider(LocalContentColor provides secondary) { placeholder() }
                            inner()
                        }
                    },
                )
            }
            if (inAlert) GlasmioAlertFieldGroup { editor() } else GlasmioGroupedList { editor() }
        } else if (inAlert && enabled && visualTransformation == VisualTransformation.None) {
            GlasmioAlertFieldGroup {
                GlasmioAlertTextField(value, onValueChange, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions)
            }
        } else {
            GlasmioGroupedList {
                GlasmioTextField(
                    value = value, onValueChange = onValueChange, enabled = enabled, trailing = trailingIcon,
                    visualTransformation = visualTransformation, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
                )
            }
        }
        if (supportingText != null) Box(Modifier.padding(horizontal = 16.dp)) {
            CompositionLocalProvider(
                LocalContentColor provides if (isError) colors.destructive else secondary,
                LocalTextStyle provides MaterialTheme.typography.bodySmall,
            ) { supportingText() }
        }
    }
}

/** Вариант для обычной строки: курсор и выделение хранятся внутри. */
@Composable
internal fun GlasmioField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    var state by remember { mutableStateOf(TextFieldValue(value)) }
    var lastText by remember(value) { mutableStateOf(value) }
    val current = state.copy(text = value)
    GlasmioField(
        value = current,
        onValueChange = { next ->
            state = next
            if (next.text != lastText) { lastText = next.text; onValueChange(next.text) }
        },
        modifier = modifier, enabled = enabled, textStyle = textStyle, label = label, placeholder = placeholder,
        trailingIcon = trailingIcon, supportingText = supportingText, isError = isError,
        keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, singleLine = singleLine,
        minLines = minLines, visualTransformation = visualTransformation,
    )
}
