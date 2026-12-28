package org.json

// Небольшая замена org.json: тот же набор вызовов, что использует общий код.

class JSONException(message: String) : RuntimeException(message)

private fun number(v: Any?): Number? = v as? Number ?: (v as? String)?.toDoubleOrNull()
private fun bool(v: Any?): Boolean? = v as? Boolean ?: (v as? String)?.lowercase()?.toBooleanStrictOrNull()

class JSONObject() {
    private val map = LinkedHashMap<String, Any>()

    constructor(text: String) : this() {
        val v = Parser(text).value()
        if (v !is JSONObject) throw JSONException("not an object")
        map.putAll(v.map)
    }

    fun put(key: String, value: Any?): JSONObject {
        if (value == null) map.remove(key) else map[key] = value
        return this
    }

    fun has(key: String) = key in map
    fun isNull(key: String) = map[key].let { it == null || it === NULL }
    fun remove(key: String): Any? = map.remove(key)
    fun length() = map.size
    fun keys(): Iterator<String> = map.keys.toList().iterator()
    fun keySet(): Set<String> = map.keys

    fun opt(key: String): Any? = map[key]
    fun optString(key: String, def: String = ""): String = map[key]?.takeIf { it !== NULL }?.toString() ?: def
    fun optInt(key: String, def: Int = 0): Int = number(map[key])?.toInt() ?: def
    fun optLong(key: String, def: Long = 0L): Long = number(map[key])?.toLong() ?: def
    fun optDouble(key: String, def: Double = Double.NaN): Double = number(map[key])?.toDouble() ?: def
    fun optBoolean(key: String, def: Boolean = false): Boolean = bool(map[key]) ?: def
    fun optJSONObject(key: String): JSONObject? = map[key] as? JSONObject
    fun optJSONArray(key: String): JSONArray? = map[key] as? JSONArray

    private fun missing(key: String): Nothing = throw JSONException("no value for $key")
    fun get(key: String): Any = map[key] ?: missing(key)
    fun getString(key: String): String = get(key).toString()
    fun getInt(key: String): Int = number(get(key))?.toInt() ?: missing(key)
    fun getLong(key: String): Long = number(get(key))?.toLong() ?: missing(key)
    fun getDouble(key: String): Double = number(get(key))?.toDouble() ?: missing(key)
    fun getBoolean(key: String): Boolean = bool(get(key)) ?: missing(key)
    fun getJSONObject(key: String): JSONObject = get(key) as? JSONObject ?: missing(key)
    fun getJSONArray(key: String): JSONArray = get(key) as? JSONArray ?: missing(key)

    override fun toString(): String = StringBuilder().also { write(it, this) }.toString()
    fun toString(indent: Int): String = toString()

    internal fun entries() = map.entries

    companion object {
        val NULL: Any = object { override fun toString() = "null" }
    }
}

class JSONArray() {
    internal val list = ArrayList<Any>()

    constructor(items: Collection<*>) : this() { items.forEach { put(it) } }

    constructor(text: String) : this() {
        val v = Parser(text).value()
        if (v !is JSONArray) throw JSONException("not an array")
        list.addAll(v.list)
    }

    fun put(value: Any?): JSONArray {
        list.add(value ?: JSONObject.NULL)
        return this
    }

    fun length() = list.size
    fun opt(i: Int): Any? = list.getOrNull(i)
    fun optString(i: Int, def: String = ""): String = opt(i)?.takeIf { it !== JSONObject.NULL }?.toString() ?: def
    fun optInt(i: Int, def: Int = 0): Int = number(opt(i))?.toInt() ?: def
    fun optDouble(i: Int, def: Double = Double.NaN): Double = number(opt(i))?.toDouble() ?: def
    fun optJSONObject(i: Int): JSONObject? = opt(i) as? JSONObject
    fun optJSONArray(i: Int): JSONArray? = opt(i) as? JSONArray

