package github.qwenz.vexel.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Контролы, у которых в стиле iOS 26 свой вид. Имена и параметры совпадают с material3, поэтому файлы приложения
 * импортируют их отсюда: в 'Классике' вызывается обычный Material 3, в стиле iOS - стеклянные капсулы, тонкий слайдер и
 * серые поля без рамок. Внутри панелей стекло не берёт фон ([WithoutBackdrop]): стекло в стекле выглядит грязно (HIG).
 */

@Composable
private fun IosPillButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    prominent: Boolean,
    contentPadding: PaddingValues,
    content: @Composable RowScope.() -> Unit,
) {
    if (UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioButton(
            onClick = onClick, modifier = modifier, enabled = enabled,
            emphasis = if (prominent) io.github.neoruaa.glasmio.glass.GlassEmphasis.Prominent else io.github.neoruaa.glasmio.glass.GlassEmphasis.Regular,
            content = content,
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    WithoutBackdrop {
        GlassSurface(
            CircleShape,
            modifier.heightIn(min = 48.dp),
            GlassStyle.Control,
            tint = if (prominent) scheme.primary else Color.Unspecified,
            onClick = if (enabled) onClick else null,
            contentColor = (if (prominent) scheme.onPrimary else scheme.primary).copy(alpha = if (enabled) 1f else 0.4f),
        ) {
            CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.titleSmall) {
                Row(
                    Modifier.padding(contentPadding), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center, content = content,
                )
            }
        }
    }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    if (UiStyle.ios) IosPillButton(onClick, modifier, enabled, true, contentPadding, content)
    else androidx.compose.material3.Button(onClick, modifier, enabled, contentPadding = contentPadding, content = content)
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    if (UiStyle.ios) IosPillButton(onClick, modifier, enabled, false, contentPadding, content)
    else androidx.compose.material3.FilledTonalButton(onClick, modifier, enabled, contentPadding = contentPadding, content = content)
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    if (UiStyle.ios) IosPillButton(onClick, modifier, enabled, false, contentPadding, content)
    else androidx.compose.material3.OutlinedButton(onClick, modifier, enabled, contentPadding = contentPadding, content = content)
}

/** Слайдер iOS: тонкая дорожка и белый бегунок-капсула, под пальцем бегунок растёт и пружинит. */
@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    if (!UiStyle.ios) {
        // Material 3: настоящий слайдер Google (семантика для TalkBack, state layer, форма бегунка).
        // Экспрессивный M3eSlider остаётся для стиля Vexel.
        if (UiStyle.modern) androidx.compose.material3.Slider(value, onValueChange, modifier, enabled = enabled, valueRange = valueRange)
        else M3eSlider(value, onValueChange, modifier, enabled, valueRange)
        return
    }
    if (UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioSlider(value, onValueChange, modifier, valueRange = valueRange, enabled = enabled)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val touch = rememberGlassTouch()
    val press by glassPressState(touch, enabled)
    val cb by rememberUpdatedState(onValueChange)
    val lo = valueRange.start
    val hi = valueRange.endInclusive
    val span = (hi - lo).coerceAtLeast(0.000001f)
    val frac = ((value - lo) / span).coerceIn(0f, 1f)
    BoxWithConstraints(modifier.fillMaxWidth().height(40.dp)) {
        val baseW = 30.dp
        val knobW = baseW + 8.dp * press.coerceIn(0f, 1.3f)
        val knobH = 22.dp + 4.dp * press.coerceIn(0f, 1.3f)
        // центр бегунка не зависит от нажатия: под пальцем он растёт вокруг центра и не 'плывёт' вдоль дорожки
        val center = baseW / 2 + (maxWidth - baseW) * frac
        Box(
            Modifier.align(Alignment.CenterStart).fillMaxWidth().height(6.dp).clip(CircleShape)
                .background(scheme.onSurface.copy(alpha = 0.14f)),
        )
        Box(
            Modifier.align(Alignment.CenterStart).width(center).height(6.dp).clip(CircleShape)
                .background(if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.3f)),
        )
        Box(
            Modifier.align(Alignment.CenterStart).offset(x = center - knobW / 2).size(width = knobW, height = knobH)
                .shadow(3.dp + 3.dp * press.coerceIn(0f, 1f), CircleShape).clip(CircleShape)
                .background(Color.White.copy(alpha = 1f - 0.18f * press.coerceIn(0f, 1f))),
        )
        // касание по всей ширине: тап ставит значение, горизонтальное движение тянет бегунок; палец и центр бегунка совпадают
        Box(
            Modifier.matchParentSizeCompat()
                .then(if (enabled) Modifier.glassTouch(touch) else Modifier)
                .pointerInput(lo, hi, enabled) {
                    if (!enabled) return@pointerInput
                    val k = 30.dp.toPx()
                    detectTapGestures { off -> cb(lo + sliderFrac(off.x, size.width.toFloat(), k) * span) }
                }
                .pointerInput(lo, hi, enabled) {
                    if (!enabled) return@pointerInput
                    val k = 30.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = { off -> cb(lo + sliderFrac(off.x, size.width.toFloat(), k) * span) },
                    ) { change, _ ->
                        change.consume()
                        cb(lo + sliderFrac(change.position.x, size.width.toFloat(), k) * span)
                    }
                },
        )
    }
}

