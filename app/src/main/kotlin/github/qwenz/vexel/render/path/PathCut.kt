package github.qwenz.vexel.render

import android.graphics.RectF
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.i18n.tr
import kotlin.math.max
import kotlin.math.min
import android.graphics.Path as APath

/**
 * Разрезает слой по прямой через центр его контура на две части (ножницы).
 * [mode]: 0 - вертикальная линия, 1 - горизонтальная, 2 - диагональ слева сверху вниз вправо, 3 - диагональ снизу слева вверх вправо.
 * Части сохраняют цвет и обводку слоя; картинка режется как растр. null - слой не режется (пустой контур) или одна из частей пуста.
 */
fun cutNode(n: Node, mode: Int): List<Node>? {
    if (n.kind == NodeKind.IMAGE) return rasterCut(n, mode)
    val g = nodeGeometry(n) ?: return null
    val b = RectF(); g.computeBounds(b, true)
    val cx = b.centerX(); val cy = b.centerY()
    val big = max(b.width(), b.height()) * 2f + 10f
    val half = APath()
    when (mode) {
        0 -> half.addRect(cx - big, cy - big, cx, cy + big, APath.Direction.CW)
        1 -> half.addRect(cx - big, cy - big, cx + big, cy, APath.Direction.CW)
        2 -> { half.moveTo(cx - big, cy - big); half.lineTo(cx + big, cy + big); half.lineTo(cx + big, cy - big); half.close() }
        else -> { half.moveTo(cx - big, cy + big); half.lineTo(cx + big, cy - big); half.lineTo(cx - big, cy - big); half.close() }
    }
    val a = APath(g)
    if (!a.op(half, APath.Op.INTERSECT)) return null
    val c = APath(g)
    if (!c.op(half, APath.Op.DIFFERENCE)) return null
    fun tiny(p: APath): Boolean {
        if (p.isEmpty) return true
        val r = RectF(); p.computeBounds(r, true)
        return min(r.width(), r.height()) < 0.05f
    }
    if (tiny(a) || tiny(c)) return null
    val out = listOfNotNull(pathToNode(a, n, tr("part_n", 1)), pathToNode(c, n, tr("part_n", 2)))
    return if (out.size == 2) out else null
}

/**
 * Ножницы-лассо: вырезает из слоя часть, ограниченную обведённой линией [lasso] (координаты листа).
 * Возвращает остаток (если он есть) и вырезанную часть сверху. null - линия не задела слой.
 */
fun cutByLasso(n: Node, lasso: APath): List<Node>? {
    if (n.kind == NodeKind.IMAGE) return rasterCutPath(n, lasso)
    val g = nodeGeometry(n) ?: return null
    fun tiny(p: APath): Boolean {
        if (p.isEmpty) return true
        val r = RectF(); p.computeBounds(r, true)
        return min(r.width(), r.height()) < 0.05f
    }
    val inside = APath(g)
    if (!inside.op(lasso, APath.Op.INTERSECT) || tiny(inside)) return null
    val rest = APath(g)
    val restOk = rest.op(lasso, APath.Op.DIFFERENCE) && !tiny(rest)
    val a = pathToNode(inside, n, tr("part_n", 1)) ?: return null
    val b = if (restOk) pathToNode(rest, n, tr("part_n", 2)) else null
    return listOfNotNull(b, a)
}
