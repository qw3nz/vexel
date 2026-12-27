package github.qwenz.vexel.i18n

import org.json.JSONObject
import java.util.Locale

/** Те же tr и trOr, что в Android-приложении: строки из assets/lang. */
object I18n {
    private val en = load("en")
    private val current = load(Locale.getDefault().language).ifEmpty { en }

    private fun load(code: String): Map<String, String> {
        val text = I18n::class.java.getResource("/lang/$code.json")?.readText() ?: return emptyMap()
        val o = JSONObject(text)
        return o.keySet().associateWith { o.optString(it) }
    }

    fun t(key: String, vararg args: Any?): String =
        args.foldIndexed(current[key] ?: en[key] ?: key) { i, s, a -> s.replace("{$i}", a.toString()) }

    fun tOr(key: String, default: String): String = current[key] ?: en[key] ?: default
}

fun tr(key: String): String = I18n.t(key)
fun tr(key: String, vararg args: Any?): String = I18n.t(key, *args)
fun trOr(key: String, default: String): String = I18n.tOr(key, default)
