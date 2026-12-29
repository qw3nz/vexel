package github.qwenz.vexel.ui.editor.icons

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import github.qwenz.vexel.data.VectorCode
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.render.MyIcons
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import github.qwenz.vexel.ui.editor.LabeledSlider
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Сторона поля значка в единицах viewBox, как у большинства наборов. */
private const val SIDE = 24f
private const val K = 0.5523f

private enum class Tool(val key: String) { LINE("tool_line"), POLY("tool_poly"), PEN("tool_pencil"), RECT("tool_rect"), CIRCLE("tool_circle") }

private data class Stroked(val tool: Tool, val points: List<Offset>, val width: Float, val filled: Boolean, val round: Float = 0f)

private fun f(v: Float) = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }
private fun p(o: Offset) = "${f(o.x)} ${f(o.y)}"

/** Контур фигуры в координатах viewBox: один и тот же текст идёт и на экран, и в SVG. */
private fun pathData(s: Stroked): String {
    val a = s.points.first(); val b = s.points.last()
    val l = minOf(a.x, b.x); val r = maxOf(a.x, b.x); val t = minOf(a.y, b.y); val u = maxOf(a.y, b.y)
    return when (s.tool) {
        Tool.LINE, Tool.POLY, Tool.PEN -> "M" + s.points.joinToString("L") { p(it) } + if (s.filled) "Z" else ""
        Tool.RECT -> {
            val c = minOf(s.round, (r - l) / 2f, (u - t) / 2f)
            if (c <= 0f) "M${f(l)} ${f(t)}H${f(r)}V${f(u)}H${f(l)}Z"
            else {
                val h = c * (1f - K)
                "M${f(l + c)} ${f(t)}H${f(r - c)}C${f(r - h)} ${f(t)} ${f(r)} ${f(t + h)} ${f(r)} ${f(t + c)}" +
                    "V${f(u - c)}C${f(r)} ${f(u - h)} ${f(r - h)} ${f(u)} ${f(r - c)} ${f(u)}" +
                    "H${f(l + c)}C${f(l + h)} ${f(u)} ${f(l)} ${f(u - h)} ${f(l)} ${f(u - c)}" +
                    "V${f(t + c)}C${f(l)} ${f(t + h)} ${f(l + h)} ${f(t)} ${f(l + c)} ${f(t)}Z"
            }
        }
        Tool.CIRCLE -> {
            val cx = (l + r) / 2f; val cy = (t + u) / 2f; val rx = (r - l) / 2f; val ry = (u - t) / 2f
            "M${f(l)} ${f(cy)}C${f(l)} ${f(cy - ry * K)} ${f(cx - rx * K)} ${f(t)} ${f(cx)} ${f(t)}" +
                "C${f(cx + rx * K)} ${f(t)} ${f(r)} ${f(cy - ry * K)} ${f(r)} ${f(cy)}" +
                "C${f(r)} ${f(cy + ry * K)} ${f(cx + rx * K)} ${f(u)} ${f(cx)} ${f(u)}" +
                "C${f(cx - rx * K)} ${f(u)} ${f(l)} ${f(cy + ry * K)} ${f(l)} ${f(cy)}Z"
        }
    }
}

private fun svgOf(shapes: List<Stroked>): String {
    val black = 0xFF000000.toInt()
    val parts = shapes.map { VectorCode.Part(pathData(it), if (it.filled) black else 0, black, it.width, cap = 1, join = 1) }
    return VectorCode.svg(VectorCode.Art(SIDE, SIDE, 0f, 0f, parts, 0))
}

private fun composePath(s: Stroked, k: Float): Path =
    androidx.compose.ui.graphics.vector.PathParser().parsePathString(pathData(s.copy(points = s.points.map { it * k }, round = s.round * k))).toPath()

