package github.qwenz.vexel.data

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class NodeKind { RECT, ELLIPSE, SHAPE, TEXT, PATH, IMAGE }

/** Один слой документа. Координаты - в 'dp документа', вращение вокруг центра. */
data class Node(
    val id: String,
    val kind: NodeKind,
    val name: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val rotation: Float = 0f,
    /** Наклон слоя в перспективе вокруг горизонтальной и вертикальной осей, градусы (3D). */
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val fill: Int = 0xFF006A6A.toInt(),
    val stroke: Int = 0,
    val strokeWidth: Float = 0f,
    val opacity: Float = 1f,
    val corner: Float = 0f,
    /** Выбранный токен скругления MD3 (dp), 0 - ручное значение. Радиус растёт вместе с размером, токен остаётся выбранным. */
    val cornerTok: Float = 0f,
    /** Скругление отдельных углов (верх-лево, верх-право, низ-право, низ-лево); меньше 0 - как у [corner]. */
    val cTL: Float = -1f,
    val cTR: Float = -1f,
    val cBR: Float = -1f,
    val cBL: Float = -1f,
    val shapeId: String = "",
    val text: String = "",
    val fontSize: Float = 16f,
    /** Выбранный токен шкалы текста MD3 (размер в sp на листе 360 dp), 0 - свой размер. Реальный размер = токен x [typeScaleFactor] листа. */
    val textTok: Float = 0f,
    val weight: Int = 400,
    val group: String = "",
    /** Внешние группы, в которые вложена [group], от самой внешней: "A/B". Пусто - группа верхнего уровня. */
    val outer: String = "",
    val visible: Boolean = true,
    val locked: Boolean = false,
    val ratioLock: Boolean = false,
    /** PATH: контур в единичном квадрате ("M x y L x y ... Z"), масштабируется в (x, y, w, h). */
    val path: String = "",
    /** PATH: правило заливки even-odd (дырки), иначе non-zero. */
    val evenOdd: Boolean = false,
    /** IMAGE: имя файла в хранилище картинок. */
    val asset: String = "",
    /** TEXT: имя файла своего шрифта ("" - системный). */
    val font: String = "",
    /** TEXT: ширина зафиксирована (текст переносится по словам) и/или высота (шрифт сам уменьшается, чтобы влезть). */
    val fixW: Boolean = false,
    val fixH: Boolean = false,
    /** TEXT без фиксированной рамки: растяжение текста по осям (1 - как есть). Шрифт при этом не меняется. */
    val txs: Float = 1f,
    val tys: Float = 1f,
    /** Замок размера для любого слоя: 0 - нет, 1 - ширина, 2 - высота, 3 - размер целиком (слой можно только двигать). */
    val lockAxis: Int = 0,
    /** TEXT: выравнивание по горизонтали (0 - слева, 1 - по центру, 2 - справа) и по вертикали (0 - сверху, 1 - по центру, 2 - снизу). */
    val textAlign: Int = 0,
    val textVAlign: Int = 0,
    /** TEXT: цвета частей текста ("начало,конец,цвет;..."), см. [TextSpans]; пусто - один цвет. */
    val spans: String = "",
    /** Индекс токена цвета заливки/обводки в [Tone] (-1 - обычный цвет). Слой следует тону проекта. */
    val fillToken: Int = -1,
    val strokeToken: Int = -1,
    /** Размытие фона под слоем (радиус в единицах документа, 0 - выключено): 'матовое стекло'. */
    val blur: Float = 0f,
    /** 'Жидкое стекло' (0..1, 0 - выключено): размытие фона, преломление у края и блики. Режим выбирается в настройках. */
    val liquid: Float = 0f,
    /** Жидкое стекло: ширина зоны преломления у края и сила преломления (множители, 1 - как по умолчанию). */
    val lqDepth: Float = 1f,
    val lqPower: Float = 1f,
    /** Блики стекла: яркость и ширина (множители, 1 - как по умолчанию, 0 - без бликов). */
    val lqHl: Float = 1f,
    val lqHlW: Float = 1f,
    /** Размытие самого слоя (радиус в единицах документа, 0 - выключено). */
    val softBlur: Float = 0f,
    /** Скругление, в которое слой плавно переходит при нажатии в режиме 'Играть' (-1 - не меняется). */
    val pressCorner: Float = -1f,
    /** Градиент заливки: 0 - сплошной цвет, 1 - линейный, 2 - радиальный. Идёт от [fill] к [fill2]. */
    val gradKind: Int = 0,
    val fill2: Int = 0xFF000000.toInt(),
    /** Угол линейного градиента в градусах (0 - слева направо, 90 - сверху вниз). */
    val gradAngle: Float = 90f,
    /** Тень (или свечение, если без смещения и светлая): размытие, смещение и цвет. Размытие 0 - тени нет. */
    val shadowBlur: Float = 0f,
    val shadowDx: Float = 0f,
    val shadowDy: Float = 4f,
    val shadowColor: Int = 0x59000000,
    /** Маска: фигура (не рисуется сама) обрезает слой, лежащий прямо под ней. */
    val mask: Boolean = false,
    /** Роль в интерактивном компоненте для режима 'Играть': "вид:часть", например "slider:thumb" ("" - обычный слой). */
    val widget: String = "",
    /** Действие при нажатии в режиме "Играть": "" нет, "goto:<id экрана>", "back", "toggle:<id слоя>", "url:<ссылка>". */
    val action: String = "",
    /** Появление в режиме 'Играть' при показе/скрытии слоя: 0 сразу, 1 затухание, 2 масштаб, 3-6 выезд (снизу, сверху, справа, слева), 7 'поп'. */
    val appear: Int = 0,
    /** Пружина появления: 0 плавная, 1-3 Material 3 Expressive (быстрая, обычная, медленная). */
    val appearSpring: Int = 2,
    /** IMAGE: яркость (-1..1), контраст (0..2), насыщенность (0..2), сдвиг оттенка (градусы) и готовый фильтр (0 - нет). */
    val imgBright: Float = 0f,
    val imgContrast: Float = 1f,
    val imgSat: Float = 1f,
    val imgHue: Float = 0f,
    val imgFilter: Int = 0,
    /** IMAGE: отражение по горизонтали и вертикали. */
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    /** IMAGE: обрезка с каждой стороны, доля исходной картинки (0..0.9). */
    val cropL: Float = 0f,
    val cropT: Float = 0f,
    val cropR: Float = 0f,
    val cropB: Float = 0f,
    /** Раскладки групп, в которые входит слой: "id группы=параметры|...", см. [Layouts]. */
    val lay: String = "",
    /** Отступы и вес слоя (или его группы) в раскладке: "id=параметры|...", см. [Layouts]. */
    val mar: String = "",
    /** Толщина самой фигуры или значка: больше 0 - жирнее, меньше 0 - тоньше (в единицах документа). */
    val thicken: Float = 0f,
    /** Концы линий обводки: 0 обрезанные, 1 круглые, 2 квадратные. */
    val cap: Int = 0,
    /** Стыки линий: 0 острые, 1 круглые, 2 срезанные. */
    val join: Int = 0,
    /** Пунктир обводки: длина штриха (0 - сплошная) и промежутка. */
    val dash: Float = 0f,
    val dashGap: Float = 0f,
    /** Режим наложения: 0 обычный, 1 умножение, 2 экран, 3 перекрытие, 4 темнее, 5 светлее, 6 разница. */
    val blend: Int = 0,
    /** Зацикленная анимация слоя, см. [looped]: 0 нет, 1 вращение, 2 пульс, 3 прыжок, 4 затухание, 5 рост по высоте. */
    val loop: Int = 0,
    val loopMs: Int = 1000,
    /** Сдвиг фазы (0..1): у соседних слоёв даёт волну. */
    val loopPhase: Float = 0f,
) {
    val hasCrop: Boolean get() = cropL > 0.001f || cropT > 0.001f || cropR > 0.001f || cropB > 0.001f
    val hasImageAdjust: Boolean get() = imgFilter != 0 || imgBright != 0f || imgContrast != 1f || imgSat != 1f || imgHue != 0f
    /** Маской может быть только фигура, прямоугольник, эллипс или контур. */
    val canMask: Boolean get() = kind == NodeKind.RECT || kind == NodeKind.ELLIPSE || kind == NodeKind.SHAPE || kind == NodeKind.PATH
    val isMask: Boolean get() = mask && canMask

    val hasShadow: Boolean get() = shadowBlur > 0.5f && (kind == NodeKind.RECT || kind == NodeKind.ELLIPSE || kind == NodeKind.SHAPE || kind == NodeKind.PATH || kind == NodeKind.IMAGE)
    val hasGradient: Boolean get() = gradKind != 0 && (kind == NodeKind.RECT || kind == NodeKind.ELLIPSE || kind == NodeKind.SHAPE || kind == NodeKind.PATH)

    val cx: Float get() = x + w / 2f
    val cy: Float get() = y + h / 2f

    val hasCorners: Boolean get() = cTL >= 0f || cTR >= 0f || cBR >= 0f || cBL >= 0f

    /** Радиусы углов TL, TR, BR, BL; смежные углы вместе не больше стороны (правило CSS). */
    fun radii(): FloatArray {
        val r = floatArrayOf(
            if (cTL >= 0f) cTL else corner, if (cTR >= 0f) cTR else corner,
            if (cBR >= 0f) cBR else corner, if (cBL >= 0f) cBL else corner,
        ).map { min(it, 4000f) }
        var f = 1f
        fun lim(side: Float, a: Float, b: Float) { if (a + b > side && a + b > 0f) f = min(f, side / (a + b)) }
        lim(w, r[0], r[1]); lim(w, r[3], r[2]); lim(h, r[0], r[3]); lim(h, r[1], r[2])
        return floatArrayOf(r[0] * f, r[1] * f, r[2] * f, r[3] * f)
    }

    /** Один радиус для расчётов, которым нужен круг (стекло): средний. */
    fun uniformRadius(): Float = if (hasCorners) radii().average().toFloat() else min(corner, min(w, h) / 2f)

    /** Контур скруглённого прямоугольника в виде SVG path (до поворота). */
    fun roundRectSvg(fmt: (Float) -> String): String {
        val q = radii()
        val x0 = x; val y0 = y; val x1 = x + w; val y1 = y + h
        return "M ${fmt(x0 + q[0])} ${fmt(y0)} L ${fmt(x1 - q[1])} ${fmt(y0)} A ${fmt(q[1])} ${fmt(q[1])} 0 0 1 ${fmt(x1)} ${fmt(y0 + q[1])} " +
            "L ${fmt(x1)} ${fmt(y1 - q[2])} A ${fmt(q[2])} ${fmt(q[2])} 0 0 1 ${fmt(x1 - q[2])} ${fmt(y1)} " +
            "L ${fmt(x0 + q[3])} ${fmt(y1)} A ${fmt(q[3])} ${fmt(q[3])} 0 0 1 ${fmt(x0)} ${fmt(y1 - q[3])} " +
            "L ${fmt(x0)} ${fmt(y0 + q[0])} A ${fmt(q[0])} ${fmt(q[0])} 0 0 1 ${fmt(x0 + q[0])} ${fmt(y0)} Z"
    }

    /** Ограничивающий прямоугольник с учётом поворота. */
    fun bounds(): Box {
        if (rotation == 0f) return Box(x, y, x + w, y + h)
        val pts = corners()
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE
        var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (i in 0 until 4) {
            l = min(l, pts[i * 2]); r = max(r, pts[i * 2]); t = min(t, pts[i * 2 + 1]); b = max(b, pts[i * 2 + 1])
        }
        return Box(l, t, r, b)
    }

    /** 4 угла (tl, tr, br, bl) как x0,y0,x1,y1,... в координатах документа. */
    fun corners(): FloatArray {
        val out = FloatArray(8)
        val hx = w / 2f; val hy = h / 2f
        val xs = floatArrayOf(-hx, hx, hx, -hx)
        val ys = floatArrayOf(-hy, -hy, hy, hy)
        for (i in 0 until 4) {
            val p = rotate(xs[i], ys[i], rotation)
            out[i * 2] = cx + p.first; out[i * 2 + 1] = cy + p.second
        }
        return out
    }

    /** Попадает ли точка документа в слой (с запасом [pad]). */
    fun contains(px: Float, py: Float, pad: Float = 0f): Boolean {
        val p = rotate(px - cx, py - cy, -rotation)
        return abs(p.first) <= w / 2f + pad && abs(p.second) <= h / 2f + pad
    }
}

