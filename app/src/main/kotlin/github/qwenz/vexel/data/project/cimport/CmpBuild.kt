package github.qwenz.vexel.data.project.cimport

import github.qwenz.vexel.data.Tok

/** Предупреждение импорта: код причины и подставляемое значение (название компонента и т. п.). */
class ImportWarn(val code: String, val arg: String)

internal class Ctx(
    val env: Env,
    val content: Paint,
    val style: TStyle,
    val screenW: Float,
    val screenH: Float,
    val file: Map<String, KFun>,
    val warns: MutableList<ImportWarn>,
    val depth: Int,
    val counter: IntArray,
    val screens: MutableList<Triple<String, List<KT>, Env>> = ArrayList(),
) {
    fun copy(
        env: Env = this.env, content: Paint = this.content, style: TStyle = this.style,
        depth: Int = this.depth, counter: IntArray = this.counter,
    ) = Ctx(env, content, style, screenW, screenH, file, warns, depth, counter, screens)
}

/** Раскрывает вызовы Compose-компонентов в дерево [El]: Button, Card, TopAppBar и другие становятся наборами контейнеров и текстов. */
internal object CmpBuild {
    private fun tk(t: Int) = Paint(0, t)
    private fun full() = Shp.all(Shp.FULL)
    private fun lt(s: String) = KT('s', s, false)

    private val transparent = setOf(
        "MaterialTheme", "CompositionLocalProvider", "key", "AnimatedVisibility", "Crossfade", "AnimatedContent",
        "SelectionContainer", "DisableSelection", "ProvideTextStyle", "BoxWithConstraints", "Surface0", "SideEffectBox",
        "ModalNavigationDrawer", "ProvideContentColorTextStyle",
    )
    private val ignored = setOf(
        "LaunchedEffect", "DisposableEffect", "SideEffect", "BackHandler", "rememberCoroutineScope", "remember",
        "println", "Log", "Toast", "LocalContext", "SnackbarHost", "NavHost", "composable", "Scaffold0",
    )

    private val chipNames = setOf("AssistChip", "FilterChip", "SuggestionChip", "InputChip", "ElevatedAssistChip", "ElevatedFilterChip", "ElevatedSuggestionChip")
    private val cardNames = setOf("Card", "ElevatedCard", "OutlinedCard")
    private val topBars = setOf("TopAppBar", "CenterAlignedTopAppBar", "MediumTopAppBar", "LargeTopAppBar", "SmallTopAppBar")

    // ------------------------------------------------------------------ общее

    private fun modArg(args: List<KArg>): List<KT>? =
        argOf(args, "modifier") ?: args.firstOrNull { it.name == null && (it.v.firstOrNull()?.isI("Modifier") == true || it.v.firstOrNull()?.isI("modifier") == true) }?.v

    /** Тело лямбды, которое надо выполнять в своём окружении (его определила вызывающая функция). */
    private class EnvList(val env: Env, private val d: List<KT>) : List<KT> by d

    /** Окружение текущего вызова: по нему lamBody находит лямбды, переданные параметром (content = content). */
    private var curEnv: Env? = null
    private val inlineStack = ArrayList<String>()

    /** Константы верхнего уровня всего проекта: видны в теле любой раскрытой функции. */
    @JvmField internal var globals: Env? = null
    @JvmField internal var canvasW: Float = 390f

    private fun lamBody(v: List<KT>?): List<KT>? {
        if (v == null) return null
        if (v.size >= 2 && v[0].isP("{") && matchClose(v, 0) == v.size - 1) return KtParse.lambda(v.subList(1, v.size - 1)).second
        // ссылка на параметр-лямбду: идём по цепочке передач до настоящей лямбды
        var cur: List<KT> = v
        var env = curEnv ?: return null
        for (g in 0 until 8) {
            if (cur.size >= 2 && cur[0].isP("{") && matchClose(cur, 0) == cur.size - 1) {
                return EnvList(env, KtParse.lambda(cur.subList(1, cur.size - 1)).second)
            }
            if (cur.size == 1 && cur[0].k == 'i') {
                val kv = env.get(cur[0].s) ?: return null
                cur = kv.toks
                env = kv.env ?: env
                continue
            }
            return null
        }
        return null
    }

    private fun lamTokens(s: KCall): List<KT>? {
        val b = s.lambda ?: return null
        val out = ArrayList<KT>()
        out.add(KT('p', "{", false))
        if (s.lambdaParams.isNotEmpty()) {
            for ((i, p) in s.lambdaParams.withIndex()) { if (i > 0) out.add(KT('p', ",", false)); out.add(KT('i', p, false)) }
            out.add(KT('p', "->", false))
        }
        out.addAll(b)
        out.add(KT('p', "}", false))
        return out
    }

    private fun slot(args: List<KArg>, name: String, pos: Int, cx: Ctx): List<El> {
        val body = lamBody(argOf(args, name, pos)) ?: return emptyList()
        return block(body, cx)
    }

    private fun slotNamed(args: List<KArg>, name: String, cx: Ctx): List<El> = slot(args, name, -1, cx)

    private fun one(els: List<El>, name: String = "Row"): El? = when {
        els.isEmpty() -> null
        els.size == 1 -> els[0]
        else -> El(K_ROW, name).also { r -> r.cross = 1; r.kids.addAll(els) }
    }

    private fun colorsArg(ev: Ev, v: List<KT>?): Map<String, Paint> {
        if (v == null) return emptyMap()
        val open = v.indexOfFirst { it.isP("(") }
        if (open < 0) return emptyMap()
        val out = HashMap<String, Paint>()
        for (a in KtParse.args(v.subList(open + 1, matchClose(v, open)))) {
            val nm = a.name ?: continue
            ev.color(a.v)?.let { out[nm] = it }
        }
        return out
    }

    private fun onColor(p: Paint?): Paint = when (p?.tok) {
        Tok.PRIMARY -> tk(Tok.ON_PRIMARY)
        Tok.PRIMARY_CONTAINER -> tk(Tok.ON_PRIMARY_CONTAINER)
        Tok.SECONDARY, Tok.TERTIARY -> tk(Tok.ON_PRIMARY)
        Tok.SECONDARY_CONTAINER -> tk(Tok.ON_SECONDARY_CONTAINER)
        Tok.TERTIARY_CONTAINER -> tk(Tok.ON_TERTIARY_CONTAINER)
        Tok.ERROR -> tk(Tok.ON_PRIMARY)
        Tok.ERROR_CONTAINER -> tk(Tok.ON_PRIMARY_CONTAINER)
        Tok.INVERSE_SURFACE -> tk(Tok.SURFACE)
        null -> if (p != null && luminance(p.argb) < 0.5f) Paint(0xFFFFFFFF.toInt()) else tk(Tok.ON_SURFACE)
        else -> tk(Tok.ON_SURFACE)
    }

