package github.qwenz.vexel.render

import android.graphics.Paint
import github.qwenz.vexel.data.Node
import java.util.Locale
import kotlin.math.abs
import android.graphics.Path as APath

/**
 * Контур слоя с учётом его толщины ([Node.thicken]) как данные path в координатах документа (поворот уже применён).
 * Нужен для выгрузки кода: в векторных форматах срезать край фигуры линией нельзя, поэтому результат считается заранее.
 */
fun thickenedPathData(n: Node): String? {
    val shape = nodeGeometry(n) ?: return null
    val line = APath()
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = abs(n.thicken) * 2f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }.getFillPath(shape, line)
    if (!shape.op(line, if (n.thicken > 0f) APath.Op.UNION else APath.Op.DIFFERENCE)) return null
    fun num(v: Float) = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }
    val out = StringBuilder()
    for (c in sampleContours(shape)) {
        var i = 0
        while (i + 1 < c.size) { out.append(if (i == 0) "M" else "L").append(num(c[i])).append(' ').append(num(c[i + 1])).append(' '); i += 2 }
        out.append("Z ")
    }
    return out.toString().trim()
}