data class Box(val l: Float, val t: Float, val r: Float, val b: Float) {
    val w: Float get() = r - l
    val h: Float get() = b - t
    val cx: Float get() = (l + r) / 2f
    val cy: Float get() = (t + b) / 2f
    fun union(o: Box) = Box(min(l, o.l), min(t, o.t), max(r, o.r), max(b, o.b))
    fun offset(dx: Float, dy: Float) = Box(l + dx, t + dy, r + dx, b + dy)
}

data class Project(
    val id: String,
    val name: String,
    val width: Float,
    val height: Float,
    val background: Int,
    val nodes: List<Node>,
    val created: Long,
    val updated: Long,
    val tone: Tone = Tone.Baseline,
    /** Токен цвета фона листа (-1 - обычный цвет). */
    val bgToken: Int = -1,
    /** Экраны проекта. Пусто - один экран, его слои лежат в [nodes]. Иначе [nodes] - копия слоёв активного экрана. */
    val pages: List<Page> = emptyList(),
    val activePage: Int = 0,
    /** Стекло в этом проекте: -1 - как в настройках приложения, 0 авто, 1 шейдер, 2 упрощённое, 3 только размытие. */
    val glassMode: Int = -1,
    /** Анимация (ключевые кадры) поверх слоёв. */
    val motion: github.qwenz.vexel.anim.MotionData = github.qwenz.vexel.anim.MotionData(),
    /** Стиль проекта (см. [ProjectStyle]): пусто - без стиля, "ios" или "md3". */
    val style: String = "",
) {
    /** Все экраны проекта как самостоятельные проекты (для экспорта). Размер и фон у экранов общие. */
    fun pageProjects(): List<Project> =
        if (pages.size < 2) listOf(this)
        else pages.map { pg -> copy(name = "$name-${pg.name}", nodes = pg.nodes, pages = emptyList(), activePage = 0) }
}

