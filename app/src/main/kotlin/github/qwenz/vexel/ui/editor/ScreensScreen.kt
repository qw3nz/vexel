package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import github.qwenz.vexel.data.Library
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.FilledTonalButton
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.OutlinedButton
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.ProjectThumb
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import github.qwenz.vexel.ui.common.VexelMenu
import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.theme.DsShape

/** Все экраны проекта крупными превью: перейти, добавить, переставить, скопировать в другой проект. */
@Composable
fun ScreensScreen(visible: Boolean, state: EditorState, onClose: () -> Unit, onOpened: () -> Unit) {
    var renaming by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf<Int?>(null) }
    val clip = Library.screens
    fun open(i: Int) { state.switchPage(i); state.fitted = false; onOpened() }

    FullScreen(
        visible, onClose, tr("screens"), flash = state.flash,
        actions = {
            QIconButton(Ico.Copy, { state.copyScreens(state.pages.indices.toList()) }, label = tr("screens_copy_all"), plain = true)
            QIconButton(Ico.Paste, { state.pasteScreens() }, label = if (clip == null) tr("paste") else tr("paste_n", clip.pages.size), plain = true, enabled = clip != null)
        },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ state.addPage(false); state.fitted = false; onOpened() }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp)) { Text(tr("screen_new_s"), maxLines = 1) }
                OutlinedButton({ state.addPage(true); state.fitted = false; onOpened() }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp)) { Text(tr("screen_copy_s"), maxLines = 1) }
            }
        },
    ) {
        val projects = remember(state.pages, state.rev, state.activePage) { state.toProject().pageProjects() }
        val ratio = (state.width / state.height).coerceIn(0.5f, 1.5f)
        // Сетка не ленивая: экранов немного, зато каждый можно зажать и перетащить на новое место
        BoxWithConstraints(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            val gap = 14.dp
            val cols = (maxWidth / 170.dp).toInt().coerceAtLeast(2)
            val cellW = ((maxWidth - 32.dp - gap * (cols - 1)) / cols).coerceAtLeast(80.dp)
            val previewH = cellW / ratio
            val cellH = previewH + 48.dp
            val count = state.pages.size
            val rows = (count + cols - 1) / cols
            var dragIdx by remember { mutableStateOf(-1) }
            var targetIdx by remember { mutableStateOf(-1) }
            var dragOff by remember { mutableStateOf(Offset.Zero) }
            Box(Modifier.fillMaxWidth().height(cellH * (rows + 1) + 32.dp)) {
                for (i in 0..count) {
                    val col = i % cols; val row = i / cols
                    val x = 16.dp + (cellW + gap) * col
                    val y = 16.dp + cellH * row
                    if (i == count) {
                        // плитка «новый экран» в конце сетки
                        Box(
                            Modifier.offset(x = x, y = y).size(cellW, cellH).padding(4.dp).clip(adaptiveShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, adaptiveShape(22.dp))
                                .clickable { state.addPage(false); state.fitted = false; onOpened() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                QIcon(Ico.Add, tint = MaterialTheme.colorScheme.primary, size = 28.dp)
                                Text(tr("screen_new_s"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        continue
                    }
                    val page = state.pages.getOrNull(i) ?: continue
                    val active = i == state.activePage
                    val dragging = dragIdx == i
                    val target = dragIdx >= 0 && targetIdx == i && !dragging
                    var more by remember { mutableStateOf(false) }
                    Column(
                        Modifier.offset(x = x, y = y).size(cellW, cellH)
                            .zIndex(if (dragging) 2f else if (target) 1f else 0f)
                            .graphicsLayer {
                                if (dragging) {
                                    translationX = dragOff.x; translationY = dragOff.y
                                    scaleX = 1.05f; scaleY = 1.05f
                                    shadowElevation = 24f
                                }
                            }
                            .pointerInput(i, cols, cellW, cellH) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragIdx = i; targetIdx = i; dragOff = Offset.Zero },
                                    onDrag = { ch, d ->
                                        ch.consume()
                                        dragOff += d
                                        val wPx = cellW.toPx(); val hPx = cellH.toPx(); val gPx = gap.toPx(); val pPx = 16.dp.toPx()
                                        val cx = pPx + (i % cols) * (wPx + gPx) + dragOff.x + wPx / 2f
                                        val cy = pPx + (i / cols) * hPx + dragOff.y + previewH.toPx() / 2f
                                        val c = ((cx - pPx) / (wPx + gPx)).roundToInt().coerceIn(0, cols - 1)
                                        val r = ((cy - pPx) / hPx).roundToInt().coerceAtLeast(0)
                                        targetIdx = (r * cols + c).coerceIn(0, count - 1)
                                    },
                                    onDragEnd = {
                                        if (dragIdx >= 0 && targetIdx >= 0 && targetIdx != dragIdx) state.movePage(dragIdx, targetIdx - dragIdx)
                                        dragIdx = -1; targetIdx = -1; dragOff = Offset.Zero
                                    },
                                    onDragCancel = { dragIdx = -1; targetIdx = -1; dragOff = Offset.Zero },
                                )
                            }
                            .padding(4.dp)
                            .clip(adaptiveShape(22.dp))
                            .background(MaterialTheme.colorScheme.surface),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(previewH).clip(adaptiveShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .border(
                                    when {
                                        target -> 3.dp
                                        active -> 3.dp
                                        else -> 1.dp
                                    },
                                    when {
                                        target -> MaterialTheme.colorScheme.tertiary
                                        active -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                                    adaptiveShape(22.dp),
                                )
                                .clickable(enabled = dragIdx < 0) { open(i) },
                        ) {
                            projects.getOrNull(i)?.let { ProjectThumb(it, inset = 8.dp, maxSide = 560) }
                            if (active) Box(
                                Modifier.align(Alignment.TopEnd).padding(10.dp).size(26.dp).clip(adaptiveShape(13.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) { QIcon(Ico.Check, size = 16.dp, tint = MaterialTheme.colorScheme.onPrimary) }
                            if (dragging) Text(
                                trOr("screen_drag_hint", "Отпустите на нужном месте"), Modifier.align(Alignment.BottomCenter).padding(6.dp)
                                    .clip(adaptiveShape(8.dp)).background(MaterialTheme.colorScheme.inverseSurface).padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(page.name, Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            VexelMenu(more, { more = it }, anchor = { toggle -> QIconButton(Ico.More, toggle, label = tr("menu"), size = 40.dp, plain = true) }) {
                                item(tr("rename"), onClick = { more = false; renaming = i }, ico = Ico.Edit)
                                item(tr("duplicate"), onClick = { more = false; state.duplicatePage(i) }, ico = Ico.Duplicate)
                                item(tr("copy"), onClick = { more = false; state.copyScreens(listOf(i)) }, ico = Ico.Copy)
                                if (i > 0) item(tr("screen_earlier"), onClick = { more = false; state.movePage(i, -1) }, ico = Ico.Backward)
                                if (i < state.pages.size - 1) item(tr("screen_later"), onClick = { more = false; state.movePage(i, 1) }, ico = Ico.Forward)
                                if (state.pages.size > 1) item(tr("delete"), onClick = { more = false; deleting = i }, ico = Ico.Delete)
                            }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { i ->
        var text by remember(i) { mutableStateOf(state.pages.getOrNull(i)?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("screen_name")) },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, shape = DsShape.field) },
            confirmButton = { TextButton({ state.renamePage(i, text); renaming = null }) { Text(tr("done")) } },
            dismissButton = { TextButton({ renaming = null }) { Text(tr("cancel")) } },
        )
    }
    deleting?.let { i ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("screen_delete_q", state.pages.getOrNull(i)?.name.orEmpty())) },
            text = { Text(tr("screen_delete_body")) },
            confirmButton = { TextButton({ state.deletePage(i); deleting = null }) { Text(tr("delete")) } },
            dismissButton = { TextButton({ deleting = null }) { Text(tr("cancel")) } },
        )
    }
}
