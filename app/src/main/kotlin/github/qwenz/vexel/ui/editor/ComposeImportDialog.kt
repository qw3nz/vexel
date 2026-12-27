package github.qwenz.vexel.ui.editor

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import github.qwenz.vexel.ui.common.OutlinedTextField
import androidx.compose.material3.Text
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.IconNodes
import github.qwenz.vexel.data.project.ComposeImport
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.theme.DsShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream

/** Читает .kt файлы: сами файлы или .zip с проектом (берутся все .kt, кроме тестов и сборочных папок). */
private fun readKotlin(context: Context, uri: Uri): List<Pair<String, String>> {
    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "file.kt"
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return emptyList()
    val isZip = name.endsWith(".zip", true) || (bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte())
    if (!isZip) return listOf(name to String(bytes, Charsets.UTF_8))
    // строки интерфейса (lang/*.json, values*/strings.xml) нужны, чтобы вместо ключей показывались настоящие подписи
    val out = ArrayList<Pair<String, String>>()
    ZipInputStream(bytes.inputStream()).use { z ->
        while (true) {
            val e = z.nextEntry ?: break
            val n = e.name
            val isStr = (n.endsWith(".json") && "lang" in n.lowercase()) || n.endsWith("strings.xml")
            if (e.isDirectory || !(n.endsWith(".kt") || isStr)) continue
            if ("/build/" in n || "/test/" in n || "/androidTest/" in n || n.endsWith("Test.kt")) continue
            out += n to String(z.readBytes(), Charsets.UTF_8)
        }
    }
    return out
}

/** Диалог «Импорт Compose»: вставьте код или выберите файлы .kt / архив проекта, экраны соберутся из слоёв Vexel. */
@Composable
fun ComposeImportDialog(state: EditorState, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var files by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val read = withContext(Dispatchers.IO) {
                uris.flatMap { runCatching { readKotlin(context, it) }.getOrDefault(emptyList()) }
            }
            if (read.isEmpty()) Toast.makeText(context, tr("compose_import_failed"), Toast.LENGTH_LONG).show()
            else files = (files + read).distinctBy { it.first }
        }
    }

    fun run() {
        if (busy) return
        val all = if (code.isNotBlank()) files + ("pasted.kt" to code) else files
        if (all.isEmpty()) return
        busy = true
        val tone = state.tone
        val w = state.width
        val h = state.height
        scope.launch {
            // большой код вкладывается глубоко, поэтому разбор идёт в потоке с запасом стека (256 МБ виртуальной памяти)
            val outcome = withContext(Dispatchers.IO) {
                var r: Result<ComposeImport.Result>? = null
                val t = Thread(null, {
                    r = runCatching {
                        ComposeImport.parseProject(all, tone, w, h, lang = java.util.Locale.getDefault().language) { name, cx, cy, size, tok, rgb ->
                            IconNodes.make(tone, name, "", cx, cy, size, tok, false, null, if (tok >= 0) null else rgb)
                        }
                    }
                }, "compose-import", 256L * 1024 * 1024)
                t.start()
                t.join()
                r
            }
            val res = outcome?.getOrNull()
            busy = false
            when {
                res == null -> Toast.makeText(
                    context,
                    tr("compose_import_failed") + (outcome?.exceptionOrNull()?.let { ": " + it.javaClass.simpleName + " " + (it.message ?: "").take(120) } ?: ""),
                    Toast.LENGTH_LONG,
                ).show()
                res.nodes.isEmpty() -> Toast.makeText(
                    context,
                    if (res.composables == 0) tr("compose_import_no_composables") else tr("compose_import_empty"),
                    Toast.LENGTH_LONG,
                ).show()
                else -> {
                    if (res.pages.size > 1) state.addScreens(res.pages) else state.addNodes(res.nodes)
                    state.fitted = false
                    val unknown = res.warnings.filter { it.code == "unknown" }.map { it.arg }.distinct()
                    val msg = tr("compose_imported", res.nodes.size) +
                        (if (res.screens > 1) " " + tr("compose_screens", res.screens) else "") +
                        (if (unknown.isNotEmpty()) " " + tr("compose_unknown", unknown.take(5).joinToString(", ")) else "")
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    onDone()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(tr("import_compose")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("compose_import_hint"))
                OutlinedTextField(
                    value = code, onValueChange = { code = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 280.dp),
                    placeholder = { Text("@Composable\nfun Screen() { … }") },
                    shape = DsShape.field,
                )
                if (files.isNotEmpty()) Text(tr("compose_files", files.size))
                TextButton({ picker.launch(arrayOf("*/*")) }) { Text(tr("compose_pick_file")) }
            }
        },
        confirmButton = { TextButton({ run() }, enabled = (code.isNotBlank() || files.isNotEmpty()) && !busy) { Text(tr("import_compose_go")) } },
        dismissButton = { TextButton(onDone) { Text(tr("cancel")) } },
    )
}
