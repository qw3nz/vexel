package github.qwenz.vexel.render

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.wantsBackdrop
import github.qwenz.vexel.data.LiquidField
import github.qwenz.vexel.data.backdropBlur
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.shapes.ShapeLibrary
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** PNG проекта в масштабе [factor] (1 = 1 ед. документа на пиксель). */
fun renderPng(p: Project, factor: Float = 2f): ByteArray {
    val w = (p.width * factor).toInt().coerceIn(1, 8192)
    val h = (p.height * factor).toInt().coerceIn(1, 8192)
    val bitmap = renderUpTo(p, p.nodes.size, w, h).asAndroidBitmap()
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    // большой экран в 4x - сотни мегабайт: освобождаем сразу, иначе следующий экран пакета упрётся в память
    runCatching { bitmap.recycle() }
    return out.toByteArray()
}

/** Кадр анимации: слои [nodes] на листе проекта [p] в пикселях размера [w]x[h]. */
fun renderFrameArgb(p: Project, nodes: List<Node>, w: Int, h: Int): IntArray {
    val bmp = renderUpTo(p.copy(nodes = nodes, pages = emptyList()), nodes.size, w, h).asAndroidBitmap()
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    // кадров в видео сотни: без recycle память нативных битмапов копится и приложение убивает после экспорта
    runCatching { bmp.recycle() }
    return px
}

/** Небольшая картинка проекта для карточек и окна экспорта: то же, что уйдёт в PNG, включая размытие. */
fun renderPreview(p: Project, maxSide: Int): ImageBitmap {
    val k = maxSide / max(p.width, p.height)
    return renderUpTo(p, p.nodes.size, (p.width * k).toInt().coerceAtLeast(1), (p.height * k).toInt().coerceAtLeast(1))
}

/**
 * Рисует фон и первые [count] слоёв проекта в битмап [w]x[h]. Размытие фона считается на процессоре
 * (гауссиана по уже нарисованному ниже), поэтому в PNG оно есть на любой версии Android.
 */
private fun renderUpTo(p: Project, count: Int, w: Int, h: Int): ImageBitmap {
    val bitmap = ImageBitmap(w, h)
    val canvas = Canvas(bitmap)
    val sx = w / p.width
    val sy = h / p.height
    val hasBlur = p.nodes.take(count).any { it.visible && it.wantsBackdrop() }
    // Слои рисуются в один проход снизу вверх, поэтому к моменту стеклянного слоя в битмапе уже лежит ровно то, что ниже него.
    // Берём из него только область под слоем (раньше весь проект перерисовывался заново на каждый стеклянный слой).
    val backdrop = if (!hasBlur) null else object : Backdrop {
        override val liquidShader: Boolean get() = LiquidGlass.shaderOn()
        override fun drawBlurred(scope: DrawScope, index: Int, node: Node, outline: Path) {
            val refract = node.liquid > 0.01f && LiquidGlass.shaderOn()
            val sigma = node.backdropBlur(clear = refract) * (sx + sy) / 2f
            val rad = Math.toRadians(node.rotation.toDouble())
            val ca = Math.abs(Math.cos(rad)).toFloat(); val sa = Math.abs(Math.sin(rad)).toFloat()
            val bw = node.w * ca + node.h * sa
            val bh = node.w * sa + node.h * ca
            val marginDoc = (if (refract) LiquidField(node).amount else 0f) + 4f
            val mx = marginDoc * sx + sigma * 3f
            val my = marginDoc * sy + sigma * 3f
            val x0 = ((node.cx - bw / 2f) * sx - mx).toInt().coerceIn(0, w - 1)
            val y0 = ((node.cy - bh / 2f) * sy - my).toInt().coerceIn(0, h - 1)
            val x1 = (((node.cx + bw / 2f) * sx) + mx).toInt().coerceIn(x0 + 1, w)
            val y1 = (((node.cy + bh / 2f) * sy) + my).toInt().coerceIn(y0 + 1, h)
            val cw = x1 - x0; val ch = y1 - y0
            val below = Bitmap.createBitmap(bitmap.asAndroidBitmap(), x0, y0, cw, ch).asImageBitmap()
            val frosted = blurImage(below, sigma)
            val blurred = if (refract) refractImage(frosted, node, sx, sy, x0, y0) else frosted
            with(scope) {
                clipPath(outline) {
                    rotate(-node.rotation, Offset(node.cx, node.cy)) {
                        translate(x0 / sx, y0 / sy) { scale(1f / sx, 1f / sy, pivot = Offset.Zero) { drawImage(blurred) } }
                    }
                }
            }
            for (img in listOf(below, frosted, blurred).distinctBy { System.identityHashCode(it.asAndroidBitmap()) }) runCatching { img.asAndroidBitmap().recycle() }
        }
    }
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(w.toFloat(), h.toFloat())) {
        drawRect(Color(p.background))
        scale(sx, sy, pivot = Offset.Zero) { drawNodes(p.nodes.subList(0, count), backdrop = backdrop) }
    }
    return bitmap
}

