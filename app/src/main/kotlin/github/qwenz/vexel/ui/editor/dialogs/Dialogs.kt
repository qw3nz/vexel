package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.theme.DsShape
import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.OutlinedButton
import github.qwenz.vexel.ui.common.FilledTonalButton
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import github.qwenz.vexel.ui.common.QIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.ProjectThumb
import github.qwenz.vexel.ui.common.QIconButton

/** Готовый код Compose в окне с горизонтальной и вертикальной прокруткой и кнопкой 'Копировать'. */
@Composable
fun ComposeCodeDialog(code: String, forSelection: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("compose_code")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (forSelection) tr("code_of_selection") else tr("code_of_screen"),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    Modifier.fillMaxWidth().heightIn(max = 340.dp).clip(DsShape.tile)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp),
                ) {
                    Text(code, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp, softWrap = false)
                }
                Text(tr("code_note"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton({
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Vexel Compose", code))
                Toast.makeText(context, tr("code_copied"), Toast.LENGTH_SHORT).show()
                onDismiss()
            }) { Text(tr("copy")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("close")) } },
    )
}

/** Полоска экранов над нижним блоком: переключение в один тап, плюс для нового экрана, многоточие открывает полный список. */
@Composable
fun ScreenStrip(state: EditorState, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(state.activePage) { list.animateScrollToItem(state.activePage) }
    androidx.compose.foundation.lazy.LazyRow(
        modifier, state = list,
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(state.pages, key = { _, p -> p.id }) { i, page ->
            val active = i == state.activePage
            val bg by androidx.compose.animation.animateColorAsState(
                if (active) scheme.primaryContainer else scheme.surfaceContainerHigh, github.qwenz.vexel.ui.theme.Motion.effects(), label = "chip",
            )
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.CircleShape, color = bg, shadowElevation = 3.dp,
                modifier = Modifier.animateItem().clip(androidx.compose.foundation.shape.CircleShape).clickable { state.switchPage(i) },
            ) {
                Text(
                    page.name, Modifier.widthIn(max = 120.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (active) scheme.onPrimaryContainer else scheme.onSurface,
                )
            }
        }
        item {
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.CircleShape, color = scheme.surfaceContainerHigh, shadowElevation = 3.dp,
            ) {
                Row {
                    QIconButton(Ico.Add, { state.addPage(false) }, label = tr("screen_add"), size = 36.dp)
                    QIconButton(Ico.Screens, onMore, label = tr("screens"), size = 36.dp)
                }
            }
        }
    }
}

/** Выгрузка проекта целиком в ZIP: спрашивает пакет, в котором будет код. */
@Composable
fun ProjectExportDialog(codeAssist: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var pkg by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(github.qwenz.vexel.data.ProjectExport.DEFAULT_PACKAGE) }
    val valid = github.qwenz.vexel.data.ProjectExport.cleanPackage(pkg) == pkg.trim().lowercase()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(if (codeAssist) "codeassist_project" else "compose_project")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr(if (codeAssist) "codeassist_project_note" else "compose_project_note"), style = MaterialTheme.typography.bodyMedium)
                github.qwenz.vexel.ui.common.OutlinedTextField(
                    value = pkg, onValueChange = { pkg = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr(if (codeAssist) "codeassist_project_pkg" else "compose_project_pkg")) }, isError = !valid,
                    supportingText = { if (!valid) Text(tr("compose_project_pkg_bad")) },
                )
            }
        },
        confirmButton = { TextButton({ onSave(pkg); onDismiss() }, enabled = valid) { Text(tr("compose_project_save")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("cancel")) } },
    )
}
