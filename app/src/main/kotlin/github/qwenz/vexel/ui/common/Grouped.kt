package github.qwenz.vexel.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.ui.theme.IosMotion

/** Группа строк настроек с подписью сверху: в стиле Glasmio - настоящий сгруппированный список iOS. */
@Composable
fun SettingsGroup(header: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (header != null) Text(
            header, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioGroupedList(content = content)
        else Surface(shape = adaptiveShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(content = content)
        }
        if (footer != null) Text(
            footer, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Цветной квадрат со значком, как в настройках iOS. */
@Composable
fun IconSquare(ico: Ico, color: Color) {
    Box(Modifier.size(32.dp).clip(adaptiveShape(9.dp)).background(color), contentAlignment = Alignment.Center) {
        QIcon(ico, tint = Color.White, size = 18.dp)
    }
}

/**
 * Строка группы: значок, название, значение справа. С [body] строка раскрывается по нажатию ([expanded]),
 * без него [onClick] ведёт дальше.
 */
@Composable
fun SettingsRow(
    ico: Ico,
    color: Color,
    title: String,
    value: String? = null,
    first: Boolean = false,
    expanded: Boolean = false,
    onClick: (() -> Unit)? = null,
    body: (@Composable () -> Unit)? = null,
) {
    val turn by animateFloatAsState(if (expanded) 90f else 0f, tween(260, easing = IosMotion.ease), label = "chevron")
    val chevron: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (onClick != null) Box(Modifier.graphicsLayer { rotationZ = turn }) {
                QIcon(Ico.ChevronRight, size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioListRow(
            title, leading = { IconSquare(ico, color) }, onClick = onClick, trailing = chevron, showTopSeparator = !first,
        )
    } else {
        if (!first) Box(Modifier.fillMaxWidth().padding(start = 60.dp).heightIn(min = 1.dp, max = 1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Row(
            Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconSquare(ico, color)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2)
            chevron()
        }
    }
    if (body != null) AnimatedVisibility(
        expanded,
        enter = expandVertically(tween(320, easing = IosMotion.ease)) + fadeIn(tween(220, delayMillis = 60)),
        exit = shrinkVertically(tween(260, easing = IosMotion.ease)) + fadeOut(tween(140)),
    ) { Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp)) { body() } }
}
