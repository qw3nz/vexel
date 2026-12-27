package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.DesignPalette
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.Slider
import github.qwenz.vexel.ui.common.VexelSwitch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Строит контуры в формате слоя PATH (единичный квадрат; M, L, C, Z через пробел). */
object PathBuilder {
    class Result(val d: String, val w: Float, val h: Float)

    private fun n(v: Float) = String.format(Locale.US, "%.4f", v)

    /** Контур по точкам. [smooth] - плавная кривая через точки (Катмулл-Ром в кубические Безье). */
    fun fromPoints(pts: List<Offset>, smooth: Boolean, closed: Boolean, maxSide: Float = 200f): Result? {
        if (pts.size < 2) return null
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (p in pts) { l = min(l, p.x); r = max(r, p.x); t = min(t, p.y); b = max(b, p.y) }
        val bw = max(r - l, 1f); val bh = max(b - t, 1f)
        fun u(p: Offset) = Offset((p.x - l) / bw, (p.y - t) / bh)
        val q = pts.map(::u)
        val sb = StringBuilder()
        sb.append("M ${n(q[0].x)} ${n(q[0].y)} ")
        if (!smooth || q.size < 3) {
            for (i in 1 until q.size) sb.append("L ${n(q[i].x)} ${n(q[i].y)} ")
        } else {
            val cnt = q.size
            val segs = if (closed) cnt else cnt - 1
            fun at(i: Int): Offset = if (closed) q[((i % cnt) + cnt) % cnt] else q[i.coerceIn(0, cnt - 1)]
            for (i in 0 until segs) {
                val p0 = at(i - 1); val p1 = at(i); val p2 = at(i + 1); val p3 = at(i + 2)
                val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
                val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
                sb.append("C ${n(c1.x)} ${n(c1.y)} ${n(c2.x)} ${n(c2.y)} ${n(p2.x)} ${n(p2.y)} ")
            }
        }
        if (closed) sb.append("Z")
        val k = maxSide / max(bw, bh)
        return Result(sb.toString().trim(), bw * k, bh * k)
    }

    /** Правильный многоугольник или звезда с [sides] вершинами; [inner] - внутренний радиус звезды (0..1) или 1 для многоугольника. */
    fun polygon(sides: Int, star: Boolean, inner: Float): String {
        val cnt = if (star) sides * 2 else sides
        val sb = StringBuilder()
        for (i in 0 until cnt) {
            val a = -PI / 2 + 2 * PI * i / cnt
            val rad = if (star && i % 2 == 1) inner else 1f
            val x = 0.5f + 0.5f * rad * cos(a).toFloat()
            val y = 0.5f + 0.5f * rad * sin(a).toFloat()
            sb.append(if (i == 0) "M " else "L ").append(n(x)).append(' ').append(n(y)).append(' ')
        }
        sb.append("Z")
        return sb.toString()
    }
}

/** Контур по точкам в тех же координатах, что и точки (для предпросмотра на холсте). */
fun penDocPath(pts: List<Offset>, smooth: Boolean, closed: Boolean): Path {
    val path = Path()
    if (pts.isEmpty()) return path
    path.moveTo(pts[0].x, pts[0].y)
    if (!smooth || pts.size < 3) {
        for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
    } else {
        val cnt = pts.size
        val segs = if (closed) cnt else cnt - 1
        fun at(i: Int): Offset = if (closed) pts[((i % cnt) + cnt) % cnt] else pts[i.coerceIn(0, cnt - 1)]
        for (i in 0 until segs) {
            val p0 = at(i - 1); val p1 = at(i); val p2 = at(i + 1); val p3 = at(i + 2)
            path.cubicTo(
                p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
                p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
                p2.x, p2.y,
            )
        }
    }
    if (closed && pts.size >= 3) path.close()
    return path
}

/** Рисование на холсте закончено: из точек получается слой PATH ровно там, где он нарисован. */
fun commitPen(state: EditorState) {
    val pts = state.penPts.toList()
    if (pts.size < 2) { state.cancelPen(); return }
    var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
    for (p in pts) { l = min(l, p.x); r = max(r, p.x); t = min(t, p.y); b = max(b, p.y) }
    val bw = max(r - l, 1f); val bh = max(b - t, 1f)
    val closed = state.penClosed && pts.size >= 3
    val res = PathBuilder.fromPoints(pts, state.penSmooth, closed, max(bw, bh))
    if (res == null) { state.cancelPen(); return }
    val tok = DesignPalette.nextToken(state.nodes.size)
    val c = state.tone.color(tok)
    val node = Node(newId(), NodeKind.PATH, tr("pen_title"), l, t, res.w, res.h, path = res.d,
        fill = if (closed) c else 0, fillToken = if (closed) tok else -1, stroke = if (closed) 0 else c, strokeWidth = if (closed) 0f else 4f)
    state.cancelPen()
    state.addNodes(listOf(node))
}

