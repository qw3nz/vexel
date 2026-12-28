package github.qwenz.vexel.i18n

import android.content.res.AssetManager
import java.util.Locale
import org.json.JSONObject

/** Те же tr и trOr, что в Android-приложении: строки из assets/lang. */
object I18n {
    private val en = load("en")
    private val current = load(Locale.getDefault().language).ifEmpty { en }

    private fun load(code: String): Map<String, String> = runCatching {
        val o = JSONObject(AssetManager().open("lang/$code.json").readBytes().decodeToString())
        o.keySet().associateWith { o.optString(it) }
    }.getOrDefault(emptyMap())

    fun t(key: String, vararg args: Any?): String =
        args.foldIndexed(current[key] ?: en[key] ?: key) { i, s, a -> s.replace("{$i}", a.toString()) }

    fun tOr(key: String, default: String): String = current[key] ?: en[key] ?: default
}

fun tr(key: String): String = I18n.t(key)
fun tr(key: String, vararg args: Any?): String = I18n.t(key, *args)
fun trOr(key: String, default: String): String = I18n.tOr(key, default)
