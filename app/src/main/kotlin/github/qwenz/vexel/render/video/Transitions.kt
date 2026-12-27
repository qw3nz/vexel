package github.qwenz.vexel.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Переходы между экранами (набор как в презентациях): готовые картинки двух экранов смешиваются по прогрессу 0..1.
 * "morph" (плавное перетекание слоёв с одинаковым id) считается отдельно, на уровне слоёв, см. [VideoExport].
 */
object Transitions {
    const val MORPH = "morph"

    /** Группы для каталога: id -> название по умолчанию (в интерфейсе trOr("trncat_<id>")). */
    val groups: List<Pair<String, String>> = listOf("subtle" to "Тонкие", "exciting" to "Эффектные", "dynamic" to "Динамичные")

    private class Def(val id: String, val name: String, val group: String)

    private val defs: List<Def> = listOf(
        // тонкие
        Def("fade", "Растворение", "subtle"),
        Def("dip-black", "Через чёрный", "subtle"),
        Def("dip-white", "Через белый", "subtle"),
        Def("dip", "Через цвет фона", "subtle"),
        Def("wipe", "Шторка вправо", "subtle"),
        Def("wipe-left", "Шторка влево", "subtle"),
        Def("wipe-up", "Шторка вверх", "subtle"),
        Def("wipe-down", "Шторка вниз", "subtle"),
        Def("slide-left", "Сдвиг влево", "subtle"),
        Def("slide-right", "Сдвиг вправо", "subtle"),
        Def("slide-up", "Сдвиг вверх", "subtle"),
        Def("slide-down", "Сдвиг вниз", "subtle"),
        Def("cover", "Накрытие справа", "subtle"),
        Def("cover-left", "Накрытие слева", "subtle"),
        Def("cover-up", "Накрытие сверху", "subtle"),
        Def("cover-down", "Накрытие снизу", "subtle"),
        Def("uncover-left", "Открытие влево", "subtle"),
        Def("uncover-right", "Открытие вправо", "subtle"),
        Def("uncover-up", "Открытие вверх", "subtle"),
        Def("uncover-down", "Открытие вниз", "subtle"),
        Def("split-h-out", "Раздвижка от центра (гориз.)", "subtle"),
        Def("split-h-in", "Раздвижка к центру (гориз.)", "subtle"),
        Def("split-v-out", "Раздвижка от центра (верт.)", "subtle"),
        Def("split-v-in", "Раздвижка к центру (верт.)", "subtle"),
        Def("blinds-h", "Жалюзи горизонтальные", "subtle"),
        Def("blinds-v", "Жалюзи вертикальные", "subtle"),
        Def("checkerboard", "Шахматная доска", "subtle"),
        Def("dissolve", "Растворение пикселями", "subtle"),
        Def("box-out", "Прямоугольник наружу", "subtle"),
        Def("box-in", "Прямоугольник внутрь", "subtle"),
        Def("circle", "Круг наружу", "subtle"),
        Def("circle-in", "Круг внутрь", "subtle"),
        Def("diamond-out", "Ромб наружу", "subtle"),
        Def("diamond-in", "Ромб внутрь", "subtle"),
        Def("plus-out", "Крест", "subtle"),
        Def("clock", "Часы", "subtle"),
        Def("fan", "Веер", "subtle"),
        // эффектные
        Def("blur", "Размытие", "exciting"),
        Def("zoom-in", "Наезд", "exciting"),
        Def("zoom-out", "Отъезд", "exciting"),
        Def("flip", "Переворот", "exciting"),
        Def("flip-x", "Переворот вертикальный", "exciting"),
        Def("cube-left", "Куб влево", "exciting"),
        Def("cube-right", "Куб вправо", "exciting"),
        Def("cube-up", "Куб вверх", "exciting"),
        Def("cube-down", "Куб вниз", "exciting"),
        Def("swing-left", "Дверь слева", "exciting"),
        Def("swing-right", "Дверь справа", "exciting"),
        Def("swing-up", "Люк сверху", "exciting"),
        Def("swing-down", "Люк снизу", "exciting"),
        Def("doors-h", "Двери (створки)", "exciting"),
        Def("doors-v", "Ставни", "exciting"),
        // динамичные
        Def("zoom-rotate", "Наезд с поворотом", "dynamic"),
        Def("spin", "Вращение", "dynamic"),
        Def("newsflash", "Экстренный выпуск", "dynamic"),
        Def("honeycomb", "Соты", "dynamic"),
        Def("ripple", "Рябь", "dynamic"),
        Def("glitch", "Глитч", "dynamic"),
        Def("pixelate", "Пикселизация", "dynamic"),
    )