/** Доля значения по положению пальца: крайние положения - когда центр бегунка (ширина [k]) упирается в край дорожки. */
private fun sliderFrac(x: Float, width: Float, k: Float): Float = ((x - k / 2f) / (width - k).coerceAtLeast(1f)).coerceIn(0f, 1f)

private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.fillMaxWidth().height(40.dp))

/** Поле ввода: в iOS - светло-серая скруглённая плашка без рамки, подпись внутри. */
@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    shape: Shape = MaterialTheme.shapes.extraSmall,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
) {
    if (!UiStyle.ios) {
        androidx.compose.material3.OutlinedTextField(
            value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, textStyle = textStyle,
            label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
            supportingText = supportingText, isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            singleLine = singleLine, minLines = minLines, shape = shape, visualTransformation = visualTransformation,
        )
        return
    }
    if (UiStyle.glasmioOn) {
        GlasmioField(
            value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, textStyle = textStyle,
            label = label, placeholder = placeholder, trailingIcon = trailingIcon ?: iosClear(enabled, value.isNotEmpty()) { onValueChange("") },
            supportingText = supportingText, isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            singleLine = singleLine, minLines = minLines, visualTransformation = visualTransformation,
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.TextField(
        value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, textStyle = textStyle,
        label = null, placeholder = placeholder ?: label, leadingIcon = leadingIcon, trailingIcon = trailingIcon ?: iosClear(enabled, value.isNotEmpty()) { onValueChange("") },
        supportingText = supportingText, isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        singleLine = singleLine, minLines = minLines, shape = adaptiveShape(12.dp), visualTransformation = visualTransformation,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
            focusedContainerColor = scheme.onSurface.copy(alpha = 0.09f), unfocusedContainerColor = scheme.onSurface.copy(alpha = 0.07f),
            disabledContainerColor = scheme.onSurface.copy(alpha = 0.04f), errorContainerColor = scheme.error.copy(alpha = 0.10f),
        ),
    )
}

/** Тот же стиль для поля с выделением и составителем ввода ([TextFieldValue]). */
@Composable
fun OutlinedTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    shape: Shape = MaterialTheme.shapes.extraSmall,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
) {
    if (!UiStyle.ios) {
        androidx.compose.material3.OutlinedTextField(
            value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, textStyle = textStyle,
            label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
            supportingText = supportingText, isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            singleLine = singleLine, minLines = minLines, shape = shape, visualTransformation = visualTransformation,
        )
        return
    }
    if (UiStyle.glasmioOn) {
        GlasmioField(
            value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, textStyle = textStyle,
            label = label, placeholder = placeholder, trailingIcon = trailingIcon ?: iosClear(enabled, value.text.isNotEmpty()) { onValueChange(TextFieldValue("")) },
            supportingText = supportingText, isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            singleLine = singleLine, minLines = minLines, visualTransformation = visualTransformation,
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.TextField(
        value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, textStyle = textStyle,
        label = null, placeholder = placeholder ?: label, leadingIcon = leadingIcon, trailingIcon = trailingIcon ?: iosClear(enabled, value.text.isNotEmpty()) { onValueChange(androidx.compose.ui.text.input.TextFieldValue("")) },
        supportingText = supportingText, isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        singleLine = singleLine, minLines = minLines, shape = adaptiveShape(12.dp), visualTransformation = visualTransformation,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
            focusedContainerColor = scheme.onSurface.copy(alpha = 0.09f), unfocusedContainerColor = scheme.onSurface.copy(alpha = 0.07f),
            disabledContainerColor = scheme.onSurface.copy(alpha = 0.04f), errorContainerColor = scheme.error.copy(alpha = 0.10f),
        ),
    )
}

/** Кнопка очистки поля iOS (серый круг с крестиком), видна только когда есть текст. */
private fun iosClear(enabled: Boolean, hasText: Boolean, onClear: () -> Unit): (@Composable () -> Unit)? =
    if (!enabled || !hasText) null else {
        {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(Color(0x4D3C3C43)).clickable(onClick = onClear),
                contentAlignment = Alignment.Center,
            ) { QIcon(Ico.Close, tint = Color.White, size = 12.dp) }
        }
    }
