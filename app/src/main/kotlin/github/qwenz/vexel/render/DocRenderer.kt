package github.qwenz.vexel.render

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.setFrom
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.graphics.shapes.Cubic
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.TextLayout
import github.qwenz.vexel.data.wantsBackdrop
import github.qwenz.vexel.data.TextMetrics
import github.qwenz.vexel.data.rotate as rotateXY
import github.qwenz.vexel.shapes.ShapeLibrary
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

fun typefaceFor(weight: Int, font: String = ""): Typeface = Fonts.typeface(font, weight)

/** Подключает реальное измерение текста для авто-размера текстовых слоёв. */
fun installTextMetrics() {
    val measure = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
    TextMetrics.widthOf = { text, size, weight, font ->
        synchronized(measure) {
            measure.textSize = size; measure.typeface = typefaceFor(weight, font)
            measure.measureText(text)
        }
    }
}

/** Один Paint на отрисовку текста: рисование идёт в одном потоке, а создавать его на каждый слой в каждом кадре дорого. */
// Paint у каждого потока свой: кадры видео кодируются в фоне, пока редактор рисуется на главном потоке. С общим Paint потоки
// портили друг другу размер шрифта, и в отдельных кадрах текст прыгал по размеру.
private val textPaintTL = ThreadLocal.withInitial { Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG) }
private val textPaint: Paint get() = textPaintTL.get()!!

/** Контуры встроенных фигур в единичном квадрате: строятся один раз, дальше только масштабируются при рисовании. */
private val unitPaths = java.util.concurrent.ConcurrentHashMap<String, Path>()
private fun unitPath(id: String, cubics: List<Cubic>): Path =
    unitPaths.getOrPut(id) { cubics.appendTo(Path(), 0f, 0f, 1f, 1f) }

private fun withOpacity(argb: Int, opacity: Float): Color = Color(argb).let { it.copy(alpha = it.alpha * opacity) }

/** Градиент слоя в координатах документа: линейный под углом (по всей длине слоя вдоль угла) или радиальный от центра. */
fun gradientBrush(n: Node): Brush {
    val c1 = Color(n.fill); val c2 = Color(n.fill2)
    if (n.gradKind == 2) {
        return Brush.radialGradient(listOf(c1, c2), center = Offset(n.cx, n.cy), radius = max(max(n.w, n.h) / 2f, 1f))
    }
    val a = Math.toRadians(n.gradAngle.toDouble())
    val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
    val half = max((abs(dx) * n.w + abs(dy) * n.h) / 2f, 1f)
    return Brush.linearGradient(listOf(c1, c2), start = Offset(n.cx - dx * half, n.cy - dy * half), end = Offset(n.cx + dx * half, n.cy + dy * half))
}

private val shadowPaintTL = ThreadLocal.withInitial { Paint(Paint.ANTI_ALIAS_FLAG) }
private val shadowPaint: Paint get() = shadowPaintTL.get()!!

/**
 * Тень/свечение слоя. Рисуется только снаружи контура: через полупрозрачную заливку ('стекло') тень не просвечивает.
 * Размытие - BlurMaskFilter; на аппаратном канвасе ниже Android 9 оно не работает, поэтому там тень не рисуется
 * (в PNG и SVG она есть всегда).
 */
private fun DrawScope.drawShadow(n: Node, op: Float, shapeCubics: List<Cubic>?) {
    val hard = drawContext.canvas.nativeCanvas.isHardwareAccelerated
    if (hard && android.os.Build.VERSION.SDK_INT < 28) return
    val outline = nodeOutline(n, shapeCubics)
    // смещение задано в осях листа, а мы внутри поворота слоя
    val (dx, dy) = rotateXY(n.shadowDx, n.shadowDy, -n.rotation)
    val c = Color(n.shadowColor).let { it.copy(alpha = it.alpha * op) }
    clipPath(outline, ClipOp.Difference) {
        shadowPaint.color = android.graphics.Color.argb((c.alpha * 255f).toInt().coerceIn(0, 255), (c.red * 255f).toInt(), (c.green * 255f).toInt(), (c.blue * 255f).toInt())
        shadowPaint.maskFilter = BlurMaskFilter(max(n.shadowBlur, 0.5f), BlurMaskFilter.Blur.NORMAL)
        val canvas = drawContext.canvas.nativeCanvas
        canvas.save()
        canvas.translate(dx, dy)
        canvas.drawPath(outline.asAndroidPath(), shadowPaint)
        canvas.restore()
    }
}

