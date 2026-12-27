package github.qwenz.vexel.data.project.cimport

/**
 * Строки приложения для подписей: из assets/lang/xx.json (ключ -> текст) и res/values/strings.xml.
 * Вызовы tr("ключ"), I18n.t("ключ"), stringResource(R.string.имя) заменяются настоящим текстом.
 */
internal object Strs {
    var map: Map<String, String> = emptyMap()

    /** Имена функций, которые берут ключ строки первым аргументом. */
    val fns = setOf("tr", "t", "T", "L", "str", "string", "getString", "stringResource", "pluralStringResource", "localized", "i18n", "text")

    /** Простой разбор плоского JSON-объекта {"ключ": "текст", ...}; вложенные значения пропускаются. */
    fun parseJson(s: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        var i = 0
        val n = s.length
        fun skipWs() { while (i < n && s[i].isWhitespace()) i++ }
        fun readStr(): String? {
            if (i >= n || s[i] != '"') return null
            i++
            val sb = StringBuilder()
            while (i < n && s[i] != '"') {
                val c = s[i]
                if (c == '\\' && i + 1 < n) {
                    i++
                    when (val e = s[i]) {
                        'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> {}
                        'u' -> if (i + 4 < n) { sb.append(s.substring(i + 1, i + 5).toIntOrNull(16)?.toChar() ?: '?'); i += 4 }
                        else -> sb.append(e)
                    }
                } else sb.append(c)
                i++
            }
            i++
            return sb.toString()
        }
        fun skipValue() {
            var d = 0
            while (i < n) {
                val c = s[i]
                if (c == '"') { readStr(); continue }
                if (c == '{' || c == '[') d++
                if (c == '}' || c == ']') { if (d == 0) return; d-- }
                if (c == ',' && d == 0) return
                i++
            }
        }
        skipWs()
        if (i < n && s[i] == '{') i++
        while (i < n) {
            skipWs()
            if (i >= n || s[i] == '}') break
            val k = readStr() ?: break
            skipWs()
            if (i < n && s[i] == ':') i++
            skipWs()
            if (i < n && s[i] == '"') { val v = readStr(); if (v != null) out[k] = v } else skipValue()
            skipWs()
            if (i < n && s[i] == ',') i++
        }
        return out
    }

    /** <string name="x">текст</string> из strings.xml. */
    fun parseXml(s: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val re = Regex("<string\\s+name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        for (m in re.findAll(s)) {
            val v = m.groupValues[2].trim()
                .replace("<![CDATA[", "").replace("]]>", "")
                .replace("\\n", "\n").replace("\\'", "'").replace("\\\"", "\"")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
            out[m.groupValues[1]] = v
        }
        return out
    }

    /**
     * Собирает таблицу строк из файлов проекта (имя, текст): язык [lang] важнее английского, английский важнее остальных.
     * Подходят lang/xx.json (и любые *.json с 'lang' в пути) и values[-xx]/strings.xml.
     */
    fun build(files: List<Pair<String, String>>, lang: String): Map<String, String> {
        class Src(val rank: Int, val m: Map<String, String>)
        val srcs = ArrayList<Src>()
        for ((name, text) in files) {
            val p = name.replace('\\', '/').lowercase()
            val code: String
            val m: Map<String, String>
            if (p.endsWith(".json") && "lang" in p) {
                code = p.substringAfterLast('/').removeSuffix(".json"); m = parseJson(text)
            } else if (p.endsWith("strings.xml")) {
                val dir = p.substringBeforeLast('/', "").substringAfterLast('/')
                code = if (dir.startsWith("values-")) dir.removePrefix("values-").substringBefore('-') else "en"; m = parseXml(text)
            } else continue
            if (m.isEmpty()) continue
            val rank = when (code) { lang.lowercase() -> 3; "en" -> 2; else -> 1 }
            srcs += Src(rank, m)
        }
        val out = HashMap<String, String>()
        for (s in srcs.sortedBy { it.rank }) out.putAll(s.m)
        return out
    }

    /** Подставляет аргументы в {0} {1} и %s %d %1$s. */
    fun format(text: String, args: List<String>): String {
        var s = text
        for ((i, a) in args.withIndex()) s = s.replace("{$i}", a).replace("%${i + 1}\$s", a).replace("%${i + 1}\$d", a)
        for (a in args) {
            val k = s.indexOf("%s").let { if (it >= 0) it else s.indexOf("%d") }
            if (k >= 0) s = s.substring(0, k) + a + s.substring(k + 2)
        }
        return s
    }
}

/**
 * Классы данных проекта (class TabItem(val icon: ..., val label: String)): порядок параметров нужен, чтобы по `item.label`
 * находить аргумент в вызове конструктора TabItem(Icons.Rounded.Home, "Главная").
 */
internal object Cls {
    var map: Map<String, List<String>> = emptyMap()

    fun scan(ts: List<KT>): Map<String, List<String>> {
        val out = HashMap<String, List<String>>()
        var i = 0
        while (i < ts.size - 2) {
            if (ts[i].isI("class") && ts[i + 1].k == 'i' && ts[i + 2].isP("(")) {
                val close = matchClose(ts, i + 2)
                val names = ArrayList<String>()
                var st = i + 3
                var j = i + 3
                fun flush(end: Int) {
                    val seg = ts.subList(st, end)
                    val colon = seg.indexOfFirst { it.isP(":") }
                    val nm = (if (colon > 0) seg.subList(0, colon) else seg).lastOrNull { it.k == 'i' }?.s
                    if (nm != null) names.add(nm)
                }
                while (j < close) {
                    val t = ts[j]
                    if (t.k == 'p' && (t.s == "(" || t.s == "[" || t.s == "{")) { j = matchClose(ts, j) + 1; continue }
                    if (t.isP(",")) { flush(j); st = j + 1 }
                    j++
                }
                if (st < close) flush(close)
                out[ts[i + 1].s] = names
                i = close + 1
                continue
            }
            i++
        }
        return out
    }

    /** `Ctor(a, b).field` -> токены аргумента, соответствующего параметру field. */
    fun project(ctor: List<KT>, field: String): List<KT>? {
        val h = ctor.firstOrNull() ?: return null
        if (h.k != 'i' || ctor.getOrNull(1)?.isP("(") != true) return null
        val params = map[h.s] ?: return null
        val close = matchClose(ctor, 1)
        if (close != ctor.size - 1) return null
        val a = KtParse.args(ctor.subList(2, close))
        a.firstOrNull { it.name == field }?.let { return it.v }
        val pi = params.indexOf(field)
        if (pi < 0) return null
        val pos = a.filter { it.name == null }
        return pos.getOrNull(pi)?.v
    }
}