/** Экран (артборд) проекта. */
data class Page(
    val id: String, val name: String, val nodes: List<Node>,
    /** Переход от этого экрана к следующему в видео: id из [github.qwenz.vexel.render.Transitions], пусто - как выбрано для всего видео. */
    val transition: String = "",
    /** Длительность этого перехода, мс; 0 - общая из настроек видео. */
    val transitionMs: Int = 0,
)

fun rotate(x: Float, y: Float, degrees: Float): Pair<Float, Float> {
    if (degrees == 0f) return x to y
    val a = Math.toRadians(degrees.toDouble())
    val c = cos(a).toFloat(); val s = sin(a).toFloat()
    return (x * c - y * s) to (x * s + y * c)
}

fun newId(): String = java.util.UUID.randomUUID().toString().replace("-", "").take(10)

/** Измерение текста подставляется на Android (Paint); здесь - грубая оценка для тестов. */
object TextMetrics {
    var widthOf: (text: String, size: Float, weight: Int, font: String) -> Float =
        { s, size, _, _ -> s.length * size * 0.55f }

    fun size(text: String, fontSize: Float, weight: Int, font: String = ""): Pair<Float, Float> {
        val lines = text.split('\n')
        val w = lines.maxOf { widthOf(it, fontSize, weight, font) }
        return max(1f, w) to max(1f, lines.size * fontSize * 1.25f)
    }
}

