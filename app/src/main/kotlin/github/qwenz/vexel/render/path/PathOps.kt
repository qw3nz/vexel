package github.qwenz.vexel.render

import github.qwenz.vexel.i18n.tr

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.boundsOf
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.shapes.ShapeLibrary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import android.graphics.Path as APath
import androidx.compose.ui.graphics.Path as CPath

/** Операции над фигурами, как в графических редакторах. */
enum class BoolOp(private val key: String) {
    UNION("op_union"),
    DIFFERENCE("op_difference"),
    INTERSECT("op_intersect"),
    EXCLUDE("op_exclude"),
    COMBINE("op_combine"),
    DIVIDE("op_divide"),
    FLATTEN("op_flatten");

    /** Название на текущем языке. */
    val title: String get() = tr(key)
}

// ------------------------------------------------------------------ геометрия слоёв

/** Контур слоя в координатах документа с учётом поворота. null - слой нельзя использовать. */
fun nodeGeometry(n: Node): APath? {
    val p: APath = when (n.kind) {
        NodeKind.RECT -> APath().apply {
            if (n.hasCorners) {
                val q = n.radii()
                addRoundRect(RectF(n.x, n.y, n.x + n.w, n.y + n.h), floatArrayOf(q[0], q[0], q[1], q[1], q[2], q[2], q[3], q[3]), APath.Direction.CW)
            } else {
                val r = min(n.corner, min(n.w, n.h) / 2f)
                addRoundRect(RectF(n.x, n.y, n.x + n.w, n.y + n.h), r, r, APath.Direction.CW)
            }
        }
        NodeKind.IMAGE -> APath().apply { addRect(RectF(n.x, n.y, n.x + n.w, n.y + n.h), APath.Direction.CW) }
        NodeKind.ELLIPSE -> APath().apply { addOval(RectF(n.x, n.y, n.x + n.w, n.y + n.h), APath.Direction.CW) }
        NodeKind.SHAPE -> {
            val cubics = ShapeLibrary.get(n.shapeId)?.cubics ?: return null
            cubics.appendTo(CPath(), n.x, n.y, n.w, n.h).asAndroidPath()
        }
        NodeKind.PATH -> if (n.path.isEmpty()) return null else n.composePath().asAndroidPath()
        NodeKind.TEXT -> {
            val laid = github.qwenz.vexel.data.TextLayout.layout(n)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = laid.size; typeface = Fonts.typeface(n.font, n.weight)
            }
            val fm = paint.fontMetrics
            val out = APath()
            for (l in laid.lines) {
                val line = l.text
                if (line.isBlank()) continue
                val baseline = n.y + l.cy - (fm.ascent + fm.descent) / 2f
                val tmp = APath()
                paint.getTextPath(line, 0, line.length, n.x + l.dx, baseline, tmp)
                out.addPath(tmp)
            }
            out
        }
    }
    if (n.rotation != 0f) {
        val m = Matrix(); m.setRotate(n.rotation, n.cx, n.cy); p.transform(m)
    }
    return p
}

private fun tiny(p: APath): Boolean {
    if (p.isEmpty) return true
    val r = RectF(); p.computeBounds(r, true)
    return min(r.width(), r.height()) < 0.05f
}

private fun androidOp(op: BoolOp): APath.Op = when (op) {
    BoolOp.UNION -> APath.Op.UNION
    BoolOp.DIFFERENCE -> APath.Op.DIFFERENCE
    BoolOp.INTERSECT -> APath.Op.INTERSECT
    BoolOp.EXCLUDE -> APath.Op.XOR
    else -> APath.Op.UNION
}

// ------------------------------------------------------------------ контур -> слой

/** Дискретизирует контуры: прямые остаются точными, углы сохраняются, кривые разбиваются мелко. */
internal fun sampleContours(path: APath): List<FloatArray> {
    val result = ArrayList<FloatArray>()
    val pm = PathMeasure(path, false)
    val pos = FloatArray(2); val tan = FloatArray(2)
    do {
        val len = pm.length
        if (len >= 0.01f) {
            val step = (len / 800f).coerceIn(0.35f, 3f)
            val n = ceil(len / step).toInt().coerceIn(8, 4000)
            val px = FloatArray(n); val py = FloatArray(n); val tx = FloatArray(n); val ty = FloatArray(n)
            for (i in 0 until n) {
                pm.getPosTan(len * i / n, pos, tan)
                px[i] = pos[0]; py[i] = pos[1]; tx[i] = tan[0]; ty[i] = tan[1]
            }
            val pts = ArrayList<Float>(n * 2 + 16)
            for (i in 0 until n) {
                pts.add(px[i]); pts.add(py[i])
                val j = (i + 1) % n
                if (tx[i] * tx[j] + ty[i] * ty[j] < 0.99f) {
                    // между двумя отсчётами резко меняется направление - ищем угол
                    var lo = len * i / n; var hi = len * (i + 1) / n
                    repeat(14) {
                        val mid = (lo + hi) / 2f
                        pm.getPosTan(mid, pos, tan)
                        if (tan[0] * tx[i] + tan[1] * ty[i] > 0.9995f) lo = mid else hi = mid
                    }
                    pm.getPosTan(lo, pos, null)
                    pts.add(pos[0]); pts.add(pos[1])
                }
            }
            result.add(simplify(pts.toFloatArray()))
        }
    } while (pm.nextContour())
    return result
}