private val softPaintTL = ThreadLocal.withInitial { Paint(Paint.ANTI_ALIAS_FLAG) }
private val softPaint: Paint get() = softPaintTL.get()!!

/** Размытие слоя делается BlurMaskFilter, как у тени: на аппаратном канвасе ниже Android 9 оно не работает. */
private fun softBlurSupported(scope: DrawScope): Boolean =
    !(scope.drawContext.canvas.nativeCanvas.isHardwareAccelerated && android.os.Build.VERSION.SDK_INT < 28)

/** Слой с размытием самой формы: размывается контур вместе с заливкой, обводкой и градиентом. */
private fun DrawScope.drawSoft(n: Node, op: Float, shapeCubics: List<Cubic>?) {
    val canvas = drawContext.canvas.nativeCanvas
    val sigma = max(n.softBlur, 0.5f)
    val hasFill = (n.fill ushr 24) != 0
    val hasStroke = (n.stroke ushr 24) != 0 && n.strokeWidth > 0f
    softPaint.reset()
    softPaint.isAntiAlias = true
    softPaint.maskFilter = BlurMaskFilter(sigma, BlurMaskFilter.Blur.NORMAL)
    if (n.kind == NodeKind.TEXT) {
        if (!hasFill) return
        val laid = TextLayout.layout(n)
        softPaint.textSize = laid.size
        softPaint.typeface = typefaceFor(n.weight, n.font)
        softPaint.color = n.fill
        softPaint.alpha = (((n.fill ushr 24) and 0xFF) * op).toInt().coerceIn(0, 255)
        val fm = softPaint.fontMetrics
        for (l in laid.lines) canvas.drawText(l.text, n.x + l.dx, n.y + l.cy - (fm.ascent + fm.descent) / 2f, softPaint)
        return
    }
    val path = nodeOutline(n, shapeCubics).asAndroidPath()
    if (n.hasGradient) {
        val c1 = n.fill; val c2 = n.fill2
        softPaint.shader = if (n.gradKind == 2) {
            android.graphics.RadialGradient(n.cx, n.cy, max(max(n.w, n.h) / 2f, 1f), c1, c2, android.graphics.Shader.TileMode.CLAMP)
        } else {
            val a = Math.toRadians(n.gradAngle.toDouble())
            val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
            val half = max((abs(dx) * n.w + abs(dy) * n.h) / 2f, 1f)
            android.graphics.LinearGradient(n.cx - dx * half, n.cy - dy * half, n.cx + dx * half, n.cy + dy * half, c1, c2, android.graphics.Shader.TileMode.CLAMP)
        }
        softPaint.alpha = (op * 255f).toInt().coerceIn(0, 255)
        canvas.drawPath(path, softPaint)
    } else if (hasFill) {
        softPaint.color = n.fill
        softPaint.alpha = (((n.fill ushr 24) and 0xFF) * op).toInt().coerceIn(0, 255)
        canvas.drawPath(path, softPaint)
    }
    if (hasStroke) {
        softPaint.shader = null
        softPaint.style = Paint.Style.STROKE
        softPaint.strokeWidth = n.strokeWidth
        softPaint.color = n.stroke
        softPaint.alpha = (((n.stroke ushr 24) and 0xFF) * op).toInt().coerceIn(0, 255)
        canvas.drawPath(path, softPaint)
    }
}

