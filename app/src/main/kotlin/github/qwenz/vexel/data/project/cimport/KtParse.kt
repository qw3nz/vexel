package github.qwenz.vexel.data.project.cimport

/**
 * Лёгкий разбор Kotlin для импорта Compose-кода: лексер и разбор тела функции на «вызовы».
 * Полный Kotlin не нужен: берутся @Composable-функции, вызовы с аргументами и вложенными лямбдами, val-константы, if/for/repeat.
 * Всё остальное пропускается, а выражения (dp, цвета, формы, модификаторы) считаются позже в [Ev].
 */
internal class KT(val k: Char, val s: String, val nl: Boolean) {
    // k: 'i' - имя, 'n' - число, 's' - строка, 'p' - знак
    fun isP(p: String) = k == 'p' && s == p
    fun isI(n: String) = k == 'i' && s == n
    override fun toString() = s
}

internal class KArg(val name: String?, val v: List<KT>)

internal sealed class KStmt
internal class KCall(val name: String, val args: List<KArg>, val lambda: List<KT>?, val lambdaParams: List<String>, val recv: List<KT> = emptyList()) : KStmt()
internal class KIf(val cond: List<KT>, val thenB: List<KT>, val elseB: List<KT>?) : KStmt()
internal class KVal(val name: String, val v: List<KT>) : KStmt()
internal class KFor(val param: String?, val count: Int?, val body: List<KT>) : KStmt()
internal class KWhen(val subject: List<KT>?, val branches: List<Pair<List<KT>, List<KT>>>) : KStmt()

internal class KParam(val name: String, val type: String, val default: List<KT>?)
internal class KFun(val name: String, val params: List<KParam>, val body: List<KT>, val composable: Boolean, val preview: Boolean)

internal object KtLex {
    private val twoChar = setOf("->", "==", "!=", "<=", ">=", "&&", "||", "?:", "::", "..", "+=", "-=", "?.", "!!")

