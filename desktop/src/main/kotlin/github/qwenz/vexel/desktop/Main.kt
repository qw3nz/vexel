package github.qwenz.vexel.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.ProjectStore
import org.json.JSONObject
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.zip.ZipFile

/** Читает .qwel (zip с project.json) или сам project.json. */
fun openProject(file: File): Project? = runCatching {
    val json = if (file.extension.equals("json", true)) file.readText()
    else ZipFile(file).use { z -> z.getInputStream(z.getEntry("project.json")).readBytes().decodeToString() }
    ProjectStore.decode(JSONObject(json))
}.getOrNull()

private fun chooseFile(): File? {
    val d = FileDialog(null as Frame?, "Открыть проект", FileDialog.LOAD)
    d.isVisible = true
    return d.file?.let { File(d.directory, it) }
}

fun main(args: Array<String>) = application {
    var project by remember { mutableStateOf(args.firstOrNull()?.let { openProject(File(it)) }) }
    var error by remember { mutableStateOf(false) }
    Window(onCloseRequest = ::exitApplication, title = project?.name ?: "Vexel") {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = {
                            chooseFile()?.let { f -> openProject(f).also { error = it == null }?.let { project = it } }
                        }) { Text("Открыть проект") }
                        project?.let { Text("${it.name}, ${it.width.toInt()} × ${it.height.toInt()}", style = MaterialTheme.typography.titleLarge) }
                    }
                    if (error) Text("Не удалось прочитать файл", color = MaterialTheme.colorScheme.error)
                    project?.let { p ->
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (screen in p.pageProjects()) {
                                item { Text(screen.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
                                items(screen.nodes) { n -> Text("${n.name}   ${n.w.toInt()} × ${n.h.toInt()}") }
                            }
                        }
                    }
                }
            }
        }
    }
}
