package github.qwenz.vexel.ui.projects

import github.qwenz.vexel.ui.common.adaptiveShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import github.qwenz.vexel.ui.common.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilledTonalButton
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.update.UpdateInfo
import github.qwenz.vexel.update.UpdateModel
import github.qwenz.vexel.update.UpdatePhase
import github.qwenz.vexel.update.UpdateSource
import github.qwenz.vexel.ui.update.MarkdownText

private fun mb(b: Long): String = if (b <= 0) "" else String.format(java.util.Locale.US, "%.1f MB", b / 1048576.0)

/** Страница «Обновления» в настройках: версия, проверка, источник (GitHub с зеркалами или Dropbox), автопроверка. */
@Composable
internal fun UpdatePage(controller: AppController) {
    val m = controller.update
    LaunchedEffect(Unit) { if (m.phase == UpdatePhase.Idle) m.check(false) }
    SettingsPage {
        Surface(shape = adaptiveShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(trOr("upd_installed", "Установлена версия"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("v" + m.currentVersion.removePrefix("v"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                UpdateBody(m, popup = false)
            }
        }
        SettingsGroup(trOr("upd_source", "Источник")) {
            item { SettingsChoiceRow(trOr("upd_src_auto", "Авто"), selected = m.source == UpdateSource.AUTO) { m.updateSource(UpdateSource.AUTO) } }
            item { SettingsChoiceRow("GitHub", selected = m.source == UpdateSource.GITHUB) { m.updateSource(UpdateSource.GITHUB) } }
            item { SettingsChoiceRow("Dropbox", selected = m.source == UpdateSource.DROPBOX) { m.updateSource(UpdateSource.DROPBOX) } }
        }
        SettingsGroup {
            item { SettingsSwitchRow(trOr("upd_auto", "Проверять при запуске"), null, m.autoCheck) { m.updateAuto(it) } }
        }
    }
}

/** Содержимое по этапу: одно и то же в странице и во всплывающем окне. */
@Composable
internal fun UpdateBody(m: UpdateModel, popup: Boolean) {
    val cs = MaterialTheme.colorScheme
    val info = m.info
    when (m.phase) {
        UpdatePhase.Idle -> Button({ m.check(false) }, Modifier.fillMaxWidth()) { Text(trOr("upd_check", "Проверить обновления")) }
        UpdatePhase.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
            if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.scaffold.GlasmioProgressIndicator(Modifier.size(22.dp))
            else CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(12.dp))
            Text(trOr("upd_checking", "Проверяю..."), color = cs.onSurface)
        }
        UpdatePhase.UpToDate -> {
            Text(trOr("upd_uptodate", "У вас последняя версия"), style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            FilledTonalButton({ m.check(false) }, Modifier.fillMaxWidth()) { Text(trOr("upd_check_again", "Проверить ещё раз")) }
        }
        UpdatePhase.Available -> if (info != null) Available(m, info, popup)
        UpdatePhase.Downloading -> {
            val total = info?.size ?: 0L
            Text(trOr("upd_downloading", "Скачиваю") + ": " + (m.progress * 100).toInt() + "%" + if (total > 0) "  (" + mb((m.progress * total).toLong()) + " / " + mb(total) + ")" else "", color = cs.onSurface)
            LinearProgressIndicator(progress = { m.progress }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
            FilledTonalButton({ m.cancelDownload() }, Modifier.fillMaxWidth()) { Text(trOr("upd_cancel", "Отмена")) }
        }
        UpdatePhase.Ready -> {
            Text(trOr("upd_ready", "Готово к установке"), style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            if (m.needPermission) Text(trOr("upd_allow", "Разрешите установку из этого приложения в настройках Android и нажмите кнопку ещё раз"), style = MaterialTheme.typography.bodySmall, color = cs.error)
            Button({ m.install() }, Modifier.fillMaxWidth()) { Text(trOr("upd_install", "Установить")) }
        }
        UpdatePhase.Error -> {
            Text(trOr("upd_failed", "Не получилось"), style = MaterialTheme.typography.titleMedium, color = cs.error)
            Text(m.error, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Button({ m.check(false) }, Modifier.fillMaxWidth()) { Text(trOr("upd_retry", "Повторить")) }
        }
    }
}

@Composable
private fun Available(m: UpdateModel, info: UpdateInfo, popup: Boolean) {
    val cs = MaterialTheme.colorScheme
    if (!popup) Text(trOr("upd_new", "Доступна новая версия"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
    Text(
        info.version + (if (info.prerelease) "  pre-release" else ""),
        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = cs.onSurface,
    )
    val meta = listOf(info.source, mb(info.size)).filter { it.isNotBlank() }.joinToString(", ")
    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    if (info.notes.isNotBlank()) Column(
        Modifier.fillMaxWidth().heightIn(max = if (popup) 220.dp else 420.dp).verticalScroll(rememberScrollState()),
    ) { MarkdownText(info.notes.trim().take(6000)) }
    Button({ m.download() }, Modifier.fillMaxWidth()) { Text(trOr("upd_download", "Скачать и установить")) }
    if (!popup) FilledTonalButton({ m.skipThis() }, Modifier.fillMaxWidth()) { Text(trOr("upd_skip", "Пропустить эту версию")) }
}

/** Всплывающее окно: появляется само, когда тихая проверка при запуске нашла новую версию. */
@Composable
internal fun UpdatePopup(controller: AppController) {
    val m = controller.update
    LaunchedEffect(Unit) { m.autoCheckOnStart() }
    if (!m.popup) return
    AlertDialog(
        onDismissRequest = { if (m.phase != UpdatePhase.Downloading) m.dismissPopup() },
        title = { Text(if (m.phase == UpdatePhase.Available) trOr("upd_new", "Доступна новая версия") else trOr("upd_title", "Обновление")) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { UpdateBody(m, popup = true) } },
        confirmButton = { github.qwenz.vexel.ui.common.TextButton({ m.dismissPopup() }) { Text(trOr("upd_later", "Позже")) } },
        dismissButton = { if (m.phase == UpdatePhase.Available) github.qwenz.vexel.ui.common.TextButton({ m.skipThis() }) { Text(trOr("upd_skip_short", "Пропустить")) } },
    )
}
