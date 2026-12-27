package github.qwenz.vexel.ui.projects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.AlertDialog
import kotlin.random.Random
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.ProjectThumb
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.isDarkUi
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Режим рабочего стола в стиле Windows 11 (Fluent): обои с 'цветением', проекты как ярлыки, панель задач по центру
 * со значком 'Пуск', поиском и часами, меню 'Пуск' из полупрозрачной панели со скруглением 12dp.
 */
@Composable
internal fun Win11Desktop(
    controller: AppController,
    onOpen: (Project) -> Unit,
    onNew: () -> Unit,
    onImport: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var start by remember { mutableStateOf(false) }
    var bin by remember { mutableStateOf(false) }
    var bsod by remember { mutableStateOf(false) }
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val dark = isDarkUi()
    val xp = github.qwenz.vexel.ui.common.WinMode.xp
    val projects = controller.projects.sortedByDescending { it.updated }
    val time by produceState("") {
        while (true) { value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()); delay(1000) }
    }
    val date by produceState("") {
        while (true) { value = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date()); delay(60000) }
    }
    val barBg = if (dark) Color(0xE61C1C1C) else Color(0xE6F3F3F3)
    val barFg = if (dark) Color.White else Color(0xFF1A1A1A)
    val panelBg = if (dark) Color(0xF22B2B2B) else Color(0xF2F9F9F9)
    Box(modifier) {
        if (xp) Bliss(Modifier.fillMaxSize()) else Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.linearGradient(
                    listOf(Color(0xFF061A4A), Color(0xFF0B57D0), Color(0xFF6FA8FF)),
                    Offset(0f, size.height), Offset(size.width, 0f),
                ),
            )
            val big = size.minDimension * 0.65f
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF7FD3FF).copy(alpha = 0.75f), Color.Transparent), Offset(size.width * 0.7f, size.height * 0.35f), big),
                big, Offset(size.width * 0.7f, size.height * 0.35f),
            )
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFB388FF).copy(alpha = 0.55f), Color.Transparent), Offset(size.width * 0.25f, size.height * 0.7f), big),
                big, Offset(size.width * 0.25f, size.height * 0.7f),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(92.dp),
            contentPadding = PaddingValues(
                start = 8.dp, end = 8.dp, bottom = 100.dp,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { DesktopIcon(tr("new_project"), { QIcon(Ico.Add, tint = Color.White, size = 30.dp) }, onNew) }
            item { DesktopIcon(tr("quick_open"), { QIcon(Ico.Import, tint = Color.White, size = 30.dp) }, onImport) }
            item { DesktopIcon(trOr("recycle_bin", "Корзина"), { QIcon(Ico.Delete, tint = Color.White, size = 30.dp) }, { bin = true }) }
            items(projects, key = { it.id }) { p ->
                DesktopIcon(p.name, { ProjectThumb(p, inset = 4.dp, persist = true) }, { onOpen(p) }, plate = Color.White.copy(alpha = 0.9f))
            }
        }
        if (start && xp) XpStart(
            projects = projects, version = controller.versionCode,
            onOpen = { start = false; onOpen(it) }, onSettings = { start = false; onSettings() },
            onShutdown = { start = false; controller.updateWin11(false) }, onDismiss = { start = false },
        )
        if (start && !xp) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { start = false } })
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp)
                    .fillMaxWidth(0.92f).widthIn(max = 380.dp)
                    .clip(shape).background(panelBg).border(1.dp, barFg.copy(alpha = 0.12f), shape).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(tr("continue_work"), style = MaterialTheme.typography.labelLarge, color = barFg.copy(alpha = 0.7f))
                if (projects.isEmpty()) Text(tr("no_projects_hint"), style = MaterialTheme.typography.bodyMedium, color = barFg)
                for (p in projects.take(6)) Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { start = false; onOpen(p) }.padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).background(barFg.copy(alpha = 0.08f))) {
                        ProjectThumb(p, inset = 3.dp, persist = true)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(p.name, style = MaterialTheme.typography.bodyMedium, color = barFg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).background(barFg.copy(alpha = 0.06f)).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Vexel v${controller.versionCode}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = barFg)
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable { start = false; onSettings() }.padding(6.dp)) {
                        QIcon(Ico.Settings, tint = barFg, size = 22.dp)
                    }
                }
            }
        }
        // 'Активация Windows' - как в настоящей, без неё никак
        Column(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 14.dp, bottom = 84.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(trOr("win_activate_t", "Активация Windows"), style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.6f))
            Text(
                trOr("win_activate_b", "Перейдите в раздел «Параметры», чтобы активировать Windows."),
                style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.End,
            )
        }
        // панель задач: плавающая плашка в стиле Fluent. Значки с индикатором 'открыто' и счётчиками
        if (xp) XpTaskbar(
            time = time, count = projects.size, startOpen = start, onStart = { start = !start }, onProjects = { start = true },
            onClock = {
                val n = System.currentTimeMillis()
                taps = if (n - lastTap < 900L) taps + 1 else 1
                lastTap = n
                if (taps >= 5) { taps = 0; bsod = true }
            },
        ) else {
        val green = Color(0xFF26A17B)
        val barShape = RoundedCornerShape(18.dp)
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp)
                .height(56.dp).shadow(14.dp, barShape).clip(barShape).background(barBg).border(0.5.dp, barFg.copy(alpha = 0.14f), barShape),
        ) {
            Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                NavItem(start, 0, barFg, { start = !start }) { WinLogo(Modifier.size(20.dp)) }
                NavItem(false, 0, barFg, { start = true }) { QIcon(Ico.Search, tint = barFg, size = 22.dp) }
                Box(
                    Modifier.padding(horizontal = 2.dp).size(40.dp).clip(RoundedCornerShape(10.dp)).background(green).clickable(onClick = onNew),
                    contentAlignment = Alignment.Center,
                ) { QIcon(Ico.Add, tint = Color.White, size = 22.dp) }
                NavItem(false, projects.size, barFg, { start = true }) { QIcon(Ico.Folder, tint = barFg, size = 22.dp) }
                NavItem(false, 0, barFg, onSettings) { QIcon(Ico.Settings, tint = barFg, size = 22.dp) }
            }
            // пять быстрых тапов по часам - синий экран
            Column(
                Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).clip(RoundedCornerShape(8.dp)).clickable {
                    val n = System.currentTimeMillis()
                    taps = if (n - lastTap < 900L) taps + 1 else 1
                    lastTap = n
                    if (taps >= 5) { taps = 0; bsod = true }
                }.padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(time, style = MaterialTheme.typography.labelSmall, color = barFg)
                Text(date, style = MaterialTheme.typography.labelSmall, color = barFg)
            }
        }
        }
        if (bin) AlertDialog(
            onDismissRequest = { bin = false },
            title = { Text(trOr("recycle_bin", "Корзина")) },
            text = { Text(trOr("recycle_bin_body", "Корзина пуста. Всё, что в ней было, съели тараканы.")) },
            confirmButton = { TextButton({ bin = false }) { Text("OK") } },
        )
        if (bsod) Bsod { bsod = false }
    }
}