/** Обводка слоя со стилем концов, стыков и пунктиром. */
private fun strokeOf(n: Node, width: Float = n.strokeWidth) = Stroke(
    width = width,
    cap = when (n.cap) { 1 -> StrokeCap.Round; 2 -> StrokeCap.Square; else -> StrokeCap.Butt },
    join = when (n.join) { 1 -> StrokeJoin.Round; 2 -> StrokeJoin.Bevel; else -> StrokeJoin.Miter },
    pathEffect = if (n.dash > 0f) PathEffect.dashPathEffect(floatArrayOf(n.dash, max(n.dashGap, 0.1f))) else null,
)

private fun blendModeOf(i: Int): BlendMode = when (i) {
    1 -> BlendMode.Multiply; 2 -> BlendMode.Screen; 3 -> BlendMode.Overlay
    4 -> BlendMode.Darken; 5 -> BlendMode.Lighten; 6 -> BlendMode.Difference
    else -> BlendMode.SrcOver
}

/** Меняет ли [Node.thicken] этот слой: только у фигур с заливкой. */
private val Node.thickens: Boolean get() = thicken != 0f && (fill ushr 24) != 0 && kind != NodeKind.TEXT && kind != NodeKind.IMAGE

/** Слой нужно собрать отдельно, чтобы смешать с нижними или срезать края. */
private val Node.needsLayer: Boolean get() = blend != 0 || (thickens && thicken < 0f)

/**
 * Рисует один слой в координатах документа.
 * [shapeCubics] - подмена контура (для анимации морфинга).
 */
fun DrawScope.drawNode(n: Node, shapeCubics: List<Cubic>? = null, backdrop: Backdrop? = null, index: Int = -1) {
    if (n.visible && n.needsLayer) {
        val r = kotlin.math.hypot(abs(n.w), abs(n.h)) / 2f + n.strokeWidth + abs(n.thicken) + 4f + if (n.hasShadow) n.shadowBlur * 2f + abs(n.shadowDx) + abs(n.shadowDy) else 0f
        val canvas = drawContext.canvas
        canvas.saveLayer(Rect(n.cx - r, n.cy - r, n.cx + r, n.cy + r), androidx.compose.ui.graphics.Paint().apply { blendMode = blendModeOf(n.blend) })
        drawNodeTilted(n, shapeCubics, backdrop, index)
        canvas.restore()
    } else drawNodeTilted(n, shapeCubics, backdrop, index)
}

private fun DrawScope.drawNodeTilted(n: Node, shapeCubics: List<Cubic>?, backdrop: Backdrop?, index: Int) {
    if (n.rotX == 0f && n.rotY == 0f) { drawNodeFlat(n, shapeCubics, backdrop, index); return }
    // 3D: плоский слой наклоняется в перспективе вокруг своего центра
    val m = tiltMatrix(n)
    withTransform({ transform(m) }) { drawNodeFlat(n, shapeCubics, backdrop, index) }
}

/** Матрица наклона слоя: поворот вокруг осей X и Y через камеру с перспективой, центр слоя остаётся на месте. */
private fun tiltMatrix(n: Node): androidx.compose.ui.graphics.Matrix {
    val cam = android.graphics.Camera()
    cam.rotateX(-n.rotX)
    cam.rotateY(n.rotY)
    // расстояние камеры задаёт силу перспективы: в 2.4 размера слоя - заметно, но без искажения до абсурда (Camera считает в дюймах по 72 точки)
    cam.setLocation(0f, 0f, -(max(abs(n.w), abs(n.h)).coerceAtLeast(64f) * 2.4f) / 72f)
    val m = android.graphics.Matrix()
    cam.getMatrix(m)
    m.preTranslate(-n.cx, -n.cy)
    m.postTranslate(n.cx, n.cy)
    return androidx.compose.ui.graphics.Matrix().also { it.setFrom(m) }
}

