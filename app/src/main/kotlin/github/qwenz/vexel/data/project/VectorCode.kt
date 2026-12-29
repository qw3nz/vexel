package github.qwenz.vexel.data

import github.qwenz.vexel.render.svgPathData
import github.qwenz.vexel.render.thickenedPathData
import github.qwenz.vexel.shapes.ShapeLibrary
import org.w3c.dom.Element
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.min

/** Код из векторной графики: SVG, Android Vector XML и ImageVector для Compose - из слоёв или из текста SVG. */
object VectorCode {
    /** Один контур. Цвета ARGB (0 - нет); [rotation] в градусах вокруг (px, py). */
    class Part(
        val d: String, val fill: Int, val stroke: Int, val strokeWidth: Float,
        val cap: Int = 0, val join: Int = 0, val evenOdd: Boolean = false,
        val dash: Float = 0f, val gap: Float = 0f,
        val rotation: Float = 0f, val px: Float = 0f, val py: Float = 0f,
    )

    /** Картинка: размер, начало координат viewBox и контуры. [skipped] - сколько слоёв или элементов не вошло. */
    class Art(val width: Float, val height: Float, val minX: Float, val minY: Float, val parts: List<Part>, val skipped: Int)

    private fun f(v: Float) = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }

    private fun ellipsePath(cx: Float, cy: Float, rx: Float, ry: Float) =
        "M${f(cx - rx)} ${f(cy)}A${f(rx)} ${f(ry)} 0 1 0 ${f(cx + rx)} ${f(cy)}A${f(rx)} ${f(ry)} 0 1 0 ${f(cx - rx)} ${f(cy)}Z"

    private fun rectPath(x: Float, y: Float, w: Float, h: Float, rx: Float, ry: Float): String {
        if (rx <= 0f || ry <= 0f) return "M${f(x)} ${f(y)}H${f(x + w)}V${f(y + h)}H${f(x)}Z"
        val a = min(rx, w / 2f); val b = min(ry, h / 2f)
        fun arc(tx: Float, ty: Float) = "A${f(a)} ${f(b)} 0 0 1 ${f(tx)} ${f(ty)}"
        return "M${f(x + a)} ${f(y)}H${f(x + w - a)}${arc(x + w, y + b)}V${f(y + h - b)}${arc(x + w - a, y + h)}H${f(x + a)}${arc(x, y + h - b)}V${f(y + b)}${arc(x + a, y)}Z"
    }

    // ---------------------------------------------------------------- из слоёв

    fun fromNodes(nodes: List<Node>): Art? {
        val visible = nodes.filter { it.visible && !it.isMask }
        val vector = visible.filter { it.kind != NodeKind.TEXT && it.kind != NodeKind.IMAGE }
        val box = boundsOf(vector) ?: return null
        val parts = vector.mapNotNull { src ->
            val n = src.copy(x = src.x - box.l, y = src.y - box.t)
            fun alpha(c: Int) = if (c == 0) 0 else (((c ushr 24) * n.opacity).toInt().coerceIn(0, 255) shl 24) or (c and 0xFFFFFF)
            val baked = if (n.thicken != 0f) thickenedPathData(n) else null
            val d = baked ?: when (n.kind) {
                NodeKind.RECT -> if (n.hasCorners) n.roundRectSvg(::f) else rectPath(n.x, n.y, n.w, n.h, n.corner, n.corner)
                NodeKind.ELLIPSE -> ellipsePath(n.cx, n.cy, n.w / 2f, n.h / 2f)
                NodeKind.SHAPE -> ShapeLibrary.get(n.shapeId)?.cubics?.takeIf { it.isNotEmpty() }?.let { cubics ->
                    val sb = StringBuilder("M${f(n.x + cubics[0].anchor0X * n.w)} ${f(n.y + cubics[0].anchor0Y * n.h)}")
                    for (c in cubics) sb.append("C").append(
                        listOf(c.control0X to c.control0Y, c.control1X to c.control1Y, c.anchor1X to c.anchor1Y)
                            .joinToString(" ") { "${f(n.x + it.first * n.w)} ${f(n.y + it.second * n.h)}" },
                    )
                    sb.append("Z").toString()
                }
                NodeKind.PATH -> n.path.takeIf { it.isNotEmpty() }?.let { svgPathData(n) }
                else -> null
            } ?: return@mapNotNull null
            Part(
                d, alpha(n.fill), if (n.strokeWidth > 0f && baked == null) alpha(n.stroke) else 0, n.strokeWidth,
                n.cap, n.join, n.evenOdd && baked == null, n.dash, n.dashGap,
                if (baked != null) 0f else n.rotation, n.cx, n.cy,
            )
        }
        if (parts.isEmpty()) return null
        return Art(box.w, box.h, 0f, 0f, parts, visible.size - parts.size)
    }

    // ---------------------------------------------------------------- из SVG (кривые остаются кривыми)

    /** Читает контуры и простые фигуры из SVG. Преобразования, градиенты и текст не переносятся (считаются в [Art.skipped]). */
    fun fromSvg(text: String): Art? {
        if (text.length > 2_000_000 || text.contains("<!ENTITY", ignoreCase = true)) return null
        val root = runCatching {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(text.trim().byteInputStream()).documentElement
        }.getOrNull() ?: return null
        if (root.tagName.substringAfter(':') != "svg") return null
        fun num(s: String) = s.trim().removeSuffix("px").toFloatOrNull()
        val vb = root.getAttribute("viewBox").split(Regex("[,\\s]+")).mapNotNull { it.toFloatOrNull() }
        val box = if (vb.size == 4 && vb[2] > 0f && vb[3] > 0f) vb
        else listOf(0f, 0f, num(root.getAttribute("width")) ?: 24f, num(root.getAttribute("height")) ?: 24f)
        val parts = ArrayList<Part>()
        var skipped = 0

        fun color(v: String, old: Int): Int = when {
            v.isEmpty() -> old
            v == "none" || v == "transparent" -> 0
            v == "currentColor" -> 0xFF000000.toInt()
            v.startsWith("#") -> {
                val h = v.substring(1)
                val full = if (h.length == 3) h.map { "$it$it" }.joinToString("") else h
                full.toLongOrNull(16)?.takeIf { full.length == 6 }?.let { (0xFF000000 or it).toInt() } ?: old
            }
            v == "white" -> -1
            else -> 0xFF000000.toInt()
        }

        class St(val fill: Int, val stroke: Int, val sw: Float, val cap: Int, val join: Int, val eo: Boolean)

        fun walk(el: Element, parent: St) {
            if (parts.size >= 500) return
            val style = el.getAttribute("style").split(';').mapNotNull { d ->
                val i = d.indexOf(':'); if (i < 0) null else d.substring(0, i).trim() to d.substring(i + 1).trim()
            }.toMap()
            fun a(k: String) = style[k] ?: el.getAttribute(k).trim()
            val st = St(
                color(a("fill"), parent.fill), color(a("stroke"), parent.stroke), num(a("stroke-width")) ?: parent.sw,
                when (a("stroke-linecap")) { "round" -> 1; "square" -> 2; "butt" -> 0; else -> parent.cap },
                when (a("stroke-linejoin")) { "round" -> 1; "bevel" -> 2; "miter" -> 0; else -> parent.join },
                if (a("fill-rule").isEmpty()) parent.eo else a("fill-rule") == "evenodd",
            )
            if (el.getAttribute("transform").isNotEmpty()) skipped++
            fun v(k: String) = num(el.getAttribute(k)) ?: 0f
            fun add(d: String, fill: Int = st.fill) {
                if (d.isNotBlank()) parts += Part(d, fill, st.stroke, st.sw, st.cap, st.join, st.eo)
            }
            when (el.tagName.substringAfter(':')) {
                "svg", "g", "a" -> {
                    var c = el.firstChild
                    while (c != null) { if (c is Element) walk(c, st); c = c.nextSibling }
                }
                "path" -> add(el.getAttribute("d").trim().replace(Regex("\\s+"), " "))
                "rect" -> {
                    val rx = num(el.getAttribute("rx")); val ry = num(el.getAttribute("ry"))
                    add(rectPath(v("x"), v("y"), v("width"), v("height"), rx ?: ry ?: 0f, ry ?: rx ?: 0f))
                }
                "circle" -> add(ellipsePath(v("cx"), v("cy"), v("r"), v("r")))
                "ellipse" -> add(ellipsePath(v("cx"), v("cy"), v("rx"), v("ry")))
                "line" -> add("M${f(v("x1"))} ${f(v("y1"))}L${f(v("x2"))} ${f(v("y2"))}", fill = 0)
                "polyline", "polygon" -> {
                    val p = el.getAttribute("points").split(Regex("[,\\s]+")).mapNotNull { it.toFloatOrNull() }.chunked(2).filter { it.size == 2 }
                    if (p.size > 1) add("M" + p.joinToString("L") { "${f(it[0])} ${f(it[1])}" } + if (el.tagName.endsWith("polygon")) "Z" else "")
                }
                "title", "desc", "metadata", "defs" -> {}
                else -> skipped++
            }
        }
        walk(root, St(0xFF000000.toInt(), 0, 1f, 0, 0, false))
        if (parts.isEmpty()) return null
        return Art(box[2], box[3], box[0], box[1], parts, skipped)
    }

    // ---------------------------------------------------------------- форматы

    private fun rgb(c: Int) = String.format(Locale.US, "#%06X", c and 0xFFFFFF)
    private fun argb(c: Int) = String.format(Locale.US, "#%08X", c)
    private fun a(c: Int) = (c ushr 24) / 255f
    private val caps = listOf("butt", "round", "square")
    private val joins = listOf("miter", "round", "bevel")

    fun svg(art: Art): String = buildString {
        append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"${f(art.width)}\" height=\"${f(art.height)}\" ")
        append("viewBox=\"${f(art.minX)} ${f(art.minY)} ${f(art.width)} ${f(art.height)}\">\n")
        for (p in art.parts) {
            append("  <path d=\"${p.d}\"")
            if (p.fill == 0) append(" fill=\"none\"") else {
                append(" fill=\"${rgb(p.fill)}\""); if (a(p.fill) < 0.999f) append(" fill-opacity=\"${f(a(p.fill))}\"")
            }
            if (p.evenOdd) append(" fill-rule=\"evenodd\"")
            if (p.stroke != 0) {
                append(" stroke=\"${rgb(p.stroke)}\" stroke-width=\"${f(p.strokeWidth)}\"")
                if (a(p.stroke) < 0.999f) append(" stroke-opacity=\"${f(a(p.stroke))}\"")
                if (p.cap != 0) append(" stroke-linecap=\"${caps[p.cap]}\"")
                if (p.join != 0) append(" stroke-linejoin=\"${joins[p.join]}\"")
                if (p.dash > 0f) append(" stroke-dasharray=\"${f(p.dash)} ${f(p.gap)}\"")
            }
            if (p.rotation != 0f) append(" transform=\"rotate(${f(p.rotation)} ${f(p.px)} ${f(p.py)})\"")
            append("/>\n")
        }
        append("</svg>\n")
    }

    fun androidXml(art: Art): String = buildString {
        append("<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n")
        append("    android:width=\"${f(art.width.coerceAtMost(512f))}dp\"\n    android:height=\"${f(art.height.coerceAtMost(512f))}dp\"\n")
        append("    android:viewportWidth=\"${f(art.width)}\"\n    android:viewportHeight=\"${f(art.height)}\">\n")
        val moved = art.minX != 0f || art.minY != 0f
        if (moved) append("  <group android:translateX=\"${f(-art.minX)}\" android:translateY=\"${f(-art.minY)}\">\n")
        for (p in art.parts) {
            if (p.rotation != 0f) append("  <group android:rotation=\"${f(p.rotation)}\" android:pivotX=\"${f(p.px)}\" android:pivotY=\"${f(p.py)}\">\n")
            append("  <path\n      android:pathData=\"${p.d}\"")
            if (p.fill != 0) append("\n      android:fillColor=\"${argb(p.fill)}\"")
            if (p.evenOdd) append("\n      android:fillType=\"evenOdd\"")
            if (p.stroke != 0) {
                append("\n      android:strokeColor=\"${argb(p.stroke)}\"\n      android:strokeWidth=\"${f(p.strokeWidth)}\"")
                if (p.cap != 0) append("\n      android:strokeLineCap=\"${caps[p.cap]}\"")
                if (p.join != 0) append("\n      android:strokeLineJoin=\"${joins[p.join]}\"")
            }
            append(" />\n")
            if (p.rotation != 0f) append("  </group>\n")
        }
        if (moved) append("  </group>\n")
        append("</vector>\n")
    }

    fun compose(art: Art, name: String): String {
        val id = name.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }
            .joinToString("") { it.replaceFirstChar { c -> c.uppercase() } }
            .let { if (it.isEmpty() || it[0].isDigit()) "Icon$it" else it }
        fun color(c: Int) = "SolidColor(Color(0x${String.format(Locale.US, "%08X", c)}))"
        val dashed = art.parts.any { it.dash > 0f }
        return buildString {
            append("import androidx.compose.ui.graphics.Color\n")
            if (art.parts.any { it.evenOdd }) append("import androidx.compose.ui.graphics.PathFillType\n")
            append("import androidx.compose.ui.graphics.SolidColor\n")
            if (art.parts.any { it.stroke != 0 && it.cap != 0 }) append("import androidx.compose.ui.graphics.StrokeCap\n")
            if (art.parts.any { it.stroke != 0 && it.join != 0 }) append("import androidx.compose.ui.graphics.StrokeJoin\n")
            append("import androidx.compose.ui.graphics.vector.ImageVector\n")
            append("import androidx.compose.ui.graphics.vector.addPathNodes\n")
            if (art.parts.any { it.rotation != 0f } || art.minX != 0f || art.minY != 0f) append("import androidx.compose.ui.graphics.vector.group\n")
            append("import androidx.compose.ui.unit.dp\n\n")
            if (dashed) append("// ImageVector не умеет пунктир: обводка здесь сплошная\n")
            append("val $id: ImageVector = ImageVector.Builder(\n    name = \"$id\",\n")
            append("    defaultWidth = ${f(art.width.coerceAtMost(512f))}.dp,\n    defaultHeight = ${f(art.height.coerceAtMost(512f))}.dp,\n")
            append("    viewportWidth = ${f(art.width)}f,\n    viewportHeight = ${f(art.height)}f,\n).apply {\n")
            val moved = art.minX != 0f || art.minY != 0f
            if (moved) append("    group(translationX = ${f(-art.minX)}f, translationY = ${f(-art.minY)}f) {\n")
            for (p in art.parts) {
                if (p.rotation != 0f) append("    group(rotate = ${f(p.rotation)}f, pivotX = ${f(p.px)}f, pivotY = ${f(p.py)}f) {\n")
                append("    addPath(\n        pathData = addPathNodes(\"${p.d}\"),\n")
                if (p.fill != 0) append("        fill = ${color(p.fill)},\n")
                if (p.evenOdd) append("        pathFillType = PathFillType.EvenOdd,\n")
                if (p.stroke != 0) {
                    append("        stroke = ${color(p.stroke)},\n        strokeLineWidth = ${f(p.strokeWidth)}f,\n")
                    if (p.cap != 0) append("        strokeLineCap = StrokeCap.${if (p.cap == 1) "Round" else "Square"},\n")
                    if (p.join != 0) append("        strokeLineJoin = StrokeJoin.${if (p.join == 1) "Round" else "Bevel"},\n")
                }
                append("    )\n")
                if (p.rotation != 0f) append("    }\n")
            }
            if (moved) append("    }\n")
            append("}.build()\n")
        }
    }
}
