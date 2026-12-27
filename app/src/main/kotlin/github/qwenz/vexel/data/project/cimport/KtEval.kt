package github.qwenz.vexel.data.project.cimport

import github.qwenz.vexel.data.Tok

/** Значение переменной: токены выражения и окружение, в котором оно записано (без захвата имён при вставке функций). */
internal class KV(val toks: List<KT>, val env: Env?)

internal class Env(val parent: Env? = null) {
    val vars = HashMap<String, KV>()
    fun get(n: String): KV? = vars[n] ?: parent?.get(n)
    fun put(n: String, toks: List<KT>, scope: Env?) { vars[n] = KV(toks, scope) }
    fun child() = Env(this)
}

/** Цвет: либо готовый ARGB, либо токен схемы (тогда цвет берётся из тона проекта); [alpha] множится на оба. */
internal class Paint(val argb: Int, val tok: Int = -1, val alpha: Float = 1f)

/** Углы в dp: левый верхний, правый верхний, правый нижний, левый нижний. [FULL] - полная округлость. */
internal class Shp(val tl: Float, val tr: Float, val br: Float, val bl: Float) {
    val uniform: Boolean get() = tl == tr && tr == br && br == bl
    companion object {
        const val FULL = 9999f
        fun all(v: Float) = Shp(v, v, v, v)
    }
}

/** Выравнивание: столбец и строка сетки 3x3 (-1 - не задано). */
internal class Al(val col: Int = -1, val row: Int = -1)

/** [main]: 0 - к началу, 1 - по центру, 2 - к концу, 3 - space-between, 4 - space-around, 5 - space-evenly. */
internal class Arr(val spacing: Float, val main: Int)

internal class TStyle(var size: Float? = null, var weight: Int? = null, var lineH: Float? = null, var color: Paint? = null, var align: Int? = null)

internal class Grad(val c1: Paint, val c2: Paint, val angle: Float, val radial: Boolean)

internal sealed class ModEl
internal class MPad(val l: Float, val t: Float, val r: Float, val b: Float) : ModEl()
internal class MSize(val w: Float?, val h: Float?) : ModEl()
internal class MFill(val fw: Float?, val fh: Float?) : ModEl()
internal class MBound(val minW: Float?, val maxW: Float?, val minH: Float?, val maxH: Float?) : ModEl()
internal class MAspect(val r: Float) : ModEl()
internal class MBg(val paint: Paint?, val shape: Shp?, val grad: Grad?) : ModEl()
internal class MBorder(val w: Float, val paint: Paint?, val shape: Shp?) : ModEl()
internal class MClip(val shape: Shp?) : ModEl()
internal class MShadow(val elev: Float, val shape: Shp?) : ModEl()
internal class MOffset(val x: Float, val y: Float) : ModEl()
internal class MAlpha(val a: Float) : ModEl()
internal class MRotate(val deg: Float) : ModEl()

internal class ModSet {
    val chain = ArrayList<ModEl>()
    var weight = 0f
    var weightFill = true
    var al = Al()
    var click = false
    var matchParent = false
    var scroll = false
}

internal fun argOf(args: List<KArg>, name: String, pos: Int = -1): List<KT>? {
    args.firstOrNull { it.name == name }?.let { return it.v }
    if (pos >= 0) return args.filter { it.name == null }.getOrNull(pos)?.v
    return null
}

internal object Roles {
    val tok: Map<String, Int> = mapOf(
        "primary" to Tok.PRIMARY, "onPrimary" to Tok.ON_PRIMARY, "primaryContainer" to Tok.PRIMARY_CONTAINER,
        "onPrimaryContainer" to Tok.ON_PRIMARY_CONTAINER, "primaryVariant" to Tok.PRIMARY_CONTAINER,
        "secondary" to Tok.SECONDARY, "onSecondary" to Tok.ON_PRIMARY, "secondaryContainer" to Tok.SECONDARY_CONTAINER,
        "onSecondaryContainer" to Tok.ON_SECONDARY_CONTAINER, "secondaryVariant" to Tok.SECONDARY_CONTAINER,
        "tertiary" to Tok.TERTIARY, "onTertiary" to Tok.ON_PRIMARY, "tertiaryContainer" to Tok.TERTIARY_CONTAINER,
        "onTertiaryContainer" to Tok.ON_TERTIARY_CONTAINER,
        "error" to Tok.ERROR, "onError" to Tok.ON_PRIMARY, "errorContainer" to Tok.ERROR_CONTAINER, "onErrorContainer" to Tok.ON_PRIMARY_CONTAINER,
        "surface" to Tok.SURFACE, "background" to Tok.SURFACE, "surfaceDim" to Tok.SURFACE_LOW, "surfaceBright" to Tok.SURFACE_HIGH,
        "surfaceContainerLowest" to Tok.SURFACE_LOW, "surfaceContainerLow" to Tok.SURFACE_LOW, "surfaceContainer" to Tok.SURFACE_CONTAINER,
        "surfaceContainerHigh" to Tok.SURFACE_HIGH, "surfaceContainerHighest" to Tok.SURFACE_HIGHEST, "surfaceVariant" to Tok.SURFACE_HIGHEST,
        "onSurface" to Tok.ON_SURFACE, "onBackground" to Tok.ON_SURFACE, "onSurfaceVariant" to Tok.ON_SURFACE_VARIANT,
        "outline" to Tok.OUTLINE, "outlineVariant" to Tok.OUTLINE_VARIANT, "inverseSurface" to Tok.INVERSE_SURFACE,
        "inverseOnSurface" to Tok.SURFACE, "inversePrimary" to Tok.PRIMARY_CONTAINER, "surfaceTint" to Tok.PRIMARY,
    )