/** Преломление 'жидкого стекла' слоя [node] по готовому фону [src] (те же формулы, что в шейдере, см. [LiquidField]). */
private fun refractImage(src: ImageBitmap, node: Node, sx: Float, sy: Float, offX: Int = 0, offY: Int = 0): ImageBitmap {
    val bmp = src.asAndroidBitmap()
    val w = bmp.width
    val h = bmp.height
    val inPx = IntArray(w * h)
    bmp.getPixels(inPx, 0, w, 0, 0, w, h)
    val out = inPx.copyOf()
    val field = LiquidField(node)
    val pad = 4f
    val rad = Math.hypot(node.w.toDouble(), node.h.toDouble()).toFloat() / 2f + pad
    val x0 = ((node.cx - rad) * sx - offX).toInt().coerceIn(0, w - 1)
    val x1 = ((node.cx + rad) * sx - offX).toInt().coerceIn(0, w - 1)
    val y0 = ((node.cy - rad) * sy - offY).toInt().coerceIn(0, h - 1)
    val y1 = ((node.cy + rad) * sy - offY).toInt().coerceIn(0, h - 1)
    if (NativeExport.active && runCatching {
            NativeExport.refract(inPx, out, w, h, x0, x1, y0, y1, offX, offY, sx, sy, field.params())
        }.getOrDefault(false)) {
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    ExportTuning.parallelRange(y1 - y0 + 1) { ra, rb ->
        val f = FloatArray(3)
        fun sample(fx: Float, fy: Float, shift: Int): Float {
            val xf = (fx - 0.5f).coerceIn(0f, (w - 1).toFloat()); val yf = (fy - 0.5f).coerceIn(0f, (h - 1).toFloat())
            val xi = xf.toInt(); val yi = yf.toInt()
            val xn = min(xi + 1, w - 1); val yn = min(yi + 1, h - 1)
            val tx = xf - xi; val ty = yf - yi
            fun ch(x: Int, y: Int) = ((inPx[y * w + x] ushr shift) and 255).toFloat()
            val a = ch(xi, yi) * (1f - tx) + ch(xn, yi) * tx
            val b = ch(xi, yn) * (1f - tx) + ch(xn, yn) * tx
            return a * (1f - ty) + b * ty
        }
        val k = node.liquid.coerceIn(0f, 1f)
        for (y in (y0 + ra) until (y0 + rb)) for (x in x0..x1) {
            val px = (x + offX + 0.5f) / sx
            val py = (y + offY + 0.5f) / sy
            val d = field.at(px, py, f)
            if (d > 1f) continue
            val fx = x + 0.5f; val fy = y + 0.5f
            var r = sample(fx + f[0] * sx, fy + f[1] * sy, 16)
            var g = sample(fx + f[0] * sx, fy + f[1] * sy, 8)
            var b = sample(fx + f[0] * sx, fy + f[1] * sy, 0)
            // насыщенность фона как в шейдере (vibrancy), затем свет по кромке
            val sat = 1.2f
            val inv = 1f - sat
            val r2 = (0.213f * inv + sat) * r + 0.715f * inv * g + 0.072f * inv * b
            val g2 = 0.213f * inv * r + (0.715f * inv + sat) * g + 0.072f * inv * b
            val b2 = 0.213f * inv * r + 0.715f * inv * g + (0.072f * inv + sat) * b
            val light = f[2] * 255f
            r = r2 + light; g = g2 + light; b = b2 + light
            out[y * w + x] = (0xFF shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private fun blurImage(img: ImageBitmap, sigma: Float): ImageBitmap {
    if (sigma < 0.5f) return img
    val src0 = img.asAndroidBitmap()
    if (ExportTuning.halfBlur && sigma >= 6f && src0.width >= 64 && src0.height >= 64) {
        val hw = src0.width / 2; val hh = src0.height / 2
        val small = Bitmap.createScaledBitmap(src0, hw, hh, true)
        val px2 = IntArray(hw * hh)
        small.getPixels(px2, 0, hw, 0, 0, hw, hh)
        val blurred = Bitmap.createBitmap(hw, hh, Bitmap.Config.ARGB_8888)
        blurred.setPixels(gaussianBlurArgb(px2, hw, hh, sigma / 2f), 0, hw, 0, 0, hw, hh)
        val big = Bitmap.createScaledBitmap(blurred, src0.width, src0.height, true)
        if (small !== src0) small.recycle()
        blurred.recycle()
        return big.asImageBitmap()
    }
    val src = src0
    val w = src.width
    val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(gaussianBlurArgb(px, w, h, sigma), 0, w, 0, 0, w, h)
    return out.asImageBitmap()
}

private fun f(v: Float): String = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }

private fun hex(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

private fun alpha(argb: Int, opacity: Float): Float = ((argb ushr 24) and 0xFF) / 255f * opacity

private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

private fun paintAttrs(n: Node): String {
    val sb = StringBuilder()
    if (n.hasGradient) sb.append(" fill=\"url(#g_").append(n.id).append(")\"")
    else if ((n.fill ushr 24) == 0) sb.append(" fill=\"none\"")
    else {
        sb.append(" fill=\"").append(hex(n.fill)).append('"')
        val a = alpha(n.fill, n.opacity)
        if (a < 0.999f) sb.append(" fill-opacity=\"").append(f(a)).append('"')
    }
    if ((n.stroke ushr 24) != 0 && n.strokeWidth > 0f) {
        sb.append(" stroke=\"").append(hex(n.stroke)).append("\" stroke-width=\"").append(f(n.strokeWidth)).append('"')
        val a = alpha(n.stroke, n.opacity)
        if (a < 0.999f) sb.append(" stroke-opacity=\"").append(f(a)).append('"')
        if (n.cap != 0) sb.append(" stroke-linecap=\"").append(if (n.cap == 1) "round" else "square").append('"')
        if (n.join != 0) sb.append(" stroke-linejoin=\"").append(if (n.join == 1) "round" else "bevel").append('"')
        if (n.dash > 0f) sb.append(" stroke-dasharray=\"").append(f(n.dash)).append(' ').append(f(n.dashGap)).append('"')
    } else if (n.thicken > 0f && (n.fill ushr 24) != 0 && !n.hasGradient) {
        sb.append(" stroke=\"").append(hex(n.fill)).append("\" stroke-width=\"").append(f(n.thicken * 2f)).append("\" stroke-linejoin=\"round\"")
    }
    if (n.blend != 0) sb.append(" style=\"mix-blend-mode:").append(listOf("multiply", "screen", "overlay", "darken", "lighten", "difference")[(n.blend - 1).coerceIn(0, 5)]).append('"')
    if (n.hasShadow || n.softBlur > 0.5f) sb.append(" filter=\"url(#s_").append(n.id).append(")\"")
    return sb.toString()
}

/** Градиенты и тени слоёв: <defs> для SVG. */
private fun svgDefs(nodes: List<Node>): String {
    val sb = StringBuilder()
    for (n in nodes) {
        if (!n.visible) continue
        if (n.hasGradient) {
            val a1 = f(alpha(n.fill, n.opacity)); val a2 = f(alpha(n.fill2, n.opacity))
            val stops = "<stop offset=\"0\" stop-color=\"${hex(n.fill)}\" stop-opacity=\"$a1\"/>" +
                "<stop offset=\"1\" stop-color=\"${hex(n.fill2)}\" stop-opacity=\"$a2\"/>"
            if (n.gradKind == 2) {
                sb.append("    <radialGradient id=\"g_${n.id}\" gradientUnits=\"userSpaceOnUse\" cx=\"${f(n.cx)}\" cy=\"${f(n.cy)}\" r=\"${f(maxOf(n.w, n.h) / 2f)}\">")
            } else {
                val rad = Math.toRadians(n.gradAngle.toDouble())
                val dx = Math.cos(rad).toFloat(); val dy = Math.sin(rad).toFloat()
                val half = (Math.abs(dx) * n.w + Math.abs(dy) * n.h) / 2f
                sb.append("    <linearGradient id=\"g_${n.id}\" gradientUnits=\"userSpaceOnUse\" x1=\"${f(n.cx - dx * half)}\" y1=\"${f(n.cy - dy * half)}\" x2=\"${f(n.cx + dx * half)}\" y2=\"${f(n.cy + dy * half)}\">")
            }
            sb.append(stops).append(if (n.gradKind == 2) "</radialGradient>\n" else "</linearGradient>\n")
        }
        if (n.softBlur > 0.5f) {
            sb.append("    <filter id=\"s_${n.id}\" x=\"-100%\" y=\"-100%\" width=\"300%\" height=\"300%\">")
                .append("<feGaussianBlur stdDeviation=\"${f(n.softBlur * 0.58f)}\"/>")
            if (n.hasShadow) sb.append("<feDropShadow dx=\"${f(n.shadowDx)}\" dy=\"${f(n.shadowDy)}\" stdDeviation=\"${f(n.shadowBlur / 2f)}\" flood-color=\"${hex(n.shadowColor)}\" flood-opacity=\"${f(alpha(n.shadowColor, n.opacity))}\"/>")
            sb.append("</filter>\n")
        } else if (n.hasShadow) {
            sb.append("    <filter id=\"s_${n.id}\" x=\"-60%\" y=\"-60%\" width=\"220%\" height=\"220%\">")
                .append("<feDropShadow dx=\"${f(n.shadowDx)}\" dy=\"${f(n.shadowDy)}\" stdDeviation=\"${f(n.shadowBlur / 2f)}\" ")
                .append("flood-color=\"${hex(n.shadowColor)}\" flood-opacity=\"${f(alpha(n.shadowColor, n.opacity))}\"/></filter>\n")
        }
    }
    return sb.toString()
}

/** Контур слоя для <clipPath>. */
private fun svgShapeEl(m: Node): String {
    val sb = StringBuilder()
    when (m.kind) {
        NodeKind.RECT -> if (m.hasCorners) sb.append("<path d=\"${m.roundRectSvg(::f)}\"${transform(m)}/>")
            else sb.append("<rect x=\"${f(m.x)}\" y=\"${f(m.y)}\" width=\"${f(m.w)}\" height=\"${f(m.h)}\" rx=\"${f(min(m.corner, min(m.w, m.h) / 2f))}\"${transform(m)}/>")
        NodeKind.ELLIPSE -> sb.append("<ellipse cx=\"${f(m.cx)}\" cy=\"${f(m.cy)}\" rx=\"${f(m.w / 2)}\" ry=\"${f(m.h / 2)}\"${transform(m)}/>")
        NodeKind.SHAPE -> {
            val cubics = ShapeLibrary.get(m.shapeId)?.cubics.orEmpty()
            val d = StringBuilder()
            if (cubics.isNotEmpty()) {
                d.append("M").append(f(m.x + cubics[0].anchor0X * m.w)).append(' ').append(f(m.y + cubics[0].anchor0Y * m.h))
                for (c in cubics) {
                    d.append(" C ")
                        .append(f(m.x + c.control0X * m.w)).append(' ').append(f(m.y + c.control0Y * m.h)).append(", ")
                        .append(f(m.x + c.control1X * m.w)).append(' ').append(f(m.y + c.control1Y * m.h)).append(", ")
                        .append(f(m.x + c.anchor1X * m.w)).append(' ').append(f(m.y + c.anchor1Y * m.h))
                }
                d.append(" Z")
            }
            sb.append("<path d=\"$d\"${transform(m)}/>")
        }
        else -> sb.append("<path d=\"${svgPathData(m)}\"${if (m.evenOdd) " clip-rule=\"evenodd\"" else ""}${transform(m)}/>")
    }
    return sb.toString()
}

private fun Node.isGlassVector() = visible && !isMask && wantsBackdrop() &&
    (kind == NodeKind.RECT || kind == NodeKind.ELLIPSE || kind == NodeKind.SHAPE || kind == NodeKind.PATH)

/** <clipPath> для каждой маски и для каждого стеклянного слоя (в него кладётся растровый кусок стекла). */
private fun svgMaskDefs(nodes: List<Node>): String {
    val sb = StringBuilder()
    for ((i, m) in nodes.withIndex()) {
        if (m.isMask && m.visible && i != 0) sb.append("    <clipPath id=\"m_${m.id}\">").append(svgShapeEl(m)).append("</clipPath>\n")
        if (m.isGlassVector()) sb.append("    <clipPath id=\"q_${m.id}\">").append(svgShapeEl(m)).append("</clipPath>\n")
    }
    return sb.toString()
}

/**
 * Стекло в SVG: размытие и преломление нельзя выразить векторами без тысяч элементов, поэтому участок под слоем
 * (фон + всё ниже + само стекло, ровно как в приложении) кладётся одной вставкой-картинкой, обрезанной по форме слоя.
 */
private fun svgGlassImage(p: Project, idx: Int, n: Node, k: Float, w: Int, h: Int, full: Bitmap?): String {
    if (full == null) return ""
    val rad = Math.toRadians(n.rotation.toDouble())
    val ca = Math.abs(Math.cos(rad)).toFloat(); val sa = Math.abs(Math.sin(rad)).toFloat()
    val bw = n.w * ca + n.h * sa
    val bh = n.w * sa + n.h * ca
    val x0 = ((n.cx - bw / 2f) * k).toInt().coerceIn(0, w - 1)
    val y0 = ((n.cy - bh / 2f) * k).toInt().coerceIn(0, h - 1)
    val x1 = (((n.cx + bw / 2f) * k).toInt() + 1).coerceIn(x0 + 1, w)
    val y1 = (((n.cy + bh / 2f) * k).toInt() + 1).coerceIn(y0 + 1, h)
    return runCatching {
        val crop = Bitmap.createBitmap(full, x0, y0, x1 - x0, y1 - y0)
        val out = ByteArrayOutputStream()
        crop.compress(Bitmap.CompressFormat.PNG, 100, out)
        crop.recycle()
        "<image clip-path=\"url(#q_${n.id})\" x=\"${f(x0 / k)}\" y=\"${f(y0 / k)}\" width=\"${f((x1 - x0) / k)}\" height=\"${f((y1 - y0) / k)}\" preserveAspectRatio=\"none\" href=\"data:image/png;base64," +
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) + "\"/>"
    }.getOrDefault("")
}

private fun transform(n: Node): String =
    if (n.rotation == 0f) "" else " transform=\"rotate(${f(n.rotation)} ${f(n.cx)} ${f(n.cy)})\""

/** Чистый SVG: прямоугольники, эллипсы, <path> для фигур MD3, <text> для текста. */
fun toSvg(p: Project): String {
    val sb = StringBuilder()
    sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"${f(p.width)}\" height=\"${f(p.height)}\" viewBox=\"0 0 ${f(p.width)} ${f(p.height)}\">\n")
    sb.append("  <title>${esc(p.name)}</title>\n")
    val usedFonts = p.nodes.filter { it.visible && it.kind == NodeKind.TEXT && it.font.isNotEmpty() }
        .map { it.font to it.weight }.distinct()
    val faces = StringBuilder()
    val written = HashSet<String>()
    for ((fnt, weight) in usedFonts) {
        val (bytes, mime, faceWeight) = Fonts.embedData(fnt, weight) ?: continue
        // встроенные семейства - по файлу на вес; импортированные - один файл на все веса
        val id = fnt + "/" + (faceWeight ?: 0)
        if (!written.add(id)) continue
        faces.append("    @font-face { font-family: '${esc(Fonts.displayName(fnt))}';")
        if (faceWeight != null) faces.append(" font-weight: $faceWeight;")
        faces.append(" src: url(data:$mime;base64,").append(Base64.encodeToString(bytes, Base64.NO_WRAP)).append("); }\n")
    }
    if (faces.isNotEmpty()) sb.append("  <defs><style>\n").append(faces).append("  </style></defs>\n")
    val defs = svgDefs(p.nodes) + svgMaskDefs(p.nodes)
    if (defs.isNotEmpty()) sb.append("  <defs>\n").append(defs).append("  </defs>\n")
    if ((p.background ushr 24) != 0)
        sb.append("  <rect width=\"${f(p.width)}\" height=\"${f(p.height)}\" fill=\"${hex(p.background)}\"/>\n")
    val glassK = (2f).coerceAtMost(4096f / max(p.width, p.height)).coerceAtLeast(0.5f)
    for ((idx, n) in p.nodes.withIndex()) {
        if (!n.visible || n.isMask) continue
        // слой под маской заворачивается в <g clip-path>
        val masked = p.nodes.getOrNull(idx + 1)?.takeIf { it.isMask && it.visible }
        sb.append("  ")
        if (masked != null) sb.append("<g clip-path=\"url(#m_${masked.id})\">")
        when (n.kind) {
            NodeKind.RECT -> if (n.hasCorners) {
                sb.append("<path d=\"${n.roundRectSvg(::f)}\"").append(paintAttrs(n)).append(transform(n)).append("/>")
            } else {
                val r = min(n.corner, min(n.w, n.h) / 2f)
                sb.append("<rect x=\"${f(n.x)}\" y=\"${f(n.y)}\" width=\"${f(n.w)}\" height=\"${f(n.h)}\" rx=\"${f(r)}\"")
                    .append(paintAttrs(n)).append(transform(n)).append("/>")
            }
            NodeKind.ELLIPSE -> {
                sb.append("<ellipse cx=\"${f(n.cx)}\" cy=\"${f(n.cy)}\" rx=\"${f(n.w / 2)}\" ry=\"${f(n.h / 2)}\"")
                    .append(paintAttrs(n)).append(transform(n)).append("/>")
            }
            NodeKind.SHAPE -> {
                val cubics = ShapeLibrary.get(n.shapeId)?.cubics.orEmpty()
                val d = StringBuilder()
                if (cubics.isNotEmpty()) {
                    d.append("M").append(f(n.x + cubics[0].anchor0X * n.w)).append(' ').append(f(n.y + cubics[0].anchor0Y * n.h))
                    for (c in cubics) {
                        d.append(" C ")
                            .append(f(n.x + c.control0X * n.w)).append(' ').append(f(n.y + c.control0Y * n.h)).append(", ")
                            .append(f(n.x + c.control1X * n.w)).append(' ').append(f(n.y + c.control1Y * n.h)).append(", ")
                            .append(f(n.x + c.anchor1X * n.w)).append(' ').append(f(n.y + c.anchor1Y * n.h))
                    }
                    d.append(" Z")
                }
                sb.append("<path d=\"$d\"").append(paintAttrs(n)).append(transform(n)).append("/>")
            }
            NodeKind.PATH -> {
                sb.append("<path d=\"${svgPathData(n)}\"").append(paintAttrs(n))
                    .append(if (n.evenOdd) " fill-rule=\"evenodd\"" else "").append(transform(n)).append("/>")
            }
            NodeKind.IMAGE -> {
                val bytes = Assets.bytes(n.asset)
                if (bytes != null) {
                    val cr = min(n.corner, min(n.w, n.h) / 2f)
                    val clipId = "ic" + n.id.filter { it.isLetterOrDigit() }
                    if (cr > 0.5f) sb.append("<clipPath id=\"$clipId\"><rect x=\"${f(n.x)}\" y=\"${f(n.y)}\" width=\"${f(n.w)}\" height=\"${f(n.h)}\" rx=\"${f(cr)}\" ry=\"${f(cr)}\"${transform(n)}/></clipPath>")
                    sb.append("<image x=\"${f(n.x)}\" y=\"${f(n.y)}\" width=\"${f(n.w)}\" height=\"${f(n.h)}\" preserveAspectRatio=\"none\"")
                        .append(if (cr > 0.5f) " clip-path=\"url(#$clipId)\"" else "")
                        .append(if (n.opacity < 0.999f) " opacity=\"${f(n.opacity)}\"" else "")
                        .append(transform(n)).append(" href=\"data:${Assets.mime(n.asset)};base64,")
                        .append(Base64.encodeToString(bytes, Base64.NO_WRAP)).append("\"/>")
                }
            }
            NodeKind.TEXT -> {
                val laid = github.qwenz.vexel.data.TextLayout.layout(n)
                val family = if (n.font.isNotEmpty()) "'${esc(Fonts.displayName(n.font))}', Roboto, sans-serif" else "Roboto, sans-serif"
                sb.append("<text font-family=\"$family\" font-size=\"${f(laid.size)}\" font-weight=\"${n.weight}\"")
                    .append(paintAttrs(n)).append(transform(n)).append(">")
                for (l in laid.lines) {
                    sb.append("<tspan x=\"${f(n.x + l.dx)}\" y=\"${f(n.y + l.cy)}\" dominant-baseline=\"central\">${esc(l.text)}</tspan>")
                }
                sb.append("</text>")
            }
        }
        if (n.isGlassVector()) {
            val k = glassK
            val full = runCatching { renderUpTo(p, idx + 1, (p.width * k).toInt().coerceIn(1, 8192), (p.height * k).toInt().coerceIn(1, 8192)).asAndroidBitmap() }.getOrNull()
            sb.append(svgGlassImage(p, idx, n, k, (p.width * k).toInt().coerceIn(1, 8192), (p.height * k).toInt().coerceIn(1, 8192), full))
            runCatching { full?.recycle() }
        }
        if (masked != null) sb.append("</g>")
        sb.append('\n')
    }
    sb.append("</svg>\n")
    return sb.toString()
}
