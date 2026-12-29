package github.qwenz.vexel.ui.editor.icons

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.VectorCode
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.TextButton
import github.qwenz.vexel.ui.common.Text

private const val SHOWN = 12_000

fun copyText(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Vexel", text))
    Toast.makeText(context, tr("code_copied"), Toast.LENGTH_SHORT).show()
}

/** Код картинки в трёх видах: SVG, Compose ImageVector и Android Vector XML. */
@Composable
fun CodeDialog(art: VectorCode.Art, name: String, onDelete: (() -> Unit)? = null, close: () -> Unit) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(0) }
    val text = remember(art, kind) {
        when (kind) { 0 -> VectorCode.svg(art); 1 -> VectorCode.compose(art, name); else -> VectorCode.androidXml(art) }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(tr("code_title")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SVG", "Compose", "Android XML").forEachIndexed { i, label -> FilterChip(selected = kind == i, onClick = { kind = i }, label = { Text(label) }) }
                }
                if (art.skipped > 0) Text(tr("code_skipped", art.skipped), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                SelectionContainer {
                    Text(
                        // очень длинный код целиком не рисуем: копируется он всё равно полностью
                        if (text.length > SHOWN) text.take(SHOWN) + "\n…" else text,
                        Modifier.fillMaxWidth().height(280.dp).verticalScroll(rememberScrollState()),
                        style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { copyText(context, text) }) { Text(tr("code_copy")) } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = { onDelete(); close() }) { Text(tr("delete")) }
                TextButton(onClick = {
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
                }) { Text(tr("code_share")) }
                TextButton(onClick = close) { Text(tr("close")) }
            }
        },
    )
}