private fun DrawScope.drawNodeFlat(n: Node, shapeCubics: List<Cubic>?, backdrop: Backdrop?, index: Int) {
    if (!n.visible) return
    val op = n.opacity.coerceIn(0f, 1f)
    val hasFill = (n.fill ushr 24) != 0
    val hasStroke = (n.stroke ushr 24) != 0 && n.strokeWidth > 0f
    rotate(n.rotation, pivot = Offset(n.cx, n.cy)) {
        if (n.hasShadow && n.kind != NodeKind.IMAGE && op > 0.01f) drawShadow(n, op, shapeCubics)
        // 'матовое стекло': сначала размытый фон под слоем, поверх - обычная (обычно полупрозрачная) заливка
        if (n.wantsBackdrop() && op > 0.01f && backdrop != null && index >= 0) {
            backdrop.drawBlurred(this, index, n, nodeOutline(n, shapeCubics))
        }
        if (n.softBlur > 0.5f && op > 0.01f && softBlurSupported(this) && n.kind != NodeKind.IMAGE) {
            drawSoft(n, op, shapeCubics)
        } else when (n.kind) {
            NodeKind.RECT -> if (n.hasCorners) {
                val path = nodeOutline(n)
                if (n.hasGradient) drawPath(path, gradientBrush(n), alpha = op)
                else if (hasFill) drawPath(path, withOpacity(n.fill, op))
                if (hasStroke) drawPath(path, withOpacity(n.stroke, op), style = strokeOf(n))
            } else {
                val r = min(n.corner, min(n.w, n.h) / 2f)
                if (n.hasGradient) drawRoundRect(gradientBrush(n), Offset(n.x, n.y), Size(n.w, n.h), CornerRadius(r), alpha = op)
                else if (hasFill) drawRoundRect(withOpacity(n.fill, op), Offset(n.x, n.y), Size(n.w, n.h), CornerRadius(r))
                if (hasStroke) drawRoundRect(
                    withOpacity(n.stroke, op), Offset(n.x, n.y), Size(n.w, n.h), CornerRadius(r),
                    style = strokeOf(n),
                )
            }
            NodeKind.ELLIPSE -> {
                if (n.hasGradient) drawOval(gradientBrush(n), Offset(n.x, n.y), Size(n.w, n.h), alpha = op)
                else if (hasFill) drawOval(withOpacity(n.fill, op), Offset(n.x, n.y), Size(n.w, n.h))
                if (hasStroke) drawOval(withOpacity(n.stroke, op), Offset(n.x, n.y), Size(n.w, n.h), style = strokeOf(n))
            }
            NodeKind.SHAPE -> {
                val cubics = shapeCubics ?: ShapeLibrary.get(n.shapeId)?.cubics
                if (cubics != null) {
                    if (n.hasGradient) {
                        drawPath(cubics.appendTo(Path(), n.x, n.y, n.w, n.h), gradientBrush(n), alpha = op)
                    } else if (hasFill) {
                        if (shapeCubics == null) {
                            val unit = unitPath(n.shapeId, cubics)
                            translate(n.x, n.y) { scale(n.w, n.h, pivot = Offset.Zero) { drawPath(unit, withOpacity(n.fill, op)) } }
                        } else drawPath(cubics.appendTo(Path(), n.x, n.y, n.w, n.h), withOpacity(n.fill, op))
                    }
                    if (hasStroke) drawPath(cubics.appendTo(Path(), n.x, n.y, n.w, n.h), withOpacity(n.stroke, op), style = strokeOf(n))
                }
            }
            NodeKind.TEXT -> drawNodeText(n, op)
            NodeKind.PATH -> if (n.path.isNotEmpty()) {
                if (!n.hasGradient && !hasStroke && !n.thickens) {
                    // самый частый случай (иконки): готовый контур единичного квадрата, без пересборки пути каждый кадр
                    if (hasFill) translate(n.x, n.y) { scale(n.w, n.h, pivot = Offset.Zero) { drawPath(n.unitPath(), withOpacity(n.fill, op)) } }
                    return@rotate
                }
                val path = n.composePath()
                if (n.hasGradient) drawPath(path, gradientBrush(n), alpha = op)
                else if (hasFill) drawPath(path, withOpacity(n.fill, op))
                if (hasStroke) drawPath(path, withOpacity(n.stroke, op), style = strokeOf(n))
            }
            NodeKind.IMAGE -> {
                val full = Assets.bitmap(n.asset)
                val bmp = if (full != null && full.width > 0 && full.height > 0 && n.hasCrop) ImageAdjust.cropped(full, n.asset, n.cropL, n.cropT, n.cropR, n.cropB) else full
                val key = if (n.hasCrop) "${n.asset}|c${(n.cropL * 1000).toInt()}.${(n.cropT * 1000).toInt()}.${(n.cropR * 1000).toInt()}.${(n.cropB * 1000).toInt()}" else n.asset
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    translate(n.x, n.y) {
                        val sx = n.w / bmp.width
                        val sy = n.h / bmp.height
                        val fl = Offset(bmp.width / 2f, bmp.height / 2f)
                        val fxs = if (n.flipX) -1f else 1f
                        val fys = if (n.flipY) -1f else 1f
                        scale(sx, sy, pivot = Offset.Zero) {
                            // тень и обводка идут по форме самой картинки (по прозрачности), а не по прямоугольнику
                            if (n.shadowBlur > 0.5f && op > 0.01f) ImageFx.shadow(bmp, key, (n.shadowBlur / sx).coerceIn(0.5f, 120f), n.shadowColor)?.let { (b, pad) ->
                                translate(n.shadowDx / sx, n.shadowDy / sx) {
                                    scale(fxs, fys, pivot = fl) { drawImage(b, Offset(-pad.toFloat(), -pad.toFloat()), alpha = op) }
                                }
                            }
                            if (hasStroke && op > 0.01f) ImageFx.outline(bmp, key, (n.strokeWidth / sx).coerceIn(0.5f, 120f), n.stroke)?.let { (b, pad) ->
                                scale(fxs, fys, pivot = fl) { drawImage(b, Offset(-pad.toFloat(), -pad.toFloat()), alpha = op) }
                            }
                            val cf = ImageAdjust.colorFilter(n)
                            val cr = min(n.corner, min(n.w, n.h) / 2f)
                            if (cr > 0.5f) {
                                val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), CornerRadius(cr / sx, cr / sy))) }
                                clipPath(clip) { scale(fxs, fys, pivot = fl) { drawImage(bmp, alpha = op, colorFilter = cf) } }
                            } else scale(fxs, fys, pivot = fl) { drawImage(bmp, alpha = op, colorFilter = cf) }
                        }
                    }
                } else {
                    drawRect(Color(0x33888888), Offset(n.x, n.y), Size(n.w, n.h))
                }
            }
        }
        if (n.thickens && op > 0.01f) {
            // жирнее - обводим контур цветом заливки, тоньше - срезаем той же линией (слой собран отдельно)
            val outline = nodeOutline(n, shapeCubics)
            val line = Stroke(abs(n.thicken) * 2f, join = StrokeJoin.Round, cap = StrokeCap.Round)
            if (n.thicken > 0f) {
                if (n.hasGradient) drawPath(outline, gradientBrush(n), alpha = op, style = line)
                else drawPath(outline, withOpacity(n.fill, op), style = line)
            } else drawPath(outline, Color.Black, style = line, blendMode = BlendMode.Clear)
        }
        // 'жидкое стекло' без шейдера: кромка, блик и тень поверх слоя
        if (n.liquid > 0.01f && op > 0.01f && n.kind != NodeKind.TEXT && n.kind != NodeKind.IMAGE && backdrop?.liquidShader != true && !LiquidGlass.blurOnly) {
            drawLiquidSimple(n, op, nodeOutline(n, shapeCubics))
        }
    }
}