    val named: Map<String, Int> = mapOf(
        "Red" to 0xFFFF0000.toInt(), "Green" to 0xFF00FF00.toInt(), "Blue" to 0xFF0000FF.toInt(), "Black" to 0xFF000000.toInt(),
        "White" to 0xFFFFFFFF.toInt(), "Gray" to 0xFF888888.toInt(), "DarkGray" to 0xFF444444.toInt(), "LightGray" to 0xFFCCCCCC.toInt(),
        "Yellow" to 0xFFFFFF00.toInt(), "Cyan" to 0xFF00FFFF.toInt(), "Magenta" to 0xFFFF00FF.toInt(), "Transparent" to 0,
    )

    /** Шкала текста Material 3: размер, насыщенность, высота строки. */
    val typo: Map<String, Triple<Float, Int, Float>> = mapOf(
        "displayLarge" to Triple(57f, 400, 64f), "displayMedium" to Triple(45f, 400, 52f), "displaySmall" to Triple(36f, 400, 44f),
        "headlineLarge" to Triple(32f, 400, 40f), "headlineMedium" to Triple(28f, 400, 36f), "headlineSmall" to Triple(24f, 400, 32f),
        "titleLarge" to Triple(22f, 400, 28f), "titleMedium" to Triple(16f, 500, 24f), "titleSmall" to Triple(14f, 500, 20f),
        "bodyLarge" to Triple(16f, 400, 24f), "bodyMedium" to Triple(14f, 400, 20f), "bodySmall" to Triple(12f, 400, 16f),
        "labelLarge" to Triple(14f, 500, 20f), "labelMedium" to Triple(12f, 500, 16f), "labelSmall" to Triple(11f, 500, 16f),
        // Material 2
        "h1" to Triple(96f, 300, 112f), "h2" to Triple(60f, 300, 72f), "h3" to Triple(48f, 400, 56f), "h4" to Triple(34f, 400, 36f),
        "h5" to Triple(24f, 400, 32f), "h6" to Triple(20f, 500, 24f), "subtitle1" to Triple(16f, 400, 24f), "subtitle2" to Triple(14f, 500, 24f),
        "body1" to Triple(16f, 400, 24f), "body2" to Triple(14f, 400, 20f), "button" to Triple(14f, 500, 16f), "caption" to Triple(12f, 400, 16f),
        "overline" to Triple(10f, 400, 16f),
    )

    /** Шкала скруглений M3: 0 / 4 / 8 / 12 / 16 / 20 / 28 / 32 / 48 / full (20, 32 и 48 появились в Expressive). */
    val shapes: Map<String, Float> = mapOf(
        "none" to 0f, "extraSmall" to 4f, "small" to 8f, "medium" to 12f, "large" to 16f, "largeIncreased" to 20f,
        "extraLarge" to 28f, "extraLargeIncreased" to 32f, "extraExtraLarge" to 48f, "full" to Shp.FULL,
        "None" to 0f, "ExtraSmall" to 4f, "Small" to 8f, "Medium" to 12f, "Large" to 16f, "LargeIncreased" to 20f,
        "ExtraLarge" to 28f, "ExtraLargeIncreased" to 32f, "ExtraExtraLarge" to 48f, "Full" to Shp.FULL,
    )

    val weights: Map<String, Int> = mapOf(
        "Thin" to 100, "ExtraLight" to 200, "Light" to 300, "Normal" to 400, "Medium" to 500,
        "SemiBold" to 600, "Bold" to 700, "ExtraBold" to 800, "Black" to 900,
    )

    /** Положение в сетке 3x3 и по одной оси. */
    val aligns: Map<String, Al> = mapOf(
        "TopStart" to Al(0, 0), "TopCenter" to Al(1, 0), "TopEnd" to Al(2, 0),
        "CenterStart" to Al(0, 1), "Center" to Al(1, 1), "CenterEnd" to Al(2, 1),
        "BottomStart" to Al(0, 2), "BottomCenter" to Al(1, 2), "BottomEnd" to Al(2, 2),
        "Start" to Al(0, -1), "CenterHorizontally" to Al(1, -1), "End" to Al(2, -1),
        "Top" to Al(-1, 0), "CenterVertically" to Al(-1, 1), "Bottom" to Al(-1, 2),
    )

    val arrMain: Map<String, Int> = mapOf(
        "Start" to 0, "Top" to 0, "Center" to 1, "End" to 2, "Bottom" to 2,
        "SpaceBetween" to 3, "SpaceAround" to 4, "SpaceEvenly" to 5,
    )

    /** Название на английском для слоя: homeWork -> home_work (имя файла в наборе иконок). */
    fun snake(s: String): String {
        val sb = StringBuilder()
        for ((i, c) in s.withIndex()) {
            if (c.isUpperCase() && i > 0) sb.append('_')
            sb.append(c.lowercaseChar())
        }
        return sb.toString()
    }

    /** Имя из идентификатора для подписи: some_name / someName -> Some name. */
    fun human(s: String): String {
        val sp = snake(s).replace('_', ' ').trim()
        return sp.replaceFirstChar { it.uppercaseChar() }
    }
}

/** Вычисление значений из токенов: числа, цвета, формы, строки, модификаторы. Всё, что не удалось, возвращает null. */
internal class Ev(val env: Env, private val depth: Int = 0) {
    private val stateFns = setOf(
        "remember", "rememberSaveable", "mutableStateOf", "mutableIntStateOf", "mutableFloatStateOf",
        "mutableDoubleStateOf", "mutableLongStateOf", "derivedStateOf",
    )

    fun lookup(name: String): KV? = if (depth > 30) null else env.get(name)
    fun sub(kv: KV): Ev = Ev(kv.env ?: env, depth + 1)

