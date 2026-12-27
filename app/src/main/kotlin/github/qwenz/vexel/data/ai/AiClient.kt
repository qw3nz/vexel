package github.qwenz.vexel.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Клиент любого OpenAI-совместимого API (/chat/completions и /models). Ключ хранится только на устройстве. */
object AiClient {
    private fun open(base: String, path: String, key: String, post: Boolean): HttpURLConnection {
        val c = URL(base.trim().trimEnd('/') + path).openConnection() as HttpURLConnection
        c.connectTimeout = 20_000; c.readTimeout = 180_000
        c.requestMethod = if (post) "POST" else "GET"
        c.setRequestProperty("Authorization", "Bearer ${key.trim()}")
        if (post) { c.setRequestProperty("Content-Type", "application/json"); c.doOutput = true }
        return c
    }

    private fun HttpURLConnection.body(): String {
        val ok = responseCode in 200..299
        val text = (if (ok) inputStream else errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (!ok) error("HTTP $responseCode: ${text.take(300)}")
        return text
    }

    suspend fun chat(base: String, key: String, model: String, system: String, user: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val c = open(base, "/chat/completions", key, post = true)
                val msgs = JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user))
                val req = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.7)
                c.outputStream.use { it.write(req.toString().toByteArray()) }
                JSONObject(c.body()).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            }
        }

    /**
     * Потоковый ответ (SSE): таймаут чтения не срабатывает на долгих моделях, прогресс виден по [onProgress] (число символов).
     * Отмена корутины рвёт соединение, сервер перестаёт генерировать. [maxTokens] ограничивает расход.
     */
    suspend fun chatStream(
        base: String, key: String, model: String, system: String, user: String,
        maxTokens: Int = 600000, onProgress: (chars: Int, answering: Boolean) -> Unit = { _, _ -> },
    ): Result<String> = withContext(Dispatchers.IO) {
        var c: HttpURLConnection? = null
        try {
            c = open(base, "/chat/completions", key, post = true).also { it.readTimeout = 120_000 }
            val msgs = JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", user))
            val req = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.7)
                .put("stream", true).put("max_tokens", maxTokens)
            c.outputStream.use { it.write(req.toString().toByteArray()) }
            if (c.responseCode !in 200..299) {
                val err = c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                return@withContext Result.failure(IllegalStateException("HTTP ${c.responseCode}: ${err.take(300)}"))
            }
            val out = StringBuilder(); var thinking = 0
            c.inputStream.bufferedReader().use { r ->
                while (true) {
                    coroutineContext.ensureActive()
                    val line = r.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val d = runCatching { JSONObject(data).getJSONArray("choices").getJSONObject(0).optJSONObject("delta") }.getOrNull() ?: continue
                    val t = d.optString("content", "")
                    if (t.isNotEmpty() && t != "null") { out.append(t); onProgress(out.length, true) }
                    else {
                        val th = d.optString("reasoning_content", d.optString("reasoning", ""))
                        if (th.isNotEmpty() && th != "null") { thinking += th.length; onProgress(thinking, false) }
                    }
                }
            }
            if (out.isEmpty()) Result.failure(IllegalStateException("Пустой ответ (модель только думала или лимит токенов исчерпан)"))
            else Result.success(out.toString())
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
        finally { c?.disconnect() }
    }

    suspend fun models(base: String, key: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONObject(open(base, "/models", key, post = false).body()).getJSONArray("data")
                List(arr.length()) { arr.getJSONObject(it).getString("id") }.sorted()
            }
        }

    /** Достаёт первый SVG из ответа модели (она может обернуть его в ``` или написать пояснение). */
    fun extractSvg(text: String): String? {
        val i = text.indexOf("<svg"); val j = text.lastIndexOf("</svg>")
        return if (i >= 0 && j > i) text.substring(i, j + 6) else null
    }

    const val SVG_SYSTEM = "Ты рисуешь векторные иллюстрации и иконки. Ответь ТОЛЬКО одним SVG без пояснений. " +
        "viewBox=\"0 0 512 512\". Используй только path, rect, circle, ellipse, polygon, line, g. " +
        "Цвета только в виде hex в атрибуте fill/stroke. Без CSS, без текста, без фильтров, без градиентов, без внешних ссылок."
}