/** Упрощённое 'жидкое стекло': светлая кромка (свет сверху-слева, отсвет снизу-справа), блик сверху, тень снизу и мягкое свечение у края. */
private fun DrawScope.drawLiquidSimple(n: Node, op: Float, outline: Path) {
    val k = n.liquid.coerceIn(0f, 1f) * op
    val white = Color.White
    clipPath(outline) {
        drawRect(
            Brush.verticalGradient(listOf(white.copy(alpha = 0.10f * k), Color.Transparent), startY = n.y, endY = n.y + n.h * 0.5f),
            Offset(n.x, n.y), Size(n.w, n.h),
        )
    }
    // тонкая кромка: свет по диагонали (сверху-слева и снизу-справа), как блик в библиотеке Backdrop
    drawPath(
        outline,
        Brush.linearGradient(
            0f to white.copy(alpha = 0.55f * k), 0.3f to white.copy(alpha = 0.06f * k),
            0.7f to white.copy(alpha = 0.0f), 1f to white.copy(alpha = 0.35f * k),
            start = Offset(n.x, n.y), end = Offset(n.x + n.w, n.y + n.h),
        ),
        style = Stroke(1f),
    )
}

private fun DrawScope.drawNodeText(n: Node, opacity: Float) {
    if ((n.fill ushr 24) == 0) return
    val paint = textPaint
    val laid = TextLayout.layout(n)
    paint.textSize = laid.size
    paint.typeface = typefaceFor(n.weight, n.font)
    paint.color = n.fill
    paint.alpha = (((n.fill ushr 24) and 0xFF) * opacity).toInt().coerceIn(0, 255)
    val fm = paint.fontMetrics
    val canvas = drawContext.canvas.nativeCanvas
    // растяжение текста по осям (когда рамка не зафиксирована): рисуем как обычно, а холст растягиваем от левого верхнего угла слоя
    val stretched = !n.fixW && !n.fixH && (n.txs != 1f || n.tys != 1f)
    if (stretched) { canvas.save(); canvas.scale(n.txs, n.tys, n.x, n.y) }
    // обводка текста: контур рисуется под заливкой, видна его внешняя половина
    if (n.strokeWidth > 0f && (n.stroke ushr 24) != 0) {
        val sp = android.graphics.Paint(paint)
        sp.style = android.graphics.Paint.Style.STROKE
        sp.strokeWidth = n.strokeWidth * 2f
        sp.strokeJoin = android.graphics.Paint.Join.ROUND
        sp.shader = null
        sp.color = n.stroke
        sp.alpha = (((n.stroke ushr 24) and 0xFF) * opacity).toInt().coerceIn(0, 255)
        for (l in laid.lines) canvas.drawText(l.text, n.x + l.dx, n.y + l.cy - (fm.ascent + fm.descent) / 2f, sp)
    }
    // градиент по рамке слоя (линейный с углом или радиальный)
    val grad: android.graphics.Shader? = if (n.gradKind == 0) null else {
        val cx = n.x + n.w / 2f; val cy = n.y + n.h / 2f
        if (n.gradKind == 2) android.graphics.RadialGradient(cx, cy, max(max(n.w, n.h) / 2f, 1f), n.fill, n.fill2, android.graphics.Shader.TileMode.CLAMP)
        else {
            val rad = Math.toRadians(n.gradAngle.toDouble())
            val ca = kotlin.math.cos(rad).toFloat(); val sa = kotlin.math.sin(rad).toFloat()
            val half = (kotlin.math.abs(ca) * n.w + kotlin.math.abs(sa) * n.h) / 2f
            android.graphics.LinearGradient(cx - ca * half, cy - sa * half, cx + ca * half, cy + sa * half, n.fill, n.fill2, android.graphics.Shader.TileMode.CLAMP)
        }
    }
    paint.shader = grad
    if (n.spans.isEmpty()) {
        for (l in laid.lines) canvas.drawText(l.text, n.x + l.dx, n.y + l.cy - (fm.ascent + fm.descent) / 2f, paint)
    } else {
        // части текста разных цветов: строка режется на куски по границам окраски
        val cols = github.qwenz.vexel.data.TextSpans.colors(n.spans, n.text.length)
        var pos = 0
        for (l in laid.lines) {
            val at = n.text.indexOf(l.text, pos).let { if (it < 0) pos else it }
            val y = n.y + l.cy - (fm.ascent + fm.descent) / 2f
            var x = n.x + l.dx
            var i = 0
            while (i < l.text.length) {
                val c = cols.getOrElse(at + i) { 0 }
                var j = i + 1
                while (j < l.text.length && cols.getOrElse(at + j) { 0 } == c) j++
                val seg = l.text.substring(i, j)
                if (c != 0) { paint.shader = null; paint.color = c; paint.alpha = (((c ushr 24) and 0xFF) * opacity).toInt().coerceIn(0, 255) }
                else { paint.shader = grad; paint.color = n.fill; paint.alpha = (((n.fill ushr 24) and 0xFF) * opacity).toInt().coerceIn(0, 255) }
                canvas.drawText(seg, x, y, paint)
                x += paint.measureText(seg)
                i = j
            }
            pos = at + l.text.length
        }
    }
    paint.shader = null
    if (stretched) canvas.restore()
}