    /** remember { mutableStateOf(X) } -> X. */
    fun unwrap(ts: List<KT>): List<KT> {
        var cur = ts
        for (g in 0 until 6) {
            val h = cur.firstOrNull() ?: return cur
            if (h.k != 'i' || h.s !in stateFns) return cur
            if (h.s.startsWith("remember") || h.s == "derivedStateOf") {
                val brace = cur.indexOfFirst { it.isP("{") }
                if (brace >= 0) { cur = cur.subList(brace + 1, matchClose(cur, brace)); continue }
            }
            val open = cur.indexOfFirst { it.isP("(") }
            if (open < 0) return cur
            val inner = cur.subList(open + 1, matchClose(cur, open))
            val first = KtParse.args(inner).firstOrNull { it.name == null }?.v ?: return cur
            cur = first
        }
        return cur
    }

    private fun deref(ts: List<KT>): Pair<List<KT>, Ev>? {
        val t0 = ts.firstOrNull() ?: return null
        if (t0.k != 'i') return null
        val ok = ts.size == 1 || (ts.size == 3 && ts[1].isP(".") && ts[2].isI("value"))
        if (!ok) return member(ts)
        val kv = lookup(t0.s) ?: return null
        return unwrap(kv.toks) to sub(kv)
    }

    /** `item.label`, где item связан с вызовом конструктора TabItem(...): берём соответствующий аргумент. */
    fun member(ts: List<KT>): Pair<List<KT>, Ev>? {
        if (ts.size != 3 || ts[0].k != 'i' || !ts[1].isP(".") || ts[2].k != 'i') return null
        var ev: Ev = this
        var kv = lookup(ts[0].s) ?: return null
        for (g in 0 until 10) {
            val u = ev.unwrap(kv.toks)
            val arg = Cls.project(u, ts[2].s)
            if (arg != null) return ev.unwrap(arg) to ev.sub(kv)
            if (u.size == 1 && u[0].k == 'i') {
                val e2 = ev.sub(kv)
                kv = e2.lookup(u[0].s) ?: return null
                ev = e2
            } else return null
        }
        return null
    }

    /** Переменная с продолжением (colors.primary, shapes.medium): подставляем её выражение. */
    private fun subst(ts: List<KT>): Pair<List<KT>, Ev>? {
        val t0 = ts.firstOrNull() ?: return null
        if (t0.k != 'i' || ts.size < 3 || !ts[1].isP(".")) return null
        val kv = lookup(t0.s) ?: return null
        return (kv.toks + ts.subList(1, ts.size)) to sub(kv)
    }

    // ------------------------------------------------------------------ числа

    private class NumP(val ts: List<KT>, val ev: Ev) {
        var i = 0
        var fail = false
        fun end() = i >= ts.size
        fun sum(): Float {
            var v = term()
            while (!end() && (ts[i].isP("+") || ts[i].isP("-"))) {
                val op = ts[i].s; i++
                val r = term()
                v = if (op == "+") v + r else v - r
            }
            return v
        }
        fun term(): Float {
            var v = unary()
            while (!end() && (ts[i].isP("*") || ts[i].isP("/") || ts[i].isP("%"))) {
                val op = ts[i].s; i++
                val r = unary()
                v = when (op) {
                    "*" -> v * r
                    "/" -> if (r == 0f) { fail = true; 0f } else v / r
                    else -> if (r == 0f) { fail = true; 0f } else v % r
                }
            }
            return v
        }
        fun unary(): Float {
            if (!end() && ts[i].isP("-")) { i++; return -unary() }
            if (!end() && ts[i].isP("+")) { i++; return unary() }
            return post(prim())
        }
        fun prim(): Float {
            if (end()) { fail = true; return 0f }
            val t = ts[i]
            if (t.k == 'n') { i++; return parseNum(t.s) }
            if (t.isP("(")) {
                val c = matchClose(ts, i)
                val inner = NumP(ts.subList(i + 1, c), ev)
                val v = inner.sum()
                if (inner.fail || !inner.end()) fail = true
                i = c + 1
                return v
            }
            if (t.k == 'i') {
                if ((t.s == "Dp" || t.s == "TextUnit") && ts.getOrNull(i + 1)?.isP("(") == true) {
                    val c = matchClose(ts, i + 1)
                    val r = ev.num(ts.subList(i + 2, c))
                    i = c + 1
                    if (r == null) fail = true
                    return r ?: 0f
                }
                if (t.s == "Dp" && ts.getOrNull(i + 1)?.isP(".") == true) {
                    val nm = ts.getOrNull(i + 2)?.s
                    i += 3
                    return when (nm) { "Hairline" -> 1f; "Infinity" -> Float.POSITIVE_INFINITY; else -> { fail = true; 0f } }
                }
                val kv = ev.lookup(t.s)
                i++
                if (kv != null) {
                    val r = ev.sub(kv).num(kv.toks)
                    if (r == null) fail = true
                    return r ?: 0f
                }
            }
            fail = true
            i++
            return 0f
        }
        fun post(v: Float): Float {
            while (i + 1 < ts.size && ts[i].isP(".") && ts[i + 1].k == 'i') {
                when (ts[i + 1].s) {
                    "dp", "sp", "px", "value", "toFloat", "toInt", "toDouble", "toLong", "coerceAtLeast", "coerceAtMost", "coerceIn" -> {}
                    else -> { fail = true; return v }
                }
                i += 2
                if (i < ts.size && ts[i].isP("(")) i = matchClose(ts, i) + 1
            }
            return v
        }
    }

    companion object {
        fun parseNum(s: String): Float {
            var x = s
            if (x.startsWith("0x") || x.startsWith("0X")) {
                val h = x.substring(2).trimEnd('L', 'l', 'u', 'U')
                return (h.toLongOrNull(16) ?: 0L).toFloat()
            }
            x = x.trimEnd('f', 'F', 'L')
            return x.toFloatOrNull() ?: 0f
        }
    }