/** Убирает точки, лежащие на прямой между соседями. */
private fun simplify(pts: FloatArray): FloatArray {
    val n = pts.size / 2
    if (n < 4) return pts
    val keep = ArrayList<Float>(pts.size)
    var ax = pts[0]; var ay = pts[1]
    keep.add(ax); keep.add(ay)
    for (i in 1 until n - 1) {
        val bx = pts[i * 2]; val by = pts[i * 2 + 1]
        val cx = pts[(i + 1) * 2]; val cy = pts[(i + 1) * 2 + 1]
        val dx = cx - ax; val dy = cy - ay
        val len = sqrt(dx * dx + dy * dy)
        val dist = if (len < 1e-6f) 0f else abs((bx - ax) * dy - (by - ay) * dx) / len
        if (dist > 0.002f) { keep.add(bx); keep.add(by); ax = bx; ay = by }
    }
    keep.add(pts[(n - 1) * 2]); keep.add(pts[(n - 1) * 2 + 1])
    return keep.toFloatArray()
}

private fun fmt(v: Float): String = String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }

/** Собирает слой PATH из контура. Стиль берётся у [style]. null - контур пустой. */
fun pathToNode(path: APath, style: Node, name: String): Node? {
    val contours = sampleContours(path).filter { it.size >= 6 }
    if (contours.isEmpty()) return null
    var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
    for (c in contours) for (i in 0 until c.size / 2) {
        l = min(l, c[i * 2]); r = max(r, c[i * 2]); t = min(t, c[i * 2 + 1]); b = max(b, c[i * 2 + 1])
    }
    val w = max(r - l, 0.01f); val h = max(b - t, 0.01f)
    val sb = StringBuilder()
    for (c in contours) {
        for (i in 0 until c.size / 2) {
            sb.append(if (i == 0) "M " else "L ")
                .append(fmt((c[i * 2] - l) / w)).append(' ').append(fmt((c[i * 2 + 1] - t) / h)).append(' ')
        }
        sb.append("Z ")
    }
    val evenOdd = path.fillType == APath.FillType.EVEN_ODD || path.fillType == APath.FillType.INVERSE_EVEN_ODD
    return Node(
        id = newId(), kind = NodeKind.PATH, name = name, x = l, y = t, w = w, h = h,
        fill = style.fill, stroke = style.stroke, strokeWidth = style.strokeWidth, opacity = style.opacity,
        path = sb.toString().trim(), evenOdd = evenOdd, group = style.group,
        ratioLock = false,
    )
}

// ------------------------------------------------------------------ операции

/**
 * Применяет [op] к слоям [nodes] (в порядке снизу вверх). Возвращает новые слои или null при ошибке.
 * Для FLATTEN результат - один слой-картинка.
 */
fun applyBoolOp(nodes: List<Node>, op: BoolOp): List<Node>? {
    if (nodes.isEmpty()) return null
    if (op == BoolOp.FLATTEN) return flattenNodes(nodes)?.let { listOf(it) }
    // среди слоёв есть картинка: векторные операции не годятся, считаем по пикселям
    if (nodes.any { it.kind == NodeKind.IMAGE }) return rasterBool(nodes, op)
    val geoms = nodes.map { nodeGeometry(it) ?: return null }
    val base = nodes.first()
    return when (op) {
        BoolOp.UNION, BoolOp.DIFFERENCE, BoolOp.INTERSECT, BoolOp.EXCLUDE -> {
            if (nodes.size < 2) return null
            var acc = APath(geoms[0])
            for (i in 1 until geoms.size) {
                val next = APath(acc)
                if (!next.op(geoms[i], androidOp(op))) return null
                acc = next
            }
            pathToNode(acc, base, op.title)?.let { listOf(it) }
        }
        BoolOp.COMBINE -> {
            val all = APath().apply { fillType = APath.FillType.EVEN_ODD; for (g in geoms) addPath(g) }
            pathToNode(all, base, op.title)?.let { listOf(it) }
        }
        BoolOp.DIVIDE -> {
            if (nodes.size < 2) return null
            class Piece(val path: APath, val src: Node)
            var pieces = ArrayList<Piece>()
            for ((idx, n) in nodes.withIndex()) {
                val g = geoms[idx]
                val next = ArrayList<Piece>()
                val remainder = APath(g)
                for (pc in pieces) {
                    val inter = APath(pc.path)
                    if (inter.op(g, APath.Op.INTERSECT) && !tiny(inter)) next.add(Piece(inter, n))
                    val rest = APath(pc.path)
                    if (rest.op(g, APath.Op.DIFFERENCE) && !tiny(rest)) next.add(Piece(rest, pc.src))
                    remainder.op(pc.path, APath.Op.DIFFERENCE)
                }
                if (!tiny(remainder)) next.add(Piece(remainder, n))
                pieces = next
            }
            val out = pieces.mapIndexedNotNull { i, pc -> pathToNode(pc.path, pc.src, tr("part_n", i + 1)) }
            out.ifEmpty { null }
        }
        BoolOp.FLATTEN -> null
    }
}

/** 'Объединить слои': сливает слои в одну картинку. */
fun flattenNodes(sel: List<Node>): Node? {
    val box = boundsOf(sel.filter { it.visible }) ?: return null
    val bw = max(box.w, 1f); val bh = max(box.h, 1f)
    val factor = min(3f, 4096f / max(bw, bh))
    val pw = (bw * factor).roundToInt().coerceAtLeast(1)
    val ph = (bh * factor).roundToInt().coerceAtLeast(1)
    val bitmap = ImageBitmap(pw, ph)
    val canvas = Canvas(bitmap)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(pw.toFloat(), ph.toFloat())) {
        scale(pw / bw, ph / bh, pivot = Offset.Zero) {
            translate(-box.l, -box.t) { drawNodes(sel) }
        }
    }
    val name = Assets.saveBitmap(bitmap.asAndroidBitmap()) ?: return null
    return Node(newId(), NodeKind.IMAGE, tr("merged_layer"), box.l, box.t, bw, bh, asset = name)
}
