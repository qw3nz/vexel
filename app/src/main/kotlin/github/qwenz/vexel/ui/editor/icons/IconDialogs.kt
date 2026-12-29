package github.qwenz.vexel.ui.editor.icons

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.VectorCode
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.render.MyIcons
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton

/** Сохранить выделенные слои как свой значок. */
@Composable
fun SaveIconDialog(context: Context, art: VectorCode.Art, suggested: String, close: () -> Unit) {
    var name by remember { mutableStateOf(suggested) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(tr("icon_save")) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), placeholder = { Text(tr("icon_name")) }) },
        confirmButton = {
            TextButton(onClick = {
                MyIcons.save(context, name, VectorCode.svg(art))
                Toast.makeText(context, tr("icon_saved"), Toast.LENGTH_SHORT).show()
                close()
            }) { Text(tr("save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(tr("cancel")) } },
    )
}

/** Вставленный текст SVG: на лист, в свои значки или в код. */
@Composable
fun PasteSvgDialog(context: Context, insert: (String) -> Boolean, onSaved: () -> Unit, close: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var art by remember { mutableStateOf<VectorCode.Art?>(null) }
    fun fail() = Toast.makeText(context, tr("svg_bad"), Toast.LENGTH_SHORT).show()
    art?.let { a -> CodeDialog(a, "Icon", close = { art = null }); return }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(tr("icon_from_svg")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().height(180.dp), placeholder = { Text("<svg …>") })
                Row {
                    TextButton(onClick = { art = VectorCode.fromSvg(text); if (art == null) fail() }) { Text(tr("code_get_short")) }
                    TextButton(onClick = {
                        val a = VectorCode.fromSvg(text)
                        if (a == null) fail() else {
                            // сохраняем исходный текст: так не теряется то, что разбор не понимает
                            MyIcons.save(context, "svg", text.trim())
                            Toast.makeText(context, tr("icon_saved"), Toast.LENGTH_SHORT).show()
                            onSaved(); close()
                        }
                    }) { Text(tr("icon_to_my")) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (insert(text)) close() else fail() }) { Text(tr("insert")) } },
        dismissButton = { TextButton(onClick = close) { Text(tr("cancel")) } },
    )
}