/** Мастерская значков: рисуем на сетке 24x24, сохраняем в набор «Мои». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconStudio(context: Context, onSaved: () -> Unit, close: () -> Unit) {
    val shapes = remember { mutableStateListOf<Stroked>() }
    var draft by remember { mutableStateOf<Stroked?>(null) }
    var tool by remember { mutableStateOf(Tool.LINE) }
    var width by remember { mutableStateOf(2f) }
    var round by remember { mutableStateOf(2f) }
    var filled by remember { mutableStateOf(false) }
    var snap by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }

    fun commitDraft() {
        draft?.let { if (it.points.size > 1) shapes.add(it) }
        draft = null
    }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.systemBarsPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("icon_studio"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = close) { Text(tr("close")) }
                }
                val ink = MaterialTheme.colorScheme.onSurface
                val grid = MaterialTheme.colorScheme.outlineVariant
                val accent = MaterialTheme.colorScheme.primary
                // поле не прокручивается вместе с настройками, иначе рисование спорит с прокруткой
                Canvas(
                    Modifier.fillMaxWidth().aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceContainerHighest).border(1.dp, grid)
                        .pointerInput(tool, snap) {
                            awaitEachGesture {
                                fun at(o: Offset): Offset {
                                    var x = (o.x / size.width * SIDE).coerceIn(0f, SIDE)
                                    var y = (o.y / size.width * SIDE).coerceIn(0f, SIDE)
                                    if (snap && tool != Tool.PEN) { x = (x * 2f).roundToInt() / 2f; y = (y * 2f).roundToInt() / 2f }
                                    return Offset(x, y)
                                }
                                val down = awaitFirstDown()
                                down.consume()
                                val start = at(down.position)
                                var end = start
                                val pen = arrayListOf(start)
                                while (true) {
                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.positionChange() != Offset.Zero) change.consume()
                                    end = at(change.position)
                                    if (tool == Tool.PEN) {
                                        val last = pen.last()
                                        if (abs(end.x - last.x) + abs(end.y - last.y) > 0.35f) pen.add(end)
                                    }
                                    if (tool != Tool.POLY) draft = Stroked(tool, if (tool == Tool.PEN) pen.toList() else listOf(start, end), width, filled, round)
                                    if (!change.pressed) break
                                }
                                if (tool == Tool.POLY) {
                                    val old = draft?.takeIf { it.tool == Tool.POLY }?.points.orEmpty()
                                    if (old.lastOrNull() != end) draft = Stroked(Tool.POLY, old + end, width, filled)
                                } else {
                                    if (tool != Tool.PEN && start == end) draft = null
                                    commitDraft()
                                }
                            }
                        },
                ) {
                    val k = size.width / SIDE
                    for (i in 0..24) {
                        val main = i == 2 || i == 12 || i == 22
                        val c = if (main) grid else grid.copy(alpha = 0.45f)
                        drawLine(c, Offset(i * k, 0f), Offset(i * k, size.height), if (main) 2f else 1f)
                        drawLine(c, Offset(0f, i * k), Offset(size.width, i * k), if (main) 2f else 1f)
                    }
                    for (s in shapes + listOfNotNull(draft)) {
                        val path = composePath(s, k)
                        val color = if (s === draft) accent else ink
                        if (s.filled) drawPath(path, color)
                        drawPath(path, color, style = Stroke(s.width * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    draft?.takeIf { it.tool == Tool.POLY }?.points?.forEach { drawCircle(accent, 6f, it * k) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (t in Tool.entries) FilterChip(selected = tool == t, onClick = { commitDraft(); tool = t }, label = { Text(tr(t.key)) })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = filled, onClick = { filled = !filled }, label = { Text(tr("icon_fill_shape")) })
                        FilterChip(selected = snap, onClick = { snap = !snap }, label = { Text(tr("icon_snap")) })
                        if (draft?.tool == Tool.POLY) TextButton(onClick = { commitDraft() }) { Text(tr("icon_finish_line")) }
                        TextButton(onClick = { if (draft != null) draft = null else shapes.removeLastOrNull() }, enabled = draft != null || shapes.isNotEmpty()) { Text(tr("undo")) }
                        TextButton(onClick = { draft = null; shapes.clear() }) { Text(tr("clear")) }
                    }
                    // толщина меняется сразу у всего значка: в наборах она одна на все линии
                    LabeledSlider(tr("icon_width"), width, 0.5f..4f, f(width)) { v ->
                        width = (v * 4f).roundToInt() / 4f
                        for (i in shapes.indices) shapes[i] = shapes[i].copy(width = width)
                        draft = draft?.copy(width = width)
                    }
                    if (tool == Tool.RECT) LabeledSlider(tr("icon_round"), round, 0f..8f, f(round)) { round = (it * 2f).roundToInt() / 2f }
                    OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), placeholder = { Text(tr("icon_name")) })
                    Button(onClick = {
                        commitDraft()
                        if (shapes.isNotEmpty()) {
                            MyIcons.save(context, name, svgOf(shapes))
                            Toast.makeText(context, tr("icon_saved"), Toast.LENGTH_SHORT).show()
                            onSaved(); close()
                        }
                    }, enabled = shapes.isNotEmpty() || (draft?.points?.size ?: 0) > 1, modifier = Modifier.fillMaxWidth()) { Text(tr("save")) }
                }
            }
        }
    }
}
