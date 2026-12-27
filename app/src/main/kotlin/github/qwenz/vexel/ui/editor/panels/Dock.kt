package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.theme.DsShape
import github.qwenz.vexel.ui.common.GlassSurface
import github.qwenz.vexel.ui.common.GlassStyle
import github.qwenz.vexel.ui.common.WithoutBackdrop
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.UiStyle
import github.qwenz.vexel.ui.common.frostedGlass
import github.qwenz.vexel.ui.common.glassBorder
import github.qwenz.vexel.ui.common.glassElevation
import github.qwenz.vexel.ui.common.glassColor

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.render.BoolOp
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.theme.Motion

private enum class QuickTool { FONT, SIZE, BOX, WEIGHT, SHAPE, CORNER, FILL, STROKE, OPACITY, GRADIENT, SHADOW, BLUR, IMAGE }

/**
 * Панель над выделением. Свёрнутая - пилюля с основными кнопками; тяните её вверх (или нажмите на ручку) -
 * раскроется большая панель инструментов выбранного слоя: шрифт, размер, цвет, обводка и т. д.
 */
@Composable
fun SelectionDock(
    state: EditorState,
    expanded: Boolean,
    onExpanded: (Boolean) -> Unit,
    onEditText: (String) -> Unit,
    onOpenPanel: (Panel) -> Unit,
) {
    val drag = Modifier.pointerInput(expanded) {
        val threshold = 24.dp.toPx()
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { if (total < -threshold) onExpanded(true) else if (total > threshold) onExpanded(false) },
            onDragCancel = {},
        ) { _, dy -> total += dy }
    }
    Column(
        Modifier.animateContentSize(Motion.spatial()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DockHandle(drag) { onExpanded(!expanded) }
        if (expanded && !UiStyle.newProps) github.qwenz.vexel.ui.common.PanelScale {
            GlassSurface(
                if (UiStyle.modern) MaterialTheme.shapes.extraLarge else DsShape.sheet,
                Modifier.fillMaxWidth(), GlassStyle.Panel,
                classicColor = MaterialTheme.colorScheme.surfaceContainerLow, classicElevation = 3.dp,
            ) {
                Column(Modifier.height(400.dp).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    PropsPanel(state, onEditText, onOpenPanel) { onExpanded(false) }
                }
            }
        }
        else if (expanded && UiStyle.newProps) github.qwenz.vexel.ui.common.PanelScale { QuickPanel(state, onEditText, onOpenPanel) { onExpanded(false) } }
        else PillBar(state, drag)
    }
}

@Composable
private fun DockHandle(drag: Modifier, onClick: () -> Unit) {
    val modern = UiStyle.modern
    val scheme = MaterialTheme.colorScheme
    // вся полоса ручки - зона нажатия (48 dp по высоте), а не только 28x4
    Box(
        // Material 3: цель ручки - не меньше 48dp по высоте (сама полоска остаётся тонкой)
        Modifier.fillMaxWidth().then(drag).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).height(if (modern) 48.dp else 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.width(if (modern) 32.dp else 28.dp).height(4.dp).clip(CircleShape).background(if (modern) scheme.onSurfaceVariant.copy(alpha = 0.4f) else scheme.outline))
            if (!modern) Text(tr("dock_tools"), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
    }
}

/** Меню булевых операций (как в графических редакторах). */
@Composable
fun BoolMenu(state: EditorState, open: Boolean, onOpenChange: (Boolean) -> Unit, anchor: @Composable (toggle: () -> Unit) -> Unit) {
    val context = LocalContext.current
    github.qwenz.vexel.ui.common.VexelMenu(open, onOpenChange, anchor) {
        val count = state.selectedNodes().count { it.visible }
        val groups = listOf(
            listOf(BoolOp.UNION to Ico.BoolUnion, BoolOp.DIFFERENCE to Ico.BoolDiff,
                BoolOp.INTERSECT to Ico.BoolIntersect, BoolOp.EXCLUDE to Ico.BoolExclude),
            listOf(BoolOp.COMBINE to Ico.BoolCombine, BoolOp.DIVIDE to Ico.BoolDivide, BoolOp.FLATTEN to Ico.BoolFlatten),
        )
        for ((gi, group) in groups.withIndex()) {
            if (gi > 0) divider()
            for ((op, ico) in group) {
                val need = if (op == BoolOp.COMBINE || op == BoolOp.FLATTEN) 1 else 2
                item(op.title, onClick = {
                        onOpenChange(false)
                        if (!state.applyBool(op)) Toast.makeText(context, tr("op_failed"), Toast.LENGTH_SHORT).show()
                    }, ico = ico, enabled = count >= need)
            }
        }
    }
}

