package github.qwenz.vexel.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.render.Gallery
import github.qwenz.vexel.render.VideoExport
import github.qwenz.vexel.render.VideoOptions
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilterChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Экран 'Видео': настройки, кодирование с прогрессом и результат. Занимает весь экран и не закрывается случайным касанием:
 * пока идёт кодирование, закрыть можно только кнопкой 'Отменить'.
 */
@Composable
fun VideoScreen(state: EditorState, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var side by remember { mutableIntStateOf(1280) }
    var fps by remember { mutableIntStateOf(30) }
    // качество кодека: доля битрейта на пиксель (больше - чётче и тяжелее файл)
    var quality by remember { mutableFloatStateOf(0.15f) }
    // 0 - настройки, 1 - кодирование, 2 - готово, 3 - ошибка
    var phase by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var savedUri by remember { mutableStateOf<Uri?>(null) }
    var savedName by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val project = remember { state.toProject() }
    // запись идёт с 30 к/с; выбранная частота получается выборкой кадров (меньше - пропуск, больше - повтор), длительность не меняется
    val srcFrames = state.recFrames.size
    val frames = (srcFrames * fps / 30f).toInt().coerceAtLeast(2)
    val seconds = srcFrames / 30f
    val (fw, fh) = VideoExport.frameSize(project, VideoOptions(side, fps))
    val estMb = (fw * fh * fps * quality).toInt().coerceIn(1_500_000, 24_000_000) / 8f * seconds / 1_000_000f

    fun start() {
        phase = 1; progress = 0f
        val src = state.recFrames.toList()
        val list = List(frames) { i -> src[(i * 30f / fps).toInt().coerceIn(0, src.size - 1)] }
        job = scope.launch {
            val file = File(context.cacheDir, "vexel-video-${System.currentTimeMillis()}.mp4")
            val ok = runCatching {
                withContext(Dispatchers.Default) {
                    VideoExport.encodeRecording(project.copy(pages = emptyList()), list, fps, side, file, { progress = it }, { !isActive }, quality)
                }
            }.getOrDefault(false)
            if (!isActive) { file.delete(); return@launch }
            if (!ok) { file.delete(); phase = 3; return@launch }
            val name = Gallery.safeName(project.name + "-preview", "mp4")
            val uri = withContext(Dispatchers.IO) {
                runCatching { Gallery.save(context, name, "video/mp4", file.readBytes()) }.getOrNull().also { file.delete() }
            }
            savedUri = uri; savedName = name
            phase = if (uri != null) 2 else 3
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) start() }
    fun begin() {
        if (Build.VERSION.SDK_INT < 29 && context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        else start()
    }

    Dialog(
        onDismissRequest = { if (phase != 1) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(tr("vs_title"), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "$fw × $fh",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when (phase) {
                        0 -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            VideoSetting(trOr("video_presets", "Готовые настройки"), "") {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val presets = listOf(
                                        Triple(trOr("video_p_draft", "Черновик"), Pair(640, 24), 0.07f),
                                        Triple(trOr("video_p_std", "Обычное"), Pair(1280, 30), 0.15f),
                                        Triple(trOr("video_p_high", "Высокое"), Pair(1920, 30), 0.3f),
                                        Triple(trOr("video_p_smooth", "Плавное 60"), Pair(1280, 60), 0.15f),
                                    )
                                    for ((name, v, q) in presets) FilterChip(
                                        selected = side == v.first && fps == v.second && quality == q,
                                        onClick = { side = v.first; fps = v.second; quality = q },
                                        label = { Text(name) },
                                    )
                                }
                            }
                            VideoSetting(trOr("vs_size", "Размер"), "${fw} x $fh") {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (sd in listOf(640, 1280, 1920)) FilterChip(selected = side == sd, onClick = { side = sd }, label = { Text("$sd px") })
                                }
                            }
                            VideoSetting(trOr("vs_fps", "Частота кадров"), "$fps ${trOr("vs_fps_unit", "к/с")}") {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (f in listOf(15, 24, 30, 60)) FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f") })
                                }
                            }
                            VideoSetting(trOr("vs_result", "Результат"), "~${"%.1f".format(estMb)} ${trOr("vs_mb", "МБ")}") {
                                Text(
                                    "${"%.1f".format(seconds)} ${tr("sec_short")}, $frames ${trOr("vs_frames", "кадров")}, MP4",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        1 -> Box(contentAlignment = Alignment.Center) {
                            WavyCircularProgress(progress, Modifier.size(220.dp))
                            Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.displaySmall)
                        }
                        2 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Box(Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                github.qwenz.vexel.ui.common.QIcon(github.qwenz.vexel.ui.common.Ico.Check, tint = MaterialTheme.colorScheme.onPrimaryContainer, size = 48.dp)
                            }
                            Text(tr("vs_done"), style = MaterialTheme.typography.headlineSmall)
                            Text(savedName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(tr("video_failed"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (phase) {
                        0 -> {
                            Button(onClick = { begin() }, modifier = Modifier.fillMaxWidth()) { Text(tr("video_make")) }
                            TextButton({ onClose() }, Modifier.fillMaxWidth()) { Text(tr("vs_discard")) }
                        }
                        1 -> TextButton({ job?.cancel(); phase = 0 }, Modifier.fillMaxWidth()) { Text(tr("cancel")) }
                        2 -> {
                            Button(onClick = {
                                val u = savedUri ?: return@Button
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(u, "video/mp4")
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr("vs_open")) }
                            TextButton({ onClose() }, Modifier.fillMaxWidth()) { Text(tr("vs_finish")) }
                        }
                        else -> {
                            Button(onClick = { begin() }, modifier = Modifier.fillMaxWidth()) { Text(tr("vs_retry")) }
                            TextButton({ onClose() }, Modifier.fillMaxWidth()) { Text(tr("close")) }
                        }
                    }
                }
            }
        }
    }
}


/** Круглый индикатор с волнистой линией (как 'wavy' в Material 3 Expressive, но без этих API): волна плавно бежит по кругу. */
@Composable
private fun WavyCircularProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    trackColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    strokeWidth: androidx.compose.ui.unit.Dp = 10.dp,
    amplitude: androidx.compose.ui.unit.Dp = 4.dp,
    waves: Int = 12,
) {
    val phase by androidx.compose.animation.core.rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f, targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = androidx.compose.animation.core.infiniteRepeatable<Float>(
            androidx.compose.animation.core.tween<Float>(2600, easing = androidx.compose.animation.core.LinearEasing),
        ),
        label = "phase",
    )
    androidx.compose.foundation.Canvas(modifier) {
        val sw = strokeWidth.toPx()
        val amp = amplitude.toPx()
        val r = size.minDimension / 2f - sw / 2f - amp
        val cx = size.width / 2f
        val cy = size.height / 2f
        // линия по кругу: радиус колеблется по синусу вдоль угла, фаза сдвигается со временем
        fun ring(sweepDeg: Float): androidx.compose.ui.graphics.Path {
            val path = androidx.compose.ui.graphics.Path()
            val steps = (kotlin.math.abs(sweepDeg) / 2f).toInt().coerceAtLeast(2)
            for (i in 0..steps) {
                val deg = -90f + sweepDeg * i / steps
                val rad = Math.toRadians(deg.toDouble())
                val rr = r + amp * kotlin.math.sin(waves * (rad + Math.PI / 2.0) + phase).toFloat()
                val x = cx + rr * kotlin.math.cos(rad).toFloat()
                val y = cy + rr * kotlin.math.sin(rad).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            return path
        }
        val style = androidx.compose.ui.graphics.drawscope.Stroke(
            width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        // серая дорожка - ровный круг, а пройденная часть - 'змейка'
        // дорожка рисуется только там, где змейки ещё нет (с небольшим зазором), поэтому под волной круга не видно
        val sweep = 360f * progress.coerceIn(0f, 1f)
        val gap = (sw * 1.6f + amp) / r * 57.2958f
        val start = -90f + sweep + (if (sweep > 0.5f) gap else 0f)
        val trackSweep = 360f - sweep - (if (sweep > 0.5f) 2 * gap else 0f)
        if (trackSweep > 1f) drawArc(trackColor, start, trackSweep, false,
            topLeft = androidx.compose.ui.geometry.Offset(cx - r, cy - r),
            size = androidx.compose.ui.geometry.Size(2 * r, 2 * r), style = style)
        if (sweep > 0.5f) drawPath(ring(sweep), color, style = style)
    }
}

/** Блок настройки: заголовок, значение справа и содержимое на мягкой карточке. */
@Composable
private fun VideoSetting(title: String, value: String, content: @Composable () -> Unit) {
    // Material 3: карточка настройки - форма large (16dp) из шкалы MaterialTheme.shapes
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            content()
        }
    }
}