/** Одна строка раскладки: текст, отступ слева внутри слоя и середина строки от верха слоя. */
class TextLine(val text: String, val dx: Float, val cy: Float)

/** Итог раскладки текстового слоя: размер шрифта (мог уменьшиться), строки и размер самого текста. */
class TextLaid(val size: Float, val lines: List<TextLine>, val contentW: Float, val contentH: Float)

/**
 * Раскладка текста по рамке слоя. Ширина зафиксирована - строки переносятся по словам (длинное слово режется по буквам).
 * Высота зафиксирована - шрифт уменьшается, пока текст не влезет. Выравнивание действует внутри рамки.
 * Результат кэшируется: рисуется каждый кадр.
 */
object TextLayout {
    const val LINE = 1.25f
    private const val MIN_SIZE = 4f

    private data class Key(
        val text: String, val size: Float, val weight: Int, val font: String,
        val w: Float, val h: Float, val fixW: Boolean, val fixH: Boolean, val ta: Int, val va: Int,
    )

    private val cache = object : LinkedHashMap<Key, TextLaid>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, TextLaid>?) = size > 256
    }

    fun wrap(text: String, size: Float, weight: Int, font: String, maxW: Float): List<String> {
        fun wd(s: String) = TextMetrics.widthOf(s, size, weight, font)
        val out = ArrayList<String>()
        for (para in text.split('\n')) {
            var cur = ""
            for (word in para.split(' ')) {
                val cand = if (cur.isEmpty()) word else "$cur $word"
                if (wd(cand) <= maxW) { cur = cand; continue }
                if (cur.isNotEmpty()) { out += cur; cur = "" }
                var w = word
                while (w.length > 1 && wd(w) > maxW) {
                    var k = w.length - 1
                    while (k > 1 && wd(w.substring(0, k)) > maxW) k--
                    out += w.substring(0, k)
                    w = w.substring(k)
                }
                cur = w
            }
            out += cur
        }
        return out
    }

    fun layout(n: Node): TextLaid {
        val key = Key(n.text, n.fontSize, n.weight, n.font, n.w, n.h, n.fixW, n.fixH, n.textAlign, n.textVAlign)
        synchronized(cache) { cache[key] }?.let { return it }
        var size = n.fontSize
        fun linesAt(s: Float) = if (n.fixW) wrap(n.text, s, n.weight, n.font, n.w) else n.text.split('\n')
        var lines = linesAt(size)
        if (n.fixH) {
            var guard = 0
            while (lines.size * size * LINE > n.h && size > MIN_SIZE && guard++ < 60) {
                size = max(MIN_SIZE, size * 0.94f)
                lines = linesAt(size)
            }
        }
        val widths = lines.map { TextMetrics.widthOf(it, size, n.weight, n.font) }
        val contentW = max(1f, widths.maxOrNull() ?: 1f)
        val contentH = max(1f, lines.size * size * LINE)
        val boxW = if (n.fixW) n.w else contentW
        val boxH = if (n.fixH) n.h else contentH
        val top = when (n.textVAlign) { 1 -> (boxH - contentH) / 2f; 2 -> boxH - contentH; else -> 0f }
        val placed = lines.mapIndexed { i, t ->
            val dx = when (n.textAlign) { 1 -> (boxW - widths[i]) / 2f; 2 -> boxW - widths[i]; else -> 0f }
            TextLine(t, dx, top + (i + 0.5f) * size * LINE)
        }
        val laid = TextLaid(size, placed, contentW, contentH)
        synchronized(cache) { cache[key] = laid }
        return laid
    }
}

