package github.qwenz.vexel.ios

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.ProjectStore
import github.qwenz.vexel.data.Templates
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.render.Assets
import github.qwenz.vexel.render.Fonts
import github.qwenz.vexel.render.LayerBackdrop
import github.qwenz.vexel.render.MAX_BLUR_LAYERS
import github.qwenz.vexel.render.drawNodes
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

/** Один экран проекта, нарисованный тем же кодом, что на Android. */
@Composable
private fun Screen(p: Project, zoom: Float) {
    val layers = List(MAX_BLUR_LAYERS) { rememberGraphicsLayer() }
    val density = LocalDensity.current.density
    Canvas(Modifier.size((p.width * zoom).dp, (p.height * zoom).dp)) {
        val k = size.width / p.width
        val background = Color(p.background)
        val backdrop = LayerBackdrop(layers, p.nodes, { null }, background, p.width, p.height, zoom * density)
        scale(k, k, pivot = Offset.Zero) {
            drawRect(background, size = Size(p.width, p.height))
            clipRect(0f, 0f, p.width, p.height) { drawNodes(p.nodes, backdrop = backdrop) }
        }
    }
}

@Composable
fun App(documents: String, start: Project?) {
    var project by remember { mutableStateOf(start) }
    var error by remember { mutableStateOf("") }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
            val p = project
            if (p == null) Home(documents, error) { opened ->
                if (opened == null) error = "Не удалось прочитать файл" else { error = ""; project = opened }
            } else Viewer(p) { project = null }
        }
    }
}

@Composable
private fun Home(documents: String, error: String, open: (Project?) -> Unit) {
    val files = remember {
        File(documents).listFiles()?.filter { it.extension.lowercase() in setOf("qwel", "json") }?.sortedBy { it.name }.orEmpty()
    }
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
        item { header("Мои файлы") }
        if (files.isEmpty()) item {
            Text("Положите .qwel в папку Vexel через приложение «Файлы»", Modifier.padding(horizontal = 20.dp), color = color.onSurfaceVariant)
        }
        items(files) { f -> item(f.name) { open(openProject(f)) } }
        item { header("Шаблоны") }
        items(Templates.all) { t -> item(t.name) { open(fromTemplate(t.id)) } }
    }
}

@Composable
private fun Viewer(p: Project, back: () -> Unit) {
    val screens = remember(p) { p.pageProjects() }
    val pager = rememberPagerState { screens.size }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back) { Text("Назад") }
            Text(
                screens[pager.currentPage].name + if (screens.size > 1) "  ${pager.currentPage + 1}/${screens.size}" else "",
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            val screen = screens[i]
            BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                Screen(screen, minOf(maxWidth.value / screen.width, maxHeight.value / screen.height))
            }
        }
    }
}
