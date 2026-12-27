package github.qwenz.vexel.render

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.boundsOf
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.i18n.tr
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import android.graphics.Canvas as ACanvas
import androidx.compose.ui.graphics.Canvas as CCanvas

/**
 * Операции над слоями, среди которых есть картинки (растр): слои рисуются в битмапы, операция идёт по прозрачности (PorterDuff),
 * результат - картинки с теми же пикселями и цветами. Векторный путь для таких слоёв не годится.
 */
private class Frame(val l: Float, val t: Float, val w: Float, val h: Float, val k: Float, val pw: Int, val ph: Int)

private val overPaint = Paint(Paint.FILTER_BITMAP_FLAG)
private fun maskPaint(mode: PorterDuff.Mode) = Paint().apply { xfermode = PorterDuffXfermode(mode) }

private fun frameFor(nodes: List<Node>, maxSide: Float): Frame? {
    val box = boundsOf(nodes.filter { it.visible }) ?: return null
    val bw = max(box.w, 1f); val bh = max(box.h, 1f)
    val k = min(2f, maxSide / max(bw, bh))
    return Frame(box.l, box.t, bw, bh, k, (bw * k).roundToInt().coerceAtLeast(1), (bh * k).roundToInt().coerceAtLeast(1))
}

private fun renderLayer(n: Node, f: Frame): Bitmap {
    val ib = ImageBitmap(f.pw, f.ph)
    val canvas = CCanvas(ib)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(f.pw.toFloat(), f.ph.toFloat())) {
        scale(f.k, f.k, pivot = Offset.Zero) { translate(-f.l, -f.t) { drawNodes(listOf(n)) } }
    }
    return ib.asAndroidBitmap()
}

private fun Bitmap.mcopy(): Bitmap = copy(Bitmap.Config.ARGB_8888, true)
private fun Bitmap.cut(by: Bitmap, mode: PorterDuff.Mode) { ACanvas(this).drawBitmap(by, 0f, 0f, maskPaint(mode)) }

/** Обрезает прозрачные поля и делает слой-картинку. null - пусто. */
private fun toNode(bmp: Bitmap, f: Frame, name: String): Node? {
    val w = bmp.width; val h = bmp.height
    var minX = w; var minY = h; var maxX = -1; var maxY = -1
    val row = IntArray(w)
    for (y in 0 until h) {
        bmp.getPixels(row, 0, w, 0, y, w, 1)
        for (x in 0 until w) if ((row[x] ushr 24) > 8) {
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            maxY = y
        }
    }
    if (maxX < 0) return null
    val cw = maxX - minX + 1; val ch = maxY - minY + 1
    if (cw < 2 || ch < 2) return null
    val cropped = Bitmap.createBitmap(bmp, minX, minY, cw, ch)
    val asset = Assets.saveBitmap(cropped) ?: return null
    return Node(newId(), NodeKind.IMAGE, name, f.l + minX / f.k, f.t + minY / f.k, cw / f.k, ch / f.k, asset = asset)
}