@Composable
private fun PillBar(state: EditorState, drag: Modifier) {
    var boolMenu by remember { mutableStateOf(false) }
    var saveComp by remember { mutableStateOf(false) }
    if (saveComp) SaveComponentDialog(state) { saveComp = false }
    val buttons: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        // крестик первым: снимает выделение, и плашка уходит
        QIconButton(Ico.Close, { state.clearSelection() }, label = tr("close"))
        QIconButton(Ico.Duplicate, { state.duplicateSelected() }, label = tr("duplicate"))
        QIconButton(Ico.Copy, { state.copySelection() }, label = tr("copy"))
        BoolMenu(state, boolMenu, { boolMenu = it }) { toggle -> QIconButton(Ico.Bool, toggle, label = tr("combine_shapes")) }
        QIconButton(Ico.Forward, { state.reorder(forward = true, toEnd = false) }, label = tr("up"))
        QIconButton(Ico.Backward, { state.reorder(forward = false, toEnd = false) }, label = tr("down"))
        if (state.canMaskSelection()) QIconButton(Ico.Mask, { state.toggleMask() }, label = tr(if (state.selectionIsMask()) "mask_off" else "mask_below"))
        if (state.hasGroupSelected()) QIconButton(Ico.Ungroup, { state.ungroup() }, label = tr("ungroup"))
        else if (state.selection.size > 1) QIconButton(Ico.Group, { state.group() }, label = tr("group"))
        // эффекты: эхо для одной фигуры, переход для двух. Место общее с замком (замок остаётся в раскрытой панели)
        val picked = state.selectedNodes()
        if (picked.size == 1 && github.qwenz.vexel.data.Echo.canEcho(picked[0])) {
            QIconButton(Ico.Layers, { state.effect = "echo" }, label = tr("echo"))
        }
        else if (picked.size == 2 && picked.none { it.kind == NodeKind.TEXT || it.kind == NodeKind.IMAGE })
            QIconButton(Ico.Shapes, { state.effect = "blend" }, label = tr("blend"))
        else QIconButton(Ico.Lock, { state.updateSelected { it.copy(locked = true) }; state.clearSelection() }, label = tr("lock"))
        QIconButton(Ico.Delete, { state.deleteSelected() }, label = tr("delete"))
        if (github.qwenz.vexel.data.Library.layers != null) QIconButton(Ico.Paste, { state.pasteLayers() }, label = tr("paste"))
        QIconButton(Ico.SaveComp, { saveComp = true }, label = tr("comp_save_short"))
    }
    if (UiStyle.glasmioOn) {
        Box(drag.horizontalScroll(rememberScrollState())) { io.github.neoruaa.glasmio.glass.GlasmioToolbarActionGroup(content = buttons) }
        return
    }
    GlassSurface(
        // Material 3: панель действий - floating toolbar капсулой (full), контейнер surface-container, тональный уровень 2 (3dp).
        // Vexel/iOS - прежняя форма с тенью.
        CircleShape, drag, GlassStyle.Bar,
        classicColor = if (UiStyle.modern) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        classicElevation = if (UiStyle.modern) 3.dp else 6.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            content = buttons,
        )
    }
}

@Composable
private fun Swatch(argb: Int) {
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(if (argb == 0) Color.Transparent else Color(argb))
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

/** Крупная плашка инструмента: значок + подпись. */
@Composable
private fun ToolChip(label: String, selected: Boolean, icon: @Composable () -> Unit, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    if (UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.GlasmioTap(onClick, selected = selected, shape = CircleShape) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                icon()
                Text(label, style = MaterialTheme.typography.titleSmall, color = androidx.compose.material3.LocalContentColor.current, maxLines = 1)
            }
        }
        return
    }
    if (UiStyle.modern) {
        // M3 Expressive: выбранная плашка раскрывается и показывает подпись, остальные - только значок
        Surface(
            shape = DsShape.chip,
            color = if (selected) scheme.primaryContainer else scheme.secondaryContainer,
            contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
            modifier = Modifier.animateContentSize(Motion.standard()).clip(DsShape.chip).clickable(onClick = onClick),
        ) {
            Row(
                Modifier.heightIn(min = 48.dp).padding(horizontal = if (selected) 18.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                icon()
                if (selected) Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            }
        }
        return
    }
    Surface(
        shape = if (selected && !UiStyle.ios) DsShape.control else DsShape.tile,
        color = if (selected) scheme.primaryContainer else scheme.secondaryContainer,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
        modifier = Modifier.clip(DsShape.tile).clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            icon()
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}

/** Действие: значок над подписью. */
@Composable
private fun ActionItem(ico: Ico, label: String, onClick: () -> Unit) {
    if (UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.GlasmioTap(onClick, Modifier.width(84.dp)) {
            Column(Modifier.padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val tint = androidx.compose.material3.LocalContentColor.current
                QIcon(ico, tint = tint, size = 28.dp)
                Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
        return
    }
    Column(
        Modifier.width(84.dp).clip(DsShape.tile).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        QIcon(ico, tint = MaterialTheme.colorScheme.primary, size = 28.dp)
        Text(
            label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Шапка раскрытой панели в стиле M3 Expressive: круглый значок, название, пара «копировать | удалить» и сворачивание.
 * Кнопки - не меньше 48dp, у каждой есть подпись для screen reader; у соединённой пары внутренние углы меньше внешних.
 */
@Composable
private fun M3Header(title: String, onDuplicate: () -> Unit, onDelete: () -> Unit, onCollapse: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
            QIcon(Ico.Style, tint = scheme.onPrimaryContainer)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        // две соединённые кнопки (connected button group): у соседних краёв маленькие скругления
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                Modifier.size(width = 56.dp, height = 48.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onDuplicate)
                    .semantics { contentDescription = tr("duplicate") }
                    .background(scheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) { QIcon(Ico.Duplicate, tint = scheme.onSecondaryContainer) }
            Box(
                Modifier.size(width = 56.dp, height = 48.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 24.dp, bottomEnd = 24.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onDelete)
                    .semantics { contentDescription = tr("delete") }
                    .background(scheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) { QIcon(Ico.Delete, tint = scheme.onErrorContainer) }
        }
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onCollapse)
                .semantics { contentDescription = tr("close") }.background(scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) { QIcon(Ico.Close, tint = scheme.onSurfaceVariant) }
    }
}