    /** Порядок как в окне выбора: сначала перетекание слоёв, потом остальные. */
    val all: List<Pair<String, String>> = listOf(MORPH to "Перетекание") + defs.map { it.id to it.name }

    fun groupOf(id: String): String = defs.firstOrNull { it.id == id }?.group ?: "subtle"

    fun isMorph(id: String) = id.isEmpty() || id == MORPH

    // ------------------------------------------------------------------ рисование

    private fun smooth(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val crisp = Paint()
    private val tmp = RectF()
    private val m = Matrix()
    private val src8 = FloatArray(8)
    private val dst8 = FloatArray(8)

    /** Размытие уменьшением в несколько шагов и растяжением обратно: на процессоре быстро и выглядит мягко. */
    private fun blurred(src: Bitmap, level: Float): Bitmap {
        val f = 1f + 15f * level.coerceIn(0f, 1f).pow(1.4f)
        if (f < 1.5f) return src
        var cur = src
        var k = f
        while (k >= 2f) {
            val nw = max(cur.width / 2, 1); val nh = max(cur.height / 2, 1)
            val next = Bitmap.createScaledBitmap(cur, nw, nh, true)
            if (cur !== src) cur.recycle()
            cur = next; k /= 2f
        }
        return cur
    }

    private fun Canvas.drawFit(bmp: Bitmap, w: Int, h: Int, scale: Float, alpha: Float, dx: Float = 0f, dy: Float = 0f, rot: Float = 0f) {
        paint.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        val sw = w * scale; val sh = h * scale
        val l = (w - sw) / 2f + dx; val t = (h - sh) / 2f + dy
        tmp.set(l, t, l + sw, t + sh)
        if (rot != 0f) {
            save(); rotate(rot, w / 2f + dx, h / 2f + dy)
            drawBitmap(bmp, null, tmp, paint)
            restore()
        } else drawBitmap(bmp, null, tmp, paint)
        paint.alpha = 255
    }

    private fun Canvas.drawBlurred(src: Bitmap, w: Int, h: Int, level: Float, scale: Float, alpha: Float) {
        val b = blurred(src, level)
        drawFit(b, w, h, scale, alpha)
        if (b !== src) b.recycle()
    }

    /** Картинка [b] как есть, поверх неё картинка [a] в области [region] (для переходов "внутрь") - или наоборот. */
    private fun Canvas.under(base: Bitmap, over: Bitmap, w: Int, h: Int, clip: Path) {
        drawFit(base, w, h, 1f, 1f)
        save(); clipPath(clip); drawFit(over, w, h, 1f, 1f); restore()
    }

    private fun Canvas.underRect(base: Bitmap, over: Bitmap, w: Int, h: Int, l: Float, t: Float, r: Float, b: Float) {
        drawFit(base, w, h, 1f, 1f)
        save(); clipRect(l, t, r, b); drawFit(over, w, h, 1f, 1f); restore()
    }

    private fun hash(i: Int, j: Int): Float {
        var x = i * 374761393 + j * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0xFFFFFF) / 16777215f
    }

