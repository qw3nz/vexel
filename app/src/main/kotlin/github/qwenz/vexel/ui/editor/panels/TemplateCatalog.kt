package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.adaptiveShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import github.qwenz.vexel.anim.AnimTemplate
import github.qwenz.vexel.anim.AnimTemplates
import github.qwenz.vexel.anim.Evaluator
import github.qwenz.vexel.anim.MotionDoc
import github.qwenz.vexel.anim.Orbit
import github.qwenz.vexel.anim.Target
import github.qwenz.vexel.anim.Track
import github.qwenz.vexel.anim.category
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.render.drawNodes
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.i18n.trOr

private const val ORBIT_ID = "orbit-group"
private const val SAMPLE = 200f
private const val LEAD = 250

private fun sampleRect(fill: Int) =
    Node(id = "s", kind = NodeKind.RECT, name = "s", x = 60f, y = 60f, w = 80f, h = 80f, fill = fill, corner = 20f)

private fun sampleProject(nodes: List<Node>, bg: Int) =
    Project("catalog", "catalog", SAMPLE, SAMPLE, bg, nodes, 0L, 0L)

/** Применяет шаблон к текущей цели как предпросмотр (потом - применить или отменить в панели анимации). */
private fun applyTemplate(state: EditorState, tpl: AnimTemplate): Boolean {
    val target = state.motionTarget ?: return false
    val node = state.motionDoc().nodeOf(target)
    val start = if (state.tplPreview != null) state.tplStart else state.motionTime.toInt()
    val tracks = tpl.build(target, node, start, tpl.defaultMs)
    pushPreview(state, tpl.id, start, tracks)
    return true
}

private fun applyOrbit(state: EditorState): Boolean {
    val start = if (state.tplPreview != null) state.tplStart else state.motionTime.toInt()
    val tracks = Orbit.tracks(state.motionDoc(), state.selection.toList(), start) ?: return false
    pushPreview(state, ORBIT_ID, start, tracks)
    return true
}

private fun pushPreview(state: EditorState, id: String, start: Int, tracks: List<Track>) {
    val blk = "$id#${github.qwenz.vexel.data.newId()}"
    val tagged = tracks.map { tr -> tr.copy(keys = tr.keys.map { it.copy(blk = blk) }) }
    state.previewTemplate(id, start) { d ->
        val nd = d.withTracks(tagged)
        val end = tracks.maxOfOrNull { t -> t.keys.maxOfOrNull { k -> k.t } ?: 0 } ?: 0
        if (end > nd.durationMs) nd.copy(durationMs = end + 300) else nd
    }
    state.commitTemplate() // шаблон применяется сразу; отменить можно кнопкой отмены в панели
}

