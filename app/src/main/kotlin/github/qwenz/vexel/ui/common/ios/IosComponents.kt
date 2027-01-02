package github.qwenz.vexel.ui.common

import github.qwenz.vexel.ui.theme.DsShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.Modifier.Node
import kotlinx.coroutines.launch

/**
 * Компоненты, которые в стиле iOS выглядят иначе, чем в Material 3. Имена и параметры совпадают с material3: файлы приложения
 * импортируют их отсюда, поэтому в стиле iOS меняется всё приложение, а в 'Классике' вызывается обычный Material 3.
 */

/** Нажатие в iOS: без волны, цвет под пальцем слегка темнеет (HIG: отклик должен быть мгновенным и тихим). */
object IosPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = -1

    private class PressNode(private val source: InteractionSource) : Node(), DrawModifierNode {
        private var pressed by mutableStateOf(false)
        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> pressed = true
                        is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                        else -> Unit
                    }
                }
            }
        }
        override fun ContentDrawScope.draw() {
            drawContent()
            if (pressed) drawRect(Color.Gray.copy(alpha = 0.2f))
        }
    }
}

/** Алерт iOS: узкая скруглённая карточка, заголовок и текст по центру, кнопки внизу в ряд, разделённые тонкими линиями. */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape? = null,
    containerColor: Color = Color.Unspecified,
) {
    if (WinMode.on) {
        WinAlertDialog(onDismissRequest, confirmButton, dismissButton, icon, title, text)
        return
    }
    if (!UiStyle.ios) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest, confirmButton = confirmButton, modifier = modifier, dismissButton = dismissButton,
            icon = icon, title = title, text = text, shape = shape ?: AlertDialogDefaults.shape,
            containerColor = containerColor.takeOrElse { AlertDialogDefaults.containerColor },
        )
        return
    }
    if (UiStyle.glasmioOn) {
        // Лаборатория: настоящий iOS-алерт Glasmio вместе с его кнопками, слоты остаются нашими
        val sch = MaterialTheme.colorScheme
        io.github.neoruaa.glasmio.ui.GlasmioAlertDialog(onDismissRequest = onDismissRequest, title = "", modifier = modifier, titleContent = title) {
          androidx.compose.runtime.CompositionLocalProvider(LocalGlasmioInAlert provides true) {
            Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                if (icon != null) { icon(); Box(Modifier.height(8.dp)) }
                if (text != null) androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(color = sch.onSurfaceVariant, textAlign = TextAlign.Center),
                ) { text() }
            }
            Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dismissButton != null) Box(Modifier.weight(1f)) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalGlasmioAlertRole provides io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole.Cancel) { dismissButton() }
                }
                Box(Modifier.weight(1f)) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalGlasmioAlertRole provides io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole.Default) { confirmButton() }
                }
            }
          }
        }
        return
    }
    val scheme = MaterialTheme.colorScheme
    val card = SquircleShape(34.dp)
    val dark = isDarkUi()
    val enter = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { enter.animateTo(1f, androidx.compose.animation.core.spring(1f, 500f)) }
    Dialog(onDismissRequest = onDismissRequest, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = card, color = containerColor.takeOrElse { if (dark) Color(0xFF2C2C2E).copy(alpha = 0.86f) else Color(0xFFF7F7FA).copy(alpha = 0.88f) },
            shadowElevation = 24.dp,
            modifier = modifier.width(300.dp).graphicsLayer {
                val e = enter.value
                val sc = 1.2f - 0.2f * e
                scaleX = sc; scaleY = sc; alpha = e.coerceIn(0f, 1f)
            }.glassRim(card),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 24.dp).heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (icon != null) { icon(); Box(Modifier.height(8.dp)) }
                    if (title != null) androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                    ) { title() }
                    if (text != null) {
                        Box(Modifier.height(6.dp))
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurfaceVariant, textAlign = TextAlign.Center),
                        ) { text() }
                    }
                }
                val cells = buildList<@Composable () -> Unit> { if (dismissButton != null) add(dismissButton); add(confirmButton) }
                IosAlertActions(cells, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp).height(48.dp))
            }
        }
    }
}

/** Плашка-фильтр: в iOS - серая капсула, выбранная заливается акцентным цветом (без рамок и галочек). */
@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape? = null,
) {
    if (!UiStyle.ios) {
        // Material 3: чипы filter - форма 8dp (corner-small) из шкалы; можно переопределить параметром
        androidx.compose.material3.FilterChip(
            selected = selected, onClick = onClick, label = label, modifier = modifier, enabled = enabled,
            leadingIcon = leadingIcon, trailingIcon = trailingIcon,
            // Material 3 Expressive: у filter chip своя форма из темы (не выбран - small, выбран - full)
            shape = shape ?: if (UiStyle.modern) androidx.compose.material3.FilterChipDefaults.shape else DsShape.chip,
        )
        return
    }
    if (UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioButton(
            onClick = onClick, modifier = modifier.semantics { this.selected = selected }, enabled = enabled,
            emphasis = if (selected) io.github.neoruaa.glasmio.glass.GlassEmphasis.Prominent else io.github.neoruaa.glasmio.glass.GlassEmphasis.Regular,
            size = io.github.neoruaa.glasmio.ui.GlasmioButtonSize.Medium,
        ) {
            leadingIcon?.invoke()
            label()
            trailingIcon?.invoke()
        }
        return
    }
    val scheme = MaterialTheme.colorScheme
    val bg = androidx.compose.animation.animateColorAsState(if (selected) scheme.primary else scheme.surfaceContainerHigh, label = "chip").value
    val fg = if (selected) scheme.onPrimary else scheme.onSurface
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 420f), label = "chipPress",
    )
    Row(
        modifier.height(34.dp)
            .graphicsLayer { val k = 1f - 0.05f * press.coerceIn(0f, 1.5f); scaleX = k; scaleY = k }
            .clip(CircleShape).background(bg)
            .then(if (selected) Modifier.glassRim(CircleShape) else Modifier)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides fg.copy(alpha = if (enabled) 1f else 0.4f),
            androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.labelLarge,
        ) {
            if (leadingIcon != null) { leadingIcon(); Box(Modifier.width(6.dp)) }
            label()
            if (trailingIcon != null) { Box(Modifier.width(6.dp)); trailingIcon() }
        }
    }
}