    /**
     * Плоская картинка в 3D: поворот на [angle] градусов вокруг вертикальной (или горизонтальной, [horizontalAxis]) оси,
     * проходящей через [axisPos] на листе и на глубине [axisZ] за листом; потом перспектива.
     */
    private fun Canvas.drawTurned(bmp: Bitmap, w: Int, h: Int, angle: Float, axisPos: Float, axisZ: Float, horizontalAxis: Boolean) {
        val f = max(w, h) * 1.6f
        val rad = angle * PI.toFloat() / 180f
        val c = cos(rad); val s = sin(rad)
        val cx = w / 2f; val cy = h / 2f
        val xs = floatArrayOf(0f, w.toFloat(), w.toFloat(), 0f)
        val ys = floatArrayOf(0f, 0f, h.toFloat(), h.toFloat())
        for (i in 0 until 4) {
            var x = xs[i]; var y = ys[i]; var z = 0f
            if (!horizontalAxis) {
                val rx = x - axisPos; val rz = z - axisZ
                x = rx * c + rz * s + axisPos; z = -rx * s + rz * c + axisZ
            } else {
                val ry = y - axisPos; val rz = z - axisZ
                y = ry * c - rz * s + axisPos; z = ry * s + rz * c + axisZ
            }
            val d = f + z
            if (d < f * 0.25f) return
            val k = f / d
            dst8[i * 2] = cx + (x - cx) * k; dst8[i * 2 + 1] = cy + (y - cy) * k
        }
        src8[0] = 0f; src8[1] = 0f; src8[2] = bmp.width.toFloat(); src8[3] = 0f
        src8[4] = bmp.width.toFloat(); src8[5] = bmp.height.toFloat(); src8[6] = 0f; src8[7] = bmp.height.toFloat()
        // ребром к зрителю четырёхугольник вырождается: матрицу построить нельзя, тогда не рисуем (иначе остаётся прошлая и кадр ломается)
        if (!m.setPolyToPoly(src8, 0, dst8, 0, 4)) return
        val shade = (170 * abs(sin(rad))).toInt().coerceIn(0, 255)
        paint.colorFilter = if (shade > 0) PorterDuffColorFilter(Color.argb(shade, 0, 0, 0), PorterDuff.Mode.SRC_ATOP) else null
        drawBitmap(bmp, m, paint)
        paint.colorFilter = null
    }

    private fun gridPath(w: Int, h: Int, cols: Int, rect: (path: Path, i: Int, j: Int, cw: Float, ch: Float) -> Unit, rows: Int): Path {
        val path = Path()
        val cw = w.toFloat() / cols; val ch = h.toFloat() / rows
        for (j in 0 until rows) for (i in 0 until cols) rect(path, i, j, cw, ch)
        return path
    }

