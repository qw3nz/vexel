package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.DesignCheck
import github.qwenz.vexel.data.Library
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.theme.DsShape
import java.util.Locale

/** Окно с одним полем: имя компонента. */
@Composable
fun ComponentNameDialog(title: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, shape = DsShape.field) },
        confirmButton = { TextButton({ onDone(text); onDismiss() }) { Text(tr("done")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("cancel")) } },
    )
}

/** «В компоненты»: выделенное сохраняется в раздел «Мои» и доступно во всех проектах. */
@Composable
fun SaveComponentDialog(state: EditorState, onDismiss: () -> Unit) {
    val suggested = remember {
        state.selectedNodes().firstOrNull { it.kind == github.qwenz.vexel.data.NodeKind.TEXT }?.text?.lineSequence()?.firstOrNull()?.take(24)
            ?: tr("comp_own_default", Library.own.size + 1)
    }
    ComponentNameDialog(tr("comp_save_title"), suggested, onDismiss) { state.saveAsComponent(it) }
}

private fun issueTitle(i: DesignCheck.Issue): String {
    fun n(v: Float) = if (i.kind == DesignCheck.Kind.CONTRAST) String.format(Locale.US, "%.1f", v) else String.format(Locale.US, "%.0f", v)
    return when (i.kind) {
        DesignCheck.Kind.CONTRAST -> tr("check_contrast", n(i.value))
        DesignCheck.Kind.SMALL_TEXT -> tr("check_small_text", n(i.value))
        DesignCheck.Kind.SMALL_TARGET -> tr("check_small_target", n(i.value))
        DesignCheck.Kind.OUTSIDE -> tr("check_outside")
        DesignCheck.Kind.EMPTY_TEXT -> tr("check_empty")
        DesignCheck.Kind.OVERLAP -> tr("check_overlap")
    }
}

private class Found(val page: Int, val screen: String, val layer: String, val issue: DesignCheck.Issue)

/** Проверка дизайна по всем экранам: касание по замечанию показывает слой, «Исправить» правит его. */
@Composable
fun DesignCheckDialog(state: EditorState, onDismiss: () -> Unit, onShow: () -> Unit) {
    val found = remember(state.rev, state.activePage) {
        state.allPages().flatMapIndexed { page, p ->
            val byId = p.nodes.associateBy { it.id }
            DesignCheck.check(p.nodes, state.width, state.height, state.background).map { issue ->
                val n = byId[issue.id]
                Found(page, p.name, n?.let { if (it.kind == github.qwenz.vexel.data.NodeKind.TEXT && it.text.isNotBlank()) "«" + it.text.replace('\n', ' ').take(28) + "»" else it.name }.orEmpty(), issue)
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("check_title")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (found.isEmpty()) Text(tr("check_ok"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(found) { f ->
                        Row(
                            Modifier.fillMaxWidth().clip(adaptiveShape(12.dp))
                                .clickable { state.focusLayer(f.page, f.issue.id); onShow() }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(issueTitle(f.issue), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (state.pages.size > 1) "${f.layer}, ${f.screen}" else f.layer,
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (f.issue.fixable) TextButton({ state.fixIssue(f.page, f.issue) }) { Text(tr("check_fix")) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (found.any { it.issue.fixable }) TextButton({ state.fixDesign() }) { Text(tr("check_fix_all")) }
            else TextButton(onDismiss) { Text(tr("close")) }
        },
        dismissButton = { if (found.any { it.issue.fixable }) TextButton(onDismiss) { Text(tr("close")) } },
    )
}
