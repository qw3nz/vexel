package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Library
import github.qwenz.vexel.i18n.tr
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
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp), modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(state.pages.indices.toList()) { i ->
                val page = state.pages.getOrNull(i) ?: return@items
                val active = i == state.activePage
                var more by remember { mutableStateOf(false) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(ratio).clip(adaptiveShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .border(if (active) 3.dp else 1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, adaptiveShape(22.dp))
                            .clickable { open(i) },
                    ) {
                        projects.getOrNull(i)?.let { ProjectThumb(it, inset = 8.dp, maxSide = 560) }
                        if (active) Box(
                            Modifier.align(Alignment.TopEnd).padding(10.dp).size(26.dp).clip(adaptiveShape(13.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) { QIcon(Ico.Check, size = 16.dp, tint = MaterialTheme.colorScheme.onPrimary) }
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
