package github.qwenz.vexel.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.GlasmioToolbarActionGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioEditableText
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList

/** Слой с содержимым экрана (холст редактора, список проектов), из которого стекло Glasmio берёт картинку. */
@Composable
fun rememberGlasmioCanvas(bg: Color): LayerBackdrop {
    val onDraw = remember(bg) { { s: ContentDrawScope -> with(s) { drawRect(bg); drawContent() } } }
    return rememberLayerBackdrop(onDraw = onDraw)
}

fun Modifier.recordGlasmio(canvas: LayerBackdrop, enabled: Boolean): Modifier =
    if (enabled) this.layerBackdrop(canvas) else this

/**
 * Слои над записанным содержимым: всё стекло, меню и алерты внутри берут картинку из [canvas].
 * В самом записываемом содержимом провайдера быть не должно, иначе слой рисует сам себя.
 */
@Composable
fun GlasmioOver(canvas: LayerBackdrop, enabled: Boolean, content: @Composable () -> Unit) {
    if (enabled) GlasmioBackdropProvider(canvas, content) else content()
}

/** Панель или капсула на настоящем стекле Glasmio. Вложенные кнопки берут картинку у самой панели. */
@Composable
internal fun GlasmioPanel(
    shape: Shape,
    modifier: Modifier,
    prominent: Boolean,
    onClick: (() -> Unit)?,
    contentColor: Color,
    content: @Composable () -> Unit,
) {
    val surface = rememberLayerBackdrop()
    GlassSurface(
        modifier = modifier,
        shape = shape,
        emphasis = if (prominent) GlassEmphasis.Prominent else GlassEmphasis.Regular,
        exportedBackdrop = surface,
        onClick = onClick,
        contentAlignment = Alignment.TopStart,
    ) {
        Box(Modifier.clip(shape), propagateMinConstraints = true) {
            CompositionLocalProvider(LocalContentColor provides contentColor, LocalGlassBackdrop provides surface) { content() }
        }
    }
}

/** Кнопка произвольной формы (значок над подписью, плитка, вкладка) на настоящем стекле Glasmio. */
@Composable
internal fun GlasmioTap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val fg = if (selected) Color.White else GlasmioTheme.colors.content
    GlassSurface(
        modifier = modifier,
        shape = shape,
        emphasis = if (selected) GlassEmphasis.Prominent else GlassEmphasis.Regular,
        enabled = enabled,
        onClick = onClick,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) fg else fg.copy(alpha = 0.38f)) { content() }
    }
}

/** Капсула с кнопками-значками: в Glasmio - его слитная группа действий, иначе наша стеклянная капсула. */
@Composable
internal fun GlassActions(
    shape: Shape,
    modifier: Modifier = Modifier,
    classicColor: Color,
    classicElevation: Dp,
    content: @Composable RowScope.() -> Unit,
) {
    if (UiStyle.glasmioOn) GlasmioToolbarActionGroup(modifier, content = content)
    else github.qwenz.vexel.ui.common.GlassSurface(shape, modifier, classicColor = classicColor, classicElevation = classicElevation) { Row(content = content) }
}

/** Плашка вокруг мелкого поля инспектора: в Glasmio - его сгруппированный список. */
@Composable
internal fun FieldRow(
    modifier: Modifier,
    classicShape: Shape,
    classicColor: Color,
    padding: Dp,
    spacing: Dp,
    content: @Composable RowScope.() -> Unit,
) {
    val arrangement = Arrangement.spacedBy(spacing)
    if (UiStyle.glasmioOn) GlasmioGroupedList(modifier) {
        Row(Modifier.fillMaxSize().padding(horizontal = padding), arrangement, Alignment.CenterVertically, content)
    } else Row(modifier.clip(classicShape).background(classicColor).padding(horizontal = padding), arrangement, Alignment.CenterVertically, content)
}

/** Мелкие поля инспектора: в Glasmio - его редактор текста (iOS-выделение и меню правки), иначе обычный BasicTextField. */
@Composable
internal fun BasicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    textStyle: TextStyle = TextStyle.Default,
    cursorBrush: Brush,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    if (!UiStyle.glasmioOn) {
        androidx.compose.foundation.text.BasicTextField(
            value = value, onValueChange = onValueChange, modifier = modifier, singleLine = singleLine, textStyle = textStyle,
            cursorBrush = cursorBrush, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        )
        return
    }
    var state by remember { mutableStateOf(TextFieldValue(value)) }
    var lastText by remember(value) { mutableStateOf(value) }
    GlasmioEditableText(
        value = state.copy(text = value),
        onValueChange = { next ->
            state = next
            if (next.text != lastText) { lastText = next.text; onValueChange(next.text) }
        },
        modifier = modifier, singleLine = singleLine, textStyle = textStyle, cursorBrush = cursorBrush,
        keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
    )
}