    fun lex(src: String): List<KT> {
        val out = ArrayList<KT>()
        var i = 0
        val n = src.length
        var nl = false
        fun add(k: Char, s: String) { out.add(KT(k, s, nl)); nl = false }
        while (i < n) {
            val c = src[i]
            when {
                c == '\n' -> { nl = true; i++ }
                c.isWhitespace() -> i++
                c == '/' && i + 1 < n && src[i + 1] == '/' -> { while (i < n && src[i] != '\n') i++ }
                c == '/' && i + 1 < n && src[i + 1] == '*' -> {
                    var depth = 1
                    i += 2
                    while (i < n && depth > 0) {
                        if (src.startsWith("/*", i)) { depth++; i += 2 }
                        else if (src.startsWith("*/", i)) { depth--; i += 2 }
                        else { if (src[i] == '\n') nl = true; i++ }
                    }
                }
                c == '"' -> {
                    if (src.startsWith("\"\"\"", i)) {
                        val e = src.indexOf("\"\"\"", i + 3).let { if (it < 0) n else it }
                        add('s', src.substring(i + 3, e))
                        i = minOf(n, e + 3)
                    } else {
                        i++
                        val sb = StringBuilder()
                        while (i < n && src[i] != '"') {
                            val ch = src[i]
                            if (ch == '\\' && i + 1 < n) {
                                when (val e = src[i + 1]) {
                                    'n' -> sb.append('\n')
                                    't' -> sb.append('\t')
                                    '$' -> sb.append('\u0001')
                                    'u' -> {
                                        val hex = src.substring(i + 2, minOf(n, i + 6))
                                        val cp = hex.toIntOrNull(16)
                                        if (cp != null && hex.length == 4) { sb.append(cp.toChar()); i += 4 } else sb.append('u')
                                    }
                                    else -> sb.append(e)
                                }
                                i += 2
                            } else if (ch == '$' && i + 1 < n && src[i + 1] == '{') {
                                val st = i
                                var d = 0
                                while (i < n) {
                                    if (src[i] == '{') d++
                                    else if (src[i] == '}') { d--; if (d == 0) { i++; break } }
                                    i++
                                }
                                sb.append(src, st, i)
                            } else { sb.append(ch); i++ }
                        }
                        i++
                        add('s', sb.toString())
                    }
                }
                c == '\'' -> {
                    i++
                    val sb = StringBuilder()
                    while (i < n && src[i] != '\'') {
                        if (src[i] == '\\' && i + 1 < n) { sb.append(src[i + 1]); i += 2 } else { sb.append(src[i]); i++ }
                    }
                    i++
                    add('s', sb.toString())
                }
                c.isDigit() -> {
                    val st = i
                    if (c == '0' && i + 1 < n && (src[i + 1] == 'x' || src[i + 1] == 'X')) {
                        i += 2
                        while (i < n && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                    } else {
                        while (i < n && (src[i].isDigit() || src[i] == '_')) i++
                        if (i + 1 < n && src[i] == '.' && src[i + 1].isDigit()) {
                            i++
                            while (i < n && (src[i].isDigit() || src[i] == '_')) i++
                        }
                        if (i < n && (src[i] == 'f' || src[i] == 'F' || src[i] == 'L')) i++
                    }
                    add('n', src.substring(st, i).replace("_", ""))
                }
                c.isLetter() || c == '_' -> {
                    val st = i
                    while (i < n && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                    add('i', src.substring(st, i))
                }
                c == '`' -> {
                    val e = src.indexOf('`', i + 1).let { if (it < 0) n else it }
                    add('i', src.substring(i + 1, e))
                    i = minOf(n, e + 1)
                }
                else -> {
                    if (i + 1 < n && src.substring(i, i + 2) in twoChar) { add('p', src.substring(i, i + 2)); i += 2 }
                    else { add('p', c.toString()); i++ }
                }
            }
        }
        return out
    }
}

internal fun matchClose(ts: List<KT>, i: Int): Int {
    var d = 0
    var j = i
    while (j < ts.size) {
        val t = ts[j]
        if (t.k == 'p') {
            when (t.s) {
                "(", "[", "{" -> d++
                ")", "]", "}" -> { d--; if (d == 0) return j }
            }
        }
        j++
    }
    return ts.size - 1
}

private val contPrev = setOf(".", "?.", "?:", "&&", "||", "+", "-", "*", "/", "%", "=", ",", "(", "[", "{", "->", ":", "==", "!=", "<", ">", "<=", ">=", "..", "+=", "-=")
private val contNext = setOf(".", "?.", "?:", "&&", "||", "+", "*", "/", "%", "->", "==", "!=", "=", ",", ")", "]", "}", ":", "?", "..", "!!")

private fun continues(prev: KT, next: KT): Boolean {
    if (next.k == 'p' && next.s in contNext) return true
    if (next.k == 'i' && (next.s == "else" || next.s == "catch" || next.s == "finally" || next.s == "by" || next.s == "is" || next.s == "in" || next.s == "as")) return true
    if (prev.k == 'p' && prev.s in contPrev) return true
    return false
}

/** Конец оператора, начавшегося в [from] (индекс первого токена следующего оператора). */
internal fun skipStmt(ts: List<KT>, from: Int): Int {
    var j = from
    while (j < ts.size) {
        val t = ts[j]
        if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) j = matchClose(ts, j) + 1
        else if (t.k == 'p' && (t.s == ")" || t.s == "]" || t.s == "}")) return if (j == from) j + 1 else j
        else if (t.k == 'p' && t.s == ";") return j + 1
        else j++
        if (j >= ts.size) return ts.size
        val nx = ts[j]
        if (nx.nl && !continues(ts[j - 1], nx)) return j
    }
    return j
}

/** Как skipStmt, но для ветки if без скобок: останавливается на else верхнего уровня (if (x) a else b). */
internal fun skipThen(ts: List<KT>, from: Int): Int {
    val e = skipStmt(ts, from)
    var j = from
    while (j < e) {
        val t = ts[j]
        if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) { j = matchClose(ts, j) + 1; continue }
        if (j > from && t.isI("else")) return j
        j++
    }
    return e
}

internal object KtParse {
    private val modifiers = setOf("private", "internal", "public", "inline", "suspend", "override", "open", "abstract", "final", "tailrec", "operator", "infix", "expect", "actual", "external")

