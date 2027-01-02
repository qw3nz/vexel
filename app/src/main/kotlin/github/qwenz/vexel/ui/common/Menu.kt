package github.qwenz.vexel.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.i18n.tr

/** Стиль интерфейса приложения: пока в стиле iOS меняется только внешний вид меню. */
object UiStyle {
    var ios by mutableStateOf(false)
    /** Лаборатория: настоящий Glasmio вместо собственных iOS-компонентов (только в стиле iOS). */
    var glasmio by mutableStateOf(false)
    /** Размер нижних панелей редактора (1 - как есть). */
    var panelScale by androidx.compose.runtime.mutableFloatStateOf(0.9f)
    /** Редактор в стиле Figma: плавающая панель у слоя и компактный инспектор. */
    var figma by androidx.compose.runtime.mutableStateOf(true)
    /** Подписи под значками плавающей панели. */
    var figmaLabels by androidx.compose.runtime.mutableStateOf(true)
    val glasmioOn: Boolean get() = ios && glasmio
    /** Новый чистый дизайн Material 3 (включается в настройках). false - прежний вид 'как в v99' (по умолчанию). */
    var clean by mutableStateOf(false)
    /** Чистый M3 включается только вне стиля iOS. */
    val modern: Boolean get() = clean && !ios
    /** Новая панель свойств (вкладки) и её размер: false - компактная, true - большая. */
    var newProps by mutableStateOf(false)
    var bigProps by mutableStateOf(false)
    /** Плавающая мини-панель у выделения: сдвиг от авто-позиции (dp), компактный вид и скрыта ли она. */
    var barDx by androidx.compose.runtime.mutableFloatStateOf(0f)
    var barDy by androidx.compose.runtime.mutableFloatStateOf(0f)
    var barMini by mutableStateOf(false)
    var barHidden by mutableStateOf(false)
}

/** Пункты меню описываются обычным кодом: Glasmio должен знать их число ещё до открытия. */
class VexelMenuScope {
    internal val entries = ArrayList<VexelMenuEntry>()

    fun item(
        title: String,
        onClick: () -> Unit,
        ico: Ico? = null,
        checked: Boolean? = null,
        enabled: Boolean = true,
        destructive: Boolean = false,
    ) { entries += VexelMenuEntry.Item(title, onClick, ico, checked, enabled, destructive) }

    /** Подпись раздела; в меню Glasmio разделы отделяются только чертой. */
    fun section(text: String) { entries += VexelMenuEntry.Section(text) }

    fun divider() { entries += VexelMenuEntry.Divider }
}

internal sealed class VexelMenuEntry {
    class Item(val title: String, val onClick: () -> Unit, val ico: Ico?, val checked: Boolean?, val enabled: Boolean, val destructive: Boolean) : VexelMenuEntry()
    class Section(val text: String) : VexelMenuEntry()
    object Divider : VexelMenuEntry()
}

/**
 * Выпадающее меню вместе с кнопкой, из которой оно растёт: [anchor] получает действие "открыть или закрыть".
 * Glasmio - его GlasmioCascadingMenu (стекло перетекает из кнопки), Material 3 - родное меню Compose,
 * iOS - стекло, Vexel - мягкая карточка со скруглением 20.
 */
