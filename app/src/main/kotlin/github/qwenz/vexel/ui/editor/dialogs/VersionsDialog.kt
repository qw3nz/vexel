package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.Text

/** Версии проекта: автоматические копии (не чаще раза в 4 минуты, последние 25). Выбор версии заменяет слои текущего экрана; это можно отменить. */
@Composable
fun VersionsDialog(state: EditorState, controller: AppController, onDismiss: () -> Unit) {
    val items = remember { controller.versionsOfEditor() }
    val fmt = remember { java.text.SimpleDateFormat("dd.MM  HH:mm:ss", java.util.Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(trOr("versions_title", "Версии проекта")) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (items.isEmpty()) Text(trOr("versions_empty", "Пока нет версий"), style = MaterialTheme.typography.bodyMedium)
                for ((t, f) in items) {
                    Text(
                        fmt.format(java.util.Date(t)),
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                            .clickable {
                                val p = controller.readVersion(f)
                                if (p != null) { state.restoreVersion(p); state.flashMessage(trOr("versions_done", "Версия возвращена")); onDismiss() }
                                else state.flashMessage(trOr("versions_fail", "Не удалось открыть версию"))
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(trOr("close", "Закрыть")) } },
    )
}
