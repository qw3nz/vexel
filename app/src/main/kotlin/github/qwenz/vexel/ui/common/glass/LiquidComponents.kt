package github.qwenz.vexel.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Компоненты 'жидкого стекла' iOS 26. Правила HIG, которым они следуют: стекло - только слой управления над содержимым
 * (панели, кнопки, поиск), а не фон списков; стекло внутри стекла не ставим; цвет - у фона кнопки, а не у значка.
 */

/** Состояние пальца на стекле: нажато ли и где. Положение нужно, чтобы свечение 'тянулось' за пальцем. */
@Stable
class GlassTouch {
    var pressed by mutableStateOf(false)
    var pos by mutableStateOf(Offset.Zero)
    var hasPos: Boolean = false
}

@Composable
fun rememberGlassTouch(): GlassTouch = remember { GlassTouch() }

/**
 * Следит за пальцем, ничего не перехватывая (смотрит событие раньше дочерних элементов): клики и прокрутка работают как обычно.
 * Если палец ушёл дальше нескольких 'слопов' (началась прокрутка), нажатие считается отпущенным.
 */
fun Modifier.glassTouch(t: GlassTouch): Modifier = pointerInput(t) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        t.pos = down.position
        t.hasPos = true
        t.pressed = true
        // finally: если жест оборван (экран закрылся, жест сброшен), стекло не должно остаться 'нажатым'
        try {
            var moved = 0f
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed) break
                t.pos = ch.position
                moved += (ch.position - ch.previousPosition).getDistance()
                if (moved > viewConfiguration.touchSlop * 3f) break
            }
        } finally {
            t.pressed = false
        }
    }
}

/**
 * Пружина нажатия стекла. Направления разные (отклик обязан быть мгновенным, отскок оправдан только на
 * отпускании, когда палец «бросает» стекло): нажатие — критически демпфированная быстрота, отпускание —
 * лёгкий перелёт. Анимация идёт от текущего значения, поэтому перехват жеста посреди хода не дёргается.
 */
@Composable
fun glassPressState(touch: GlassTouch, enabled: Boolean = true): State<Float> {
    val target = if (touch.pressed && enabled) 1f else 0f
    val anim = remember { Animatable(target) }
    LaunchedEffect(target) {
        if (target > 0.5f) {
            anim.animateTo(1f, spring(dampingRatio = 1f, stiffness = 900f))
        } else {
            anim.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 500f))
        }
    }
    val result = object : State<Float> {
        override val value: Float get() = anim.value
    }
    return result
}

/**
 * Поверхность из стекла. В стиле iOS - [liquidGlass] (живое, если есть фон, иначе матовое), в 'Классике' - обычный Surface.
 * [tint] - цвет стекла для главного действия (синее стекло); [onClick] включает реакцию на нажатие.
 */
@Composable
fun GlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    style: GlassStyle = GlassStyle.Control,
    tint: Color = Color.Unspecified,
    classicColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    classicElevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    contentColor: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    if (!UiStyle.ios) {
        if (onClick != null) Surface(onClick = onClick, shape = shape, color = classicColor, shadowElevation = classicElevation, modifier = modifier, content = content)
        else Surface(shape = shape, color = classicColor, shadowElevation = classicElevation, modifier = modifier, content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    if (UiStyle.glasmioOn) {
        val color = if (contentColor != Color.Unspecified) contentColor else if (tint != Color.Unspecified) Color.White else scheme.onSurface
        GlasmioPanel(shape, modifier, tint != Color.Unspecified, onClick, color, content)
        return
    }
    val touch = rememberGlassTouch()
    val press = glassPressState(touch, onClick != null)
    val fg = if (contentColor != Color.Unspecified) contentColor else scheme.onSurface
    val click = if (onClick != null) Modifier.glassTouch(touch).clickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick,
    ) else Modifier
    Box(
        modifier.liquidGlass(shape, style, tint, press = { press.value }, touch = touch).clip(shape).then(click),
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) { content() }
    }
}

/** Круглая кнопка из стекла: тулбары, 'назад', 'ещё'. [tint] - цветное стекло (главное действие). */
@Composable
fun GlassIconButton(
    ico: Ico,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    size: Dp = 46.dp,
    tint: Color = Color.Unspecified,
    iconTint: Color = Color.Unspecified,
    iconSize: Dp = 24.dp,
    style: GlassStyle = GlassStyle.Control,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val ic = if (iconTint != Color.Unspecified) iconTint else if (tint != Color.Unspecified) Color.White else scheme.onSurface
    if (UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioIconButton(
            onClick = onClick, enabled = enabled, size = size,
            emphasis = if (tint != Color.Unspecified) io.github.neoruaa.glasmio.glass.GlassEmphasis.Prominent else io.github.neoruaa.glasmio.glass.GlassEmphasis.Regular,
            modifier = modifier.semantics { if (label != null) contentDescription = label },
        ) { QIcon(ico, tint = if (enabled) ic else ic.copy(alpha = 0.38f), size = iconSize) }
        return
    }
    GlassSurface(
        CircleShape, modifier.size(size).semantics { if (label != null) contentDescription = label }, style, tint,
        onClick = if (enabled) onClick else null,
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(), contentAlignment = Alignment.Center) {
            QIcon(ico, tint = if (enabled) ic else ic.copy(alpha = 0.38f), size = iconSize)
        }
    }
}

/** Группа кнопок в одной капсуле стекла (как группа в тулбаре iOS 26). */
@Composable
fun GlassGroup(modifier: Modifier = Modifier, style: GlassStyle = GlassStyle.Control, content: @Composable () -> Unit) {
    GlassSurface(CircleShape, modifier, style) {
        Row(Modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            content()
        }
    }
}

/** Поле поиска в капсуле стекла. [onFocus] сообщает о фокусе (чтобы соседняя кнопка могла уступить место). */
@Composable
fun GlassSearchField(
    query: String,
    onQuery: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    clearLabel: String = "",
    height: Dp = 52.dp,
    onFocus: (Boolean) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    if (UiStyle.glasmioOn) {
        var active by remember { mutableStateOf(false) }
        var field by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(query)) }
        val current = if (field.text == query) field else androidx.compose.ui.text.input.TextFieldValue(query, androidx.compose.ui.text.TextRange(query.length))
        io.github.neoruaa.glasmio.ui.GlasmioSearchBar(
            query = current,
            onQueryChange = { field = it; if (it.text != query) onQuery(it.text) },
            active = active,
            onActiveChange = { active = it; onFocus(it) },
            onClose = { active = false; onQuery(""); focus.clearFocus(); onFocus(false) },
            placeholder = placeholder,
            closeContentDescription = clearLabel,
            modifier = modifier,
            onSearch = { focus.clearFocus() },
        )
        return
    }
    GlassSurface(CircleShape, modifier.height(height), GlassStyle.Bar) {
        Row(Modifier.fillMaxHeight().padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            QIcon(Ico.Search, tint = scheme.onSurfaceVariant, size = 22.dp)
            Box(Modifier.width(10.dp))
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.weight(1f).onFocusChanged { onFocus(it.isFocused) },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1)
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) Box(
                Modifier.size(36.dp).clip(CircleShape).clickable(role = Role.Button) { onQuery("") }.semantics { contentDescription = clearLabel },
                contentAlignment = Alignment.Center,
            ) { QIcon(Ico.Close, tint = scheme.onSurfaceVariant, size = 20.dp) }
        }
    }
}
