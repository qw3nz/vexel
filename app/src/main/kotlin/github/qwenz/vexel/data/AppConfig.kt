package github.qwenz.vexel.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Свои значения из assets/SettingsRow.json (или Android/data/<пакет>/files/SettingsRow.json, он главнее).
 * versionName / versionCode - версия, которую приложение показывает и по которой решает, показывать ли 'Что нового';
 * funny - false отключает раздел "Смешнявки" и все его эффекты (по умолчанию true);
 * panic - false отключает жест экстренного выхода (два пальца два раза);
 * newsVersion - версия, чьи заметки показывать. Пустое значение (или 0) - взять из манифеста. Ошибки чтения не роняют приложение.
 */
class AppConfig(val versionName: String, val versionCode: Int, val newsVersion: String, val funny: Boolean = true, val panic: Boolean = true) {
    companion object {
        fun load(ctx: Context): AppConfig {
            var name = ""; var code = 0; var news = ""; var funny = true; var panic = true
            fun read(text: String) = runCatching {
                val o = JSONObject(text)
                o.optString("versionName", "").takeIf { it.isNotBlank() }?.let { name = it }
                o.optInt("versionCode", 0).takeIf { it > 0 }?.let { code = it }
                if (o.has("panic")) panic = o.optBoolean("panic", true)
                if (o.has("funny")) funny = o.optBoolean("funny", true)
                o.optString("newsVersion", "").takeIf { it.isNotBlank() }?.let { news = it }
            }
            runCatching { ctx.assets.open("SettingsRow.json").use { read(it.bufferedReader().readText()) } }
            runCatching { ctx.getExternalFilesDir(null)?.let { File(it, "SettingsRow.json") }?.takeIf { it.exists() }?.let { read(it.readText()) } }
            return AppConfig(name, code, news, funny, panic)
        }
    }
}