    /** Аргументы вызова: токены между скобками, разделённые запятыми верхнего уровня. */
    fun args(inner: List<KT>): List<KArg> {
        val out = ArrayList<KArg>()
        var st = 0
        var i = 0
        fun cut(end: Int) {
            val seg = inner.subList(st, end)
            if (seg.isEmpty()) return
            if (seg.size >= 2 && seg[0].k == 'i' && seg[1].isP("=")) out.add(KArg(seg[0].s, seg.subList(2, seg.size)))
            else out.add(KArg(null, seg))
        }
        while (i < inner.size) {
            val t = inner[i]
            if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) { i = matchClose(inner, i) + 1; continue }
            if (t.isP(",")) { cut(i); st = i + 1 }
            i++
        }
        cut(inner.size)
        return out
    }

    /** Лямбда { a, b -> тело }: возвращает параметры и тело. */
    fun lambda(toks: List<KT>): Pair<List<String>, List<KT>> {
        var i = 0
        val names = ArrayList<String>()
        if (toks.isNotEmpty() && toks[0].isP("(")) {
            val c = matchClose(toks, 0)
            if (toks.getOrNull(c + 1)?.isP("->") == true) {
                val ids = toks.subList(1, c).filter { it.k == 'i' }.map { it.s }
                return listOf("(" + ids.joinToString(",") + ")") to toks.subList(c + 2, toks.size)
            }
        }
        while (i < toks.size && toks[i].k == 'i') {
            names.add(toks[i].s)
            i++
            if (i < toks.size && toks[i].isP(",")) { i++; continue }
            break
        }
        return if (i < toks.size && toks[i].isP("->") && names.isNotEmpty()) names to toks.subList(i + 1, toks.size)
        else if (toks.isNotEmpty() && toks[0].isP("->")) emptyList<String>() to toks.subList(1, toks.size)
        else emptyList<String>() to toks
    }

    fun stmts(ts: List<KT>): List<KStmt> {
        val out = ArrayList<KStmt>()
        var i = 0
        while (i < ts.size) {
            val t = ts[i]
            if (t.k == 'p' && (t.s == ";" || t.s == "}" || t.s == ")")) { i++; continue }
            if (t.k == 'i') {
                when (t.s) {
                    "val", "var" -> {
                        val end = skipStmt(ts, i)
                        val nameTok = ts.getOrNull(i + 1)
                        if (nameTok != null && nameTok.k == 'i') {
                            var j = i + 2
                            var eq = -1
                            while (j < end) {
                                val x = ts[j]
                                if (x.k == 'p' && (x.s == "(" || x.s == "[" || x.s == "{")) { j = matchClose(ts, j) + 1; continue }
                                if (x.isP("=") || x.isI("by")) { eq = j; break }
                                j++
                            }
                            if (eq >= 0 && eq + 1 < end) out.add(KVal(nameTok.s, ts.subList(eq + 1, end)))
                        }
                        i = end
                        continue
                    }
                    "if" -> {
                        var j = i + 1
                        if (ts.getOrNull(j)?.isP("(") == true) {
                            val c = matchClose(ts, j)
                            val cond = ts.subList(j + 1, c)
                            j = c + 1
                            val thenB: List<KT>
                            if (ts.getOrNull(j)?.isP("{") == true) { val c2 = matchClose(ts, j); thenB = ts.subList(j + 1, c2); j = c2 + 1 }
                            else { val e = skipThen(ts, j); thenB = ts.subList(j, e); j = e }
                            var elseB: List<KT>? = null
                            if (ts.getOrNull(j)?.isI("else") == true) {
                                j++
                                if (ts.getOrNull(j)?.isP("{") == true) { val c3 = matchClose(ts, j); elseB = ts.subList(j + 1, c3); j = c3 + 1 }
                                else { val e = skipStmt(ts, j); elseB = ts.subList(j, e); j = e }
                            }
                            out.add(KIf(cond, thenB, elseB))
                            i = j
                            continue
                        }
                    }
                    "for" -> {
                        var j = i + 1
                        if (ts.getOrNull(j)?.isP("(") == true) {
                            val c = matchClose(ts, j)
                            val head = ts.subList(j + 1, c)
                            val param = head.firstOrNull()?.takeIf { it.k == 'i' }?.s
                            val nums = head.filter { it.k == 'n' }.mapNotNull { it.s.toIntOrNull() }
                            val cnt = if (nums.size >= 2 && head.any { it.isI("until") }) nums[1] - nums[0]
                            else if (nums.size >= 2 && head.any { it.isP("..") }) nums[1] - nums[0] + 1 else null
                            j = c + 1
                            val body: List<KT>
                            if (ts.getOrNull(j)?.isP("{") == true) { val c2 = matchClose(ts, j); body = ts.subList(j + 1, c2); j = c2 + 1 }
                            else { val e = skipStmt(ts, j); body = ts.subList(j, e); j = e }
                            out.add(KFor(param, cnt, body))
                            i = j
                            continue
                        }
                    }
                    "when" -> {
                        var j = i + 1
                        var subject: List<KT>? = null
                        if (ts.getOrNull(j)?.isP("(") == true) { val c = matchClose(ts, j); subject = ts.subList(j + 1, c); j = c + 1 }
                        if (ts.getOrNull(j)?.isP("{") == true) {
                            val c = matchClose(ts, j)
                            out.add(KWhen(subject, whenBranches(ts.subList(j + 1, c))))
                            i = c + 1
                            continue
                        }
                        i = skipStmt(ts, i); continue
                    }
                    "try", "while", "return", "throw", "do", "break", "continue" -> { i = skipStmt(ts, i); continue }
                    "else" -> { i++; continue }
                }
                val call = tryCall(ts, i)
                if (call != null) { out.add(call.first); i = call.second; continue }
            }
            i = skipStmt(ts, i)
        }
        return out
    }

    /** Ветки when: условие -> тело (блок в фигурных скобках или одно выражение). */
    private fun whenBranches(inner: List<KT>): List<Pair<List<KT>, List<KT>>> {
        val out = ArrayList<Pair<List<KT>, List<KT>>>()
        var k = 0
        while (k < inner.size) {
            var a = k
            while (a < inner.size && !inner[a].isP("->")) {
                a = if (inner[a].k == 'p' && (inner[a].s == "(" || inner[a].s == "[" || inner[a].s == "{")) matchClose(inner, a) + 1 else a + 1
            }
            if (a >= inner.size) break
            val cond = inner.subList(k, a)
            k = a + 1
            if (k >= inner.size) break
            val body: List<KT>
            if (inner[k].isP("{")) { val c = matchClose(inner, k); body = inner.subList(k + 1, c); k = c + 1 }
            else {
                var e = skipStmt(inner, k)
                // следующая ветка `else ->` на новой строке не должна считаться продолжением выражения
                var j = k
                while (j < e) {
                    val t = inner[j]
                    if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) { j = matchClose(inner, j) + 1; continue }
                    if (j > k && t.isI("else") && inner.getOrNull(j + 1)?.isP("->") == true) { e = j; break }
                    j++
                }
                body = inner.subList(k, e); k = e
            }
            out.add(cond to body)
        }
        return out
    }

    private fun tryCall(ts: List<KT>, start: Int): Pair<KCall, Int>? {
        var j = start
        var name = ts[j].s
        j++
        var recvEnd = -1
        while (j + 1 < ts.size && (ts[j].isP(".") || ts[j].isP("?.")) && ts[j + 1].k == 'i') { recvEnd = j; name = ts[j + 1].s; j += 2 }
        if (j < ts.size && ts[j].isP("<") && !ts[j].nl) {
            var d = 0
            var k = j
            while (k < ts.size) {
                if (ts[k].isP("<")) d++ else if (ts[k].isP(">")) { d--; if (d == 0) break }
                if (ts[k].nl && k > j) { k = -1; break }
                k++
            }
            if (k < 0 || k >= ts.size) return null
            j = k + 1
        }
        var args: List<KArg> = emptyList()
        var hasParen = false
        if (j < ts.size && ts[j].isP("(") && !ts[j].nl) {
            val c = matchClose(ts, j)
            args = args(ts.subList(j + 1, c))
            j = c + 1
            hasParen = true
        }
        var lam: List<KT>? = null
        var params: List<String> = emptyList()
        if (j < ts.size && ts[j].isP("{") && !ts[j].nl) {
            val c = matchClose(ts, j)
            val (p, body) = lambda(ts.subList(j + 1, c))
            params = p
            lam = body
            j = c + 1
        } else if (!hasParen) return null
        // хвост цепочки (.also { }, ?.let { }) пропускаем
        if (j < ts.size && !ts[j].nl && ts[j].k == 'p' && (ts[j].s == "." || ts[j].s == "?.")) j = skipStmt(ts, j)
        return KCall(name, args, lam, params, if (recvEnd > start) ts.subList(start, recvEnd) else emptyList()) to j
    }

    private fun splitParams(inner: List<KT>): List<List<KT>> {
        val out = ArrayList<List<KT>>()
        var st = 0
        var i = 0
        var angle = 0
        while (i < inner.size) {
            val t = inner[i]
            if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) { i = matchClose(inner, i) + 1; continue }
            if (t.isP("<") && i > 0 && inner[i - 1].k == 'i' && inner[i - 1].s.firstOrNull()?.isUpperCase() == true) angle++
            else if (t.isP(">") && angle > 0) angle--
            else if (t.isP(",") && angle == 0) { out.add(inner.subList(st, i)); st = i + 1 }
            i++
        }
        if (st < inner.size) out.add(inner.subList(st, inner.size))
        return out
    }

    fun functions(ts: List<KT>): List<KFun> {
        val out = ArrayList<KFun>()
        val ann = HashSet<String>()
        var i = 0
        while (i < ts.size) {
            val t = ts[i]
            if (t.isP("@")) {
                val nm = ts.getOrNull(i + 1)
                if (nm != null && nm.k == 'i') {
                    var name = nm.s
                    var j = i + 2
                    while (j + 1 < ts.size && ts[j].isP(".") && ts[j + 1].k == 'i') { name = ts[j + 1].s; j += 2 }
                    ann.add(name)
                    if (j < ts.size && ts[j].isP("(") && !ts[j].nl) j = matchClose(ts, j) + 1
                    i = j
                    continue
                }
                i++
                continue
            }
            if (t.isI("fun")) {
                var j = i + 1
                if (ts.getOrNull(j)?.isP("<") == true) {
                    var d = 0
                    while (j < ts.size) { if (ts[j].isP("<")) d++ else if (ts[j].isP(">")) { d--; if (d == 0) { j++; break } }; j++ }
                }
                var name = ""
                while (j < ts.size && !ts[j].isP("(")) { if (ts[j].k == 'i') name = ts[j].s; j++ }
                if (j >= ts.size) break
                val pc = matchClose(ts, j)
                val params = splitParams(ts.subList(j + 1, pc)).mapNotNull { seg ->
                    var s = 0
                    while (s < seg.size && seg[s].k == 'i' && seg[s].s in setOf("vararg", "noinline", "crossinline")) s++
                    val nameTok = seg.getOrNull(s)?.takeIf { it.k == 'i' } ?: return@mapNotNull null
                    var colon = -1
                    var eq = -1
                    var k = s + 1
                    while (k < seg.size) {
                        val x = seg[k]
                        if (x.k == 'p' && (x.s == "(" || x.s == "[" || x.s == "{")) { k = matchClose(seg, k) + 1; continue }
                        if (x.isP(":") && colon < 0) colon = k
                        if (x.isP("=") && eq < 0) { eq = k; break }
                        k++
                    }
                    val type = if (colon >= 0) seg.subList(colon + 1, if (eq >= 0) eq else seg.size).joinToString(" ") { it.s } else ""
                    KParam(nameTok.s, type, if (eq >= 0) seg.subList(eq + 1, seg.size) else null)
                }
                j = pc + 1
                while (j < ts.size && !ts[j].isP("{") && !ts[j].isP("=")) j++
                if (j >= ts.size) break
                val body: List<KT>
                if (ts[j].isP("{")) { val c = matchClose(ts, j); body = ts.subList(j + 1, c); j = c + 1 }
                else { val e = skipStmt(ts, j + 1); body = ts.subList(j + 1, e); j = e }
                out.add(KFun(name, params, body, "Composable" in ann, "Preview" in ann || ann.any { it.endsWith("Preview") || it.startsWith("Preview") }))
                ann.clear()
                i = j
                continue
            }
            if (t.k == 'i' && t.s in modifiers) { i++; continue }
            if (t.isP("{") || t.isP("(")) { i = matchClose(ts, i) + 1; ann.clear(); continue }
            ann.clear()
            i++
        }
        return out
    }
}
