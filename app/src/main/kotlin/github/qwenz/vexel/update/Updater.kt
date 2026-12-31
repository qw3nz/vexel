package github.qwenz.vexel.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import github.qwenz.vexel.i18n.trOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Откуда берём обновления. Менять здесь. */
object UpdateConfig {
    /** Репозиторий с релизами (APK прикладывается к релизу). Пустая строка - GitHub не используется. */
    const val GITHUB_REPO = "qw3nz/vexel"

    /** JSON в Dropbox: версия, ссылка на APK и описание. Скачивается как есть, ссылка на APK берётся из самого файла. */
    const val DROPBOX_JSON = "https://www.dropbox.com/scl/fi/t9bhehfy5ic22daj915vn/Vexel.json?rlkey=bmidhf17gxkkbmkvzrpuu5ot0&st=1t10c8dh&dl=1"

    const val INCLUDE_PRERELEASES = true
    const val AUTO_CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000

    /** Сначала оригинал, потом зеркала (если провайдер режет github). */
    val API_BASES = listOf("https://api.github.com", "https://api.kkgithub.com", "https://gh-proxy.com/https://api.github.com")

    fun downloadCandidates(url: String): List<String> =
        if (url.contains("github.com")) listOf(url, url.replace("https://github.com", "https://kkgithub.com"), "https://gh-proxy.com/$url").distinct()
        else listOf(url)
}

enum class UpdateSource { AUTO, GITHUB, DROPBOX }

enum class UpdatePhase { Idle, Checking, Available, Downloading, Ready, UpToDate, Error }

class UpdateInfo(
    val version: String, val code: Int, val notes: String, val apkUrl: String, val size: Long,
    val prerelease: Boolean, val source: String, val sha256: String,
)

private class Found(val info: UpdateInfo?, val error: String?)