/** Пересчитывает размер текстового слоя: сам (по тексту) или по зафиксированной ширине/высоте. */
fun Node.withTextSize(): Node {
    if (kind != NodeKind.TEXT) return this
    if (!fixW && !fixH) {
        val (nw, nh) = TextMetrics.size(text, fontSize, weight, font)
        return copy(w = nw * txs, h = nh * tys)
    }
    val laid = TextLayout.layout(this)
    return copy(w = if (fixW) w else laid.contentW, h = if (fixH) h else laid.contentH)
}

/** Слою нужен фон под ним: размытие или 'жидкое стекло'. */
/** Копия слоёв, увеличенных в [k] раз относительно точки ([ox], [oy]): размеры, шрифт, обводка, скругление, тень. */
fun List<Node>.scaledBy(k: Float, ox: Float, oy: Float): List<Node> {
    if (k == 1f) return this
    return map { n ->
        var r = n.copy(
            x = ox + (n.x - ox) * k, y = oy + (n.y - oy) * k, w = n.w * k, h = n.h * k,
            strokeWidth = n.strokeWidth * k, fontSize = n.fontSize * k, textTok = 0f,
            corner = if (n.corner in 0f..4000f) n.corner * k else n.corner,
            cTL = if (n.cTL in 0f..4000f) n.cTL * k else n.cTL, cTR = if (n.cTR in 0f..4000f) n.cTR * k else n.cTR,
            cBR = if (n.cBR in 0f..4000f) n.cBR * k else n.cBR, cBL = if (n.cBL in 0f..4000f) n.cBL * k else n.cBL,
            pressCorner = if (n.pressCorner in 0f..4000f) n.pressCorner * k else n.pressCorner,
            thicken = n.thicken * k, dash = n.dash * k, dashGap = n.dashGap * k,
            shadowBlur = n.shadowBlur * k, shadowDx = n.shadowDx * k, shadowDy = n.shadowDy * k,
            blur = n.blur * k, softBlur = n.softBlur * k,
            lay = Layouts.scaleSpecs(n.lay, k, ox, oy), mar = Layouts.scaleMars(n.mar, k),
        )
        if (n.kind == NodeKind.TEXT) r = r.withTextSize().let { t -> t.copy(x = r.x, y = r.y, w = r.w, h = r.h) }
        r
    }
}