/** Упрощение ломаной (Рамер-Дуглас-Пекер): убирает лишние точки, форма остаётся. */
fun simplifyLine(pts: List<Offset>, eps: Float): List<Offset> {
    if (pts.size < 3) return pts
    val keep = BooleanArray(pts.size)
    keep[0] = true; keep[pts.size - 1] = true
    val stack = ArrayList<IntArray>()
    stack.add(intArrayOf(0, pts.size - 1))
    while (stack.isNotEmpty()) {
        val (a, b) = stack.removeAt(stack.size - 1)
        var far = -1; var best = eps
        val dx = pts[b].x - pts[a].x; val dy = pts[b].y - pts[a].y
        val len = kotlin.math.sqrt(dx * dx + dy * dy)
        for (i in a + 1 until b) {
            val dist = if (len < 1e-6f) (pts[i] - pts[a]).getDistance() else abs((pts[i].x - pts[a].x) * dy - (pts[i].y - pts[a].y) * dx) / len
            if (dist > best) { best = dist; far = i }
        }
        if (far >= 0) { keep[far] = true; stack.add(intArrayOf(a, far)); stack.add(intArrayOf(far, b)) }
    }
    return pts.filterIndexed { i, _ -> keep[i] }
}

/** Линия закончена: карандаш делает слой, лассо режет слой. */
fun finishFree(state: EditorState) {
    if (state.penCutId != null) commitLasso(state) else commitFreehand(state)
}

/** Карандаш: нарисованная линия становится слоем PATH (сглаженная, замкнутая, если концы сошлись). Режим не выключается. */
fun commitFreehand(state: EditorState) {
    val raw = state.penPts.toList()
    state.penPts.clear()
    if (raw.size < 2) return
    val pts = simplifyLine(raw, 1.2f / state.scale.coerceAtLeast(0.05f))
    if (pts.size < 2) return
    var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
    for (p in pts) { l = min(l, p.x); r = max(r, p.x); t = min(t, p.y); b = max(b, p.y) }
    val bw = max(r - l, 1f); val bh = max(b - t, 1f)
    val closed = pts.size >= 8 && (pts.first() - pts.last()).getDistance() < 0.12f * kotlin.math.sqrt(bw * bw + bh * bh)
    val res = PathBuilder.fromPoints(pts, true, closed, max(bw, bh)) ?: return
    val node = Node(newId(), NodeKind.PATH, tr("pen_title"), l, t, res.w, res.h, path = res.d,
        fill = 0, fillToken = -1, stroke = state.penColor, strokeWidth = state.penWidth)
    state.edit { it + node }
}

/** Ножницы-лассо: обведённая область вырезается из слоя в отдельный слой, остальное остаётся на месте. */
fun commitLasso(state: EditorState) {
    val id = state.penCutId
    val pts = state.penPts.toList()
    state.cancelPen()
    val n = state.nodes.firstOrNull { it.id == id } ?: return
    if (pts.size < 3) return
    val lasso = android.graphics.Path()
    lasso.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) lasso.lineTo(pts[i].x, pts[i].y)
    lasso.close()
    val parts = runCatching { github.qwenz.vexel.render.cutByLasso(n, lasso) }.getOrNull()
    if (parts.isNullOrEmpty()) return
    val fixed = parts.map { it.copy(group = n.group) }
    state.edit { l -> l.flatMap { if (it.id == n.id) fixed else listOf(it) } }
    state.selection = setOf(fixed.last().id)
}