    private fun missing(i: Int): Nothing = throw JSONException("no value at $i")
    fun get(i: Int): Any = opt(i) ?: missing(i)
    fun getString(i: Int): String = get(i).toString()
    fun getInt(i: Int): Int = number(get(i))?.toInt() ?: missing(i)
    fun getLong(i: Int): Long = number(get(i))?.toLong() ?: missing(i)
    fun getDouble(i: Int): Double = number(get(i))?.toDouble() ?: missing(i)
    fun getBoolean(i: Int): Boolean = bool(get(i)) ?: missing(i)
    fun getJSONObject(i: Int): JSONObject = get(i) as? JSONObject ?: missing(i)
    fun getJSONArray(i: Int): JSONArray = get(i) as? JSONArray ?: missing(i)

    override fun toString(): String = StringBuilder().also { write(it, this) }.toString()
}

private fun write(out: StringBuilder, v: Any) {
    when (v) {
        is JSONObject -> {
            out.append('{')
            v.entries().forEachIndexed { i, e -> if (i > 0) out.append(','); quote(out, e.key); out.append(':'); write(out, e.value) }
            out.append('}')
        }
        is JSONArray -> {
            out.append('[')
            v.list.forEachIndexed { i, x -> if (i > 0) out.append(','); write(out, x) }
            out.append(']')
        }
        is Double -> if (v == v.toLong().toDouble()) out.append(v.toLong()) else out.append(v)
        is Float -> if (v == v.toLong().toFloat()) out.append(v.toLong()) else out.append(v)
        is Number, is Boolean -> out.append(v.toString())
        else -> if (v === JSONObject.NULL) out.append("null") else quote(out, v.toString())
    }
}

private fun quote(out: StringBuilder, s: String) {
    out.append('"')
    for (c in s) when {
        c == '"' || c == '\\' -> out.append('\\').append(c)
        c == '\n' -> out.append("\\n")
        c == '\r' -> out.append("\\r")
        c == '\t' -> out.append("\\t")
        c < ' ' -> out.append("\\u").append(c.code.toString(16).padStart(4, '0'))
        else -> out.append(c)
    }
    out.append('"')
}

private class Parser(private val s: String) {
    private var i = 0

    private fun skip() { while (i < s.length && (s[i].isWhitespace() || s[i] == '\uFEFF')) i++ }
    private fun fail(): Nothing = throw JSONException("bad json at $i")
    private fun peek(): Char { skip(); return if (i < s.length) s[i] else fail() }
    private fun expect(c: Char) { if (peek() != c) fail(); i++ }

    fun value(): Any = when (peek()) {
        '{' -> obj()
        '[' -> array()
        '"' -> string()
        else -> word()
    }

    private fun obj(): JSONObject {
        expect('{')
        val o = JSONObject()
        if (peek() == '}') { i++; return o }
        while (true) {
            val key = string()
            expect(':')
            o.put(key, value())
            if (peek() == ',') { i++; continue }
            expect('}')
            return o
        }
    }

    private fun array(): JSONArray {
        expect('[')
        val a = JSONArray()
        if (peek() == ']') { i++; return a }
        while (true) {
            a.put(value())
            if (peek() == ',') { i++; continue }
            expect(']')
            return a
        }
    }

    private fun string(): String {
        expect('"')
        val out = StringBuilder()
        while (true) {
            if (i >= s.length) fail()
            val c = s[i++]
            if (c == '"') return out.toString()
            if (c != '\\') { out.append(c); continue }
            if (i >= s.length) fail()
            when (val e = s[i++]) {
                'n' -> out.append('\n')
                't' -> out.append('\t')
                'r' -> out.append('\r')
                'b' -> out.append('\b')
                'f' -> out.append('\u000C')
                'u' -> { out.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                else -> out.append(e)
            }
        }
    }

    private fun word(): Any {
        val start = i
        while (i < s.length && s[i] !in ",]}" && !s[i].isWhitespace()) i++
        val w = s.substring(start, i)
        return when (w) {
            "true" -> true
            "false" -> false
            "null" -> JSONObject.NULL
            else -> w.toIntOrNull() ?: w.toLongOrNull() ?: w.toDoubleOrNull() ?: fail()
        }
    }
}