fun Node.wantsBackdrop(): Boolean = kind != NodeKind.TEXT && (blur > 0.5f || liquid > 0.01f)

/**
 * Радиус размытия фона под слоем: свой; у 'жидкого стекла' без размытия - небольшой в упрощённом исполнении
 * и 2 (как у библиотеки) в исполнении с преломлением ([clear]).
 */
fun Node.backdropBlur(clear: Boolean = false): Float = if (blur > 0.5f) blur else if (liquid > 0.01f) (if (clear) 2f else 3f) else 0f

fun boundsOf(nodes: List<Node>): Box? {
    var res: Box? = null
    for (n in nodes) res = res?.union(n.bounds()) ?: n.bounds()
    return res
}

/** Пометить слой ролью для режима 'Играть'. */
fun Node.w(role: String): Node = copy(widget = role)

/** Все группы слоя от внешней к внутренней (последняя - [Node.group], она определяет роль компонента в игре). */
val Node.levels: List<String>
    get() = if (outer.isEmpty()) (if (group.isEmpty()) emptyList() else listOf(group))
    else outer.split('/').filter { it.isNotEmpty() } + (if (group.isEmpty()) emptyList() else listOf(group))

/** Самая внешняя группа слоя или пустая строка. */
val Node.topGroup: String get() = levels.firstOrNull().orEmpty()

/**
 * Скругления при смене размера слоя: ВСЕ радиусы (общий, каждого угла, при нажатии) растут и уменьшаются вместе с размером,
 * как масштаб по короткой стороне. Радиус сначала обрезается до половины короткой стороны, поэтому 'таблетка' остаётся таблеткой.
 * 'Full' (очень большие значения) и 'как у общего' (-1) не трогаются; выбранный токен [Node.cornerTok] остаётся подсвеченным.
 */
fun Node.withScaledCorners(nw: Float, nh: Float): Node {
    val oldS = min(w, h)
    val newS = min(nw, nh)
    if (oldS <= 0f || newS <= 0f || abs(newS - oldS) < 1e-4f) return this
    val k = newS / oldS
    val cap = oldS / 2f
    fun sc(v: Float) = if (v in 0f..4000f) min(v, cap) * k else v
    // у выбранного токена радиус считается заново от нового размера, а не наследуется от старого
    val c = if (cornerTok > 0f) cornerTok * newS / CORNER_REF else sc(corner)
    return copy(corner = c, cTL = sc(cTL), cTR = sc(cTR), cBR = sc(cBR), cBL = sc(cBL), pressCorner = sc(pressCorner))
}

/**
 * Применяет токен скругления [v] (номинал MD3 в dp): радиус = токен x (короткая сторона / [CORNER_REF]). Радиус не больше
 * половины короткой стороны, и пока токен выбран, он пересчитывается при каждой смене размера. 'Full' (>= 9000) остаётся полной округлостью.
 */
fun Node.withCornerToken(v: Float): Node =
    if (v >= 9000f || v <= 0f) copy(corner = v, cornerTok = 0f)
    else copy(corner = min(v * min(w, h) / CORNER_REF, min(w, h) / 2f), cornerTok = v)
