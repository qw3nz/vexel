package github.qwenz.vexel.ui.common

import github.qwenz.vexel.i18n.tr

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import github.qwenz.vexel.render.Gallery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Возвращает функцию 'сохранить в Pictures/Qwel': (имя файла, mime, генератор байтов).
 * На Android 9 и ниже сама запросит разрешение на запись; на 10+ оно не нужно.
 */
@Composable
fun rememberGallerySaver(): (String, String, () -> ByteArray) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val job = pending
        pending = null
        if (granted) job?.invoke()
        else Toast.makeText(context, tr("need_storage_permission"), Toast.LENGTH_LONG).show()
    }
    return remember(context) {
        val save: (String, String, () -> ByteArray) -> Unit = { name, mime, produce ->
            val run: () -> Unit = {
                scope.launch {
                    var err = ""
                    val uri = withContext(Dispatchers.Default) {
                        runCatching { Gallery.save(context, name, mime, produce()) }
                            .onFailure { err = it.message ?: it.javaClass.simpleName }.getOrNull()
                    }
                    if (uri == null && err.isEmpty()) err = Gallery.lastError
                    Toast.makeText(
                        context,
                        if (uri != null) tr("saved_to", if (mime.startsWith("video/")) Gallery.SHOWN_VIDEO else Gallery.SHOWN) else tr("save_failed") + (if (err.isNotEmpty()) ": $err" else ""),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            if (Build.VERSION.SDK_INT < 29 &&
                context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                pending = run
                permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else run()
        }
        save
    }
}

/** Одна задача пакетного экспорта: имя файла, тип, 'вес' (оценка нагрузки в пикселях) и генератор байтов. */
class ExportJob(val name: String, val mime: String, val weight: Long, val produce: () -> ByteArray)

/** Экраны легче этого порога рисуются по два сразу, тяжёлые (большие или с размытием и тенями) - строго по одному. */
private const val LIGHT_WEIGHT = 12_000_000L

/**
 * Пакетный экспорт в галерею (несколько экранов за раз). Порядок файлов - как экранов в приложении. Каждый результат сразу уходит
 * во временную папку приложения (в памяти не копятся), и только когда всё готово, файлы по очереди переезжают в Pictures/Vexel.
 * Так рисование не упирается в запись в общую папку, память не раздувается, а при сбое в галерее не остаётся недоделанного набора.
 */
@Composable
fun rememberGalleryBatchSaver(): (List<ExportJob>) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val job = pending
        pending = null
        if (granted) job?.invoke() else Toast.makeText(context, tr("need_storage_permission"), Toast.LENGTH_LONG).show()
    }
    return remember(context) {
        val save: (List<ExportJob>) -> Unit = { jobs ->
            val run: () -> Unit = { scope.launch { runBatch(context, jobs) } }
            if (Build.VERSION.SDK_INT < 29 &&
                context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                pending = run
                permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else run()
        }
        save
    }
}

private suspend fun runBatch(context: android.content.Context, jobs: List<ExportJob>) {
    if (jobs.isEmpty()) return
    val dir = java.io.File(context.cacheDir, "export_tmp/${System.nanoTime()}").apply { mkdirs() }
    Toast.makeText(context, tr("export_batch_start", jobs.size), Toast.LENGTH_SHORT).show()
    val ready = java.util.concurrent.ConcurrentHashMap<Int, java.io.File>()
    val order = jobs.indices.toList()
    var saved = 0
    try {
        fun stage(i: Int) {
            runCatching {
                val f = java.io.File(dir, "$i.tmp")
                f.writeBytes(jobs[i].produce())
                ready[i] = f
            }
        }
        // по порядку экранов, как в приложении: лёгкие идут по два одновременно, тяжёлый ждёт предыдущих и рисуется один
        val gate = kotlinx.coroutines.sync.Semaphore(2)
        kotlinx.coroutines.coroutineScope {
            val inflight = ArrayList<kotlinx.coroutines.Deferred<Unit>>()
            for (i in jobs.indices) {
                if (jobs[i].weight <= LIGHT_WEIGHT) {
                    inflight += async(Dispatchers.Default) { gate.acquire(); try { stage(i) } finally { gate.release() } }
                } else {
                    inflight.forEach { it.await() }
                    inflight.clear()
                    withContext(Dispatchers.Default) { stage(i) }
                }
            }
            inflight.forEach { it.await() }
        }
        // всё готово: переносим в основную папку в том же порядке экранов
        for (i in order) {
            val f = ready[i] ?: continue
            val uri = withContext(Dispatchers.IO) { runCatching { Gallery.save(context, jobs[i].name, jobs[i].mime, f.readBytes()) }.getOrNull() }
            if (uri != null) saved++
            f.delete()
        }
    } finally {
        withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { dir.deleteRecursively() }
    }
    val folder = if (jobs.first().mime.startsWith("video/")) Gallery.SHOWN_VIDEO else Gallery.SHOWN
    Toast.makeText(
        context,
        if (saved == jobs.size) tr("saved_to", folder) else tr("export_batch_partial", saved, jobs.size, folder),
        Toast.LENGTH_LONG,
    ).show()
}
