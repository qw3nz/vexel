package github.qwenz.vexel.render

import android.util.LruCache
import androidx.compose.ui.graphics.PathFillType
import github.qwenz.vexel.data.Node
import java.util.Locale
import androidx.compose.ui.graphics.Path as CPath

// Разбор контура слоя PATH. Без Android-графики: общий для телефона и компьютера.

// ------------------------------------------------------------------ хранение контура

/** Разобранный контур: verbs 0 = M, 1 = L, 2 = Z, 3 = C (кубическая кривая, три пары); coords - пары x, y в единичном квадрате. */
class ParsedPath(val verbs: ByteArray, val coords: FloatArray)

// Кэш большой: у проекта с иконками сотни разных контуров, а с маленьким кэшем они разбирались заново каждый кадр.
private val parsedCache = LruCache<String, ParsedPath>(2048)

fun parsePath(s: String): ParsedPath {
    parsedCache.get(s)?.let { return it }
    var verbs = ByteArray(16); var vn = 0
    var coords = FloatArray(64); var cn = 0
    val n = s.length
    var i = 0
    while (i < n) {
        while (i < n && s[i] == ' ') i++
        if (i >= n) break
        var j = i
        while (j < n && s[j] != ' ') j++
        val c = s[i]
        val v = if (j - i == 1) when (c) { 'M' -> 0; 'L' -> 1; 'Z' -> 2; 'C' -> 3; else -> -1 } else -1
        if (v >= 0) {
            if (vn == verbs.size) verbs = verbs.copyOf(vn * 2)
            verbs[vn++] = v.toByte()
        } else {
            s.substring(i, j).toFloatOrNull()?.let {
                if (cn == coords.size) coords = coords.copyOf(cn * 2)
                coords[cn++] = it
            }
        }
        i = j
    }
    val res = ParsedPath(verbs.copyOf(vn), coords.copyOf(cn))
    parsedCache.put(s, res)
    return res
}

private val unitNonZero = LruCache<String, CPath>(1024)
private val unitEvenOdd = LruCache<String, CPath>(1024)

/** Контур слоя PATH в единичном квадрате: строится один раз, при рисовании только масштабируется (годится для заливки без градиента). */
fun Node.unitPath(): CPath {
    val cache = if (evenOdd) unitEvenOdd else unitNonZero
    cache.get(path)?.let { return it }
    val pp = parsePath(path)
    val p = CPath()
    var ci = 0
    for (v in pp.verbs) {
        when (v.toInt()) {
            0 -> { p.moveTo(pp.coords[ci], pp.coords[ci + 1]); ci += 2 }
            1 -> { p.lineTo(pp.coords[ci], pp.coords[ci + 1]); ci += 2 }
            3 -> { p.cubicTo(pp.coords[ci], pp.coords[ci + 1], pp.coords[ci + 2], pp.coords[ci + 3], pp.coords[ci + 4], pp.coords[ci + 5]); ci += 6 }
            else -> p.close()
        }
    }
    p.fillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero
    cache.put(path, p)
    return p
}

/** Контур слоя PATH в координатах документа (без поворота). */
fun Node.composePath(): CPath {
    val pp = parsePath(path)
    val p = CPath()
    var ci = 0
    for (v in pp.verbs) {
        when (v.toInt()) {
            0 -> { p.moveTo(x + pp.coords[ci] * w, y + pp.coords[ci + 1] * h); ci += 2 }
            1 -> { p.lineTo(x + pp.coords[ci] * w, y + pp.coords[ci + 1] * h); ci += 2 }
            3 -> {
                p.cubicTo(
                    x + pp.coords[ci] * w, y + pp.coords[ci + 1] * h, x + pp.coords[ci + 2] * w, y + pp.coords[ci + 3] * h,
                    x + pp.coords[ci + 4] * w, y + pp.coords[ci + 5] * h,
                ); ci += 6
            }
            else -> p.close()
        }
    }
    p.fillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero
    return p
}

/** Данные для SVG <path d="...">, в координатах документа (без поворота). */
fun svgPathData(n: Node): String {
    val pp = parsePath(n.path)
    val sb = StringBuilder()
    var ci = 0
    fun num(v: Float) = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }
    for (v in pp.verbs) {
        when (v.toInt()) {
            0, 1 -> {
                sb.append(if (v.toInt() == 0) "M" else "L")
                    .append(num(n.x + pp.coords[ci] * n.w)).append(' ').append(num(n.y + pp.coords[ci + 1] * n.h)).append(' ')
                ci += 2
            }
            3 -> {
                sb.append("C")
                for (k in 0 until 3) sb.append(num(n.x + pp.coords[ci + k * 2] * n.w)).append(' ').append(num(n.y + pp.coords[ci + k * 2 + 1] * n.h)).append(' ')
                ci += 6
            }
            else -> sb.append("Z ")
        }
    }
    return sb.toString().trim()
}
