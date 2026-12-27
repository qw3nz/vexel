package github.qwenz.vexel.data.project

import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Tok
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.data.project.cimport.C
import github.qwenz.vexel.data.project.cimport.CmpBuild
import github.qwenz.vexel.data.project.cimport.CmpLayout
import github.qwenz.vexel.data.project.cimport.Ctx
import github.qwenz.vexel.data.project.cimport.El
import github.qwenz.vexel.data.project.cimport.Emit
import github.qwenz.vexel.data.project.cimport.Env
import github.qwenz.vexel.data.project.cimport.ImportWarn
import github.qwenz.vexel.data.project.cimport.K_BOX
import github.qwenz.vexel.data.project.cimport.KFun
import github.qwenz.vexel.data.project.cimport.skipStmt
import github.qwenz.vexel.data.project.cimport.KT
import github.qwenz.vexel.data.project.cimport.KtLex
import github.qwenz.vexel.data.project.cimport.KtParse
import github.qwenz.vexel.data.project.cimport.MBg
import github.qwenz.vexel.data.project.cimport.MSize
import github.qwenz.vexel.data.project.cimport.Paint
import github.qwenz.vexel.data.project.cimport.Cls
import github.qwenz.vexel.data.project.cimport.Strs
import github.qwenz.vexel.data.project.cimport.TStyle
import github.qwenz.vexel.data.project.cimport.matchClose

/** Фабрика иконок: имя Material-иконки, центр, размер, токен цвета (или -1) и RGB, если токена нет. */
typealias IconMaker = (name: String, cx: Float, cy: Float, size: Float, tok: Int, rgb: Int) -> List<Node>?

/**
 * Импорт Jetpack Compose: разбирает Kotlin-код (один файл или весь проект) с @Composable-функциями
 * и строит слои Vexel (группы с раскладками linear/frame и отступами), которые потом можно править в редакторе.
 *
 * Для проекта точка входа ищется так: тело `setContent { }` из Activity, иначе композиция, которую никто не вызывает.
 * Экраны NavHost (composable("route") { }) выкладываются в ряд, стартовый - первым.
 */
object ComposeImport {
    class Result(
        val nodes: List<Node>,
        val width: Float,
        val height: Float,
        val name: String,
        val warnings: List<ImportWarn>,
        /** Сколько экранов выложено (стартовый и найденные в NavHost). */
        val screens: Int = 1,
        /** Сколько @Composable-функций найдено во всех файлах. */
        val composables: Int = 0,
        /** Те же слои по экранам (имя, слои), каждый экран сдвинут в начало полотна; для фреймов проекта. */
        val pages: List<Pair<String, List<Node>>> = emptyList(),
    )

    fun parse(
        code: String,
        tone: Tone,
        canvasW: Float = 390f,
        canvasH: Float = 844f,
        originX: Float = 0f,
        originY: Float = 0f,
        icons: IconMaker? = null,
    ): Result = parseProject(listOf("code.kt" to code), tone, canvasW, canvasH, originX, originY, "ru", icons)