/**
 * Рисует слои снизу вверх. Слой-маска сам не рисуется: он обрезает только слой, лежащий прямо под ним
 * (следующий в списке ниже), - например картинка в форме звезды.
 */
fun DrawScope.drawNodes(nodes: List<Node>, override: (Node) -> List<Cubic>? = { null }, backdrop: Backdrop? = null) {
    // то, что целиком за пределами видимой области, не рисуем (при увеличении на большом проекте это большая часть слоёв)
    val clip = runCatching { drawContext.canvas.nativeCanvas.clipBounds }.getOrNull()?.takeIf { !it.isEmpty }
    for ((i, n) in nodes.withIndex()) {
        if (n.isMask) continue
        if (clip != null && outside(n, clip)) continue
        val cubics = if (n.kind == NodeKind.SHAPE) override(n) else null
        val m = nodes.getOrNull(i + 1)?.takeIf { it.isMask && it.visible }
        if (m == null) drawNode(n, cubics, backdrop, i)
        else drawMasked(m, if (m.kind == NodeKind.SHAPE) override(m) else null) { drawNode(n, cubics, backdrop, i) }
    }
}

/** Слой точно не попадает в [clip] (в координатах документа). Берём запас на тень, размытие и обводку; текст не отсекаем. */
private fun outside(n: Node, clip: android.graphics.Rect): Boolean {
    if (n.kind == NodeKind.TEXT) return false
    var r = kotlin.math.hypot(abs(n.w), abs(n.h)) / 2f + n.strokeWidth + 4f
    if (n.hasShadow) r += n.shadowBlur * 2f + kotlin.math.hypot(n.shadowDx, n.shadowDy)
    if (n.softBlur > 0f) r += n.softBlur * 3f
    if (n.blur > 0f) r += 8f
    return n.cx + r < clip.left || n.cx - r > clip.right || n.cy + r < clip.top || n.cy - r > clip.bottom
}