    fun num(ts0: List<KT>): Float? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        val p = NumP(ts, this)
        val v = p.sum()
        return if (p.fail || !p.end()) null else v
    }

    // ------------------------------------------------------------------ цвета

    private fun lastCopy(ts: List<KT>): Int {
        var d = 0
        var res = -1
        for (i in ts.indices) {
            val t = ts[i]
            if (t.k == 'p') {
                if (t.s == "(" || t.s == "[" || t.s == "{") d++ else if (t.s == ")" || t.s == "]" || t.s == "}") d--
            }
            if (d == 0 && i > 0 && t.isI("copy") && ts[i - 1].isP(".") && ts.getOrNull(i + 1)?.isP("(") == true) res = i
        }
        return res
    }

    fun color(ts0: List<KT>): Paint? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        val ci = lastCopy(ts)
        if (ci > 0) {
            val base = color(ts.subList(0, ci - 1)) ?: return null
            val c = matchClose(ts, ci + 1)
            val a = KtParse.args(ts.subList(ci + 2, c))
            val av = argOf(a, "alpha", 0)?.let { num(it) } ?: return base
            return Paint(base.argb, base.tok, base.alpha * av)
        }
        deref(ts)?.let { (t, e) -> return e.color(t) }
        subst(ts)?.let { (t, e) -> return e.color(t) }
        val h = ts[0]
        if (h.isI("Color") && ts.getOrNull(1)?.isP("(") == true) {
            val c = matchClose(ts, 1)
            val a = KtParse.args(ts.subList(2, c))
            val pos = a.filter { it.name == null }
            val first = a.firstOrNull { it.name == null || it.name == "value" }?.v
            if (first != null && first.size == 1 && first[0].k == 'n' && first[0].s.startsWith("0x") && a.size == 1) {
                val v = parseNum(first[0].s).toLong()
                val argb = if (v <= 0xFFFFFFL) (0xFF000000L or v) else v
                return Paint(argb.toInt())
            }
            val comps = listOf("red", "green", "blue", "alpha").mapIndexed { i, nm -> argOf(a, nm, if (i < pos.size) i else -1) }
            val nums = comps.map { it?.let { v -> num(v) } }
            if (nums[0] != null && nums[1] != null && nums[2] != null) {
                val anyFloat = comps.take(3).any { v -> v != null && v.any { t -> t.k == 'n' && (t.s.contains('.') || t.s.endsWith("f")) } }
                fun ch(v: Float) = (if (anyFloat) v * 255f else v).toInt().coerceIn(0, 255)
                val al = nums[3]?.let { (if (anyFloat) it * 255f else it).toInt().coerceIn(0, 255) } ?: 255
                return Paint((al shl 24) or (ch(nums[0]!!) shl 16) or (ch(nums[1]!!) shl 8) or ch(nums[2]!!))
            }
            if (first != null) {
                val v = num(first)
                if (v != null) return Paint(v.toLong().toInt())
            }
            return null
        }
        if (h.isI("Color") && ts.getOrNull(1)?.isP(".") == true) {
            val nm = ts.getOrNull(2)?.s
            return Roles.named[nm]?.let { Paint(it) }
        }
        val ix = ts.indexOfFirst { it.isI("colorScheme") || it.isI("colors") }
        if (ix >= 0 && ts.getOrNull(ix + 1)?.isP(".") == true) {
            val role = ts.getOrNull(ix + 2)?.s ?: return null
            if (role == "scrim") return Paint(0xFF000000.toInt(), -1, 0.32f)
            return Roles.tok[role]?.let { Paint(0, it) }
        }
        return null
    }

    fun grad(ts0: List<KT>): Grad? {
        val ts = unwrap(ts0)
        deref(ts)?.let { (t, e) -> return e.grad(t) }
        if (ts.size < 4 || !ts[0].isI("Brush") || !ts[1].isP(".") || ts.getOrNull(3)?.isP("(") != true) return null
        val kind = ts[2].s
        val c = matchClose(ts, 3)
        val a = KtParse.args(ts.subList(4, c))
        val colors = ArrayList<Paint>()
        fun collect(v: List<KT>) {
            if (v.firstOrNull()?.isI("listOf") == true || v.firstOrNull()?.isI("arrayOf") == true) {
                val oc = matchClose(v, 1)
                for (x in KtParse.args(v.subList(2, oc))) collectOne(x.v, colors)
            } else collectOne(v, colors)
        }
        val named = a.firstOrNull { it.name == "colors" }
        if (named != null) collect(named.v) else for (x in a.filter { it.name == null }) collect(x.v)
        if (colors.size < 2) return null
        val angle = when (kind) { "verticalGradient" -> 90f; "horizontalGradient" -> 0f; else -> 45f }
        return Grad(colors.first(), colors.last(), angle, kind == "radialGradient")
    }

    private fun collectOne(v: List<KT>, out: MutableList<Paint>) {
        // 0f to Color(...) - берём часть после to
        val to = v.indexOfFirst { it.isI("to") }
        val tail = if (to >= 0) v.subList(to + 1, v.size) else v
        color(tail)?.let { out.add(it) }
    }

    // ------------------------------------------------------------------ формы

    private fun corner(v: List<KT>): Float? {
        if (v.isEmpty()) return null
        if (v[0].isI("CornerSize") && v.getOrNull(1)?.isP("(") == true) {
            val inner = v.subList(2, matchClose(v, 1))
            return corner(inner)
        }
        if (v.size == 1 && v[0].k == 'n' && !v[0].s.contains('.') && !v[0].s.endsWith("f")) {
            val p = v[0].s.toFloatOrNull() ?: return null
            return if (p >= 50f) Shp.FULL else p * 0.56f
        }
        if (v.size == 2 && v[0].k == 'n' && v[1].isP("%")) {
            val p = v[0].s.toFloatOrNull() ?: return null
            return if (p >= 50f) Shp.FULL else p * 0.56f
        }
        return num(v)
    }

    fun shape(ts0: List<KT>): Shp? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        val ci = lastCopy(ts)
        if (ci > 0) {
            val base = shape(ts.subList(0, ci - 1)) ?: return null
            val a = KtParse.args(ts.subList(ci + 2, matchClose(ts, ci + 1)))
            fun ov(nm: String, cur: Float) = argOf(a, nm)?.let { corner(it) } ?: cur
            return Shp(ov("topStart", base.tl), ov("topEnd", base.tr), ov("bottomEnd", base.br), ov("bottomStart", base.bl))
        }
        deref(ts)?.let { (t, e) -> return e.shape(t) }
        subst(ts)?.let { (t, e) -> return e.shape(t) }
        val h = ts[0]
        if (h.k != 'i') return null
        when (h.s) {
            "CircleShape" -> return Shp.all(Shp.FULL)
            "RectangleShape" -> return Shp.all(0f)
            "RoundedCornerShape", "CutCornerShape", "AbsoluteRoundedCornerShape", "AbsoluteCutCornerShape" -> {
                if (ts.getOrNull(1)?.isP("(") != true) return null
                val a = KtParse.args(ts.subList(2, matchClose(ts, 1)))
                val pos = a.filter { it.name == null }
                if (a.isEmpty()) return Shp.all(0f)
                if (pos.size == 1 && a.size == 1) return corner(pos[0].v)?.let { Shp.all(it) }
                fun c(nm: String, i: Int) = argOf(a, nm, if (a.all { it.name == null }) i else -1)?.let { corner(it) } ?: 0f
                return Shp(c("topStart", 0), c("topEnd", 1), c("bottomEnd", 2), c("bottomStart", 3))
            }
            "MaterialTheme" -> {
                val ix = ts.indexOfFirst { it.isI("shapes") }
                if (ix >= 0) return Roles.shapes[ts.getOrNull(ix + 2)?.s]?.let { Shp.all(it) }
            }
            "ShapeDefaults" -> return Roles.shapes[ts.getOrNull(2)?.s]?.let { Shp.all(it) }
            "CardDefaults" -> return Shp.all(12f)
            "ButtonDefaults" -> return Shp.all(Shp.FULL)
            "FilterChipDefaults", "AssistChipDefaults", "InputChipDefaults", "SuggestionChipDefaults" -> return Shp.all(8f)
        }
        return null
    }

    // ------------------------------------------------------------------ строки, логика

    private object Unk

    private fun splitTop(ts: List<KT>, op: String): List<List<KT>> {
        val out = ArrayList<List<KT>>()
        var d = 0
        var st = 0
        for (i in ts.indices) {
            val t = ts[i]
            if (t.k != 'p') continue
            if (t.s == "(" || t.s == "[" || t.s == "{") d++
            else if (t.s == ")" || t.s == "]" || t.s == "}") d--
            else if (d == 0 && t.s == op) { out.add(ts.subList(st, i)); st = i + 1 }
        }
        out.add(ts.subList(st, ts.size))
        return out
    }

    /** Значение выражения: null, Boolean, Float, String, «Enum.ENTRY» как строка; [Unk], если без запуска не узнать. */
    private fun value(ts0: List<KT>, d: Int = 0): Any? {
        if (d > 14) return Unk
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return Unk
        if (ts.size == 1) {
            val t = ts[0]
            if (t.isI("null")) return null
            if (t.isI("true")) return true
            if (t.isI("false")) return false
            if (t.k == 's' && !t.s.contains('$')) return t.s.replace('\u0001', '$')
        }
        if (ts[0].isI("when")) {
            val w = KtParse.stmts(ts).firstOrNull() as? KWhen ?: return Unk
            val body = pickWhen(w.subject, w.branches) ?: return Unk
            return value(body, d + 1)
        }
        if (ts[0].isI("if")) {
            val k = KtParse.stmts(ts).firstOrNull() as? KIf ?: return Unk
            val br = when (bool(k.cond)) { true -> k.thenB; false -> k.elseB; null -> null } ?: return Unk
            return value(br, d + 1)
        }
        num(ts)?.let { return it }
        deref(ts)?.let { (t, e) -> return e.value(t, d + 1) }
        if (ts.size >= 3 && ts[0].k == 'i' && ts[0].s[0].isUpperCase() && ts.all { it.k == 'i' || it.isP(".") }) return ts.joinToString("") { it.s }
        return Unk
    }

    private fun same(a: Any?, b: Any?): Boolean? {
        if (a === Unk || b === Unk) return null
        return a == b
    }

    /** Ветка when: первая, чьё условие истинно; иначе else; null, если ничего не выбрать. */
    fun pickWhen(subject: List<KT>?, branches: List<Pair<List<KT>, List<KT>>>): List<KT>? {
        val sv: Any? = if (subject != null) value(subject) else Unk
        var elseBody: List<KT>? = null
        for ((cond, body) in branches) {
            if (cond.size == 1 && cond[0].isI("else")) { elseBody = body; continue }
            var hit: Boolean? = false
            for (alt in splitTop(cond, ",")) {
                val r: Boolean? = if (subject != null) same(sv, value(alt)) else bool(alt)
                if (r == true) { hit = true; break }
                if (r == null) hit = null
            }
            if (hit == true) return body
        }
        return elseBody
    }

    fun bool(ts0: List<KT>): Boolean? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        if (ts.size == 1 && ts[0].isI("true")) return true
        if (ts.size == 1 && ts[0].isI("false")) return false
        val ors = splitTop(ts, "||")
        if (ors.size > 1) {
            var unknown = false
            for (p in ors) when (bool(p)) { true -> return true; null -> unknown = true; else -> {} }
            return if (unknown) null else false
        }
        val ands = splitTop(ts, "&&")
        if (ands.size > 1) {
            var unknown = false
            for (p in ands) when (bool(p)) { false -> return false; null -> unknown = true; else -> {} }
            return if (unknown) null else true
        }
        if (ts[0].isP("!")) return bool(ts.subList(1, ts.size))?.not()
        for (op in listOf("==", "!=")) {
            val p = splitTop(ts, op)
            if (p.size == 2) {
                val r = same(value(p[0]), value(p[1])) ?: return null
                return if (op == "==") r else !r
            }
        }
        for (op in listOf(">=", "<=", ">", "<")) {
            val p = splitTop(ts, op)
            if (p.size == 2) {
                val a = num(p[0]) ?: return null
                val b = num(p[1]) ?: return null
                return when (op) { ">=" -> a >= b; "<=" -> a <= b; ">" -> a > b; else -> a < b }
            }
        }
        deref(ts)?.let { (t, e) -> return e.bool(t) }
        return null
    }

    private val tmplBrace = Regex("\\$\\{([^}]*)\\}")
    private val tmplName = Regex("\\$([A-Za-z_][A-Za-z0-9_]*)")

    private fun template(s: String): String {
        var r = tmplBrace.replace(s) { m ->
            val inner = KtLex.lex(m.groupValues[1])
            str(inner) ?: Roles.human(m.groupValues[1].substringAfterLast('.').substringBefore('(').trim())
        }
        r = tmplName.replace(r) { m ->
            val kv = lookup(m.groupValues[1])
            val v = kv?.let { sub(it).str(it.toks) }
            v ?: Roles.human(m.groupValues[1])
        }
        return r.replace('\u0001', '$')
    }

    /** Текст из выражения: литерал, шаблон, сложение строк, stringResource (по имени ресурса), переменная. */
    fun str(ts0: List<KT>): String? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        // сложение на верхнем уровне
        var d = 0
        val parts = ArrayList<List<KT>>()
        var st = 0
        for (i in ts.indices) {
            val t = ts[i]
            if (t.k == 'p') {
                if (t.s == "(" || t.s == "[" || t.s == "{") d++
                else if (t.s == ")" || t.s == "]" || t.s == "}") d--
                else if (t.s == "+" && d == 0 && i > st) { parts.add(ts.subList(st, i)); st = i + 1 }
            }
        }
        if (parts.isNotEmpty()) {
            parts.add(ts.subList(st, ts.size))
            val sb = StringBuilder()
            for (p in parts) sb.append(str(p) ?: p.lastOrNull { it.k == 'i' }?.let { Roles.human(it.s) } ?: "")
            return sb.toString()
        }
        val h = ts[0]
        if (h.k == 's' && ts.size == 1) return template(h.s)
        if (h.k == 's' && ts.size >= 3 && ts[1].isP(".")) {
            val base = template(h.s)
            return when (ts[2].s) { "uppercase", "toUpperCase" -> base.uppercase(); "lowercase", "toLowerCase" -> base.lowercase(); else -> base }
        }
        if (h.k == 'n' && ts.size == 1) return h.s.trimEnd('f', 'F', 'L')
        // tr("ключ"), I18n.t("ключ", арг), stringResource(R.string.имя, арг): настоящий текст из файлов строк проекта
        run {
            var fi = 0
            if (h.k == 'i' && ts.size > 3 && ts[1].isP(".") && ts[2].k == 'i' && ts[3].isP("(") && h.s[0].isUpperCase() && h.s != "R") fi = 2
            else if (h.k != 'i' || ts.getOrNull(1)?.isP("(") != true) return@run
            if (ts[fi].s !in Strs.fns || ts.getOrNull(fi + 1)?.isP("(") != true) return@run
            val close = matchClose(ts, fi + 1)
            if (close != ts.size - 1) return@run
            val a = KtParse.args(ts.subList(fi + 2, close))
            if (a.isEmpty()) return@run
            val first = argOf(a, "id", 0) ?: argOf(a, "key", 0) ?: a[0].v
            val key = first.lastOrNull { it.k == 's' }?.let { template(it.s) }
                ?: first.lastOrNull { it.k == 'i' }?.s ?: return@run
            val args = a.drop(1).map { arg -> str(arg.v) ?: "\u2026" }
            val found = Strs.map[key] ?: Strs.map[key.replace('_', '.')] ?: Strs.map[key.replace('.', '_')]
            return if (found != null) Strs.format(found, args) else Roles.human(key.substringAfterLast('.').substringAfterLast('/'))
        }
        deref(ts)?.let { (t, e) -> return e.str(t) }
        if (h.k == 'i' && ts.size >= 3 && ts[1].isP(".") && ts.last().isP(")") && ts[ts.size - 2].isP("(") && ts[ts.size - 3].isI("toString")) {
            return str(ts.subList(0, ts.size - 4))
        }
        return null
    }

    fun fontWeight(ts0: List<KT>): Int? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        deref(ts)?.let { (t, e) -> return e.fontWeight(t) }
        if (ts[0].isI("FontWeight")) {
            if (ts.getOrNull(1)?.isP("(") == true) return num(ts.subList(2, matchClose(ts, 1)))?.toInt()
            val nm = ts.getOrNull(2)?.s ?: return null
            Roles.weights[nm]?.let { return it }
            if (nm.startsWith("W")) return nm.substring(1).toIntOrNull()
        }
        return null
    }

    fun textAlign(ts: List<KT>): Int? {
        val nm = ts.lastOrNull { it.k == 'i' }?.s ?: return null
        return when (nm) { "Center" -> 1; "End", "Right" -> 2; "Start", "Left" -> 0; else -> null }
    }

    fun textStyle(ts0: List<KT>): TStyle? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        val ci = lastCopy(ts)
        if (ci > 0) {
            val st = textStyle(ts.subList(0, ci - 1)) ?: TStyle()
            applyStyleArgs(st, KtParse.args(ts.subList(ci + 2, matchClose(ts, ci + 1))))
            return st
        }
        deref(ts)?.let { (t, e) -> return e.textStyle(t) }
        subst(ts)?.let { (t, e) -> return e.textStyle(t) }
        val h = ts[0]
        if (h.isI("TextStyle") && ts.getOrNull(1)?.isP("(") == true) {
            val st = TStyle()
            applyStyleArgs(st, KtParse.args(ts.subList(2, matchClose(ts, 1))))
            return st
        }
        val ix = ts.indexOfFirst { it.isI("typography") }
        if (ix >= 0 && ts.getOrNull(ix + 1)?.isP(".") == true) {
            // headlineMediumEmphasized и т.д.: тот же размер, вес на ступень тяжелее (400 -> 500, 500 -> 700)
            val nm = ts.getOrNull(ix + 2)?.s ?: return null
            val emph = nm.endsWith("Emphasized")
            val (sz, w, lh) = Roles.typo[if (emph) nm.removeSuffix("Emphasized") else nm] ?: return null
            return TStyle(sz, if (!emph) w else if (w <= 400) 500 else if (w <= 500) 700 else w, lh)
        }
        return null
    }

    private fun applyStyleArgs(st: TStyle, a: List<KArg>) {
        argOf(a, "fontSize")?.let { v -> num(v)?.let { st.size = it } }
        argOf(a, "fontWeight")?.let { v -> fontWeight(v)?.let { st.weight = it } }
        argOf(a, "lineHeight")?.let { v -> num(v)?.let { st.lineH = it } }
        argOf(a, "color")?.let { v -> color(v)?.let { st.color = it } }
        argOf(a, "textAlign")?.let { v -> textAlign(v)?.let { st.align = it } }
    }

    // ------------------------------------------------------------------ выравнивание, расстановка

    fun align(ts0: List<KT>): Al? {
        val ts = unwrap(ts0)
        deref(ts)?.let { (t, e) -> return e.align(t) }
        if (ts.isEmpty() || !ts[0].isI("Alignment")) return null
        return Roles.aligns[ts.last().s]
    }

    fun arrangement(ts0: List<KT>): Arr? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        deref(ts)?.let { (t, e) -> return e.arrangement(t) }
        subst(ts)?.let { (t, e) -> return e.arrangement(t) }
        if (!ts[0].isI("Arrangement")) return null
        var ix = 1
        if (ts.getOrNull(1)?.isP(".") == true && ts.getOrNull(2)?.isI("Absolute") == true) ix = 3
        val nm = ts.getOrNull(ix + 1)?.s ?: return null
        if (nm == "spacedBy" && ts.getOrNull(ix + 2)?.isP("(") == true) {
            val a = KtParse.args(ts.subList(ix + 3, matchClose(ts, ix + 2)))
            val sp = argOf(a, "space", 0)?.let { num(it) } ?: 0f
            val al = argOf(a, "alignment", 1)?.let { align(it) }
            val main = when { al == null -> 0; al.row >= 0 -> al.row; al.col >= 0 -> al.col; else -> 0 }
            return Arr(sp, main)
        }
        return Roles.arrMain[nm]?.let { Arr(0f, it) }
    }

    // ------------------------------------------------------------------ отступы и модификаторы

    fun paddingValues(ts0: List<KT>): FloatArray? {
        val ts = unwrap(ts0)
        if (ts.isEmpty()) return null
        deref(ts)?.let { (t, e) -> return e.paddingValues(t) }
        if (!ts[0].isI("PaddingValues") || ts.getOrNull(1)?.isP("(") != true) return null
        return paddingArgs(KtParse.args(ts.subList(2, matchClose(ts, 1))))
    }

    private fun paddingArgs(a: List<KArg>): FloatArray? {
        if (a.isEmpty()) return floatArrayOf(0f, 0f, 0f, 0f)
        val pos = a.filter { it.name == null }
        if (a.all { it.name == null }) {
            val n = pos.map { num(it.v) }
            if (n.any { it == null }) {
                if (pos.size == 1) return paddingValues(pos[0].v)
                return null
            }
            return when (n.size) {
                1 -> floatArrayOf(n[0]!!, n[0]!!, n[0]!!, n[0]!!)
                2 -> floatArrayOf(n[0]!!, n[1]!!, n[0]!!, n[1]!!)
                4 -> floatArrayOf(n[0]!!, n[1]!!, n[2]!!, n[3]!!)
                else -> null
            }
        }
        val all = argOf(a, "all")?.let { num(it) }
        val hz = argOf(a, "horizontal")?.let { num(it) } ?: all
        val vt = argOf(a, "vertical")?.let { num(it) } ?: all
        val l = argOf(a, "start")?.let { num(it) } ?: hz ?: 0f
        val t = argOf(a, "top")?.let { num(it) } ?: vt ?: 0f
        val r = argOf(a, "end")?.let { num(it) } ?: hz ?: 0f
        val b = argOf(a, "bottom")?.let { num(it) } ?: vt ?: 0f
        return floatArrayOf(l, t, r, b)
    }

    fun modifiers(ts0: List<KT>?): ModSet {
        val set = ModSet()
        if (ts0 != null) applyMods(set, ts0)
        return set
    }

    private fun splitDots(ts: List<KT>): List<List<KT>> {
        val out = ArrayList<List<KT>>()
        var st = 0
        var i = 0
        while (i < ts.size) {
            val t = ts[i]
            if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) { i = matchClose(ts, i) + 1; continue }
            if (t.isP(".") || t.isP("?.")) { out.add(ts.subList(st, i)); st = i + 1 }
            i++
        }
        out.add(ts.subList(st, ts.size))
        return out
    }

    private fun applyMods(set: ModSet, ts0: List<KT>) {
        val ts = unwrap(ts0)
        val segs = splitDots(ts)
        for ((idx, seg) in segs.withIndex()) {
            if (seg.isEmpty() || seg[0].k != 'i') continue
            val name = seg[0].s
            if (idx == 0 && seg.size == 1) {
                if (name == "Modifier") continue
                val kv = lookup(name)
                if (kv != null && depth < 30) sub(kv).applyMods(set, kv.toks)
                continue
            }
            val open = if (seg.getOrNull(1)?.isP("(") == true) 1 else -1
            val a = if (open >= 0) KtParse.args(seg.subList(2, matchClose(seg, open))) else emptyList()
            apply(set, name, a)
        }
    }

    private fun dp(a: List<KArg>, name: String, pos: Int): Float? = argOf(a, name, pos)?.let { num(it) }

    private fun apply(set: ModSet, name: String, a: List<KArg>) {
        val c = set.chain
        when (name) {
            "padding", "absolutePadding" -> {
                val v = paddingArgs(a)
                if (v != null) c.add(MPad(v[0], v[1], v[2], v[3]))
            }
            "size", "requiredSize" -> {
                val w = dp(a, "width", 0) ?: dp(a, "size", 0)
                val h = dp(a, "height", 1) ?: w
                if (w != null || h != null) c.add(MSize(w, h))
            }
            "width", "requiredWidth" -> dp(a, "width", 0)?.let { c.add(MSize(it, null)) }
            "height", "requiredHeight" -> dp(a, "height", 0)?.let { c.add(MSize(null, it)) }
            "fillMaxWidth", "fillParentMaxWidth" -> c.add(MFill(dp(a, "fraction", 0) ?: 1f, null))
            "fillMaxHeight", "fillParentMaxHeight" -> c.add(MFill(null, dp(a, "fraction", 0) ?: 1f))
            "fillMaxSize", "fillParentMaxSize" -> { val f = dp(a, "fraction", 0) ?: 1f; c.add(MFill(f, f)) }
            "matchParentSize" -> set.matchParent = true
            "widthIn" -> c.add(MBound(dp(a, "min", 0), dp(a, "max", 1), null, null))
            "heightIn" -> c.add(MBound(null, null, dp(a, "min", 0), dp(a, "max", 1)))
            "sizeIn" -> c.add(MBound(dp(a, "minWidth", 0), dp(a, "maxWidth", 2), dp(a, "minHeight", 1), dp(a, "maxHeight", 3)))
            "defaultMinSize" -> c.add(MBound(dp(a, "minWidth", 0), null, dp(a, "minHeight", 1), null))
            "aspectRatio" -> dp(a, "ratio", 0)?.takeIf { it > 0f }?.let { c.add(MAspect(it)) }
            "weight" -> {
                set.weight = dp(a, "weight", 0) ?: 1f
                set.weightFill = argOf(a, "fill", 1)?.let { bool(it) } ?: true
            }
            "background" -> {
                val first = argOf(a, "color", 0) ?: argOf(a, "brush", 0)
                val sh = argOf(a, "shape", 1)?.let { shape(it) }
                val g = first?.let { grad(it) }
                val p = if (g == null) first?.let { color(it) } else null
                if (p != null || g != null) c.add(MBg(p, sh, g))
            }
            "border" -> {
                val first = argOf(a, "width", 0) ?: argOf(a, "border", 0)
                if (first != null && first.firstOrNull()?.isI("BorderStroke") == true && first.getOrNull(1)?.isP("(") == true) {
                    val ba = KtParse.args(first.subList(2, matchClose(first, 1)))
                    val w = dp(ba, "width", 0) ?: 1f
                    val col = (argOf(ba, "color", 1) ?: argOf(ba, "brush", 1))?.let { color(it) }
                    c.add(MBorder(w, col, argOf(a, "shape", 1)?.let { shape(it) }))
                } else {
                    val w = first?.let { num(it) } ?: 1f
                    val col = (argOf(a, "color", 1) ?: argOf(a, "brush", 1))?.let { color(it) }
                    c.add(MBorder(w, col, argOf(a, "shape", 2)?.let { shape(it) }))
                }
            }
            "clip" -> c.add(MClip(argOf(a, "shape", 0)?.let { shape(it) }))
            "shadow" -> c.add(MShadow(dp(a, "elevation", 0) ?: 0f, argOf(a, "shape", 1)?.let { shape(it) }))
            "alpha" -> dp(a, "alpha", 0)?.let { c.add(MAlpha(it.coerceIn(0f, 1f))) }
            "offset", "absoluteOffset" -> c.add(MOffset(dp(a, "x", 0) ?: 0f, dp(a, "y", 1) ?: 0f))
            "rotate" -> dp(a, "degrees", 0)?.let { c.add(MRotate(it)) }
            "align" -> argOf(a, "alignment", 0)?.let { v -> align(v)?.let { set.al = it } }
            "clickable", "combinedClickable", "selectable", "toggleable", "pointerInput" -> set.click = true
            "then" -> a.firstOrNull()?.let { applyMods(set, it.v) }
            "verticalScroll", "horizontalScroll" -> set.scroll = true
            "statusBarsPadding" -> c.add(MPad(0f, 24f, 0f, 0f))
        }
    }
}