/** Значок панели задач: плитка 44dp, под активным - зелёная чёрточка, в углу - счётчик. */
@Composable
private fun NavItem(active: Boolean, badge: Int, tint: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(if (active) tint.copy(alpha = 0.12f) else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon()
        if (badge > 0) Box(
            Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 1.dp).defaultMinSize(minWidth = 18.dp).height(18.dp)
                .clip(CircleShape).background(Color(0xFF26A17B)).padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) { Text(if (badge > 99) "99+" else badge.toString(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1) }
        if (active) Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).width(14.dp).height(3.dp).clip(CircleShape).background(Color(0xFF26A17B)),
        )
    }
}

/** Синий экран смерти: честные 100% за шесть секунд, потом 'перезагрузка'. Касания глотает. */
@Composable
private fun Bsod(onDone: () -> Unit) {
    var pct by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (pct < 100) { delay(60); pct++ }
        delay(500)
        onDone()
    }
    val qr = remember { val r = Random(7); List(21 * 21) { r.nextBoolean() } }
    Box(Modifier.fillMaxSize().background(Color(0xFF0078D7)).pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.align(Alignment.CenterStart).statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp)) {
            Text(":(", fontSize = 84.sp, color = Color.White)
            Text(
                trOr("bsod_body", "На вашем устройстве возникла проблема, и его необходимо перезагрузить. Мы лишь собираем некоторые сведения об ошибке, а затем будет выполнена перезагрузка."),
                Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyLarge, color = Color.White,
            )
            Text("$pct% " + trOr("bsod_done", "завершено"), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(72.dp).background(Color.White).padding(3.dp)) {
                    val cell = size.width / 21f
                    for (i in 0 until 21 * 21) if (qr[i]) drawRect(Color.Black, Offset((i % 21) * cell, (i / 21) * cell), Size(cell, cell))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(trOr("bsod_stop", "Код остановки:"), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    Text("COCKROACH_EXCEPTION_NOT_HANDLED", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }
    }
}

/** Значок 'Пуск': четыре синих квадрата. */
@Composable
private fun WinLogo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val g = size.minDimension * 0.08f
        val q = (size.minDimension - g) / 2f
        val c = Color(0xFF0A84FF)
        val r = CornerRadius(q * 0.1f)
        drawRoundRect(c, Offset(0f, 0f), Size(q, q), r)
        drawRoundRect(c, Offset(q + g, 0f), Size(q, q), r)
        drawRoundRect(c, Offset(0f, q + g), Size(q, q), r)
        drawRoundRect(c, Offset(q + g, q + g), Size(q, q), r)
    }
}

/** Ярлык на рабочем столе: плитка 56dp и подпись белым с тенью. */
@Composable
private fun DesktopIcon(label: String, icon: @Composable () -> Unit, onClick: () -> Unit, plate: Color = Color.White.copy(alpha = 0.18f)) {
    Column(
        Modifier.width(92.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(plate).border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Text(
            label, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, color = Color.White,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