    private fun luminance(argb: Int): Float {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun iconName(ev: Ev, v: List<KT>?, depth: Int = 0): String? {
        if (v == null || v.isEmpty() || depth > 5) return null
        val ix = v.indexOfFirst { it.isI("Icons") }
        if (ix >= 0) {
            val last = v.lastOrNull { it.k == 'i' }?.s ?: return null
            return Roles.snake(last)
        }
        if (v[0].isI("painterResource") || v[0].isI("ImageVector")) {
            val last = v.lastOrNull { it.k == 'i' && it.s != "R" && it.s != "drawable" }?.s ?: return null
            return last.removePrefix("ic_").removePrefix("baseline_").removeSuffix("_24dp").removeSuffix("_24")
        }
        if (v.size == 1 && v[0].k == 'i') {
            val kv = ev.lookup(v[0].s) ?: return null
            return iconName(ev.sub(kv), kv.toks, depth + 1)
        }
        // item.icon, где item - вызов конструктора TabItem(Icons.Rounded.Home, ...)
        ev.member(v)?.let { (t, e) -> return iconName(e, t, depth + 1) }
        // R.drawable.ic_xxx, rememberVectorPainter(Icons...)
        val last = v.lastOrNull { it.k == 'i' } ?: return null
        return if (last.s.startsWith("ic_")) last.s.removePrefix("ic_") else null
    }

    private fun iconEl(name: String?, size: Float, color: Paint): El {
        val e = El(K_ICON, "Icon")
        e.icon = name
        e.leafW = size; e.leafH = size
        e.color = color
        return e
    }

    private fun textEl(text: String, st: TStyle, color: Paint, name: String = "Text"): El {
        val e = El(K_TEXT, name)
        e.text = text
        e.fs = st.size ?: 14f
        e.fw = st.weight ?: 400
        e.lineH = st.lineH ?: 0f
        e.color = color
        e.ta = st.align ?: 0
        return e
    }

    private fun style(name: String): TStyle { val (s, w, l) = Roles.typo.getValue(name); return TStyle(s, w, l) }

    private fun box(name: String, w: Float?, h: Float?, bg: Paint?, shape: Shp?, vararg kids: El): El {
        val e = El(K_BOX, name)
        val m = ArrayList<ModEl>()
        if (w != null || h != null) m.add(MSize(w, h))
        if (bg != null) m.add(MBg(bg, shape, null))
        e.mods = m
        e.boxAl = 4
        e.kids.addAll(kids)
        return e
    }

    private fun withExtra(e: El, ms: ModSet, vararg tail: ModEl): El {
        e.withMods(ms)
        e.mods = e.mods + tail.toList()
        return e
    }

    /** Для значения, которое без запуска не вычислить (item.title, state.name), показываем читаемую заглушку: «Title». */
    private fun placeholder(v0: List<KT>?, env0: Env? = null): String {
        // параметр функции (title) ведёт к выражению вызова (tr("home.title")): идём по цепочке
        var v = v0
        var env = env0
        for (g in 0 until 6) {
            val cur = v ?: break
            if (cur.size == 1 && cur[0].k == 'i' && env != null) {
                val kv = env.get(cur[0].s) ?: break
                v = kv.toks
                env = kv.env ?: env
            } else if (cur.size == 3 && cur[1].isP(".") && env != null) {
                val m = Ev(env).member(cur) ?: break
                v = m.first
                env = m.second.env
            } else break
        }
        val key = v?.lastOrNull { it.k == 's' }?.s?.takeIf { it.length in 2..60 && !it.contains('$') }
        if (key != null) {
            Strs.map[key]?.let { return it }
            val w = key.replace('.', ' ').replace('_', ' ').replace(Regex("([a-z0-9])([A-Z])"), "\$1 \$2").trim().lowercase()
            if (w.isNotEmpty()) return w.replaceFirstChar { it.uppercase() }
        }
        val noise = setOf("toString", "value", "orEmpty", "let", "it", "tr", "t", "stringResource", "ctx", "context", "remember", "mutableStateOf", "LocalContext", "current", "this")
        val vv = v ?: emptyList()
        // имя вызываемой функции (cacheSizeText(ctx)) говорит о смысле лучше, чем её аргумент
        val callName = vv.withIndex().firstOrNull { (i, t) -> t.k == 'i' && t.s !in noise && vv.getOrNull(i + 1)?.isP("(") == true }?.value?.s
        val id = callName ?: vv.lastOrNull { it.k == 'i' && it.s !in noise }?.s ?: return "Text"
        val words = id.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").replace('_', ' ').trim().lowercase()
        return words.replaceFirstChar { it.uppercase() }.ifEmpty { "Text" }
    }

    /** Содержимое обёртки: хвостовая лямбда, `content = { }` или `content = content` (лямбда-параметр вызывающей функции). */
    private fun contentEls(s: KCall, cx: Ctx): List<El> {
        val c = cx.copy(depth = cx.depth + 1)
        if (s.name == "AnimatedVisibility" && argOf(s.args, "visible", 0)?.let { Ev(cx.env).bool(it) } == false) return emptyList()
        s.lambda?.let { lam ->
            // AnimatedContent(targetState = x) { r -> ... }: параметр лямбды получает значение targetState
            val e2 = cx.env.child()
            val target = argOf(s.args, "targetState", 0)
            if (s.lambdaParams.isNotEmpty() && target != null) e2.put(s.lambdaParams[0], target, cx.env)
            return block(lam, c.copy(env = e2))
        }
        val v = argOf(s.args, "content") ?: return emptyList()
        lamBody(v)?.let { return block(it, c) }
        if (v.size == 1 && v[0].k == 'i') return call(KCall(v[0].s, emptyList(), null, emptyList()), c)
        return emptyList()
    }

    /** Переключатель экранов: место в коде, названия композиций по веткам и какая ветка показана по умолчанию. */
    internal class Site(val names: List<String>, val chosen: Int)

    /** Найденные в этом прогоне переключатели экранов (id по первому токену первой ветки). */
    internal val sites = LinkedHashMap<Int, Site>()

    /** Принудительно выбранная ветка (id переключателя, номер ветки): так строится вариант экрана. */
    @JvmField internal var forced: Pair<Int, Int>? = null

    private fun siteId(first: List<KT>): Int = System.identityHashCode(first.firstOrNull())

    /** Имена композиций, если каждая ветка - вызов ровно одной пользовательской @Composable (страница, экран, раздел). */
    private fun dispatchNames(bodies: List<List<KT>>, cx: Ctx): List<String>? {
        if (bodies.size < 2) return null
        val names = ArrayList<String>()
        for (b in bodies) {
            val call = KtParse.stmts(b).singleOrNull() as? KCall ?: return null
            if (cx.file[call.name]?.composable != true) return null
            names.add(call.name)
        }
        return names
    }

    private val overlays = setOf(
        "AlertDialog", "Dialog", "BasicAlertDialog", "ModalBottomSheet", "DropdownMenu", "ExposedDropdownMenu", "Popup",
        "DatePickerDialog", "TimePickerDialog", "SnackbarHost", "Snackbar",
    )

    private fun startsWithOverlay(body: List<KT>): Boolean {
        val first = KtParse.stmts(body).firstOrNull() as? KCall ?: return false
        return first.name in overlays || first.name.endsWith("Dialog") || first.name.endsWith("BottomSheet")
    }

    // ------------------------------------------------------------------ блоки

    fun block(toks: List<KT>, cx0: Ctx): List<El> {
        val cx = if (toks is EnvList) cx0.copy(env = toks.env) else cx0
        if (cx.depth > 90) return emptyList()
        val out = ArrayList<El>()
        val env = cx.env.child()
        val c = cx.copy(env = env)
        loop@ for (s in KtParse.stmts(toks)) {
            when (s) {
                is KVal -> env.put(s.name, s.v, env)
                is KIf -> {
                    val b = Ev(env).bool(s.cond)
                    var br = if (b == false) s.elseB else s.thenB
                    // условие не вычислить: окно поверх экрана (диалог, меню, шторка) скорее закрыто, чем открыто
                    if (b == null && br != null && startsWithOverlay(br)) br = s.elseB
                    // ранний выход `if (…) { …; return }`: при неизвестном условии идём дальше, к основному интерфейсу
                    if (b == null && br === s.thenB && br != null && br.any { it.isI("return") }) br = s.elseB
                    // if (…) ScreenA() else ScreenB(): запоминаем как переключатель экранов, остальные ветки станут отдельными экранами
                    if (s.elseB != null) {
                        val names = dispatchNames(listOf(s.thenB, s.elseB), c)
                        if (names != null) {
                            val id = siteId(s.thenB)
                            val f = forced
                            if (f != null && f.first == id) br = if (f.second == 0) s.thenB else s.elseB
                            else if (f == null && id !in sites) sites[id] = Site(names, if (br === s.thenB) 0 else 1)
                        }
                    }
                    if (br != null) out.addAll(block(br, c))
                    // `if (!open) return`: условие истинно, дальше экран не строится
                    if (b == true && br === s.thenB && br != null && br.indices.any { br[it].isI("return") && br.getOrNull(it + 1)?.isP("@") != true }) break@loop
                }
                is KWhen -> {
                    // ветка, условие которой истинно; если ничего не вычислить, главное состояние (else), иначе первая с интерфейсом
                    var picked = Ev(env).pickWhen(s.subject, s.branches)
                    val names = dispatchNames(s.branches.map { it.second }, c)
                    if (names != null) {
                        val id = siteId(s.branches[0].second)
                        val f = forced
                        if (f != null && f.first == id) picked = s.branches[f.second].second
                        else if (f == null && id !in sites) sites[id] = Site(names, s.branches.indexOfFirst { it.second === picked }.coerceAtLeast(0))
                    }
                    if (picked != null) out.addAll(block(picked, c))
                    else s.branches.firstOrNull { (_, body) -> block(body, c).isNotEmpty() }?.let { out.addAll(block(it.second, c)) }
                }
                is KFor -> {
                    val cnt = (s.count ?: 3).coerceIn(0, 12)
                    for (i in 0 until cnt) {
                        val e2 = env.child()
                        s.param?.let { e2.put(it, listOf(KT('n', i.toString(), false)), e2) }
                        out.addAll(block(s.body, c.copy(env = e2)))
                    }
                }
                is KCall -> out.addAll(call(s, c))
            }
        }
        return out
    }

    private fun bindParams(env: Env, names: List<String>, vals: List<List<KT>>) {
        for ((i, n) in names.withIndex()) if (n != "_" && i < vals.size) env.put(n, vals[i], env)
    }

    private val listFns = setOf("listOf", "arrayOf", "mutableListOf", "persistentListOf", "listOfNotNull", "setOf")

    /** Элементы списка-литерала listOf(...): напрямую, через переменную или поле объекта (section.tools). Иначе null. */
    private fun listElems(v: List<KT>?, env: Env): Pair<List<List<KT>>, Env>? {
        var cur = v
        var e = env
        for (g in 0 until 8) {
            val t = cur ?: return null
            val u = Ev(e).unwrap(t)
            val h = u.firstOrNull() ?: return null
            val plus = topLevel(u, "+")
            if (plus.size > 1) {
                val all = ArrayList<List<KT>>()
                for (part in plus) all += (listElems(part, e) ?: return null).first
                return all to e
            }
            if (h.k == 'i' && h.s in listFns && u.getOrNull(1)?.isP("(") == true && matchClose(u, 1) == u.size - 1) {
                return KtParse.args(u.subList(2, u.size - 1)).filter { it.name == null }.map { it.v } to e
            }
            if (u.size == 1 && h.k == 'i') { val kv = e.get(h.s) ?: return null; cur = kv.toks; e = kv.env ?: e; continue }
            val m = Ev(e).member(u) ?: return null
            cur = m.first
            e = m.second.env
        }
        return null
    }

    /** FlowRow: детей раскладываем по строкам по оценке ширины и собираем в колонку из строк. */
    private fun flowWrap(row: El, vGap: Float, ms: ModSet): El {
        val limit = canvasW - 64f
        val lines = ArrayList<ArrayList<El>>()
        var cur = ArrayList<El>()
        var w = 0f
        for (k in row.kids) {
            CmpLayout.measure(k, C(0f, C.INF, 0f, C.INF))
            val add = k.w + (if (cur.isEmpty()) 0f else row.spacing)
            if (cur.isNotEmpty() && w + add > limit) { lines.add(cur); cur = ArrayList(); w = 0f }
            w += k.w + (if (cur.isEmpty()) 0f else row.spacing)
            cur.add(k)
        }
        if (cur.isNotEmpty()) lines.add(cur)
        val col = El(K_COL, "Column")
        col.mods = row.mods
        col.weight = row.weight; col.weightFill = row.weightFill; col.selfAl = row.selfAl
        col.matchParent = row.matchParent; col.scroll = false
        col.spacing = vGap
        for (l in lines) {
            val r = El(K_ROW, "Row")
            r.spacing = row.spacing; r.main = row.main; r.cross = row.cross
            r.kids.addAll(l)
            col.kids.add(r)
        }
        return col
    }

    private fun topLevel(ts: List<KT>, op: String): List<List<KT>> {
        val out = ArrayList<List<KT>>()
        var st = 0
        var i = 0
        while (i < ts.size) {
            val t = ts[i]
            if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) { i = matchClose(ts, i) + 1; continue }
            if (i > 0 && t.isP(op)) { out.add(ts.subList(st, i)); st = i + 1 }
            i++
        }
        out.add(ts.subList(st, ts.size))
        return out
    }

