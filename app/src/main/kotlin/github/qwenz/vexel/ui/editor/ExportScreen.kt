package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.render.renderPreview
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.OutlinedButton
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.UiStyle
import github.qwenz.vexel.ui.common.VexelSwitch
import github.qwenz.vexel.ui.common.adaptiveShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Что и как экспортировать. Значения живут в редакторе, чтобы переживать закрытие экрана. */
class ExportChoice(
    val svg: Boolean,
    val all: Boolean,
    val scale: Int,
    val onSvg: (Boolean) -> Unit,
    val onAll: (Boolean) -> Unit,
    val onScale: (Int) -> Unit,
)

/** Экспорт на отдельном экране: большое превью (экраны листаются), формат, масштаб и куда сохранить. */
@Composable
fun ExportScreen(
    visible: Boolean,
    state: EditorState,
    choice: ExportChoice,
    onClose: () -> Unit,
    onGallery: () -> Unit,
    onFolder: () -> Unit,
    onCode: () -> Unit,
    onAndroidProject: () -> Unit,
    onCodeAssist: () -> Unit,
) {
    val many = state.pages.size > 1
    FullScreen(
        visible, onClose, tr("export"),
        footer = {
            Button(onGallery, Modifier.fillMaxWidth()) { Text(tr("to_gallery")) }
            // в папку сохраняется один открытый экран
            if (!(many && choice.all)) OutlinedButton(onFolder, Modifier.fillMaxWidth()) { Text(tr("to_folder")) }
        },
    ) {
        val settled = LocalScreenSettled.current
        val snapshot = remember(state.rev, state.activePage, state.pages) { state.toProject() }
        val screens = remember(snapshot) { if (snapshot.pages.size > 1) snapshot.pageProjects() else listOf(snapshot.copy(pages = emptyList(), activePage = 0)) }
        val pager = rememberPagerState(initialPage = state.activePage.coerceIn(0, screens.size - 1)) { screens.size }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            if (many && choice.all) {
                HorizontalPager(pager, Modifier.fillMaxSize(), pageSpacing = 12.dp) { i ->
                    Box(Modifier.fillMaxSize()) { ExportPreview(screens[i], settled) }
                }
                Surface(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                    shape = adaptiveShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        screens.getOrNull(pager.currentPage)?.name.orEmpty() + "  " + (pager.currentPage + 1) + "/" + screens.size,
                        Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    )
                }
            } else ExportPreview(screens[state.activePage.coerceIn(0, screens.size - 1)], settled)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (many) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("export_all_screens", state.pages.size), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                VexelSwitch(choice.all, choice.onAll)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = !choice.svg, onClick = { choice.onSvg(false) }, label = { Text("PNG") })
                FilterChip(selected = choice.svg, onClick = { choice.onSvg(true) }, label = { Text("SVG") })
                if (!choice.svg) {
                    for (k in 1..4) FilterChip(selected = choice.scale == k, onClick = { choice.onScale(k) }, label = { Text("${k}x") })
                }
            }
            val blur = snapshot.nodes.any { it.visible && it.blur > 0.5f }
            if (!choice.svg) Text(
                "${(state.width * choice.scale).roundToInt()} × ${(state.height * choice.scale).roundToInt()} px",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            ) else if (blur) Text(tr("svg_no_blur"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Text(tr("export_as_code"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = false, onClick = onCode, label = { Text(tr("compose_code")) })
                FilterChip(selected = false, onClick = onAndroidProject, label = { Text(tr("compose_project")) })
                FilterChip(selected = false, onClick = onCodeAssist, label = { Text(tr("codeassist_project")) })
            }
        }
    }
}

@Composable
private fun ExportPreview(project: Project, ready: Boolean) {
    val shot by produceState<ImageBitmap?>(null, project.id, project.updated, System.identityHashCode(project.nodes), ready) {
        // картинка строится после перехода, чтобы он шёл без рывков
        if (ready) value = withContext(Dispatchers.Default) { runCatching { renderPreview(project, 1400) }.getOrNull() }
    }
    Box(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        val img = shot
        if (img != null) Image(img, null, Modifier.fillMaxSize().clip(adaptiveShape(12.dp)), contentScale = ContentScale.Fit)
        else if (UiStyle.glasmioOn) io.github.neoruaa.glasmio.scaffold.GlasmioProgressIndicator(Modifier.size(28.dp))
        else CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
    }
}