/** Булева операция над слоями, среди которых есть картинка. null - ошибка или пустой результат. */
fun rasterBool(nodes: List<Node>, op: BoolOp): List<Node>? {
    if (op == BoolOp.FLATTEN || nodes.isEmpty()) return null
    val f = frameFor(nodes, if (op == BoolOp.DIVIDE) 1400f else 2048f) ?: return null
    val layers = nodes.map { renderLayer(it, f) }
    val out: List<Bitmap> = when (op) {
        BoolOp.UNION, BoolOp.COMBINE -> {
            val acc = layers[0].mcopy(); val c = ACanvas(acc)
            for (i in 1 until layers.size) c.drawBitmap(layers[i], 0f, 0f, overPaint)
            listOf(acc)
        }
        BoolOp.DIFFERENCE -> {
            val acc = layers[0].mcopy()
            for (i in 1 until layers.size) acc.cut(layers[i], PorterDuff.Mode.DST_OUT)
            listOf(acc)
        }
        BoolOp.INTERSECT -> {
            val acc = layers[0].mcopy()
            for (i in 1 until layers.size) acc.cut(layers[i], PorterDuff.Mode.DST_IN)
            listOf(acc)
        }
        BoolOp.EXCLUDE -> {
            var acc = layers[0].mcopy()
            for (i in 1 until layers.size) {
                val a1 = acc.mcopy().also { it.cut(layers[i], PorterDuff.Mode.DST_OUT) }
                val n1 = layers[i].mcopy().also { it.cut(acc, PorterDuff.Mode.DST_OUT) }
                ACanvas(a1).drawBitmap(n1, 0f, 0f, overPaint)
                acc = a1
            }
            listOf(acc)
        }
        BoolOp.DIVIDE -> {
            if (layers.size < 2) return null
            var pieces = ArrayList<Bitmap>()
            for (lay in layers) {
                val next = ArrayList<Bitmap>()
                val remainder = lay.mcopy()
                for (pc in pieces) {
                    next.add(lay.mcopy().also { it.cut(pc, PorterDuff.Mode.DST_IN) })
                    next.add(pc.mcopy().also { it.cut(lay, PorterDuff.Mode.DST_OUT) })
                    remainder.cut(pc, PorterDuff.Mode.DST_OUT)
                }
                next.add(remainder)
                if (next.size > 24) return null
                pieces = next
            }
            pieces
        }
        BoolOp.FLATTEN -> return null
    }
    val named = if (out.size == 1) listOf(op.title) else out.indices.map { tr("part_n", it + 1) }
    val res = out.mapIndexedNotNull { i, b -> toNode(b, f, named[i]) }
    return res.ifEmpty { null }
}

/** Ножницы для картинки: режет по прямой через центр, обе части остаются картинками. */
fun rasterCut(n: Node, mode: Int): List<Node>? {
    val f = frameFor(listOf(n), 2048f) ?: return null
    val layer = renderLayer(n, f)
    val mask = Bitmap.createBitmap(f.pw, f.ph, Bitmap.Config.ARGB_8888)
    val cx = f.pw / 2f; val cy = f.ph / 2f
    val big = max(f.pw, f.ph) * 2f + 10f
    val half = android.graphics.Path()
    when (mode) {
        0 -> half.addRect(cx - big, cy - big, cx, cy + big, android.graphics.Path.Direction.CW)
        1 -> half.addRect(cx - big, cy - big, cx + big, cy, android.graphics.Path.Direction.CW)
        2 -> { half.moveTo(cx - big, cy - big); half.lineTo(cx + big, cy + big); half.lineTo(cx + big, cy - big); half.close() }
        else -> { half.moveTo(cx - big, cy + big); half.lineTo(cx + big, cy - big); half.lineTo(cx - big, cy - big); half.close() }
    }
    ACanvas(mask).drawPath(half, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    val a = layer.mcopy().also { it.cut(mask, PorterDuff.Mode.DST_IN) }
    val b = layer.mcopy().also { it.cut(mask, PorterDuff.Mode.DST_OUT) }
    val na = toNode(a, f, tr("part_n", 1)) ?: return null
    val nb = toNode(b, f, tr("part_n", 2)) ?: return null
    return listOf(na, nb)
}

/** Ножницы-лассо для картинки: внутри обведённой линии вырезается в отдельную картинку, остаток остаётся. */
fun rasterCutPath(n: Node, lasso: android.graphics.Path): List<Node>? {
    val f = frameFor(listOf(n), 2048f) ?: return null
    val layer = renderLayer(n, f)
    val mask = Bitmap.createBitmap(f.pw, f.ph, Bitmap.Config.ARGB_8888)
    val m = android.graphics.Matrix()
    m.postTranslate(-f.l, -f.t); m.postScale(f.k, f.k)
    val p2 = android.graphics.Path(lasso); p2.transform(m)
    ACanvas(mask).drawPath(p2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    val a = layer.mcopy().also { it.cut(mask, PorterDuff.Mode.DST_IN) }
    val b = layer.mcopy().also { it.cut(mask, PorterDuff.Mode.DST_OUT) }
    val na = toNode(a, f, tr("part_n", 1)) ?: return null
    val nb = toNode(b, f, tr("part_n", 2))
    return listOfNotNull(nb, na)
}