    /** Разбор `a to b`, `Pair(a, b)` или вызова конструктора по компонентам. */
    private fun destructure(item: List<KT>, @Suppress("UNUSED_PARAMETER") n: Int): List<List<KT>> {
        var i = 0
        while (i < item.size) {
            val t = item[i]
            if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) { i = matchClose(item, i) + 1; continue }
            if (t.isI("to")) return listOf(item.subList(0, i), item.subList(i + 1, item.size))
            i++
        }
        val h = item.firstOrNull()
        if (h != null && h.k == 'i' && item.getOrNull(1)?.isP("(") == true && matchClose(item, 1) == item.size - 1) {
            val a = KtParse.args(item.subList(2, item.size - 1)).map { it.v }
            val names = Cls.map[h.s]
            if (names == null || h.s == "Pair" || h.s == "Triple") return a
            return names.mapNotNull { Cls.project(item, it) }
        }
        return listOf(item)
    }

    private fun repeatBody(s: KCall, count: Int, cx: Ctx, indexed: Boolean, elems: Pair<List<List<KT>>, Env>? = null): List<El> {
        val body = s.lambda ?: return emptyList()
        val out = ArrayList<El>()
        val n = elems?.first?.size ?: count
        for (i in 0 until n.coerceIn(0, 24)) {
            val e2 = cx.env.child()
            val idx = listOf(KT('n', i.toString(), false))
            val real = elems?.first?.getOrNull(i)
            val item = real ?: listOf(lt("Item ${i + 1}"))
            val names = s.lambdaParams
            val itemName = if (indexed) names.getOrNull(1) else names.getOrNull(0)
            val idxName = if (indexed) names.getOrNull(0) else names.getOrNull(1)
            if (itemName != null && itemName.startsWith("(")) {
                val parts = destructure(item, itemName.length)
                val ids = itemName.removePrefix("(").removeSuffix(")").split(',')
                for ((k, id) in ids.withIndex()) if (id != "_" && k < parts.size) e2.put(id, parts[k], if (real != null) elems!!.second else e2)
            } else if (itemName != null && itemName != "_") e2.put(itemName, item, if (real != null) elems.second else e2)
            if (idxName != null && idxName != "_") e2.put(idxName, idx, e2)
            out.addAll(block(body, cx.copy(env = e2)))
        }
        return out
    }

    fun call(s: KCall, cx: Ctx): List<El> {
        val saved = curEnv
        curEnv = cx.env
        try { return callInner(s, cx) } finally { curEnv = saved }
    }

    private fun callInner(s: KCall, cx: Ctx): List<El> {
        val ev = Ev(cx.env)
        val n = s.name
        // вызов лямбды-параметра: content(), icon()
        val kv = cx.env.get(n)
        if (kv != null && kv.toks.firstOrNull()?.isP("{") == true && matchClose(kv.toks, 0) == kv.toks.size - 1) {
            val (ps, body) = KtParse.lambda(kv.toks.subList(1, kv.toks.size - 1))
            val e2 = (kv.env ?: cx.env).child()
            bindParams(e2, ps, s.args.map { it.v })
            return block(body, cx.copy(env = e2, depth = cx.depth + 1))
        }
        when (n) {
            "repeat" -> {
                val cnt = argOf(s.args, "times", 0)?.let { ev.num(it) }?.toInt() ?: 3
                val body = s.lambda ?: return emptyList()
                val out = ArrayList<El>()
                for (i in 0 until cnt.coerceIn(0, 12)) {
                    val e2 = cx.env.child()
                    bindParams(e2, s.lambdaParams, listOf(listOf(KT('n', i.toString(), false))))
                    out.addAll(block(body, cx.copy(env = e2)))
                }
                return out
            }
            "forEach", "map", "filter", "forEachIndexed", "mapIndexed", "flatMap", "mapNotNull" ->
                return repeatBody(s, 3, cx, n.endsWith("Indexed"), listElems(s.recv, cx.env))
            "items", "itemsIndexed" -> {
                val first = s.args.firstOrNull()?.v
                var cnt = first?.let { ev.num(it) }?.toInt()
                var listLit = false
                if (cnt == null && first != null && (first.firstOrNull()?.isI("listOf") == true) && first.getOrNull(1)?.isP("(") == true) {
                    cnt = KtParse.args(first.subList(2, matchClose(first, 1))).size
                    listLit = true
                }
                val indexed = n == "itemsIndexed"
                val real = listElems(first, cx.env)
                if (real != null) return repeatBody(s, real.first.size, cx, indexed, real)
                return repeatBody(s, cnt ?: 3, cx, indexed || (cnt != null && !listLit && !indexed))
            }
            "item", "stickyHeader" -> return s.lambda?.let { block(it, cx) } ?: emptyList()
        }
        cx.file[n]?.takeIf { it.composable }?.let { return inline(it, s, cx) }
        if (n == "NavHost" || n == "NavDisplay" || n == "AnimatedNavHost") return navHost(s, cx, ev)
        if (n in ignored) return emptyList()
        if (n in transparent) {
            val inner = contentEls(s, cx)
            val mArg = modArg(s.args)
            if (mArg == null || inner.isEmpty()) return inner
            val e = El(K_BOX, n).withMods(ev.modifiers(mArg))
            argOf(s.args, "contentAlignment")?.let { ev.align(it) }?.let { e.boxAl = maxOf(it.row, 0) * 3 + maxOf(it.col, 0) }
            e.kids.addAll(inner)
            return listOf(e)
        }
        builtin(s, cx, ev)?.let { return it }
        // неизвестный компонент
        if (n.firstOrNull()?.isUpperCase() != true) return emptyList()
        // обёртка темы из файла, которого нет среди импортированных: просто раскрываем содержимое
        if (n.endsWith("Theme")) return contentEls(s, cx)
        // любой неизвестный компонент с content = { } / content = content раскрываем, как обёртку
        if (s.lambda == null && argOf(s.args, "content") != null) {
            val inner = contentEls(s, cx)
            if (inner.isNotEmpty()) return inner
        }
        cx.warns.add(ImportWarn("unknown", n))
        val ms = ev.modifiers(modArg(s.args))
        if (s.lambda != null) {
            val kids = block(s.lambda, cx.copy(depth = cx.depth + 1))
            val e = El(K_BOX, n).withMods(ms)
            e.kids.addAll(kids)
            return listOf(e)
        }
        val e = El(K_BOX, n).withMods(ms)
        e.mods = e.mods + listOf(MBound(48f, null, 24f, null), MBorder(1f, tk(Tok.OUTLINE_VARIANT), Shp.all(4f)))
        e.boxAl = 4
        e.group = true
        e.kids.add(textEl(n, TStyle(12f, 500, 16f), tk(Tok.ON_SURFACE_VARIANT)))
        return listOf(e)
    }

    /** Вставка пользовательской @Composable-функции из того же файла: параметры связываются с аргументами вызова. */
    private fun inline(f: KFun, s: KCall, cx: Ctx): List<El> {
        val env = Env(globals)
        val pos = s.args.filter { it.name == null }
        for ((i, p) in f.params.withIndex()) {
            val named = s.args.firstOrNull { it.name == p.name }
            var v: List<KT>? = named?.v
            var scope: Env? = cx.env
            if (named == null && i < pos.size) v = pos[i].v
            if (v == null && s.lambda != null && i == f.params.lastIndex) v = lamTokens(s)
            if (v == null && p.default != null) { v = p.default; scope = env }
            if (v != null) env.put(p.name, v, scope)
        }
        // рекурсия composable в самого себя: больше двух вложений подряд не раскрываем
        if (inlineStack.count { it == f.name } >= 2) return emptyList()
        inlineStack.add(f.name)
        val els = try { block(f.body, cx.copy(env = env, depth = cx.depth + 1)) } finally { inlineStack.removeAt(inlineStack.size - 1) }
        if (els.size == 1) els[0].group = true
        return els
    }

    // ------------------------------------------------------------------ компоненты

    private fun builtin(s: KCall, cx: Ctx, ev: Ev): List<El>? {
        val a = s.args
        val n = s.name
        val ms = ev.modifiers(modArg(a))
        val kidsCx = cx.copy(depth = cx.depth + 1)
        fun kids(v: List<KT>?, c: Ctx = kidsCx): List<El> = v?.let { block(it, c) } ?: emptyList()
        fun contentBody(): List<KT>? = s.lambda ?: lamBody(argOf(a, "content"))

        when (n) {
            "Column", "LazyColumn", "ScrollableColumn", "FlowColumn", "LazyVerticalGrid", "LazyVerticalStaggeredGrid" -> {
                if (n.endsWith("Grid")) cx.warns.add(ImportWarn("grid", n))
                val e = El(K_COL, "Column").withMods(ms)
                if (n.startsWith("Lazy")) e.scroll = true
                argOf(a, "verticalArrangement", 1)?.let { ev.arrangement(it) }?.let { e.spacing = it.spacing; e.main = it.main }
                argOf(a, "horizontalAlignment", 2)?.let { ev.align(it) }?.let { e.cross = maxOf(it.col, 0) }
                argOf(a, "contentPadding")?.let { ev.paddingValues(it) }?.let { e.mods = e.mods + MPad(it[0], it[1], it[2], it[3]) }
                e.kids.addAll(kids(contentBody()))
                return listOf(e)
            }
            "Row", "LazyRow", "ScrollableRow", "FlowRow" -> {
                val e = El(K_ROW, "Row").withMods(ms)
                if (n.startsWith("Lazy")) e.scroll = true
                argOf(a, "horizontalArrangement", 1)?.let { ev.arrangement(it) }?.let { e.spacing = it.spacing; e.main = it.main }
                argOf(a, "verticalAlignment", 2)?.let { ev.align(it) }?.let { e.cross = maxOf(it.row, 0) }
                argOf(a, "contentPadding")?.let { ev.paddingValues(it) }?.let { e.mods = e.mods + MPad(it[0], it[1], it[2], it[3]) }
                e.kids.addAll(kids(contentBody()))
                if (n == "FlowRow" && e.kids.size > 1) return listOf(flowWrap(e, argOf(a, "verticalArrangement")?.let { ev.arrangement(it) }?.spacing ?: e.spacing, ms))
                return listOf(e)
            }
            "Box", "ConstraintLayout" -> {
                if (n == "ConstraintLayout") cx.warns.add(ImportWarn("constraint", n))
                val e = El(K_BOX, "Box").withMods(ms)
                argOf(a, "contentAlignment", 1)?.let { ev.align(it) }?.let { e.boxAl = maxOf(it.row, 0) * 3 + maxOf(it.col, 0) }
                e.kids.addAll(kids(contentBody()))
                return listOf(e)
            }
            "Spacer" -> {
                val e = El(K_LEAF, "Spacer").withMods(ms)
                return listOf(e)
            }
            "Text", "BasicText" -> {
                val st = argOf(a, "style")?.let { ev.textStyle(it) } ?: TStyle()
                val textArg = argOf(a, "text", 0)
                val text = (textArg?.let { ev.str(it) }) ?: placeholder(textArg, cx.env)
                val size = argOf(a, "fontSize")?.let { ev.num(it) } ?: st.size ?: cx.style.size
                val weight = argOf(a, "fontWeight")?.let { ev.fontWeight(it) } ?: st.weight ?: cx.style.weight
                val lh = argOf(a, "lineHeight")?.let { ev.num(it) } ?: (if (st.size != null || argOf(a, "fontSize") != null) st.lineH else cx.style.lineH)
                val color = argOf(a, "color")?.let { ev.color(it) } ?: st.color ?: cx.style.color?.takeIf { cx.style === cx.style && false } ?: cx.content
                val ta = argOf(a, "textAlign")?.let { ev.textAlign(it) } ?: st.align ?: cx.style.align
                val e = textEl(text, TStyle(size, weight, lh, color, ta), color)
                e.withMods(ms)
                e.maxLines = argOf(a, "maxLines")?.let { ev.num(it) }?.toInt() ?: 0
                return listOf(e)
            }
            "Icon" -> {
                val name = iconName(ev, argOf(a, "imageVector", 0) ?: argOf(a, "painter", 0))
                val tint = argOf(a, "tint", 3)?.let { ev.color(it) } ?: cx.content
                val e = iconEl(name, 24f, tint)
                e.withMods(modArg(a)?.let { ev.modifiers(it) } ?: ms)
                return listOf(e)
            }
            "Image", "AsyncImage", "SubcomposeAsyncImage", "GlideImage", "CoilImage" -> {
                val e = El(K_BOX, "Image").withMods(ms)
                e.mods = e.mods + listOf(MBound(null, null, null, null), MBg(tk(Tok.SURFACE_HIGH), null, null))
                e.mods = listOf<ModEl>(MBound(80f, null, 80f, null)) + e.mods
                e.boxAl = 4
                e.group = true
                e.kids.add(iconEl("image", 24f, tk(Tok.ON_SURFACE_VARIANT)))
                return listOf(e)
            }
            "HorizontalDivider", "Divider", "VerticalDivider" -> {
                val th = argOf(a, "thickness", 1)?.let { ev.num(it) } ?: 1f
                val col = argOf(a, "color", 2)?.let { ev.color(it) } ?: tk(Tok.OUTLINE_VARIANT)
                val vert = n == "VerticalDivider"
                val e = El(K_LEAF, "Divider").withMods(ms).also { it.comp = "divider"; it.group = true }
                e.mods = e.mods + listOf<ModEl>(if (vert) MFill(null, 1f) else MFill(1f, null), if (vert) MSize(th, null) else MSize(null, th), MBg(col, null, null))
                return listOf(e)
            }
            "Surface" -> {
                val shape = argOf(a, "shape", 1)?.let { ev.shape(it) }
                val col = argOf(a, "color", 2)?.let { ev.color(it) } ?: tk(Tok.SURFACE)
                val cc = argOf(a, "contentColor", 3)?.let { ev.color(it) } ?: onColor(col)
                val sh = argOf(a, "shadowElevation")?.let { ev.num(it) } ?: 0f
                val e = El(K_BOX, "Surface").withMods(ms)
                val extra = ArrayList<ModEl>()
                if (sh > 0f) extra.add(MShadow(sh, shape))
                extra.add(MBg(col, shape ?: Shp.all(0f), null))
                argOf(a, "border")?.let { b -> if (b.firstOrNull()?.isI("BorderStroke") == true && b.getOrNull(1)?.isP("(") == true) {
                    val ba = KtParse.args(b.subList(2, matchClose(b, 1)))
                    extra.add(MBorder(argOf(ba, "width", 0)?.let { ev.num(it) } ?: 1f, argOf(ba, "color", 1)?.let { ev.color(it) }, shape))
                } }
                e.mods = e.mods + extra
                e.group = true
                e.kids.addAll(kids(contentBody(), kidsCx.copy(content = cc)))
                return listOf(e)
            }
            in cardNames -> {
                val shape = argOf(a, "shape", 1)?.let { ev.shape(it) } ?: Shp.all(12f)
                val cm = colorsArg(ev, argOf(a, "colors"))
                val base = when (n) { "ElevatedCard" -> tk(Tok.SURFACE_LOW); "OutlinedCard" -> tk(Tok.SURFACE); else -> tk(Tok.SURFACE_HIGHEST) }
                val col = cm["containerColor"] ?: base
                val cc = cm["contentColor"] ?: tk(Tok.ON_SURFACE)
                var elev = if (n == "ElevatedCard") 1f else 0f
                argOf(a, "elevation")?.let { v ->
                    val open = v.indexOfFirst { it.isP("(") }
                    if (open >= 0) KtParse.args(v.subList(open + 1, matchClose(v, open))).let { xs ->
                        (argOf(xs, "defaultElevation", 0)?.let { ev.num(it) })?.let { elev = it }
                    }
                }
                val e = El(K_COL, "Card").withMods(ms).also { it.comp = "card"; it.group = true }
                val extra = ArrayList<ModEl>()
                if (elev > 0f) extra.add(MShadow(elev, shape))
                extra.add(MBg(col, shape, null))
                if (n == "OutlinedCard") extra.add(MBorder(1f, tk(Tok.OUTLINE_VARIANT), shape))
                e.mods = e.mods + extra
                e.group = true
                e.kids.addAll(kids(contentBody(), kidsCx.copy(content = cc)))
                return listOf(e)
            }
            "Button", "FilledTonalButton", "OutlinedButton", "TextButton", "ElevatedButton" -> return listOf(button(s, cx, ev, ms))
            "IconButton", "FilledIconButton", "FilledTonalIconButton", "OutlinedIconButton" -> return listOf(iconButton(s, cx, ev, ms))
            "FloatingActionButton", "SmallFloatingActionButton", "LargeFloatingActionButton", "ExtendedFloatingActionButton" -> return listOf(fab(s, cx, ev, ms))
            "TextField", "OutlinedTextField", "BasicTextField" -> return listOf(textField(s, cx, ev, ms))
            "Switch" -> return listOf(switch(s, ev, ms))
            "Checkbox" -> return listOf(checkbox(s, ev, ms))
            "RadioButton" -> return listOf(radio(s, ev, ms))
            "Slider" -> return listOf(slider(s, ev, ms))
            "LinearProgressIndicator" -> return listOf(linearProgress(s, ev, ms))
            "CircularProgressIndicator" -> {
                val e = El(K_BOX, "Progress").withMods(ms).also { it.comp = "progress"; it.group = true }
                e.mods = listOf<ModEl>(MSize(40f, 40f)) + e.mods + MBorder(4f, tk(Tok.PRIMARY), full())
                e.group = true
                return listOf(e)
            }
            in chipNames -> return listOf(chip(s, cx, ev, ms))
            "ListItem" -> return listOf(listItem(s, cx, ev, ms))
            "TabRow", "ScrollableTabRow", "PrimaryTabRow", "SecondaryTabRow" -> return listOf(tabRow(s, cx, ev, ms))
            "Tab", "LeadingIconTab" -> return listOf(tab(s, cx, ev, ms))
            "NavigationBar" -> return listOf(navBar(s, cx, ev, ms))
            "NavigationBarItem", "NavigationRailItem" -> return listOf(navItem(s, cx, ev))
            in topBars -> return listOf(topBar(s, cx, ev, ms))
            "BottomAppBar" -> return listOf(bottomBar(s, cx, ev, ms))
            "Scaffold" -> return listOf(scaffold(s, cx, ev, ms))
            "Badge" -> {
                val e = El(K_ROW, "Badge").withMods(ms).also { it.comp = "badge"; it.group = true }
                e.mods = e.mods + listOf<ModEl>(MBound(16f, null, 16f, null), MPad(4f, 0f, 4f, 0f), MBg(tk(Tok.ERROR), full(), null))
                e.main = 1; e.cross = 1; e.group = true
                e.kids.addAll(kids(contentBody(), kidsCx.copy(content = tk(Tok.ON_PRIMARY), style = style("labelSmall"))))
                return listOf(e)
            }
            "BadgedBox" -> {
                val e = El(K_BOX, "BadgedBox").withMods(ms)
                e.kids.addAll(kids(contentBody()))
                val b = slotNamed(a, "badge", kidsCx).firstOrNull()
                if (b != null) { b.selfAl = Al(2, 0); b.mods = listOf<ModEl>(MOffset(6f, -4f)) + b.mods; e.kids.add(b) }
                e.group = true
                return listOf(e)
            }
            "AlertDialog", "Dialog" -> return listOf(dialog(s, cx, ev))
        }
        return null
    }

    /** NavHost: стартовый экран рисуем на месте, остальные направления собираем в [Ctx.screens] - они станут отдельными экранами рядом. */
    private fun navHost(s: KCall, cx: Ctx, ev: Ev): List<El> {
        val body = s.lambda ?: lamBody(argOf(s.args, "builder")) ?: return emptyList()
        val start = argOf(s.args, "startDestination")?.let { ev.str(it) }
        val dests = ArrayList<Pair<String, List<KT>>>()
        for (st in KtParse.stmts(body)) {
            if (st !is KCall || st.lambda == null) continue
            if (st.name != "composable" && st.name != "dialog" && st.name != "entry") continue
            val route = st.args.firstOrNull()?.v?.let { ev.str(it) } ?: "screen${dests.size + 1}"
            dests.add(route to st.lambda)
        }
        if (dests.isEmpty()) return emptyList()
        val first = dests.firstOrNull { it.first == start } ?: dests[0]
        for (d in dests) if (d !== first && cx.screens.none { it.first == d.first }) cx.screens.add(Triple(d.first, d.second, cx.env))
        return block(first.second, cx.copy(depth = cx.depth + 1))
    }

    // ------------------------------------------------------------------ кнопки

    private fun button(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val n = s.name
        val cm = colorsArg(ev, argOf(a, "colors"))
        val shape = argOf(a, "shape")?.let { ev.shape(it) } ?: full()
        var cont: Paint? = null
        var bg: Paint? = null
        var border: Paint? = null
        var hpad = 24f
        var shadow = 0f
        when (n) {
            "Button" -> { bg = tk(Tok.PRIMARY); cont = tk(Tok.ON_PRIMARY) }
            "FilledTonalButton" -> { bg = tk(Tok.SECONDARY_CONTAINER); cont = tk(Tok.ON_SECONDARY_CONTAINER) }
            "ElevatedButton" -> { bg = tk(Tok.SURFACE_LOW); cont = tk(Tok.PRIMARY); shadow = 1f }
            "OutlinedButton" -> { cont = tk(Tok.PRIMARY); border = tk(Tok.OUTLINE) }
            else -> { cont = tk(Tok.PRIMARY); hpad = 12f }
        }
        cm["containerColor"]?.let { bg = it }
        cm["backgroundColor"]?.let { bg = it }
        cm["contentColor"]?.let { cont = it }
        val e = El(K_ROW, "Button").withMods(ms)
        val extra = ArrayList<ModEl>()
        extra.add(MBound(58f, null, 40f, null))
        if (shadow > 0f) extra.add(MShadow(shadow, shape))
        if (bg != null) extra.add(MBg(bg, shape, null))
        if (border != null) extra.add(MBorder(1f, border, shape))
        val body = s.lambda ?: lamBody(argOf(a, "content"))
        val kidsList = body?.let { block(it, cx.copy(content = cont ?: tk(Tok.PRIMARY), style = style("labelLarge"), depth = cx.depth + 1)) } ?: emptyList()
        val pv = argOf(a, "contentPadding")?.let { ev.paddingValues(it) }
        val lead = kidsList.firstOrNull()?.kind == K_ICON
        extra.add(
            if (pv != null) MPad(pv[0], pv[1], pv[2], pv[3])
            else MPad(if (lead) 16f else hpad, 8f, hpad, 8f),
        )
        e.mods = e.mods + extra
        e.spacing = 8f; e.main = 1; e.cross = 1; e.group = true
        e.kids.addAll(kidsList)
        return e
    }

    private fun iconButton(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val cm = colorsArg(ev, argOf(a, "colors"))
        var bg: Paint? = null
        var cont: Paint = cx.content
        var border: Paint? = null
        when (s.name) {
            "FilledIconButton" -> { bg = tk(Tok.PRIMARY); cont = tk(Tok.ON_PRIMARY) }
            "FilledTonalIconButton" -> { bg = tk(Tok.SECONDARY_CONTAINER); cont = tk(Tok.ON_SECONDARY_CONTAINER) }
            "OutlinedIconButton" -> { border = tk(Tok.OUTLINE_VARIANT); cont = tk(Tok.ON_SURFACE_VARIANT) }
        }
        cm["containerColor"]?.let { bg = it }
        cm["contentColor"]?.let { cont = it }
        val e = El(K_BOX, "IconButton").withMods(ms)
        val extra = ArrayList<ModEl>()
        extra.add(MSize(40f, 40f))
        if (bg != null) extra.add(MBg(bg, full(), null))
        if (border != null) extra.add(MBorder(1f, border, full()))
        e.mods = e.mods + extra
        e.boxAl = 4
        e.group = true
        val body = s.lambda ?: lamBody(argOf(a, "content"))
        body?.let { e.kids.addAll(block(it, cx.copy(content = cont, depth = cx.depth + 1))) }
        return e
    }

    private fun fab(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val n = s.name
        val col = argOf(a, "containerColor")?.let { ev.color(it) } ?: tk(Tok.PRIMARY_CONTAINER)
        val cont = argOf(a, "contentColor")?.let { ev.color(it) } ?: onColor(col)
        val shape = argOf(a, "shape")?.let { ev.shape(it) }
        val e: El
        if (n == "ExtendedFloatingActionButton") {
            e = El(K_ROW, "ExtendedFAB").withMods(ms).also { it.comp = "ext-fab"; it.group = true }
            e.mods = e.mods + listOf<ModEl>(MSize(null, 56f), MShadow(3f, shape ?: Shp.all(16f)), MBg(col, shape ?: Shp.all(16f), null), MPad(16f, 0f, 16f, 0f))
            e.spacing = 8f; e.main = 1; e.cross = 1
            val c2 = cx.copy(content = cont, style = style("labelLarge"), depth = cx.depth + 1)
            slotNamed(a, "icon", c2).let { e.kids.addAll(it) }
            slotNamed(a, "text", c2).let { e.kids.addAll(it) }
            (s.lambda ?: lamBody(argOf(a, "content")))?.let { e.kids.addAll(block(it, c2)) }
        } else {
            val size = when (n) { "SmallFloatingActionButton" -> 40f; "LargeFloatingActionButton" -> 96f; else -> 56f }
            val r = when (n) { "SmallFloatingActionButton" -> 12f; "LargeFloatingActionButton" -> 28f; else -> 16f }
            e = El(K_BOX, "FAB").withMods(ms).also { it.comp = "fab"; it.group = true }
            e.mods = e.mods + listOf<ModEl>(MSize(size, size), MShadow(3f, shape ?: Shp.all(r)), MBg(col, shape ?: Shp.all(r), null))
            e.boxAl = 4
            (s.lambda ?: lamBody(argOf(a, "content")))?.let { e.kids.addAll(block(it, cx.copy(content = cont, depth = cx.depth + 1))) }
        }
        e.group = true
        return e
    }

    // ------------------------------------------------------------------ поля и переключатели

    private fun textField(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val n = s.name
        val value = argOf(a, "value", 0)?.let { ev.str(it) } ?: ""
        val labelEls = slotNamed(a, "label", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), style = style("bodySmall"), depth = cx.depth + 1))
        val phEls = slotNamed(a, "placeholder", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), style = style("bodyLarge"), depth = cx.depth + 1))
        val lead = slotNamed(a, "leadingIcon", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), depth = cx.depth + 1))
        val trail = slotNamed(a, "trailingIcon", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), depth = cx.depth + 1))
        val e = El(K_ROW, "TextField").withMods(ms).also { it.comp = "textfield"; it.group = true }
        val extra = ArrayList<ModEl>()
        if (n != "BasicTextField") {
            extra.add(MBound(280f, null, 56f, null))
            if (n == "OutlinedTextField") {
                val shape = argOf(a, "shape")?.let { ev.shape(it) } ?: Shp.all(4f)
                extra.add(MBorder(1f, tk(Tok.OUTLINE), shape))
                e.role = "focus:box"
            } else {
                val shape = argOf(a, "shape")?.let { ev.shape(it) } ?: Shp(4f, 4f, 0f, 0f)
                extra.add(MBg(tk(Tok.SURFACE_HIGHEST), shape, null))
            }
            extra.add(MPad(16f, 0f, 16f, 0f))
        }
        e.mods = e.mods + extra
        e.spacing = 12f; e.cross = 1; e.group = true
        e.kids.addAll(lead)
        val col = El(K_COL, "Field")
        col.weight = 1f
        col.main = 1
        val hasLabel = labelEls.isNotEmpty()
        if (value.isNotEmpty()) {
            for (l in labelEls) col.kids.add(l)
            col.kids.add(textEl(value, style("bodyLarge"), tk(Tok.ON_SURFACE)))
        } else if (hasLabel) {
            // подпись без значения лежит в поле крупно, как плейсхолдер
            val lab = labelEls[0]
            lab.fs = 16f; lab.lineH = 24f
            lab.role = if (n == "OutlinedTextField") "focus:label" else ""
            col.kids.add(lab)
        } else for (p in phEls) col.kids.add(p)
        col.mods = listOf(MFill(1f, null))
        e.kids.add(col)
        e.kids.addAll(trail)
        return e
    }

    private fun switch(s: KCall, ev: Ev, ms: ModSet): El {
        val on = argOf(s.args, "checked", 0)?.let { ev.bool(it) } ?: false
        val e = El(K_BOX, "Switch").withMods(ms).also { it.comp = "switch"; it.group = true }
        val extra = ArrayList<ModEl>()
        extra.add(MSize(52f, 32f))
        extra.add(MBg(if (on) tk(Tok.PRIMARY) else tk(Tok.SURFACE_HIGHEST), full(), null))
        if (!on) extra.add(MBorder(2f, tk(Tok.OUTLINE), full()))
        e.mods = e.mods + extra
        e.role = "switch:track"
        e.group = true
        val d = if (on) 24f else 16f
        val th = El(K_BOX, "Thumb")
        th.mods = listOf(MSize(d, d), MPad(if (on) 0f else 8f, 0f, if (on) 4f else 0f, 0f), MBg(if (on) tk(Tok.ON_PRIMARY) else tk(Tok.OUTLINE), full(), null))
        th.role = "switch:thumb"
        th.selfAl = Al(if (on) 2 else 0, 1)
        // отступ слева/справа лежит внутри размера, поэтому размер задаём явно
        th.mods = listOf(MOffset(if (on) -4f else 8f, 0f), MSize(d, d), MBg(if (on) tk(Tok.ON_PRIMARY) else tk(Tok.OUTLINE), full(), null))
        e.kids.add(th)
        return e
    }

    private fun checkbox(s: KCall, ev: Ev, ms: ModSet): El {
        val on = argOf(s.args, "checked", 0)?.let { ev.bool(it) } ?: false
        val e = El(K_BOX, "Checkbox").withMods(ms).also { it.comp = "checkbox"; it.group = true }
        e.mods = e.mods + MSize(24f, 24f)
        e.boxAl = 4
        e.group = true
        val b = El(K_BOX, "Box")
        val m = ArrayList<ModEl>()
        m.add(MSize(18f, 18f))
        if (on) m.add(MBg(tk(Tok.PRIMARY), Shp.all(2f), null)) else m.add(MBorder(2f, tk(Tok.ON_SURFACE_VARIANT), Shp.all(2f)))
        b.mods = m
        b.boxAl = 4
        b.role = "check:box"
        b.group = true
        if (on) b.kids.add(iconEl("check", 14f, tk(Tok.ON_PRIMARY)))
        e.kids.add(b)
        return e
    }

    private fun radio(s: KCall, ev: Ev, ms: ModSet): El {
        val on = argOf(s.args, "selected", 0)?.let { ev.bool(it) } ?: false
        val e = El(K_BOX, "RadioButton").withMods(ms).also { it.comp = "radio"; it.group = true }
        e.mods = e.mods + listOf<ModEl>(MSize(20f, 20f), MBorder(2f, if (on) tk(Tok.PRIMARY) else tk(Tok.ON_SURFACE_VARIANT), full()))
        e.boxAl = 4
        e.role = "radio:ring"
        e.group = true
        if (on) {
            val d = El(K_BOX, "Dot")
            d.mods = listOf(MSize(10f, 10f), MBg(tk(Tok.PRIMARY), full(), null))
            d.role = "radio:dot"
            e.kids.add(d)
        }
        return e
    }

    private fun fraction(ev: Ev, v: List<KT>?, range: List<KT>?, def: Float): Float {
        val body = lamBody(v) ?: v
        val x = body?.let { ev.num(it) } ?: return def
        var lo = 0f
        var hi = 1f
        if (range != null) {
            val dots = range.indexOfFirst { it.isP("..") }
            if (dots > 0) {
                lo = ev.num(range.subList(0, dots)) ?: 0f
                hi = ev.num(range.subList(dots + 1, range.size)) ?: 1f
            }
        }
        return if (hi > lo) ((x - lo) / (hi - lo)).coerceIn(0f, 1f) else def
    }

    private fun slider(s: KCall, ev: Ev, ms: ModSet): El {
        val f = fraction(ev, argOf(s.args, "value", 0), argOf(s.args, "valueRange"), 0.5f)
        val e = El(K_ROW, "Slider").withMods(ms).also { it.comp = "slider"; it.group = true }
        e.mods = listOf<ModEl>(MFill(1f, null)) + e.mods + MBound(null, null, 20f, null)
        e.cross = 1
        e.group = true
        if (f > 0f) {
            val act = El(K_BOX, "Active")
            act.weight = f
            act.mods = listOf(MSize(null, 4f), MBg(tk(Tok.PRIMARY), Shp(Shp.FULL, 0f, 0f, Shp.FULL), null))
            e.kids.add(act)
        }
        val th = El(K_BOX, "Thumb")
        th.mods = listOf(MSize(20f, 20f), MBg(tk(Tok.PRIMARY), full(), null))
        e.kids.add(th)
        if (f < 1f) {
            val rest = El(K_BOX, "Track")
            rest.weight = 1f - f
            rest.mods = listOf(MSize(null, 4f), MBg(tk(Tok.SECONDARY_CONTAINER), Shp(0f, Shp.FULL, Shp.FULL, 0f), null))
            e.kids.add(rest)
        }
        return e
    }

    private fun linearProgress(s: KCall, ev: Ev, ms: ModSet): El {
        val f = fraction(ev, argOf(s.args, "progress", 0), null, 0.4f)
        val e = El(K_BOX, "Progress").withMods(ms).also { it.comp = "progress"; it.group = true }
        e.mods = listOf<ModEl>(MSize(240f, 4f)) + e.mods + MBg(tk(Tok.SECONDARY_CONTAINER), full(), null)
        e.role = "progress:track"
        e.group = true
        val act = El(K_BOX, "Active")
        act.mods = listOf(MFill(f, null), MSize(null, 4f), MBg(tk(Tok.PRIMARY), full(), null))
        act.role = "progress:active"
        act.selfAl = Al(0, 1)
        e.kids.add(act)
        return e
    }

    private fun chip(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val on = argOf(a, "selected", 0)?.let { ev.bool(it) } ?: false
        val contentCol = if (on) tk(Tok.ON_SECONDARY_CONTAINER) else tk(Tok.ON_SURFACE_VARIANT)
        val c2 = cx.copy(content = contentCol, style = style("labelLarge"), depth = cx.depth + 1)
        val lead = slotNamed(a, "leadingIcon", c2)
        val trail = slotNamed(a, "trailingIcon", c2)
        val label = slotNamed(a, "label", c2)
        val shape = argOf(a, "shape")?.let { ev.shape(it) } ?: Shp.all(8f)
        val e = El(K_ROW, "Chip").withMods(ms).also { it.comp = "chip"; it.group = true }
        val extra = ArrayList<ModEl>()
        extra.add(MBound(null, null, 32f, null))
        if (on) extra.add(MBg(tk(Tok.SECONDARY_CONTAINER), shape, null)) else extra.add(MBorder(1f, tk(Tok.OUTLINE_VARIANT), shape))
        extra.add(MPad(if (lead.isNotEmpty()) 8f else 16f, 0f, if (trail.isNotEmpty()) 8f else 16f, 0f))
        e.mods = e.mods + extra
        e.spacing = 8f; e.cross = 1; e.main = 1; e.group = true
        e.role = "chip:bg"
        for (l in lead) { if (l.kind == K_ICON) { l.leafW = 18f; l.leafH = 18f } }
        e.kids.addAll(lead)
        for (l in label) l.role = "chip:label"
        e.kids.addAll(label)
        e.kids.addAll(trail)
        return e
    }

    private fun listItem(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val head = slotNamed(a, "headlineContent", cx.copy(content = tk(Tok.ON_SURFACE), style = style("bodyLarge"), depth = cx.depth + 1))
        val over = slotNamed(a, "overlineContent", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), style = style("labelSmall"), depth = cx.depth + 1))
        val sup = slotNamed(a, "supportingContent", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), style = style("bodyMedium"), depth = cx.depth + 1))
        val lead = slotNamed(a, "leadingContent", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), depth = cx.depth + 1))
        val trail = slotNamed(a, "trailingContent", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), style = style("labelSmall"), depth = cx.depth + 1))
        val e = El(K_ROW, "ListItem").withMods(ms).also { it.comp = "list-item"; it.group = true }
        val minH = if (sup.isNotEmpty() || over.isNotEmpty()) 72f else 56f
        e.mods = e.mods + listOf<ModEl>(MBound(null, null, minH, null), MBg(tk(Tok.SURFACE), null, null), MPad(16f, 8f, 24f, 8f))
        e.spacing = 16f; e.cross = 1; e.group = true
        e.kids.addAll(lead)
        val col = El(K_COL, "Text")
        col.weight = 1f
        col.main = 1
        col.mods = listOf(MFill(1f, null))
        col.kids.addAll(over); col.kids.addAll(head); col.kids.addAll(sup)
        e.kids.add(col)
        e.kids.addAll(trail)
        return e
    }

    private fun tabRow(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val sel = argOf(s.args, "selectedTabIndex", 0)?.let { ev.num(it) }?.toInt() ?: 0
        val e = El(K_ROW, "TabRow").withMods(ms).also { it.comp = "tabs"; it.group = true }
        e.mods = listOf<ModEl>(MFill(1f, null)) + e.mods + MBg(tk(Tok.SURFACE), null, null)
        e.group = true
        val c2 = cx.copy(counter = intArrayOf(0, sel), depth = cx.depth + 1)
        (s.lambda ?: lamBody(argOf(s.args, "tabs")))?.let { e.kids.addAll(block(it, c2)) }
        return e
    }

    private fun tab(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val idx = cx.counter[0]
        cx.counter[0] = idx + 1
        val on = argOf(a, "selected", 0)?.let { ev.bool(it) } ?: (idx == cx.counter.getOrElse(1) { 0 })
        val col = if (on) tk(Tok.PRIMARY) else tk(Tok.ON_SURFACE_VARIANT)
        val c2 = cx.copy(content = col, style = style("titleSmall"), depth = cx.depth + 1)
        val icon = slotNamed(a, "icon", c2)
        val text = slotNamed(a, "text", c2)
        val e = El(K_BOX, "Tab").withMods(ms)
        e.weight = 1f
        e.mods = e.mods + MSize(null, if (icon.isNotEmpty() && text.isNotEmpty()) 64f else 48f)
        e.boxAl = 4
        e.group = true
        val c = El(K_COL, "Content")
        c.cross = 1
        c.kids.addAll(icon); c.kids.addAll(text)
        e.kids.add(c)
        if (on) {
            val ind = El(K_LEAF, "Indicator")
            ind.mods = listOf(MFill(0.7f, null), MSize(null, 3f), MBg(tk(Tok.PRIMARY), Shp(3f, 3f, 0f, 0f), null))
            ind.selfAl = Al(1, 2)
            e.kids.add(ind)
        }
        return e
    }

    // ------------------------------------------------------------------ панели

    private fun navBar(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val bg = argOf(s.args, "containerColor")?.let { ev.color(it) } ?: tk(Tok.SURFACE_CONTAINER)
        val e = El(K_ROW, "NavigationBar").withMods(ms).also { it.comp = "nav-bar"; it.group = true }
        e.mods = listOf<ModEl>(MFill(1f, null), MSize(null, 80f)) + e.mods + MBg(bg, null, null)
        e.cross = 1; e.group = true
        val c2 = cx.copy(counter = intArrayOf(0), depth = cx.depth + 1)
        (s.lambda ?: lamBody(argOf(s.args, "content")))?.let { e.kids.addAll(block(it, c2)) }
        return e
    }

    private fun navItem(s: KCall, cx: Ctx, ev: Ev): El {
        val a = s.args
        val idx = cx.counter[0]
        cx.counter[0] = idx + 1
        val on = argOf(a, "selected", 0)?.let { ev.bool(it) } ?: (idx == 0)
        val ic = if (on) tk(Tok.ON_SECONDARY_CONTAINER) else tk(Tok.ON_SURFACE_VARIANT)
        val icons = slotNamed(a, "icon", cx.copy(content = ic, depth = cx.depth + 1))
        val lab = slotNamed(a, "label", cx.copy(content = if (on) tk(Tok.ON_SURFACE) else tk(Tok.ON_SURFACE_VARIANT), style = style("labelMedium"), depth = cx.depth + 1))
        val e = El(K_COL, "NavigationItem").withMods(ModSet().also { it.weight = 1f })
        e.mods = listOf(MFill(null, 1f), MPad(0f, 12f, 0f, 0f))
        e.cross = 1; e.spacing = 4f; e.group = true
        val pill = El(K_BOX, "Indicator")
        pill.mods = if (on) listOf(MSize(64f, 32f), MBg(tk(Tok.SECONDARY_CONTAINER), full(), null)) else listOf(MSize(64f, 32f))
        pill.boxAl = 4
        if (on) { pill.role = "pick:ind"; pill.group = true }
        pill.kids.addAll(icons)
        e.kids.add(pill)
        e.kids.addAll(lab)
        return e
    }

    private fun titleEls(a: List<KArg>, cx: Ctx, st: TStyle): List<El> =
        slotNamed(a, "title", cx.copy(content = tk(Tok.ON_SURFACE), style = st, depth = cx.depth + 1))

    private fun topBar(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val n = s.name
        val big = n == "MediumTopAppBar" || n == "LargeTopAppBar"
        val h = when (n) { "MediumTopAppBar" -> 112f; "LargeTopAppBar" -> 152f; else -> 64f }
        val cm = colorsArg(ev, argOf(a, "colors"))
        val bg = cm["containerColor"] ?: tk(Tok.SURFACE)
        val nav = slotNamed(a, "navigationIcon", cx.copy(content = cm["navigationIconContentColor"] ?: tk(Tok.ON_SURFACE), depth = cx.depth + 1))
        val acts = slotNamed(a, "actions", cx.copy(content = cm["actionIconContentColor"] ?: tk(Tok.ON_SURFACE_VARIANT), depth = cx.depth + 1))
        val title = titleEls(a, cx.copy(content = cm["titleContentColor"] ?: tk(Tok.ON_SURFACE)), style(if (n == "LargeTopAppBar") "headlineMedium" else if (n == "MediumTopAppBar") "headlineSmall" else "titleLarge"))
        val e = El(K_BOX, "TopAppBar").withMods(ms).also { it.comp = "top-bar"; it.group = true }
        e.mods = listOf<ModEl>(MFill(1f, null), MSize(null, h)) + e.mods + MBg(bg, null, null)
        e.group = true
        for (x in nav) { margin48(x); x.selfAl = Al(0, if (big) 0 else 1); e.kids.add(x) }
        val navW = nav.isNotEmpty()
        if (acts.isNotEmpty()) {
            val r = El(K_ROW, "Actions")
            r.cross = 1
            r.selfAl = Al(2, if (big) 0 else 1)
            for (x in acts) margin48(x)
            r.kids.addAll(acts)
            r.mods = listOf(MPad(0f, 0f, 4f, 0f))
            e.kids.add(r)
        }
        for (t in title) {
            if (big) { t.selfAl = Al(0, 2); t.mods = t.mods + MPad(16f, 0f, 16f, if (n == "LargeTopAppBar") 28f else 24f) }
            else if (n == "CenterAlignedTopAppBar") t.selfAl = Al(1, 1)
            else { t.selfAl = Al(0, 1); t.mods = t.mods + MPad(if (navW) 64f else 16f, 0f, 0f, 0f) }
            e.kids.add(t)
        }
        return e
    }

    /** Кнопка в панели занимает 48 x 48 (отступ 4), как в Compose. */
    private fun margin48(x: El) {
        if (x.name == "IconButton") x.mods = listOf<ModEl>(MPad(4f, 4f, 4f, 4f)) + x.mods
    }

    private fun bottomBar(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val bg = argOf(a, "containerColor")?.let { ev.color(it) } ?: tk(Tok.SURFACE_CONTAINER)
        val e = El(K_BOX, "BottomAppBar").withMods(ms)
        e.mods = listOf<ModEl>(MFill(1f, null), MSize(null, 80f)) + e.mods + MBg(bg, null, null)
        e.group = true
        val acts = slotNamed(a, "actions", cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), depth = cx.depth + 1))
        val body = s.lambda ?: lamBody(argOf(a, "content"))
        val r = El(K_ROW, "Actions")
        r.cross = 1
        r.selfAl = Al(0, 1)
        r.mods = listOf(MPad(4f, 0f, 0f, 0f))
        for (x in acts) margin48(x)
        r.kids.addAll(acts)
        body?.let { r.kids.addAll(block(it, cx.copy(content = tk(Tok.ON_SURFACE_VARIANT), depth = cx.depth + 1))) }
        if (r.kids.isNotEmpty()) e.kids.add(r)
        for (f in slotNamed(a, "floatingActionButton", cx.copy(depth = cx.depth + 1))) { f.selfAl = Al(2, 1); f.mods = listOf<ModEl>(MPad(0f, 0f, 16f, 0f)) + f.mods; e.kids.add(f) }
        return e
    }

    private fun scaffold(s: KCall, cx: Ctx, ev: Ev, ms: ModSet): El {
        val a = s.args
        val c1 = cx.copy(depth = cx.depth + 1)
        val top = one(slotNamed(a, "topBar", c1), "Row")
        val bottom = one(slotNamed(a, "bottomBar", c1), "Row")
        val fab = one(slotNamed(a, "floatingActionButton", c1), "Row")
        val wide = C(0f, cx.screenW, 0f, C.INF)
        top?.let { CmpLayout.measure(it, wide) }
        bottom?.let { CmpLayout.measure(it, wide) }
        val bg = argOf(a, "containerColor")?.let { ev.color(it) } ?: tk(Tok.SURFACE)
        val cc = argOf(a, "contentColor")?.let { ev.color(it) } ?: onColor(bg)
        val e = El(K_BOX, "Scaffold").withMods(ms)
        e.mods = listOf<ModEl>(MFill(1f, 1f)) + e.mods + MBg(bg, null, null)
        e.group = true
        // содержимое получает отступы под панели через параметр innerPadding
        val bodyToks = s.lambda ?: lamBody(argOf(a, "content"))
        if (bodyToks != null) {
            val env = cx.env.child()
            val pname = s.lambdaParams.firstOrNull() ?: argOf(a, "content")?.let { v -> KtParse.lambda(v.subList(1, maxOf(1, v.size - 1))).first.firstOrNull() }
            if (pname != null) {
                val tops = top?.h ?: 0f
                val bots = bottom?.h ?: 0f
                env.put(pname, KtLex.lex("PaddingValues(top = ${tops}f, bottom = ${bots}f)"), env)
            }
            e.kids.addAll(block(bodyToks, cx.copy(env = env, content = cc, depth = cx.depth + 1)))
        }
        if (top != null) { top.selfAl = Al(0, 0); e.kids.add(top) }
        if (bottom != null) { bottom.selfAl = Al(0, 2); e.kids.add(bottom) }
        if (fab != null) {
            val center = argOf(a, "floatingActionButtonPosition")?.lastOrNull { it.k == 'i' }?.s == "Center"
            fab.selfAl = Al(if (center) 1 else 2, 2)
            fab.mods = listOf<ModEl>(MPad(16f, 0f, 16f, 16f + (bottom?.h ?: 0f))) + fab.mods
            e.kids.add(fab)
        }
        return e
    }

    private fun dialog(s: KCall, cx: Ctx, ev: Ev): El {
        val a = s.args
        val c1 = cx.copy(depth = cx.depth + 1)
        val title = slotNamed(a, "title", c1.copy(content = tk(Tok.ON_SURFACE), style = style("headlineSmall")))
        val text = slotNamed(a, "text", c1.copy(content = tk(Tok.ON_SURFACE_VARIANT), style = style("bodyMedium")))
        val dismiss = slotNamed(a, "dismissButton", c1)
        val confirm = slotNamed(a, "confirmButton", c1)
        val card = El(K_COL, "AlertDialog").also { it.comp = "dialog"; it.group = true }
        card.mods = listOf(MBound(280f, 560f, null, null), MBg(tk(Tok.SURFACE_HIGH), Shp.all(28f), null), MPad(24f, 24f, 24f, 24f))
        card.spacing = 16f; card.group = true
        card.kids.addAll(title); card.kids.addAll(text)
        if (dismiss.isNotEmpty() || confirm.isNotEmpty()) {
            val r = El(K_ROW, "Buttons")
            r.main = 2; r.spacing = 8f; r.cross = 1
            r.mods = listOf(MFill(1f, null))
            r.kids.addAll(dismiss); r.kids.addAll(confirm)
            card.kids.add(r)
        }
        val root = El(K_BOX, "Dialog")
        root.mods = listOf(MFill(1f, 1f), MBg(Paint(0xFF000000.toInt(), -1, 0.32f), null, null))
        root.boxAl = 4; root.group = true
        root.kids.add(card)
        (s.lambda ?: lamBody(argOf(a, "content")))?.let { card.kids.addAll(block(it, c1)) }
        return root
    }
}
