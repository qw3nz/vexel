package github.qwenz.vexel.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.roundToInt

/** Кнопка внутри iOS-алерта сама регистрирует действие в ячейке; сам жест обрабатывает ряд целиком. */
class AlertCell { var onClick: () -> Unit = {}; var enabled: Boolean = true; var bold: Boolean = false }
val LocalAlertCell = compositionLocalOf<AlertCell?> { null }

/**
 * Ряд кнопок алерта: один жест на весь ряд. Палец может скользить между кнопками -
 * подсветка перетекает пружиной, нажатие срабатывает при отпускании, зона нажатия = вся ячейка.
 */
@Composable
fun IosAlertActions(cells: List<@Composable () -> Unit>, modifier: Modifier = Modifier) {
    val holders = remember(cells.size) { List(cells.size) { AlertCell() } }
    var widthPx by remember { mutableIntStateOf(0) }
    var hot by remember { mutableIntStateOf(-1) }
    val pos = remember { Animatable(0f) }
    val vis = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current
    val n = cells.size.coerceAtLeast(1)
    val gapPx = with(LocalDensity.current) { 8.dp.toPx() }
    val cellW = if (widthPx > 0) (widthPx - gapPx * (n - 1)) / n else 0f
    val stride = cellW + gapPx
    val spec = spring<Float>(dampingRatio = 1f, stiffness = 500f)
    LaunchedEffect(hot, cellW, stride) {
        if (hot >= 0 && cellW > 0f) {
            if (vis.value < 0.01f) pos.snapTo(hot * stride) else pos.animateTo(hot * stride, spec)
            vis.animateTo(1f, spring(1f, 700f))
        } else vis.animateTo(0f, spring(1f, 300f))
    }
    val dark = github.qwenz.vexel.ui.common.isDarkUi()
    Box(
        modifier.fillMaxWidth().height(48.dp).onSizeChanged { widthPx = it.width }
            .pointerInput(n, widthPx) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent(PointerEventPass.Initial)
                        val first = down.changes.firstOrNull { it.pressed } ?: continue
                        fun idx(x: Float) = (x / ((widthPx + gapPx) / n.toFloat())).toInt().coerceIn(0, n - 1)
                        var cur = idx(first.position.x)
                        if (holders[cur].enabled) hot = cur
                        first.consume()
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull() ?: break
                            ch.consume()
                            if (!ch.pressed) {
                                val inside = ch.position.y in 0f..size.height.toFloat() && ch.position.x in 0f..widthPx.toFloat()
                                val target = hot
                                hot = -1
                                if (target >= 0 && inside) holders[target].onClick()
                                break
                            }
                            val i = idx(ch.position.x)
                            if (i != cur) { cur = i; if (holders[i].enabled) { hot = i; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } else hot = -1 }
                        }
                    }
                }
            },
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            cells.forEachIndexed { i, c ->
                val primary = i == n - 1
                val fill = if (primary) MaterialTheme.colorScheme.primary
                    else if (dark) Color(0x52787880) else Color(0x28787880)
                val fg = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                Box(Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(
                        LocalAlertCell provides holders[i],
                        androidx.compose.material3.LocalContentColor provides fg,
                    ) { c() }
                }
            }
        }
        if (cellW > 0f) Box(
            Modifier.offset { IntOffset(pos.value.roundToInt(), 0) }
                .width(with(LocalDensity.current) { cellW.toDp() }).fillMaxSize()
                .alpha(vis.value).clip(CircleShape)
                .background((if (dark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.10f))),
        )
    }
}

/** Роль кнопки внутри алерта Glasmio; вне такого алерта - null. */
val LocalGlasmioAlertRole = compositionLocalOf<io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole?> { null }

/** Заменяет material3 TextButton: внутри iOS-алерта только регистрирует действие и рисует подпись. */
@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: androidx.compose.material3.ButtonColors = androidx.compose.material3.ButtonDefaults.textButtonColors(),
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.material3.ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val cell = LocalAlertCell.current
    val role = LocalGlasmioAlertRole.current
    if (UiStyle.glasmioOn && role != null) {
        io.github.neoruaa.glasmio.ui.GlasmioAlertButton(text = "", onClick = onClick, modifier = Modifier.fillMaxWidth(), role = role, enabled = enabled) {
            val fg = if (role == io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole.Default) Color.White else io.github.neoruaa.glasmio.core.GlasmioTheme.colors.content
            CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides fg,
                androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            ) { content() }
        }
        return
    }
    if (UiStyle.glasmioOn && cell == null) {
        io.github.neoruaa.glasmio.ui.GlasmioButton(
            onClick = onClick, modifier = modifier, enabled = enabled,
            size = io.github.neoruaa.glasmio.ui.GlasmioButtonSize.Medium, content = content,
        )
        return
    }
    if (cell == null) {
        androidx.compose.material3.TextButton(onClick = onClick, modifier = modifier, enabled = enabled, colors = colors, contentPadding = contentPadding, content = content)
        return
    }
    cell.onClick = onClick; cell.enabled = enabled
    val scheme = MaterialTheme.colorScheme
    CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides (if (enabled) androidx.compose.material3.LocalContentColor.current else androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.4f)),
        androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    ) { Row(Modifier, verticalAlignment = Alignment.CenterVertically, content = content) }
}