/** Состояние и логика обновления. Живёт в AppController, экран настроек и всплывающее окно показывают одно и то же. */
class UpdateModel(context: Context, private val localName: String, private val localCode: Int) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("upd", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    var phase by mutableStateOf(UpdatePhase.Idle); private set
    var info by mutableStateOf<UpdateInfo?>(null); private set
    var progress by mutableStateOf(0f); private set
    var error by mutableStateOf(""); private set
    var needPermission by mutableStateOf(false); private set
    /** Окно 'вышла новая версия' (после тихой проверки при запуске). */
    var popup by mutableStateOf(false)

    var source by mutableStateOf(UpdateSource.values().getOrElse(prefs.getInt("source", 0)) { UpdateSource.AUTO })
        private set
    var autoCheck by mutableStateOf(prefs.getBoolean("auto", true)); private set
    val currentVersion: String get() = localName
    private var apk: File? = null

    fun updateSource(s: UpdateSource) { source = s; prefs.edit().putInt("source", s.ordinal).apply() }
    fun updateAuto(on: Boolean) { autoCheck = on; prefs.edit().putBoolean("auto", on).apply() }
    fun skipThis() { info?.let { prefs.edit().putString("skip", it.version).apply() }; popup = false }
    fun dismissPopup() { popup = false }

    /** Тихая проверка при запуске: не чаще раза в несколько часов, ничего не показывает, пока не найдёт новую версию. */
    fun autoCheckOnStart() {
        if (!autoCheck) return
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("last", 0L) < UpdateConfig.AUTO_CHECK_INTERVAL_MS) return
        prefs.edit().putLong("last", now).apply()
        check(true)
    }

    fun check(silent: Boolean) {
        if (phase == UpdatePhase.Checking || phase == UpdatePhase.Downloading) return
        if (!silent) { phase = UpdatePhase.Checking; error = ""; needPermission = false }
        job = scope.launch {
            val found = withContext(Dispatchers.IO) { find() }
            val i = found.info
            if (i != null && isNewer(i)) {
                val skipped = prefs.getString("skip", "") == i.version
                if (silent && skipped) return@launch
                info = i; phase = UpdatePhase.Available
                if (silent) popup = true
            } else if (found.error != null) {
                if (!silent) { error = found.error; phase = UpdatePhase.Error }
            } else if (!silent) phase = UpdatePhase.UpToDate
        }
    }

    fun download() {
        val u = info ?: return
        progress = 0f; phase = UpdatePhase.Downloading
        job = scope.launch {
            try {
                apk = withContext(Dispatchers.IO) { fetchApk(u) { p -> progress = p } }
                phase = UpdatePhase.Ready
                install()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName; phase = UpdatePhase.Error
            }
        }
    }

    fun cancelDownload() { job?.cancel(); phase = UpdatePhase.Available }

    fun install() {
        val f = apk ?: return
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            needPermission = true
            app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        needPermission = false
        val uri = FileProvider.getUriForFile(app, "github.qwenz.vexel.fileprovider", f)
        app.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    // ------------------------------------------------------------ сравнение версий

    private fun nums(v: String): List<Int> = Regex("\\d+").findAll(v).map { it.value.toIntOrNull() ?: 0 }.toList()

    private fun isNewer(i: UpdateInfo): Boolean {
        if (i.code > 0 && localCode > 0) return i.code > localCode
        val r = nums(i.version); val l = nums(localName)
        for (k in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(k) { 0 }; val b = l.getOrElse(k) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    // ------------------------------------------------------------ поиск версии

    private fun find(): Found {
        val order = when (source) {
            UpdateSource.GITHUB -> listOf(UpdateSource.GITHUB)
            UpdateSource.DROPBOX -> listOf(UpdateSource.DROPBOX)
            UpdateSource.AUTO -> listOf(UpdateSource.GITHUB, UpdateSource.DROPBOX)
        }
        var err: String? = null
        for (s in order) {
            val f = if (s == UpdateSource.GITHUB) fromGithub() else fromDropbox()
            if (f.info != null) return f
            if (f.error != null) err = f.error
        }
        return Found(null, err)
    }

    private fun get(url: String, accept: String? = null): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 7000; c.readTimeout = 12000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "Vexel-Updater")
            if (accept != null) c.setRequestProperty("Accept", accept)
            if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun fromGithub(): Found {
        if (UpdateConfig.GITHUB_REPO.isBlank()) return Found(null, null)
        val path = "/repos/${UpdateConfig.GITHUB_REPO}/releases?per_page=10"
        val first = prefs.getInt("base", 0).coerceIn(0, UpdateConfig.API_BASES.size - 1)
        val order = listOf(first) + UpdateConfig.API_BASES.indices.filter { it != first }
        var body: String? = null
        var base = 0
        var last = trOr("upd_no_connection", "Нет соединения")
        for (idx in order) {
            try {
                val t = get(UpdateConfig.API_BASES[idx] + path, "application/vnd.github+json")
                if (t.trimStart().startsWith("[")) { body = t; base = idx; break }
                last = trOr("upd_bad_mirror", "Зеркало вернуло не тот ответ")
            } catch (e: Exception) { last = "GitHub: " + (e.message ?: e.javaClass.simpleName) }
        }
        if (body == null) return Found(null, last)
        prefs.edit().putInt("base", base).apply()
        return try {
            val arr = JSONArray(body)
            var best: UpdateInfo? = null
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optBoolean("draft")) continue
                if (o.optBoolean("prerelease") && !UpdateConfig.INCLUDE_PRERELEASES) continue
                val assets = o.optJSONArray("assets") ?: continue
                var apk: JSONObject? = null
                for (j in 0 until assets.length()) {
                    val a = assets.getJSONObject(j)
                    if (a.optString("name").endsWith(".apk", true)) { apk = a; break }
                }
                if (apk == null) continue
                val tag = o.optString("tag_name")
                // только релизы с номером версии: служебные теги (build-12, ios-ipa-...) не являются обновлениями
                if (!VERSION_TAG.containsMatchIn(tag)) continue
                val cand = UpdateInfo(tag, 0, o.optString("body"), apk.optString("browser_download_url"), apk.optLong("size"),
                    o.optBoolean("prerelease"), if (base == 0) "GitHub" else "GitHub (зеркало)", "")
                val b = best
                if (b == null || newerVer(cand.version, b.version)) best = cand
            }
            Found(best, null)
        } catch (e: Exception) { Found(null, e.message ?: e.javaClass.simpleName) }
    }

    private val VERSION_TAG = Regex("^v?\\d+\\.\\d+")

    private fun newerVer(a: String, b: String): Boolean {
        val x = nums(a); val y = nums(b)
        for (k in 0 until maxOf(x.size, y.size)) {
            val p = x.getOrElse(k) { 0 }; val q = y.getOrElse(k) { 0 }
            if (p != q) return p > q
        }
        return false
    }

    private fun fromDropbox(): Found {
        if (UpdateConfig.DROPBOX_JSON.isBlank()) return Found(null, null)
        return try {
            val i = parseManifest(get(UpdateConfig.DROPBOX_JSON))
                ?: return Found(null, trOr("upd_bad_json", "В файле Dropbox нет версии или ссылки на APK"))
            Found(i, null)
        } catch (e: Exception) { Found(null, "Dropbox: " + (e.message ?: e.javaClass.simpleName)) }
    }

    // ------------------------------------------------------------ JSON из Dropbox

    private fun str(o: JSONObject, vararg keys: String): String {
        for (k in keys) { val v = o.opt(k); if (v is String && v.isNotBlank()) return v.trim(); if (v is Number) return v.toString() }
        return ""
    }

    private fun parseManifest(text: String): UpdateInfo? {
        val t = text.trim().removePrefix("﻿")
        var o: JSONObject
        if (t.startsWith("[")) {
            val a = JSONArray(t)
            if (a.length() == 0) return null
            var pick = a.getJSONObject(0)
            for (i in 1 until a.length()) { val c = a.getJSONObject(i); if (newerVer(str(c, "version", "versionName", "tag"), str(pick, "version", "versionName", "tag"))) pick = c }
            o = pick
        } else o = JSONObject(t)
        for (k in listOf("latest", "release", "android", "stable", "app")) { val n = o.optJSONObject(k); if (n != null) { o = n; break } }

        val version = str(o, "version", "versionName", "version_name", "tag", "tag_name", "name", "v")
        val code = (o.opt("versionCode") ?: o.opt("version_code") ?: o.opt("code") ?: o.opt("build")).let {
            when (it) { is Number -> it.toInt(); is String -> it.toIntOrNull() ?: 0; else -> 0 }
        }
        var url = str(o, "url", "link", "apkUrl", "apk_url", "download", "downloadUrl", "download_url", "file", "href", "apk")
        if (url.isBlank()) for (k in listOf("apk", "download", "file")) { val n = o.optJSONObject(k); if (n != null) { url = str(n, "url", "link", "href"); break } }
        if (url.isBlank() || (version.isBlank() && code <= 0)) return null
        var notes = ""
        for (k in listOf("notes", "changelog", "changes", "whatsNew", "whats_new", "patchnote", "body", "description")) {
            val v = o.opt(k) ?: continue
            notes = when (v) {
                is String -> v
                is JSONArray -> (0 until v.length()).joinToString("\n") { "- " + v.optString(it) }
                is JSONObject -> {
                    val lang = java.util.Locale.getDefault().language
                    v.optString(lang).ifBlank { v.optString("ru").ifBlank { v.optString("en") } }
                }
                else -> ""
            }
            if (notes.isNotBlank()) break
        }
        return UpdateInfo(
            version.ifBlank { "v$code" }, code, notes, directLink(url), o.optLong("size", o.optLong("bytes", 0L)),
            o.optBoolean("prerelease", false), "Dropbox", str(o, "sha256", "sha-256", "hash").lowercase(),
        )
    }

    /** Ссылки Dropbox с dl=0 открывают страницу, а не файл: принудительно dl=1. */
    private fun directLink(u: String): String {
        if (!u.contains("dropbox.com")) return u
        return if (Regex("([?&])dl=\\d").containsMatchIn(u)) u.replace(Regex("([?&])dl=\\d"), "$1dl=1")
        else u + (if (u.contains('?')) "&" else "?") + "dl=1"
    }

    // ------------------------------------------------------------ скачивание

    private fun fetchApk(u: UpdateInfo, onProgress: (Float) -> Unit): File {
        val dir = File(app.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
        val out = File(dir, "update.apk")
        var ok = false
        var last = trOr("upd_no_connection", "Нет соединения")
        for (url in UpdateConfig.downloadCandidates(u.apkUrl)) {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 20000
                c.instanceFollowRedirects = true
                c.setRequestProperty("User-Agent", "Vexel-Updater")
                if (c.responseCode != 200) { last = "HTTP ${c.responseCode}"; c.disconnect(); continue }
                val total = if (c.contentLengthLong > 0) c.contentLengthLong else u.size
                c.inputStream.use { inp ->
                    out.outputStream().use { os ->
                        val buf = ByteArray(64 * 1024); var done = 0L
                        while (true) {
                            val n = inp.read(buf); if (n < 0) break
                            os.write(buf, 0, n); done += n
                            if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                c.disconnect()
                if (u.size > 0 && out.length() != u.size) { last = trOr("upd_corrupt", "Файл скачан не полностью"); continue }
                ok = true; break
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: Exception) { last = e.message ?: e.javaClass.simpleName }
        }
        if (!ok) throw IllegalStateException(last)
        if (u.sha256.isNotBlank()) {
            val md = MessageDigest.getInstance("SHA-256")
            out.inputStream().use { s -> val b = ByteArray(64 * 1024); while (true) { val n = s.read(b); if (n < 0) break; md.update(b, 0, n) } }
            val hex = md.digest().joinToString("") { "%02x".format(it) }
            if (hex != u.sha256) throw IllegalStateException(trOr("upd_hash", "Контрольная сумма не совпала, файл повреждён"))
        }
        val pi = app.packageManager.getPackageArchiveInfo(out.absolutePath, 0)
        if (pi == null || pi.packageName != app.packageName) throw IllegalStateException(trOr("upd_wrong_pkg", "Это не APK Vexel"))
        return out
    }
}
