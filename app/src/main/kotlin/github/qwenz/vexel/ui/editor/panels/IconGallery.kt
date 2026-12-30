package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Button
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.toArgb
import github.qwenz.vexel.data.VectorCode
import github.qwenz.vexel.render.MyIcons
import github.qwenz.vexel.render.drawNodes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.Tok
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.render.IconLibrary
import github.qwenz.vexel.render.SvgImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Вкладка 'Иконки' в панели вставки: поиск, стиль (Outlined, Rounded, Sharp) и залитый вариант. */
@Composable
fun IconGallery(state: EditorState, onPickIcon: ((style: String, name: String, fill: Boolean) -> Boolean)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rev by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val n = withContext(Dispatchers.IO) { runCatching { github.qwenz.vexel.render.IconImport.import(context, uri) }.getOrDefault(0) }
            busy = false; rev++
            Toast.makeText(context, if (n > 0) tr("icons_imported", n) else tr("icons_import_failed"), Toast.LENGTH_LONG).show()
        }
    }
    val pick = { picker.launch(arrayOf("application/zip", "application/gzip", "application/x-gzip", "application/x-compressed-tar", "application/octet-stream", "*/*")) }
    val libVersion = IconLibrary.version
    if (rev < 0 || libVersion < 0 || IconLibrary.isEmpty()) {
        if (github.qwenz.vexel.render.IconUnpack.running) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("icons_unpacking"), style = MaterialTheme.typography.titleMedium)
                github.qwenz.vexel.ui.common.VexelLoader(Modifier.size(40.dp).align(Alignment.CenterHorizontally))
            }
            return
        }
        if (github.qwenz.vexel.render.IconUnpack.missing) {
            Text(tr("icons_pack_missing"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("icons_empty_title"), style = MaterialTheme.typography.titleMedium)
            Text(tr("icons_empty_body"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = pick, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) tr("icons_importing") else tr("icons_import")) }
        }
        return
    }
    var query by remember { mutableStateOf("") }
    var studio by remember { mutableStateOf(false) }
    var paste by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf<String?>(null) }
    var style by remember { mutableStateOf(IconLibrary.styles.firstOrNull() ?: "outlined") }
    if (style !in IconLibrary.styles) style = IconLibrary.styles.firstOrNull() ?: "outlined"
    var fill by remember { mutableStateOf(false) }
    val all = remember(style, rev, libVersion) { IconLibrary.names(style) }
    val shown = remember(all, query) {
        github.qwenz.vexel.render.IconSearch.search(all, query)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) github.qwenz.vexel.ui.common.GlassSearchField(query, { query = it }, tr("icons_search"), Modifier.fillMaxWidth(), clearLabel = tr("clear"))
        else OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(tr("icons_search")) }, shape = github.qwenz.vexel.ui.theme.DsShape.search,
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in IconLibrary.styles) FilterChip(selected = style == s, onClick = { style = s }, label = { github.qwenz.vexel.ui.common.LabelWithBeta(tr("icon_style_$s"), beta = s == "ios") })
            if (IconLibrary.hasFilled(style)) FilterChip(selected = fill, onClick = { fill = !fill }, label = { Text(tr("icon_filled")) })
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { studio = true }) { Text(tr("icon_draw")) }
            TextButton(onClick = { paste = true }) { Text(tr("icon_from_svg")) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("icons_count", shown.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = pick, enabled = !busy) { Text(if (busy) tr("icons_importing") else tr("icons_import_more")) }
            if (IconLibrary.hasImported()) TextButton(onClick = { IconLibrary.clearImported(); rev++ }) { Text(tr("icons_remove")) }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4), modifier = Modifier.fillMaxWidth().height(340.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(shown, key = { it }) { name ->
                IconTile(style, name, fill, libVersion, onLong = { code = name }) {
                    val ok = onPickIcon?.invoke(style, name, fill) ?: insertIcon(state, style, name, fill)
                    if (!ok) Toast.makeText(context, tr("icon_insert_failed"), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    if (studio) github.qwenz.vexel.ui.editor.icons.IconStudio(context, onSaved = { style = MyIcons.STYLE; rev++ }) { studio = false }
    if (paste) github.qwenz.vexel.ui.editor.icons.PasteSvgDialog(
        context, insert = { svg -> insertSvg(state, svg.toByteArray(), "svg") }, onSaved = { style = MyIcons.STYLE; rev++ },
    ) { paste = false }
    code?.let { name ->
        val art = remember(name, style, fill) { IconLibrary.bytes(style, name, fill)?.let { VectorCode.fromSvg(it.toString(Charsets.UTF_8)) } }
        if (art == null) {
            Toast.makeText(context, tr("code_nothing"), Toast.LENGTH_SHORT).show()
            code = null
        } else github.qwenz.vexel.ui.editor.icons.CodeDialog(
            art, name, onDelete = if (style == MyIcons.STYLE) ({ MyIcons.delete(context, name); rev++; style = IconLibrary.styles.firstOrNull() ?: "outlined" }) else null,
            close = { code = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IconTile(style: String, name: String, fill: Boolean, version: Int, onLong: () -> Unit, onClick: () -> Unit) {
    val own = style == MyIcons.STYLE
    val shape by produceState<github.qwenz.vexel.render.IconShape?>(null, style, name, fill, version) {
        value = if (own) null else withContext(Dispatchers.IO) { IconLibrary.shape(style, name, fill) }
    }
    // свои значки нарисованы обводкой: показываем их слоями, а не одним залитым контуром
    val drawn by produceState<SvgImport.Result?>(null, style, name, version) {
        value = if (!own) null else withContext(Dispatchers.IO) {
            IconLibrary.bytes(style, name, false)?.let { SvgImport.parseOwnSize(it, 96.0 / IconLibrary.viewBoxWidth(it)) }
        }
    }
    val color = MaterialTheme.colorScheme.onSurface
    Column(
        Modifier.aspectRatio(0.85f).clip(github.qwenz.vexel.ui.theme.DsShape.card).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .combinedClickable(onClick = onClick, onLongClick = onLong).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(32.dp)) {
            drawn?.let { r ->
                val k = minOf(size.width / r.width, size.height / r.height)
                scale(k, k, pivot = Offset.Zero) { drawNodes(r.nodes.map { it.tinted(color.toArgb()) }) }
                return@Canvas
            }
            val s = shape ?: return@Canvas
            val k = minOf(size.width / s.box.width, size.height / s.box.height)
            translate(-s.box.left * k, -s.box.top * k) { scale(k, k, pivot = Offset.Zero) { drawPath(s.path, color) } }
        }
        Text(
            IconLibrary.label(name), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private fun Node.tinted(color: Int): Node = copy(
    fill = if (fill != 0) color else 0, stroke = if (stroke != 0) color else 0,
)

/** Иконка попадает на лист как обычный слой-контур (цвет из токена, можно красить, масштабировать, объединять). */
private fun insertIcon(state: EditorState, style: String, name: String, fill: Boolean): Boolean {
    val bytes = IconLibrary.bytes(style, name, fill) ?: return false
    return insertSvg(state, bytes, IconLibrary.label(name))
}

private fun insertSvg(state: EditorState, bytes: ByteArray, label: String): Boolean {
    // вписываем ширину viewBox в 64 (у Material Symbols это 960, у большинства других наборов 24)
    val res = SvgImport.parseOwnSize(bytes, 64.0 / IconLibrary.viewBoxWidth(bytes)) ?: return false
    if (res.nodes.isEmpty()) return false
    var c = state.viewCenterDoc()
    if (c.x < 0f || c.y < 0f || c.x > state.width || c.y > state.height) c = Offset(state.width / 2f, state.height / 2f)
    val dx = c.x - res.width / 2f; val dy = c.y - res.height / 2f
    val group = if (res.nodes.size > 1) newId() else ""
    val color = state.tone.color(Tok.ON_SURFACE, 0xFF1D1B20.toInt())
    state.addNodes(res.nodes.map { n ->
        n.tinted(color).copy(
            x = n.x + dx, y = n.y + dy, name = label, group = group, ratioLock = true,
            fillToken = if (n.fill != 0) Tok.ON_SURFACE else n.fillToken,
            strokeToken = if (n.stroke != 0) Tok.ON_SURFACE else n.strokeToken,
        )
    })
    return true
}