    /** Рисует кадр перехода [id] в [out]: [a] - уходящий экран, [b] - приходящий, [p0] - прогресс 0..1, [bg] - цвет фона (ARGB). */
    fun render(id: String, a: Bitmap, b: Bitmap, p0: Float, out: Bitmap, bg: Int) {
        val w = out.width; val h = out.height
        val wf = w.toFloat(); val hf = h.toFloat()
        val c = Canvas(out)
        val p = smooth(p0)
        c.drawColor(bg)
        when (id) {
            "blur" -> {
                c.drawBlurred(a, w, h, p, 1f + 0.07f * p, 1f - p)
                c.drawBlurred(b, w, h, 1f - p, 0.93f + 0.07f * p, p)
            }
            "zoom-in" -> {
                c.drawBlurred(a, w, h, p * 0.6f, 1f + 0.6f * p, 1f - p)
                c.drawBlurred(b, w, h, (1f - p) * 0.6f, 0.7f + 0.3f * p, p)
            }
            "zoom-out" -> {
                c.drawBlurred(a, w, h, p * 0.6f, 1f - 0.3f * p, 1f - p)
                c.drawBlurred(b, w, h, (1f - p) * 0.6f, 1.4f - 0.4f * p, p)
            }
            "zoom-rotate" -> {
                c.drawFit(a, w, h, 1f + 0.6f * p, 1f - p, rot = 40f * p)
                c.drawFit(b, w, h, 0.5f + 0.5f * p, p, rot = -40f * (1f - p))
            }
            "spin" -> {
                c.drawFit(a, w, h, 1f - 0.9f * p, 1f - p, rot = 360f * p)
                c.drawFit(b, w, h, 0.1f + 0.9f * p, p, rot = -360f * (1f - p))
            }
            "newsflash" -> {
                c.drawFit(a, w, h, 1f, 1f)
                c.drawFit(b, w, h, 0.05f + 0.95f * p, 1f, rot = -720f * (1f - p))
            }
            "slide-left" -> { c.drawFit(a, w, h, 1f, 1f, -wf * p); c.drawFit(b, w, h, 1f, 1f, wf * (1f - p)) }
            "slide-right" -> { c.drawFit(a, w, h, 1f, 1f, wf * p); c.drawFit(b, w, h, 1f, 1f, -wf * (1f - p)) }
            "slide-up" -> { c.drawFit(a, w, h, 1f, 1f, 0f, -hf * p); c.drawFit(b, w, h, 1f, 1f, 0f, hf * (1f - p)) }
            "slide-down" -> { c.drawFit(a, w, h, 1f, 1f, 0f, hf * p); c.drawFit(b, w, h, 1f, 1f, 0f, -hf * (1f - p)) }
            "cover", "cover-left", "cover-up", "cover-down" -> {
                val dx = when (id) { "cover" -> wf * (1f - p); "cover-left" -> -wf * (1f - p); else -> 0f }
                val dy = when (id) { "cover-up" -> -hf * (1f - p); "cover-down" -> hf * (1f - p); else -> 0f }
                c.drawFit(a, w, h, 1f - 0.06f * p, 1f)
                c.drawColor(Color.argb((70 * p).toInt(), 0, 0, 0))
                c.drawFit(b, w, h, 1f, 1f, dx, dy)
            }
            "uncover-left", "uncover-right", "uncover-up", "uncover-down" -> {
                val dx = when (id) { "uncover-left" -> -wf * p; "uncover-right" -> wf * p; else -> 0f }
                val dy = when (id) { "uncover-up" -> -hf * p; "uncover-down" -> hf * p; else -> 0f }
                c.drawFit(b, w, h, 0.94f + 0.06f * p, 1f)
                c.drawFit(a, w, h, 1f, 1f, dx, dy)
            }
            "wipe" -> c.underRect(a, b, w, h, 0f, 0f, wf * p, hf)
            "wipe-left" -> c.underRect(a, b, w, h, wf * (1f - p), 0f, wf, hf)
            "wipe-up" -> c.underRect(a, b, w, h, 0f, hf * (1f - p), wf, hf)
            "wipe-down" -> c.underRect(a, b, w, h, 0f, 0f, wf, hf * p)
            "split-h-out" -> c.underRect(a, b, w, h, wf / 2f * (1f - p), 0f, wf / 2f * (1f + p), hf)
            "split-v-out" -> c.underRect(a, b, w, h, 0f, hf / 2f * (1f - p), wf, hf / 2f * (1f + p))
            "split-h-in" -> {
                c.drawFit(b, w, h, 1f, 1f)
                c.save(); c.clipRect(0f, 0f, wf / 2f * (1f - p), hf); c.drawFit(a, w, h, 1f, 1f); c.restore()
                c.save(); c.clipRect(wf - wf / 2f * (1f - p), 0f, wf, hf); c.drawFit(a, w, h, 1f, 1f); c.restore()
            }
            "split-v-in" -> {
                c.drawFit(b, w, h, 1f, 1f)
                c.save(); c.clipRect(0f, 0f, wf, hf / 2f * (1f - p)); c.drawFit(a, w, h, 1f, 1f); c.restore()
                c.save(); c.clipRect(0f, hf - hf / 2f * (1f - p), wf, hf); c.drawFit(a, w, h, 1f, 1f); c.restore()
            }
            "blinds-h" -> c.under(a, b, w, h, gridPath(w, h, 1, { path, _, j, cw, ch -> path.addRect(0f, j * ch, cw, j * ch + ch * p0.coerceIn(0f, 1f), Path.Direction.CW) }, 9))
            "blinds-v" -> c.under(a, b, w, h, gridPath(w, h, 9, { path, i, _, cw, ch -> path.addRect(i * cw, 0f, i * cw + cw * p0.coerceIn(0f, 1f), ch, Path.Direction.CW) }, 1))
            "checkerboard" -> {
                val rows = max(2, (8f * h / w).toInt())
                c.under(a, b, w, h, gridPath(w, h, 8, { path, i, j, cw, ch ->
                    val q = (p0 * 2f - ((i + j) % 2)).coerceIn(0f, 1f)
                    if (q > 0f) path.addRect(i * cw + cw * (1f - q) / 2f, j * ch + ch * (1f - q) / 2f, i * cw + cw * (1f + q) / 2f, j * ch + ch * (1f + q) / 2f, Path.Direction.CW)
                }, rows))
            }
            "dissolve" -> {
                val rows = max(2, (36f * h / w).toInt())
                c.under(a, b, w, h, gridPath(w, h, 36, { path, i, j, cw, ch ->
                    if (hash(i, j) < p0) path.addRect(i * cw, j * ch, i * cw + cw + 1f, j * ch + ch + 1f, Path.Direction.CW)
                }, rows))
            }
            "box-out" -> c.underRect(a, b, w, h, wf / 2f * (1f - p), hf / 2f * (1f - p), wf / 2f * (1f + p), hf / 2f * (1f + p))
            "box-in" -> c.underRect(b, a, w, h, wf / 2f * p, hf / 2f * p, wf - wf / 2f * p, hf - hf / 2f * p)
            "circle", "circle-in" -> {
                val r = hypot(wf / 2f, hf / 2f)
                val path = Path().apply { addCircle(wf / 2f, hf / 2f, r * (if (id == "circle") p else 1f - p), Path.Direction.CW) }
                if (id == "circle") c.under(a, b, w, h, path) else c.under(b, a, w, h, path)
            }
            "diamond-out", "diamond-in" -> {
                val k = if (id == "diamond-out") p else 1f - p
                val rx = wf * k; val ry = hf * k
                val path = Path().apply { moveTo(wf / 2f, hf / 2f - ry); lineTo(wf / 2f + rx, hf / 2f); lineTo(wf / 2f, hf / 2f + ry); lineTo(wf / 2f - rx, hf / 2f); close() }
                if (id == "diamond-out") c.under(a, b, w, h, path) else c.under(b, a, w, h, path)
            }
            "plus-out" -> {
                val path = Path().apply {
                    addRect(wf / 2f * (1f - p), 0f, wf / 2f * (1f + p), hf, Path.Direction.CW)
                    addRect(0f, hf / 2f * (1f - p), wf, hf / 2f * (1f + p), Path.Direction.CW)
                }
                c.under(a, b, w, h, path)
            }
            "clock" -> {
                val r = hypot(wf / 2f, hf / 2f) * 1.05f
                val path = Path().apply { moveTo(wf / 2f, hf / 2f); arcTo(RectF(wf / 2f - r, hf / 2f - r, wf / 2f + r, hf / 2f + r), -90f, 360f * p); close() }
                c.under(a, b, w, h, path)
            }
            "fan" -> {
                val r = hypot(wf / 2f, hf) * 1.05f
                val path = Path().apply { moveTo(wf / 2f, hf); arcTo(RectF(wf / 2f - r, hf - r, wf / 2f + r, hf + r), 180f, 180f * p); close() }
                c.under(a, b, w, h, path)
            }
            "honeycomb" -> {
                val cols = 7
                val cell = wf / cols
                val rowH = cell * 0.866f
                val rows = (hf / rowH).toInt() + 2
                val rad = cell * 0.62f * p0.coerceIn(0f, 1f) * 1.25f
                val path = Path()
                for (j in -1..rows) for (i in -1..cols) path.addCircle(i * cell + (if (j % 2 == 0) 0f else cell / 2f), j * rowH, rad, Path.Direction.CW)
                c.under(a, b, w, h, path)
            }
            "ripple" -> {
                if (p0 >= 0.98f) c.drawFit(b, w, h, 1f, 1f)
                else {
                    val rw = hypot(wf, hf) / 10f
                    val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
                    for (k in 0 until 10) { path.addCircle(wf / 2f, hf / 2f, k * rw + p0 * rw, Path.Direction.CW); path.addCircle(wf / 2f, hf / 2f, (k + 1) * rw, Path.Direction.CW) }
                    c.under(a, b, w, h, path)
                }
            }
            "glitch" -> {
                val bands = 22
                val q = (p0 * 14f).toInt()
                val amp = sin(p0 * PI.toFloat())
                for (i in 0 until bands) {
                    val top = hf * i / bands; val bot = hf * (i + 1) / bands
                    val showB = hash(i, 91) < p0
                    val off = (hash(i, q) - 0.5f) * wf * 0.3f * amp
                    c.save(); c.clipRect(0f, top, wf, bot)
                    c.drawFit(if (showB) b else a, w, h, 1f, 1f, off)
                    c.restore()
                }
            }
            "pixelate" -> {
                val level = if (p0 < 0.5f) p0 * 2f else (1f - p0) * 2f
                val srcBmp = if (p0 < 0.5f) a else b
                val k = 1f + level * level * 40f
                val small = Bitmap.createScaledBitmap(srcBmp, max(1, (w / k).toInt()), max(1, (h / k).toInt()), false)
                tmp.set(0f, 0f, wf, hf)
                c.drawBitmap(small, null, tmp, crisp)
                small.recycle()
            }
            "flip" -> if (p < 0.5f) c.drawTurned(a, w, h, 180f * p, wf / 2f, 0f, false) else c.drawTurned(b, w, h, -180f * (1f - p), wf / 2f, 0f, false)
            "flip-x" -> if (p < 0.5f) c.drawTurned(a, w, h, 180f * p, hf / 2f, 0f, true) else c.drawTurned(b, w, h, -180f * (1f - p), hf / 2f, 0f, true)
            "cube-left", "cube-right" -> {
                val s = if (id == "cube-left") 1f else -1f
                c.drawTurned(b, w, h, s * (90f * p - 90f), wf / 2f, wf / 2f, false)
                c.drawTurned(a, w, h, s * 90f * p, wf / 2f, wf / 2f, false)
            }
            "cube-up", "cube-down" -> {
                val s = if (id == "cube-up") -1f else 1f
                c.drawTurned(b, w, h, s * (90f * p - 90f), hf / 2f, hf / 2f, true)
                c.drawTurned(a, w, h, s * 90f * p, hf / 2f, hf / 2f, true)
            }
            "swing-left" -> { c.drawFit(b, w, h, 1f, 1f); c.drawTurned(a, w, h, -90f * p, 0f, 0f, false) }
            "swing-right" -> { c.drawFit(b, w, h, 1f, 1f); c.drawTurned(a, w, h, 90f * p, wf, 0f, false) }
            "swing-up" -> { c.drawFit(b, w, h, 1f, 1f); c.drawTurned(a, w, h, 90f * p, 0f, 0f, true) }
            "swing-down" -> { c.drawFit(b, w, h, 1f, 1f); c.drawTurned(a, w, h, -90f * p, hf, 0f, true) }
            "doors-h" -> {
                c.drawFit(b, w, h, 1f, 1f)
                c.save(); c.clipRect(0f, 0f, wf / 2f, hf); c.drawFit(a, w, h, 1f, 1f, -wf / 2f * p); c.restore()
                c.save(); c.clipRect(wf / 2f, 0f, wf, hf); c.drawFit(a, w, h, 1f, 1f, wf / 2f * p); c.restore()
            }
            "doors-v" -> {
                c.drawFit(b, w, h, 1f, 1f)
                c.save(); c.clipRect(0f, 0f, wf, hf / 2f); c.drawFit(a, w, h, 1f, 1f, 0f, -hf / 2f * p); c.restore()
                c.save(); c.clipRect(0f, hf / 2f, wf, hf); c.drawFit(a, w, h, 1f, 1f, 0f, hf / 2f * p); c.restore()
            }
            "dip", "dip-black", "dip-white" -> {
                val color = when (id) { "dip-black" -> Color.BLACK; "dip-white" -> Color.WHITE; else -> bg }
                val first = p0 < 0.5f
                c.drawFit(if (first) a else b, w, h, 1f, 1f)
                val k = if (first) p0 * 2f else (1f - p0) * 2f
                c.drawColor(Color.argb((255 * smooth(k)).toInt(), Color.red(color), Color.green(color), Color.blue(color)))
            }
            else -> { c.drawFit(a, w, h, 1f, 1f); c.drawFit(b, w, h, 1f, p0) } // fade
        }
    }
}
