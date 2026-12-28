package github.qwenz.vexel.desktop

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.ProjectStore
import github.qwenz.vexel.data.Templates
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.render.Assets
import github.qwenz.vexel.render.Fonts
import github.qwenz.vexel.render.IconLibrary
import github.qwenz.vexel.render.IconUnpack
import github.qwenz.vexel.render.LayerBackdrop
import github.qwenz.vexel.render.MAX_BLUR_LAYERS
import github.qwenz.vexel.render.drawNodes
import github.qwenz.vexel.render.installTextMetrics
import org.json.JSONObject
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.zip.ZipFile

/** Читает .qwel (zip с project.json, картинками и шрифтами) или сам project.json. */
fun openProject(file: File): Project? = runCatching {
    val json = if (file.extension.equals("json", true)) file.readText()
    else ZipFile(file).use { z ->
        for (e in z.entries()) {
            if (e.isDirectory) continue
            fun bytes() = z.getInputStream(e).use { it.readBytes() }
            if (e.name.startsWith("assets/")) Assets.put(e.name.removePrefix("assets/"), bytes())
            if (e.name.startsWith("fonts/")) Fonts.put(e.name.removePrefix("fonts/"), bytes())
        }
        z.getInputStream(z.getEntry("project.json")).use { it.readBytes() }.decodeToString()
    }
    ProjectStore.decode(JSONObject(json))
}.getOrNull()

private fun fromTemplate(id: String): Project? =
    Templates.all.firstOrNull { it.id == id }?.let { it.toProject(it.name, Tone.fromSeed(0x407D7C, true)) }

private fun chooseFile(): File? {
    val d = FileDialog(null as Frame?, "Открыть проект", FileDialog.LOAD)
    d.isVisible = true
    return d.file?.let { File(d.directory, it) }
}

/** Один экран проекта, нарисованный тем же кодом, что на телефоне. */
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

fun main(args: Array<String>) {
    val context = Context(File(System.getProperty("user.home"), ".vexel").apply { mkdirs() })
    Assets.init(context)
    Fonts.init(context)
    IconLibrary.init(context)
    // при первом запуске значки распаковываются в фоне: дожидаемся, иначе в шаблоне вместо них кружки
    while (IconUnpack.running) Thread.sleep(50)
    IconLibrary.reload()
    installTextMetrics()
    val first = args.firstOrNull()?.let {
        if (it.startsWith("template:")) fromTemplate(it.removePrefix("template:")) else openProject(File(it))
    }
    application {
        var project by remember { mutableStateOf(first) }
        var error by remember { mutableStateOf(false) }
        var menu by remember { mutableStateOf(false) }
        var zoom by remember { mutableStateOf<Float?>(null) }
        Window(
            onCloseRequest = ::exitApplication,
            title = project?.name ?: "Vexel",
            state = rememberWindowState(size = DpSize(1200.dp, 760.dp)),
        ) {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = {
                                chooseFile()?.let { f ->
                                    val p = openProject(f)
                                    error = p == null
                                    if (p != null) { project = p; zoom = null }
                                }
                            }) { Text("Открыть проект") }
                            Box {
                                OutlinedButton(onClick = { menu = true }) { Text("Из шаблона") }
                                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                                    for (t in Templates.all) DropdownMenuItem(
                                        text = { Text(t.name) },
                                        onClick = { menu = false; error = false; project = fromTemplate(t.id); zoom = null },
                                    )
                                }
                            }
                            project?.let { Text("${it.name}, ${it.width.toInt()} × ${it.height.toInt()}", style = MaterialTheme.typography.titleMedium) }
                            zoom?.let { z -> Slider(z, { zoom = it }, Modifier.width(200.dp), valueRange = 0.1f..3f) }
                        }
                        if (error) Text("Не удалось прочитать файл", color = MaterialTheme.colorScheme.error)
                        project?.let { p ->
                            val screens = remember(p) { p.pageProjects() }
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                LazyColumn(Modifier.width(220.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (screen in screens) {
                                        item { Text(screen.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                                        items(screen.nodes.asReversed()) { n -> Text(n.name, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                                    }
                                }
                                BoxWithConstraints(Modifier.fillMaxSize()) {
                                    // пока масштаб не трогали, экран целиком помещается по высоте окна
                                    val fit = ((maxHeight.value - 8f) / p.height).coerceIn(0.1f, 3f)
                                    if (zoom == null) androidx.compose.runtime.SideEffect { zoom = fit }
                                    Row(
                                        Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                                    ) {
                                        for (screen in screens) Screen(screen, zoom ?: fit)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