/** Полноэкранный каталог шаблонов: карточки с живым предпросмотром, выбор применяет шаблон к выбранному слою. */
@Composable
fun TemplateCatalog(state: EditorState, initialCat: String = "all", onDismiss: () -> Unit) {
    var cat by remember { mutableStateOf(initialCat) }
    var trGroup by remember { mutableStateOf("") }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { n ->
                if (last != 0L) clock += (n - last) / 1_000_000f
                last = n
            }
        }
    }
    val hasTarget = state.motionTarget != null
    val canOrbit = state.selection.size >= 2
    val tplList = remember(state.motionTarget) {
        val target = state.motionTarget
        AnimTemplates.forTarget(target?.let { state.motionDoc().nodeOf(it) })
    }
    val cats = listOf("all") + AnimTemplates.categories + "orbit" + "morph" + "screens"
    val shown = if (cat == "morph" || cat == "screens") emptyList() else if (cat == "all") tplList else tplList.filter { it.category == cat }
    val showOrbit = cat == "all" || cat == "orbit"
    val page = state.pages.getOrNull(state.activePage)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(trOr("tpl_catalog", "Каталог шаблонов"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onDismiss) { Text(trOr("close", "Закрыть")) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in cats) {
                        val name = if (c == "all") trOr("tplcat_all", "Все") else if (c == "orbit") trOr("tplcat_orbit", "Орбита") else if (c == "morph") trOr("tplcat_morph", "Морфинг") else if (c == "screens") trOr("tplcat_screens", "Переходы экрана") else trOr("tplcat_$c", c)
                        FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(name) })
                    }
                }
                if (cat == "screens") {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = trGroup.isEmpty(), onClick = { trGroup = "" }, label = { Text(trOr("tplcat_all", "Все")) })
                        for ((g, name) in github.qwenz.vexel.render.Transitions.groups) {
                            FilterChip(selected = trGroup == g, onClick = { trGroup = g }, label = { Text(trOr("trncat_$g", name)) })
                        }
                    }
                }
                if (!hasTarget && cat != "screens") {
                    Text(
                        trOr("tpl_pick_layer", "Выберите слой на холсте, чтобы применить шаблон"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                LazyVerticalGrid(
                    GridCells.Adaptive(150.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (showOrbit) {
                        item(key = ORBIT_ID) {
                            OrbitCard(clock, canOrbit) { if (applyOrbit(state)) onDismiss() }
                        }
                    }
                    if (cat == "morph") {
                        item(key = "morph-cycle") {
                            CardShell(trOr("morph_cycle", "Морфинг по кругу"), "", state.motionTarget != null, { if (morphCycleSelected(state, 800)) onDismiss() }) {
                                Text(trOr("morph_cycle_desc", "Выбранная фигура плавно превращается в следующие по очереди"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }
                    if (cat == "screens") {
                        items(github.qwenz.vexel.render.Transitions.all.filter { !github.qwenz.vexel.render.Transitions.isMorph(it.first) && (trGroup.isEmpty() || github.qwenz.vexel.render.Transitions.groupOf(it.first) == trGroup) }, key = { "trn-" + it.first }) { (id, name) ->
                            TransitionCard(id, trOr("trn_$id", name), clock, page != null && state.pages.size > 1) {
                                state.setPageTransition(state.activePage, id)
                                onDismiss()
                            }
                        }
                    }
                    items(shown, key = { it.id }) { tpl ->
                        TemplateCard(tpl, clock, hasTarget) { if (applyTemplate(state, tpl)) onDismiss() }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateCard(tpl: AnimTemplate, clock: Float, enabled: Boolean, onPick: () -> Unit) {
    val fill = MaterialTheme.colorScheme.primary.toArgb()
    val bg = MaterialTheme.colorScheme.surfaceVariant.toArgb()
    val ev = remember(tpl.id, fill, bg) {
        val node = sampleRect(fill)
        val tracks = tpl.build(Target(false, node.id), node, LEAD, tpl.defaultMs)
        val total = (tpl.defaultMs + LEAD + 600)
        val doc = MotionDoc("c", "c", sampleProject(listOf(node), bg), total, 60, true, tracks)
        Pair(Evaluator(doc), total)
    }
    CardShell(trOr("tpl_" + tpl.id, tpl.name), "${tpl.defaultMs} ms", enabled, onPick) {
        Preview(ev.first, ev.second, clock, bg)
    }
}

@Composable
private fun OrbitCard(clock: Float, enabled: Boolean, onPick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val bg = colors.surfaceVariant.toArgb()
    val ev = remember(bg) {
        val hub = Node(id = "h", kind = NodeKind.ELLIPSE, name = "h", x = 80f, y = 80f, w = 40f, h = 40f, fill = colors.primary.toArgb())
        val sats = listOf(
            Triple("a", 80f, 25f), Triple("b", 135f, 80f), Triple("c", 80f, 135f), Triple("d", 25f, 80f),
        ).mapIndexed { i, (id, x, y) ->
            Node(id = id, kind = NodeKind.RECT, name = id, x = x, y = y, w = 30f, h = 30f, corner = 8f,
                fill = (if (i % 2 == 0) colors.tertiary else colors.secondary).toArgb())
        }
        val nodes = listOf(hub) + sats
        val proj = sampleProject(nodes, bg)
        val doc0 = MotionDoc("c", "c", proj, 4000, 60, true, emptyList())
        val tracks = Orbit.tracks(doc0, nodes.map { it.id }, 0) ?: emptyList()
        val total = 500 + 4000 + 300
        Pair(Evaluator(doc0.copy(durationMs = total, tracks = tracks)), total)
    }
    CardShell(trOr("tpl_orbit", "Орбита"), if (enabled) "" else trOr("tpl_orbit_need", "нужно 2+ слоя"), enabled, onPick) {
        Preview(ev.first, ev.second, clock, bg)
    }
}

@Composable
private fun CardShell(title: String, sub: String, enabled: Boolean, onPick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        shape = adaptiveShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().clip(adaptiveShape(20.dp)).clickable(enabled = enabled, onClick = onPick),
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
            Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Preview(ev: Evaluator, total: Int, clock: Float, bg: Int) {
    val t = clock % total
    val nodes = remember(t) { ev.frame(t).nodes }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(adaptiveShape(14.dp)).background(androidx.compose.ui.graphics.Color(bg))) {
        val s = size.width / SAMPLE
        scale(s, s, pivot = Offset.Zero) { drawNodes(nodes) }
    }
}

/** Карточка перехода между экранами: два образца экрана и живая смена по кругу. */
@Composable
private fun TransitionCard(id: String, title: String, clock: Float, enabled: Boolean, onPick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val bg = colors.surfaceVariant.toArgb()
    val ca = colors.primary.toArgb(); val cb = colors.tertiary.toArgb()
    val data = remember(ca, cb) {
        fun sample(color: Int, mark: Boolean): android.graphics.Bitmap {
            val b = android.graphics.Bitmap.createBitmap(120, 120, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(b)
            c.drawColor(color)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x66FFFFFF }
            if (mark) c.drawCircle(60f, 60f, 30f, p) else c.drawRoundRect(30f, 30f, 90f, 90f, 12f, 12f, p)
            return b
        }
        Triple(sample(ca, true), sample(cb, false), android.graphics.Bitmap.createBitmap(120, 120, android.graphics.Bitmap.Config.ARGB_8888))
    }
    val sub = github.qwenz.vexel.render.Transitions.groupOf(id).let { trOr("trncat_$it", github.qwenz.vexel.render.Transitions.groups.firstOrNull { g -> g.first == it }?.second ?: "") }
    CardShell(title, sub, enabled, onPick) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(adaptiveShape(14.dp))) {
            val cycle = 2400f
            val k = (clock % cycle) / cycle
            val p = if (k < 0.15f) 0f else if (k > 0.8f) 1f else (k - 0.15f) / 0.65f
            runCatching { github.qwenz.vexel.render.Transitions.render(id, data.first, data.second, p, data.third, bg) }
            drawImage(data.third.asImageBitmap(), dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)))
        }
    }
}