@Composable
fun VexelMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    anchor: @Composable (toggle: () -> Unit) -> Unit,
    items: VexelMenuScope.() -> Unit,
) {
    val entries = VexelMenuScope().apply(items).entries
    if (UiStyle.glasmioOn) {
        GlasmioVexelMenu(expanded, onExpandedChange, anchor, entries)
        return
    }
    val dismiss = { onExpandedChange(false) }
    val content: @Composable ColumnScope.() -> Unit = {
        for (e in entries) when (e) {
            is VexelMenuEntry.Item -> MaterialMenuItem(e)
            is VexelMenuEntry.Section -> MenuSection(e.text)
            VexelMenuEntry.Divider -> HorizontalDivider()
        }
    }
    Box {
        anchor { onExpandedChange(!expanded) }
        when {
            UiStyle.ios -> DropdownMenu(
                expanded = expanded, onDismissRequest = dismiss,
                shape = adaptiveShape(26.dp),
                containerColor = (if (isDarkUi()) Color(0xFF2C2C2E) else Color(0xFFF7F7FA)).copy(alpha = 0.88f),
                tonalElevation = 0.dp, shadowElevation = 22.dp,
                modifier = Modifier.glassRim(RoundedCornerShape(26.dp)),
                content = content,
            )
            UiStyle.modern -> DropdownMenu(
                expanded = expanded, onDismissRequest = dismiss,
                // Material 3: у меню форма extra-small (4dp), контейнер surfaceContainer, тональное возвышение 2
                shape = MaterialTheme.shapes.extraSmall, containerColor = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp, shadowElevation = 0.dp, content = content,
            )
            else -> DropdownMenu(
                expanded = expanded, onDismissRequest = dismiss,
                shape = RoundedCornerShape(20.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 0.dp, shadowElevation = 8.dp,
                modifier = Modifier.glassRim(RoundedCornerShape(20.dp)), content = content,
            )
        }
    }
}

@Composable
private fun GlasmioVexelMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    anchor: @Composable (toggle: () -> Unit) -> Unit,
    entries: List<VexelMenuEntry>,
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    Box(
        Modifier.onGloballyPositioned {
            bounds = Rect(it.localToWindow(Offset.Zero), Size(it.size.width.toFloat(), it.size.height.toFloat()))
        },
    ) {
        anchor { onExpandedChange(!expanded) }
        if (!expanded || bounds == null) return@Box
        // меню библиотеки само считает ширину по самой длинной подписи, высоту и место под значки и галочки
        val colors = io.github.neoruaa.glasmio.core.GlasmioTheme.colors
        val items = ArrayList<io.github.neoruaa.glasmio.ui.GlasmioCascadingMenuItem>()
        var separate = false
        for (e in entries) when (e) {
            is VexelMenuEntry.Item -> {
                val ico = e.ico
                val tint = if (e.destructive) colors.destructive else colors.content
                items += io.github.neoruaa.glasmio.ui.GlasmioCascadingMenuItem(
                    title = e.title,
                    destructive = e.destructive,
                    separatorBefore = separate && items.isNotEmpty(),
                    enabled = e.enabled,
                    onClick = e.onClick,
                    icon = if (ico == null) null else { { QIcon(ico, tint = tint, size = 20.dp) } },
                    checked = e.checked,
                )
                separate = false
            }
            // подписи разделов в Glasmio заменяет черта
            is VexelMenuEntry.Section, VexelMenuEntry.Divider -> separate = true
        }
        io.github.neoruaa.glasmio.ui.GlasmioCascadingMenu(
            anchorBounds = bounds,
            items = items,
            title = tr("menu"),
            expandedDescription = "",
            collapsedDescription = "",
            onDismiss = { onExpandedChange(false) },
            useAccentIcons = false,
        )
    }
}

/** Подпись раздела в меню: группирует пункты, чтобы длинные списки не сливались в одну простыню. */
@Composable
private fun MenuSection(text: String) {
    // Material 3: подпись группы - labelSmall приглушённым цветом, а не акцентом
    Text(
        text, Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
        style = if (UiStyle.modern) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
        color = if (UiStyle.modern) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun MaterialMenuItem(item: VexelMenuEntry.Item) {
    val error = MaterialTheme.colorScheme.error
    val ico = item.ico
    androidx.compose.material3.DropdownMenuItem(
        text = { Text(item.title, color = if (item.destructive) error else Color.Unspecified) },
        onClick = item.onClick,
        enabled = item.enabled,
        leadingIcon = if (ico == null) null else { { if (item.destructive) QIcon(ico, tint = error) else QIcon(ico) } },
        trailingIcon = if (item.checked == true) { { QIcon(Ico.Check) } } else null,
    )
}