/** Контур слоя с учётом его поворота - в координатах документа. */
fun rotatedOutline(n: Node, shapeCubics: List<Cubic>? = null): Path {
    val p = nodeOutline(n, shapeCubics)
    if (n.rotation == 0f) return p
    val ap = android.graphics.Path(p.asAndroidPath())
    ap.transform(android.graphics.Matrix().apply { setRotate(n.rotation, n.cx, n.cy) })
    return ap.asComposePath()
}

/** Отдельный слой с содержимым, из которого форма маски оставляет только своё внутри: края гладкие на любом Android. */
private fun DrawScope.drawMasked(mask: Node, maskCubics: List<Cubic>?, content: DrawScope.() -> Unit) {
    val path = rotatedOutline(mask, maskCubics)
    val bounds = path.getBounds().inflate(2f)
    val canvas = drawContext.canvas
    // Слой 1 - содержимое. Слой 2 (форма маски) при склейке работает как DstIn по всей рамке: где формы нет, содержимое стирается.
    // Просто рисовать форму с DstIn нельзя: режим действует только там, где рисуют, и снаружи формы ничего бы не обрезалось.
    canvas.saveLayer(bounds, androidx.compose.ui.graphics.Paint())
    content()
    canvas.saveLayer(bounds, androidx.compose.ui.graphics.Paint().apply { blendMode = BlendMode.DstIn })
    drawPath(path, Color.Black)
    canvas.restore()
    canvas.restore()
}