    /** [files]: пары (имя файла, текст). Функции и экраны из всех файлов видны друг другу. */
    fun parseProject(
        files: List<Pair<String, String>>,
        tone: Tone,
        canvasW: Float = 390f,
        canvasH: Float = 844f,
        originX: Float = 0f,
        originY: Float = 0f,
        lang: String = "ru",
        icons: IconMaker? = null,
    ): Result {
        val warns = ArrayList<ImportWarn>()
        // файлы строк (assets/lang/xx.json, values/strings.xml) идут вместе с кодом; из них берутся настоящие подписи
        Strs.map = Strs.build(files, lang)
        Cls.map = emptyMap()
        val ktFiles = files.filter { it.first.endsWith(".kt") || it.first.endsWith(".kts") || it.first == "code.kt" || it.first == "pasted.kt" }
        val allToks = ArrayList<KT>()
        val allFuns = ArrayList<KFun>()
        val topVals = ArrayList<Pair<String, List<KT>>>()
        for ((_, text) in ktFiles) {
            val t = KtLex.lex(text)
            allToks.addAll(t)
            allFuns.addAll(KtParse.functions(t))
            // константы верхнего уровня (PageMargin = 20.dp, цвета, размеры) видны всем файлам
            topVals.addAll(topLevelVals(t))
        }
        Cls.map = Cls.scan(allToks)
        val byName = HashMap<String, KFun>()
        for (f in allFuns) if (f.composable) byName.putIfAbsent(f.name, f)
        val comps = allFuns.filter { it.composable && !it.preview }

        // точка входа: setContent { ... } (Activity), иначе корневая композиция
        val entry = setContentBody(allToks)
        val root: KFun? = if (entry == null) pickRoot(comps) else null
        val name = root?.name ?: if (entry != null) "MainActivity" else "Compose"
        val bodyToks = entry ?: root?.body ?: allToks

        val env = Env(null)
        for ((n, v) in topVals) env.put(n, v, env)
        val globalEnv = Env(null)
        for ((n, v) in topVals) globalEnv.put(n, v, globalEnv)
        CmpBuild.globals = globalEnv
        CmpBuild.canvasW = canvasW
        root?.params?.forEach { p -> p.default?.let { env.put(p.name, it, env) } }
        val screens = ArrayList<Triple<String, List<KT>, Env>>()
        val cx = Ctx(
            env = env, content = Paint(0, Tok.ON_SURFACE), style = TStyle(16f, 400, 24f),
            screenW = canvasW, screenH = canvasH, file = byName, warns = warns, depth = 0, counter = intArrayOf(0), screens = screens,
        )
        val em = Emit(tone) { n, x, y, size, color -> icons?.invoke(n, x, y, size, color.tok, color.argb) }

        CmpBuild.sites.clear()
        CmpBuild.forced = null
        var shown = 0
        val parts = ArrayList<Triple<String, Set<String>, Float>>()
        fun layoutScreen(title: String, toks: List<KT>, c: Ctx, ox: Float): Boolean {
            val kids = CmpBuild.block(toks, c)
            if (kids.isEmpty()) return false
            val screen = El(K_BOX, if (shown == 0) "Screen" else "Screen $title")
            screen.mods = listOf(MSize(canvasW, canvasH), MBg(Paint(0, Tok.SURFACE), null, null))
            screen.group = true
            screen.kids.addAll(kids)
            CmpLayout.measure(screen, C(canvasW, canvasW, canvasH, canvasH))
            val from = em.nodes.size
            CmpLayout.place(screen, ox, originY, em)
            // прокручиваемое содержимое длиннее экрана: оставляем только видимую часть, как на телефоне
            val bottom = originY + canvasH
            var k = from
            while (k < em.nodes.size) {
                val nd = em.nodes[k]
                if (nd.y >= bottom - 1f) { em.nodes.removeAt(k); continue }
                if (nd.y + nd.h > bottom && (nd.kind == NodeKind.RECT || nd.kind == NodeKind.ELLIPSE)) em.nodes[k] = nd.copy(h = bottom - nd.y)
                k++
            }
            parts.add(Triple(title, em.nodes.subList(from, em.nodes.size).mapTo(HashSet()) { it.id }, ox - originX))
            shown++
            return true
        }

        if (!layoutScreen(name, bodyToks, cx, originX)) warns.add(ImportWarn("empty", name))
        // переключатели экранов (when (page) { 0 -> A(); 1 -> B() }): остальные страницы строим тем же деревом с другой веткой
        val switches = CmpBuild.sites.entries.map { it.key to it.value }
        for ((id, site) in switches) {
            for ((i, nm) in site.names.withIndex()) {
                if (i == site.chosen || shown >= 8) continue
                CmpBuild.forced = id to i
                try { layoutScreen(nm, bodyToks, cx, originX + shown * (canvasW + 48f)) } finally { CmpBuild.forced = null }
            }
        }
        // экраны навигации, найденные по пути (их список может пополняться, пока строим)
        var i = 0
        while (i < screens.size && shown < 8) {
            val (route, toks, e) = screens[i]
            layoutScreen(route, toks, cx.copy(env = e), originX + shown * (canvasW + 48f))
            i++
        }
        if (shown == 0) shown = 1
        val done = em.finish()
        val pages = parts.map { (title, ids, dx) -> title to done.filter { it.id in ids }.map { it.copy(x = it.x - dx) } }
        return Result(done, canvasW + (shown - 1) * (canvasW + 48f), canvasH, name, warns, shown, comps.size, pages)
    }

    /** Тело первого setContent { ... } в проекте. */
    private fun setContentBody(toks: List<KT>): List<KT>? {
        for (i in 0 until toks.size - 1) {
            if (!toks[i].isI("setContent")) continue
            var j = i + 1
            if (toks[j].isP("(")) { val c = matchClose(toks, j); j = c + 1 }
            if (j < toks.size && toks[j].isP("{")) {
                val c = matchClose(toks, j)
                if (c > j + 1) return toks.subList(j + 1, c)
            }
        }
        return null
    }

    /** Корень: композиция, которую не вызывает никакая другая; если таких несколько, берём с «Screen/App/Main» в имени или первую. */
    private fun pickRoot(comps: List<KFun>): KFun? {
        if (comps.isEmpty()) return null
        val called = HashSet<String>()
        for (f in comps) for (i in 0 until f.body.size - 1) {
            val t = f.body[i]
            if (t.k == 'i' && f.body[i + 1].isP("(") && t.s != f.name) called.add(t.s)
        }
        val roots = comps.filter { it.name !in called }
        if (roots.isEmpty()) return comps.first()
        return roots.firstOrNull { r -> listOf("Screen", "App", "Main", "Page").any { r.name.contains(it) } } ?: roots.first()
    }

    /** Константы верхнего уровня:  (тела функций и классов пропускаются). */
    private fun topLevelVals(t: List<KT>): List<Pair<String, List<KT>>> {
        val out = ArrayList<Pair<String, List<KT>>>()
        var i = 0
        while (i < t.size) {
            val k = t[i]
            if (k.k == 'p' && (k.s == "(" || k.s == "[" || k.s == "{")) { i = matchClose(t, i) + 1; continue }
            if (k.isI("val") && t.getOrNull(i + 1)?.k == 'i') {
                // val X = ..., val X: Type = ..., val X: Type get() = ...
                var j = i + 2
                var eq = -1
                while (j < t.size && j < i + 40) {
                    val x = t[j]
                    if (x.isP("=")) { eq = j; break }
                    if (x.isI("get") && t.getOrNull(j + 1)?.isP("(") == true && t.getOrNull(j + 2)?.isP(")") == true && t.getOrNull(j + 3)?.isP("=") == true) { eq = j + 3; break }
                    if (x.isI("val") || x.isI("var") || x.isI("fun") || x.isI("class") || x.isP("{") || x.isP(";") || x.isI("by")) break
                    j++
                }
                if (eq > 0) {
                    val e = skipStmt(t, eq + 1)
                    if (e > eq + 1) out.add(t[i + 1].s to t.subList(eq + 1, e))
                    i = e
                    continue
                }
            }
            i++
        }
        return out
    }
}