/** Многоугольник и звезда: число вершин и форма. */
@Composable
fun PolygonDialog(onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var sides by remember { mutableFloatStateOf(5f) }
    var star by remember { mutableStateOf(false) }
    var inner by remember { mutableFloatStateOf(0.45f) }
    val d = PathBuilder.polygon(sides.toInt(), star, inner)
    val line = MaterialTheme.colorScheme.primary
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("polygon_title")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1.6f)) {
                    val s = min(size.width, size.height) * 0.9f
                    val ox = (size.width - s) / 2f; val oy = (size.height - s) / 2f
                    val tk = d.split(' ')
                    val path = Path()
                    var i = 0
                    while (i < tk.size) {
                        when (tk[i]) {
                            "M" -> { path.moveTo(ox + tk[i + 1].toFloat() * s, oy + tk[i + 2].toFloat() * s); i += 3 }
                            "L" -> { path.lineTo(ox + tk[i + 1].toFloat() * s, oy + tk[i + 2].toFloat() * s); i += 3 }
                            else -> { path.close(); i++ }
                        }
                    }
                    drawPath(path, line)
                }
                Text(tr("polygon_sides") + ": " + sides.toInt())
                Slider(sides, { sides = Math.round(it).toFloat() }, valueRange = 3f..16f)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("polygon_star")); VexelSwitch(star, { star = it })
                }
                if (star) {
                    Text(tr("polygon_inner") + ": " + (inner * 100).toInt() + "%")
                    Slider(inner, { inner = it }, valueRange = 0.1f..0.9f)
                }
            }
        },
        confirmButton = { TextButton({ onDone(d) }) { Text(tr("done")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("cancel")) } },
    )
}

private val PEN_COLORS = listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFF4D4D.toInt(), 0xFFFF9F1C.toInt(), 0xFFFFDD44.toInt(), 0xFF4CD964.toInt(), 0xFF30A9DE.toInt(), 0xFF5856D6.toInt(), 0xFFFF2D92.toInt())

/** Нижняя панель пера: подсказка, переключатели, отмена последней точки, отмена и готово. Карандаш и ножницы-лассо: цвет, толщина. */
@Composable
fun PenBar(state: EditorState) {
    github.qwenz.vexel.ui.common.GlassSurface(
        // Material 3: панель - bottom sheet формы extra-large на surfaceContainerLow, уровень 2; Vexel - прежняя тень
        if (github.qwenz.vexel.ui.common.UiStyle.modern) MaterialTheme.shapes.extraLarge else RoundedCornerShape(28.dp),
        Modifier.fillMaxWidth(), github.qwenz.vexel.ui.common.GlassStyle.Panel,
        classicColor = MaterialTheme.colorScheme.surfaceContainerLow,
        classicElevation = if (github.qwenz.vexel.ui.common.UiStyle.modern) 3.dp else 6.dp,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.penCutId != null) {
                Text(github.qwenz.vexel.i18n.trOr("cut_hint", "Обведите область, которую нужно вырезать"), style = MaterialTheme.typography.bodyMedium)
                TextButton({ state.cancelPen() }) { Text(tr("cancel")) }
            } else {
                Text(
                    if (state.penFree) github.qwenz.vexel.i18n.trOr("pencil_hint", "Ведите пальцем, чтобы рисовать") else tr("pen_hint"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    github.qwenz.vexel.ui.common.FilterChip(selected = state.penFree, onClick = { state.penFree = !state.penFree; state.penPts.clear() }, label = { Text(github.qwenz.vexel.i18n.trOr("pen_pencil", "Карандаш")) })
                    if (!state.penFree) {
                        github.qwenz.vexel.ui.common.FilterChip(selected = state.penSmooth, onClick = { state.penSmooth = !state.penSmooth }, label = { Text(tr("pen_smooth")) })
                        github.qwenz.vexel.ui.common.FilterChip(selected = state.penClosed, onClick = { state.penClosed = !state.penClosed }, label = { Text(tr("pen_closed")) })
                        TextButton({ if (state.penPts.isNotEmpty()) state.penPts.removeAt(state.penPts.size - 1) }, enabled = state.penPts.isNotEmpty()) { Text(tr("pen_undo")) }
                        TextButton({ state.penPts.clear() }, enabled = state.penPts.isNotEmpty()) { Text(tr("pen_clear")) }
                    }
                }
                if (state.penFree) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (c in PEN_COLORS) {
                            Box(
                                Modifier.size(if (state.penColor == c) 34.dp else 28.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(c))
                                    .border(if (state.penColor == c) 3.dp else 1.dp, if (state.penColor == c) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.CircleShape)
                                    .clickable { state.penColor = c },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(github.qwenz.vexel.i18n.trOr("pen_brush", "Кисть"), style = MaterialTheme.typography.labelLarge)
                        Box(Modifier.weight(1f)) { Slider(state.penWidth, { state.penWidth = it }, valueRange = 1f..40f) }
                        Text("${state.penWidth.toInt()}", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    if (state.penFree) TextButton({ state.cancelPen() }) { Text(tr("done")) }
                    else {
                        TextButton({ state.cancelPen() }) { Text(tr("cancel")) }
                        TextButton({ commitPen(state) }, enabled = state.penPts.size >= 2) { Text(tr("done")) }
                    }
                }
            }
        }
    }
}
