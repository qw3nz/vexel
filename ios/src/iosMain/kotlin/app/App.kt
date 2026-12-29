package github.qwenz.vexel.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.ProjectStore
import github.qwenz.vexel.data.Templates
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.render.Assets
import github.qwenz.vexel.render.Fonts
import java.io.File
import java.util.zip.ZipFile
import org.json.JSONObject

/** Читает .qwel (zip с project.json, картинками и шрифтами) или сам project.json. */
fun openProject(file: File): Project? = runCatching {
    val json = if (file.extension.lowercase() == "json") file.readText()
    else ZipFile(file).use { z ->
        for (e in z.entries()) {
            if (e.isDirectory) continue
            fun bytes() = z.getInputStream(e).readBytes()
            if (e.name.startsWith("assets/")) Assets.put(e.name.removePrefix("assets/"), bytes())
            if (e.name.startsWith("fonts/")) Fonts.put(e.name.removePrefix("fonts/"), bytes())
        }
        z.getInputStream(z.getEntry("project.json")!!).readBytes().decodeToString()
    }
    ProjectStore.decode(JSONObject(json))
}.getOrNull()

fun fromTemplate(id: String): Project? =
    Templates.all.firstOrNull { it.id == id }?.let { it.toProject(it.name, Tone.fromSeed(0x407D7C, true)) }

@Composable
fun App(documents: String, store: ProjectStore, start: Project?) {
    var project by remember { mutableStateOf(start) }
    var error by remember { mutableStateOf("") }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
            val p = project
            if (p == null) Home(documents, store, error) { opened ->
                if (opened == null) error = "Не удалось прочитать файл" else { error = ""; project = opened }
            } else Editor(p, store) { project = null }
        }
    }
}

@Composable
private fun Home(documents: String, store: ProjectStore, error: String, open: (Project?) -> Unit) {
    val files = remember {
        File(documents).listFiles()?.filter { it.extension.lowercase() in setOf("qwel", "json") }?.sortedBy { it.name }.orEmpty()
    }
    var saved by remember { mutableStateOf(store.loadAll()) }
    var remove by remember { mutableStateOf<Project?>(null) }
    val color = MaterialTheme.colorScheme
    @Composable
    fun item(title: String, onClick: () -> Unit) =
        Text(title, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp), color = color.onBackground)
    @Composable
    fun header(title: String) =
        Text(title, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp), color = color.primary, style = MaterialTheme.typography.titleSmall)
    LazyColumn(Modifier.fillMaxSize()) {
        item { Text("Vexel", Modifier.padding(20.dp), color = color.onBackground, style = MaterialTheme.typography.headlineMedium) }
        if (error.isNotEmpty()) item { Text(error, Modifier.padding(horizontal = 20.dp), color = color.error) }
        if (saved.isNotEmpty()) {
            item { header("Мои проекты") }
            items(saved) { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, Modifier.weight(1f).clickable { open(p) }.padding(horizontal = 20.dp, vertical = 14.dp), color = color.onBackground)
                    TextButton(onClick = { remove = p }) { Text("Удалить") }
                }
            }
        }
        item { header("Из папки Vexel") }
        if (files.isEmpty()) item {
            Text("Положите .qwel в папку Vexel через приложение «Файлы»", Modifier.padding(horizontal = 20.dp), color = color.onSurfaceVariant)
        }
        // открытый файл становится своей копией в «Моих проектах»: сам файл не меняется
        items(files) { f -> item(f.name) { open(openProject(f)?.copy(id = newId())) } }
        item { header("Шаблоны") }
        items(Templates.all) { t -> item(t.name) { open(fromTemplate(t.id)) } }
    }
    remove?.let { p ->
        AlertDialog(
            onDismissRequest = { remove = null },
            title = { Text("Удалить «${p.name}»?") },
            confirmButton = { TextButton(onClick = { store.delete(p.id); saved = store.loadAll(); remove = null }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { remove = null }) { Text("Отмена") } },
        )
    }
}