/** Контур слоя в координатах документа (без поворота) - по нему обрезается размытый фон. */
fun nodeOutline(n: Node, shapeCubics: List<Cubic>? = null): Path {
    fun rect() = Path().apply { addRect(Rect(n.x, n.y, n.x + n.w, n.y + n.h)) }
    return when (n.kind) {
        NodeKind.RECT -> Path().apply {
            if (n.hasCorners) {
                val q = n.radii()
                addRoundRect(RoundRect(n.x, n.y, n.x + n.w, n.y + n.h, CornerRadius(q[0]), CornerRadius(q[1]), CornerRadius(q[2]), CornerRadius(q[3])))
            } else {
                val r = min(n.corner, min(n.w, n.h) / 2f)
                addRoundRect(RoundRect(n.x, n.y, n.x + n.w, n.y + n.h, CornerRadius(r)))
            }
        }
        NodeKind.ELLIPSE -> Path().apply { addOval(Rect(n.x, n.y, n.x + n.w, n.y + n.h)) }
        NodeKind.SHAPE -> (shapeCubics ?: ShapeLibrary.get(n.shapeId)?.cubics)?.appendTo(Path(), n.x, n.y, n.w, n.h) ?: rect()
        NodeKind.PATH -> if (n.path.isNotEmpty()) n.composePath() else rect()
        else -> rect()
    }
}

/** Превью проекта целиком, вписанное в текущий размер DrawScope (карточки проектов). */
fun DrawScope.drawProjectFit(p: Project, inset: Float = 0f) {
    val s = min((size.width - 2 * inset) / p.width, (size.height - 2 * inset) / p.height)
    val ox = (size.width - p.width * s) / 2f
    val oy = (size.height - p.height * s) / 2f
    translate(ox, oy) {
        scale(s, s, pivot = Offset.Zero) {
            drawRect(Color(p.background), size = Size(p.width, p.height))
            clipRect(0f, 0f, p.width, p.height) { drawNodes(p.nodes) }
        }
    }
}

/** Тень и обводка для картинок по их прозрачности: считаются один раз и кэшируются (по картинке, радиусу и цвету). */
private object ImageFx {
    private val cache = object : android.util.LruCache<String, Pair<androidx.compose.ui.graphics.ImageBitmap, Int>>(24) {}

    fun shadow(src: androidx.compose.ui.graphics.ImageBitmap, asset: String, radius: Float, color: Int) =
        cache.get("$asset|s|${radius.toInt()}|$color|${src.width}") ?: runCatching {
            val pad = kotlin.math.ceil(radius * 2.5f).toInt() + 2
            val alpha = src.asAndroidBitmap().extractAlpha()
            val out = android.graphics.Bitmap.createBitmap(src.width + pad * 2, src.height + pad * 2, android.graphics.Bitmap.Config.ARGB_8888)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) }
            android.graphics.Canvas(out).drawBitmap(alpha, pad.toFloat(), pad.toFloat(), p)
            Pair(out.asImageBitmap(), pad)
        }.getOrNull()?.also { cache.put("$asset|s|${radius.toInt()}|$color|${src.width}", it) }

    fun outline(src: androidx.compose.ui.graphics.ImageBitmap, asset: String, radius: Float, color: Int) =
        cache.get("$asset|o|${radius.toInt()}|$color|${src.width}") ?: runCatching {
            val pad = kotlin.math.ceil(radius).toInt() + 2
            val alpha = src.asAndroidBitmap().extractAlpha()
            val out = android.graphics.Bitmap.createBitmap(src.width + pad * 2, src.height + pad * 2, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(out)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            val steps = 28
            for (i in 0 until steps) {
                val a = (i * 2.0 * Math.PI / steps).toFloat()
                c.drawBitmap(alpha, pad + radius * kotlin.math.cos(a), pad + radius * kotlin.math.sin(a), p)
            }
            c.drawBitmap(alpha, pad.toFloat(), pad.toFloat(), p)
            Pair(out.asImageBitmap(), pad)
        }.getOrNull()?.also { cache.put("$asset|o|${radius.toInt()}|$color|${src.width}", it) }
}
