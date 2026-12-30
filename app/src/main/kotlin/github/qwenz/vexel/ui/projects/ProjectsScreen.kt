@file:OptIn(ExperimentalMaterial3Api::class)

package github.qwenz.vexel.ui.projects

import androidx.compose.material3.SegmentedButton
import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.i18n.I18n
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import github.qwenz.vexel.i18n.tr

import android.os.Build
import android.widget.Toast
import github.qwenz.vexel.render.SvgImport
import java.io.ByteArrayInputStream
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.produceState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import github.qwenz.vexel.ui.common.frostedGlass
import github.qwenz.vexel.ui.common.glassColor
import github.qwenz.vexel.ui.common.glassElevation
import github.qwenz.vexel.ui.common.recordBackdrop
import github.qwenz.vexel.ui.common.recordGlasmio
import github.qwenz.vexel.ui.common.iosScrollHost
import github.qwenz.vexel.ui.common.iosScrollShift
import github.qwenz.vexel.ui.common.rememberIosOverscroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.graphicsLayer
import github.qwenz.vexel.ui.common.glassRim
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import github.qwenz.vexel.ui.common.FloatingTab
import github.qwenz.vexel.ui.common.FloatingTabBar
import github.qwenz.vexel.ui.common.WithoutBackdrop
import github.qwenz.vexel.ui.common.FunText
import github.qwenz.vexel.ui.common.TikTok
import github.qwenz.vexel.ui.common.TikTokBackground
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import github.qwenz.vexel.ui.common.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import github.qwenz.vexel.ui.common.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.ProjectArchive
import github.qwenz.vexel.data.ProjectTemplate
import github.qwenz.vexel.data.Templates
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.render.Gallery
import github.qwenz.vexel.ui.common.ProjectThumb
import github.qwenz.vexel.render.renderPng
import github.qwenz.vexel.ui.common.QwelLogo
import github.qwenz.vexel.ui.common.rememberGallerySaver
import github.qwenz.vexel.ui.editor.SeedPresets
import github.qwenz.vexel.ui.editor.dynamicTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.MorphingShape
import github.qwenz.vexel.ui.common.NumberField
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.common.AppearanceSettings
import github.qwenz.vexel.ui.common.SectionTitle
import github.qwenz.vexel.ui.theme.DsShape
import github.qwenz.vexel.ui.theme.Motion
import github.qwenz.vexel.ui.theme.emphasized
import kotlin.math.roundToInt

private val Presets get() = listOf(
    Triple(tr("preset_phone"), 360f, 800f), Triple(tr("preset_compact"), 360f, 640f), Triple(tr("preset_tablet"), 834f, 1194f),
    Triple(tr("preset_square"), 512f, 512f), Triple(tr("preset_desktop"), 1280f, 800f),
)

@Composable
fun ProjectsScreen(controller: AppController, onOpen: (Project) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveToGallery = rememberGallerySaver()
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val projects = controller.projects
        .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
        .let { list ->
            when (controller.sortMode) {
                1 -> list.sortedBy { it.name.lowercase() }
                2 -> list.sortedByDescending { it.width * it.height }
                else -> list.sortedByDescending { it.updated }
            }
        }
        // закреплённые всегда первыми, порядок внутри групп сохраняется
        .sortedBy { it.id !in controller.pinned }
    val gridState = rememberLazyGridState()
    var creating by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var settingsPage by remember { mutableStateOf("") }
    var settingsShown by remember { mutableStateOf("look") }
    var renaming by remember { mutableStateOf<Project?>(null) }
    var deleting by remember { mutableStateOf<Project?>(null) }
    var exporting by remember { mutableStateOf<Project?>(null) }
    // 0 - главная, 1 - все проекты; настройки открываются поверх (вкладка 'Настройки')
    var tab by remember { mutableStateOf(0) }
    val dark = github.qwenz.vexel.ui.common.isDarkUi()
    val margin = github.qwenz.vexel.ui.theme.Ds.pageMargin

    // --- импорт проекта: .qwel или SVG (тип определяем по содержимому, а не по имени файла)
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val displayName = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull()
            }?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: tr("imported_drawing")
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes == null) {
                Toast.makeText(context, tr("project_open_failed"), Toast.LENGTH_SHORT).show()
                return@launch
            }
            val isZip = bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
            if (isZip) {
                val p = withContext(Dispatchers.Default) { runCatching { ProjectArchive.import(ByteArrayInputStream(bytes)) }.getOrNull() }
                if (p == null) Toast.makeText(context, tr("project_open_failed"), Toast.LENGTH_SHORT).show()
                else { controller.importProject(p); Toast.makeText(context, tr("project_added", p.name), Toast.LENGTH_SHORT).show() }
            } else {
                val made = withContext(Dispatchers.Default) { runCatching { SvgImport.toProject(bytes, displayName) }.getOrNull() }
                when {
                    made == null -> Toast.makeText(context, tr("import_unknown_file"), Toast.LENGTH_LONG).show()
                    made.second.nodes.isEmpty() -> Toast.makeText(context, tr("svg_import_empty"), Toast.LENGTH_LONG).show()
                    else -> {
                        val (p, r) = made
                        controller.importProject(p)
                        val note = (if (r.skipped > 0) " " + tr("svg_skipped", r.skipped) else "") + (if (r.approximated) " " + tr("svg_approx") else "")
                        Toast.makeText(context, tr("project_added", p.name) + note, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val p = exporting
        exporting = null
        if (uri != null && p != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { ProjectArchive.export(p, it) } }.isSuccess
            }
            Toast.makeText(context, if (ok) tr("project_saved") else tr("save_failed"), Toast.LENGTH_SHORT).show()
        }
    }

    // из поиска «назад» возвращает на главную
    androidx.activity.compose.BackHandler(enabled = tab == 3) { tab = 0 }
    val overscroll = rememberIosOverscroll()
    // список проектов пишется в графический слой: нижняя панель в стиле iOS - 'жидкое стекло' - берёт фон отсюда
    val glasmio = github.qwenz.vexel.ui.common.UiStyle.glasmioOn
    // в Glasmio фон страницы - «сгруппированный» фон iOS, чтобы карточки читались на нём
    val listBg = if (glasmio) io.github.neoruaa.glasmio.core.LocalGlassColors.current.groupedBackground else MaterialTheme.colorScheme.surface
    val listSource = github.qwenz.vexel.ui.common.rememberGlassBackdrop(listBg)
    val glassOn = !glasmio && github.qwenz.vexel.ui.common.UiStyle.ios && controller.glassUi && android.os.Build.VERSION.SDK_INT >= 31
    val glasmioList = github.qwenz.vexel.ui.common.rememberGlasmioCanvas(listBg)
    androidx.compose.runtime.CompositionLocalProvider(
        github.qwenz.vexel.ui.common.LocalBackdrop provides (if (glassOn) listSource else null),
    ) {
    Box(Modifier.fillMaxSize().background(listBg).iosScrollHost(overscroll)) {
        github.qwenz.vexel.ui.common.FunBackdrop(Modifier.fillMaxSize())
        if (controller.terminal) TerminalScreen(
            controller = controller, onOpen = onOpen, onSettings = { settings = true }, modifier = Modifier.fillMaxSize(),
        ) else if (controller.win11) Win11Desktop(
            controller = controller, onOpen = onOpen, onNew = { creating = true },
            onImport = { importLauncher.launch(arrayOf("*/*")) }, onSettings = { settings = true },
            modifier = Modifier.fillMaxSize(),
        ) else if (tab == 2) github.qwenz.vexel.ui.projects.SettingsTab(controller, Modifier.fillMaxSize().recordBackdrop(listSource, glassOn).recordGlasmio(glasmioList, glasmio)) { settingsPage = it; settingsShown = it }
        else if (tab == 1) LazyVerticalGrid(
            // Material 3: на планшете/в альбомной ориентации - больше колонок, карточки шире
            columns = if (controller.viewList) GridCells.Fixed(1) else GridCells.Adaptive(if (github.qwenz.vexel.ui.common.UiStyle.modern && github.qwenz.vexel.ui.theme.isWideLayout()) 220.dp else 168.dp),
            state = gridState,
            modifier = Modifier.fillMaxSize()
                .recordBackdrop(listSource, glassOn).recordGlasmio(glasmioList, glasmio)
                .iosScrollShift(overscroll),
            contentPadding = PaddingValues(
                // Material 3: поля страницы 16dp на телефоне, 24dp на medium+ брейкпоинтах
                start = margin, end = margin,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 112.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                // iOS: на экране проектов большой заголовок раздела, как в системных приложениях
                if (github.qwenz.vexel.ui.common.UiStyle.ios) Text(
                    tr("projects_tab"), Modifier.padding(top = 52.dp, bottom = 4.dp, start = 4.dp),
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                ) else if (github.qwenz.vexel.ui.common.UiStyle.modern) Text(
                    tr("projects_tab"), Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface,
                ) else Header(controller.versionName)
            }

            if (!controller.loaded) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        MorphingShape(Modifier.size(96.dp))
                    }
                }
            } else if (controller.projects.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { EmptyState() }
            } else {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Toolbar(controller, query, { query = it })
                }
                if (projects.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            tr("nothing_found"), Modifier.fillMaxWidth().padding(vertical = 40.dp),
                            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(projects, key = { it.id }) { p ->
                    ProjectCard(
                        p, list = controller.viewList, onClick = { onOpen(p) },
                        pinned = p.id in controller.pinned, onPin = { controller.togglePin(p.id) },
                        onRename = { renaming = p }, onDuplicate = { controller.duplicate(p.id) }, onDelete = { deleting = p },
                        onSavePng = {
                            saveToGallery(Gallery.safeName(p.name, "png"), "image/png") { renderPng(p, controller.exportScale.toFloat()) }
                        },
                        onExport = { exporting = p; exportLauncher.launch(Gallery.safeName(p.name, "qwel")) },
                    )
                }
            }
        } else if (glasmio && tab == 3) GlasmioSearchTab(
            controller = controller, onOpen = onOpen,
            modifier = Modifier.fillMaxSize().recordGlasmio(glasmioList, true).iosScrollShift(overscroll),
        ) else if (glasmio) GlasmioHome(
            controller = controller,
            onNew = { creating = true },
            onBlank = { controller.create(tr("new_project"), 360f, 800f, Tone.baseline(dark)) },
            onOpenFile = { importLauncher.launch(arrayOf("*/*")) },
            onOpen = onOpen,
            modifier = Modifier.fillMaxSize().recordGlasmio(glasmioList, true).iosScrollShift(overscroll),
        ) else HomeTab(
            controller = controller, dark = dark,
            onNew = { creating = true },
            onBlank = { controller.create(tr("new_project"), 360f, 800f, Tone.baseline(dark)) },
            onOpenFile = { importLauncher.launch(arrayOf("*/*")) },
            onAll = { tab = 1 },
            onOpen = onOpen,
            onTemplate = { tpl -> controller.create(tpl.name, tpl.width, tpl.height, Tone.baseline(dark), tpl) },
            onColor = { t -> controller.create(tr("new_project"), 360f, 800f, t) },
            modifier = Modifier.fillMaxSize().recordBackdrop(listSource, glassOn).recordGlasmio(glasmioList, glasmio).iosScrollShift(overscroll),
        )

        val tutorialOn = controller.showTutorial
        LaunchedEffect(tutorialOn) { if (!tutorialOn) { delay(800); controller.hints.show("projects") } }
        github.qwenz.vexel.ui.editor.HintCard(
            controller.hints,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 96.dp),
        )

        if (github.qwenz.vexel.ui.common.UiStyle.ios) {
            github.qwenz.vexel.ui.common.ScrollEdgeFade(listBg, WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp, top = true, modifier = Modifier.align(Alignment.TopCenter))
            github.qwenz.vexel.ui.common.ScrollEdgeFade(listBg, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 110.dp, top = false, modifier = Modifier.align(Alignment.BottomCenter))
        }
        if (!controller.win11 && !controller.terminal) {
            if (github.qwenz.vexel.ui.common.UiStyle.modern) {
                // новый дизайн: обычная нижняя навигация Material 3
                github.qwenz.vexel.ui.common.MaterialNavBar(
                    listOf(Ico.Home to tr("home_tab"), Ico.Folder to tr("projects_tab"), Ico.Settings to tr("settings")),
                    selected = tab, onSelect = { tab = it }, modifier = Modifier.align(Alignment.BottomCenter),
                )
            } else if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider(glasmioList) {
                github.qwenz.vexel.ui.common.GlasmioTabBarHost(
                selected = tab, onSelect = { tab = it },
                labels = listOf(tr("home_tab"), tr("projects_tab"), tr("settings")), searchLabel = tr("search_tab"),
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            )
            } else FloatingTabBar(
                tabs = listOf(
                    FloatingTab(Ico.Home, tr("home_tab")),
                    FloatingTab(Ico.Folder, tr("projects_tab")),
                    FloatingTab(Ico.Settings, tr("settings")),
                ),
                selected = tab,
                onSelect = { i -> tab = i },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
    }

    AnimatedVisibility(creating,
        enter = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.theme.IosMotion.sheetIn() else if (github.qwenz.vexel.ui.common.UiStyle.modern) slideInHorizontally(github.qwenz.vexel.ui.theme.Motion.enter()) { it / 3 } + fadeIn(github.qwenz.vexel.ui.theme.Motion.enter()) else slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(260)),
        exit = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.theme.IosMotion.sheetOut() else if (github.qwenz.vexel.ui.common.UiStyle.modern) slideOutHorizontally(github.qwenz.vexel.ui.theme.Motion.exit()) { it / 3 } + fadeOut(github.qwenz.vexel.ui.theme.Motion.exit()) else slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(200))) {
        NewProjectSheet(onDismiss = { creating = false }) { name, w, h, tone, tpl -> creating = false; controller.create(name, w, h, tone, tpl) }
    }
    AnimatedVisibility(settings,
        enter = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.theme.IosMotion.pushIn() else if (github.qwenz.vexel.ui.common.UiStyle.modern) slideInHorizontally(github.qwenz.vexel.ui.theme.Motion.enter()) { it / 3 } + fadeIn(github.qwenz.vexel.ui.theme.Motion.enter()) else slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(260)),
        exit = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.theme.IosMotion.pushOut() else if (github.qwenz.vexel.ui.common.UiStyle.modern) slideOutHorizontally(github.qwenz.vexel.ui.theme.Motion.exit()) { it / 3 } + fadeOut(github.qwenz.vexel.ui.theme.Motion.exit()) else slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(200))) {
        SettingsSheet(controller) { settings = false }
    }

    AnimatedVisibility(settingsPage.isNotEmpty(),
        enter = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.theme.IosMotion.pushIn() else if (github.qwenz.vexel.ui.common.UiStyle.modern) slideInHorizontally(github.qwenz.vexel.ui.theme.Motion.enter()) { it / 3 } + fadeIn(github.qwenz.vexel.ui.theme.Motion.enter()) else slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(260)),
        exit = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.theme.IosMotion.pushOut() else if (github.qwenz.vexel.ui.common.UiStyle.modern) slideOutHorizontally(github.qwenz.vexel.ui.theme.Motion.exit()) { it / 3 } + fadeOut(github.qwenz.vexel.ui.theme.Motion.exit()) else slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(200))) {
        github.qwenz.vexel.ui.projects.SettingsSubPage(controller, settingsShown, { settingsPage = "" }, { settingsPage = "" })
    }
    github.qwenz.vexel.ui.projects.UpdatePopup(controller)

    renaming?.let { p ->
        var text by remember(p.id) { mutableStateOf(p.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("rename")) },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, shape = DsShape.field) },
            confirmButton = { TextButton({ controller.rename(p.id, text); renaming = null }) { Text(tr("done")) } },
            dismissButton = { TextButton({ renaming = null }) { Text(tr("cancel")) } },
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("delete_project_q")) },
            text = { Text(tr("delete_project_msg", p.name)) },
            confirmButton = { TextButton({ controller.delete(p.id); deleting = null }) { Text(tr("delete")) } },
            dismissButton = { TextButton({ deleting = null }) { Text(tr("cancel")) } },
        )
    }
}

/** Верх главной: логотип, название правее и бейдж с номером версии. Кнопок здесь нет: настройки и открытие файла - в таб-баре и плитках. */
@Composable
private fun Header(version: String, onSearch: (() -> Unit)? = null) {
    val ios = github.qwenz.vexel.ui.common.UiStyle.ios
    if (github.qwenz.vexel.ui.common.UiStyle.modern) {
        // Material 3: app bar главной - заголовок titleLarge слева, действие-поиск справа, без бейджа версии
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QwelLogo(Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            FunText(
                "Vexel", Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge.emphasized(),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (onSearch != null) QIconButton(Ico.Search, onSearch, label = tr("search_projects"))
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(top = if (ios) 52.dp else 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QwelLogo(Modifier.size(52.dp))
        Spacer(Modifier.width(14.dp))
        FunText(
            "Vexel",
            style = if (ios) MaterialTheme.typography.displaySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) else MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(version, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
        }
    }
}

/** Поиск, сортировка и вид списка. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun Toolbar(controller: AppController, query: String, onQuery: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (github.qwenz.vexel.ui.common.UiStyle.ios) WithoutBackdrop {
            github.qwenz.vexel.ui.common.GlassSearchField(query, onQuery, tr("search_projects"), Modifier.fillMaxWidth(), clearLabel = tr("clear"))
        }
        // Material 3 search bar: залитая капсула без обводки и индикатора
        if (github.qwenz.vexel.ui.common.UiStyle.modern) androidx.compose.material3.TextField(
            value = query, onValueChange = onQuery, singleLine = true,
            placeholder = { Text(tr("search_projects")) },
            leadingIcon = { QIcon(Ico.Search, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = { if (query.isNotEmpty()) QIconButton(Ico.Close, { onQuery("") }, label = tr("clear"), size = 40.dp) },
            shape = CircleShape,
            colors = androidx.compose.material3.TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) else if (!github.qwenz.vexel.ui.common.UiStyle.ios) OutlinedTextField(
            value = query, onValueChange = onQuery, singleLine = true,
            placeholder = { Text(tr("search_projects")) },
            leadingIcon = { QIcon(Ico.Search, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = { if (query.isNotEmpty()) QIconButton(Ico.Close, { onQuery("") }, label = tr("clear"), size = 40.dp) },
            // Material 3: поиск - поле с полной капсулой (search bar), Vexel - прежнее 28
            shape = github.qwenz.vexel.ui.theme.DsShape.search,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.common.IosSegmented(
                listOf(tr("sort_recent"), tr("sort_name"), tr("sort_size")), controller.sortMode, { controller.updateSortMode(it) },
                Modifier.weight(1f),
            ) else if (github.qwenz.vexel.ui.common.UiStyle.modern) androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                // три равных сегмента: подписи не обрезаются краем экрана, как чипы в прокрутке
                listOf(tr("sort_recent"), tr("sort_name"), tr("sort_size")).forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = controller.sortMode == i, onClick = { controller.updateSortMode(i) },
                        shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, 3),
                        icon = {},
                        label = { Text(t, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            } else LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(tr("sort_recent"), tr("sort_name"), tr("sort_size"))) { t ->
                    val i = when (t) { tr("sort_recent") -> 0; tr("sort_name") -> 1; else -> 2 }
                    FilterChip(selected = controller.sortMode == i, onClick = { controller.updateSortMode(i) }, label = { Text(t) })
                }
            }
            QIconButton(
                if (controller.viewList) Ico.Components else Ico.List,
                { controller.updateViewList(!controller.viewList) },
                label = if (controller.viewList) tr("grid") else tr("list"),
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (github.qwenz.vexel.ui.common.UiStyle.ios) Box(Modifier.size(120.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            QIcon(Ico.Layers, tint = MaterialTheme.colorScheme.primary, size = 56.dp)
        } else if (github.qwenz.vexel.ui.common.UiStyle.modern) Box(
            Modifier.size(112.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            QIcon(Ico.Layers, tint = MaterialTheme.colorScheme.onPrimaryContainer, size = 52.dp)
        } else MorphingShape(Modifier.size(140.dp), color = MaterialTheme.colorScheme.tertiary)
        Text(tr("no_projects"), style = MaterialTheme.typography.titleLarge)
        Text(
            tr("no_projects_hint"),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ProjectCard(
    p: Project, list: Boolean, onClick: () -> Unit, onRename: () -> Unit, onDuplicate: () -> Unit,
    onDelete: () -> Unit, onSavePng: () -> Unit, onExport: () -> Unit,
    pinned: Boolean, onPin: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // 'живая' форма: при нажатии карточка становится круглее
    val ios = github.qwenz.vexel.ui.common.UiStyle.ios
    val modern = github.qwenz.vexel.ui.common.UiStyle.modern
    // новый дизайн: ровные скругления без 'живой' формы под пальцем
    val corner by animateDpAsState(if (ios) 26.dp else if (modern) 12.dp else if (pressed) 40.dp else 28.dp, Motion.spatial(), label = "card")
    val cardShape = TikTok.shape(p.id, RoundedCornerShape(corner))
    // iOS: карточка чуть проседает под пальцем и пружинит обратно
    val cardPress by androidx.compose.animation.core.animateFloatAsState(
        if (ios && pressed) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 380f), label = "cardPress",
    )
    val pressMod = if (ios) Modifier.graphicsLayer { val k = 1f - 0.035f * cardPress.coerceIn(0f, 1.5f); scaleX = k; scaleY = k } else Modifier
    val card = if (ios) null else LocalIndication.current
    var menu by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    @Composable
    fun Menu() {
        github.qwenz.vexel.ui.common.VexelMenu(menu, { menu = it }, anchor = { toggle -> QIconButton(Ico.More, toggle, label = tr("actions"), size = if (modern) 40.dp else 44.dp) }) {
                item(tr(if (pinned) "unpin" else "pin"), onClick = { menu = false; onPin() }, ico = Ico.Pin)
                item(tr("rename"), onClick = { menu = false; onRename() }, ico = Ico.Edit)
                item(tr("duplicate"), onClick = { menu = false; onDuplicate() }, ico = Ico.Duplicate)
                item(tr("png_to_pictures"), onClick = { menu = false; onSavePng() }, ico = Ico.Export)
                item(tr("save_as_qwel"), onClick = { menu = false; onExport() }, ico = Ico.Export)
                divider()
                item(tr("delete"), onClick = { menu = false; onDelete() }, ico = Ico.Delete, destructive = true)
        }
    }

    @Composable
    fun Titles(mod: Modifier) {
        Column(mod) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (pinned) QIcon(Ico.Pin, tint = scheme.primary, size = 14.dp)
                Text(
                    p.name, style = if (modern) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, color = scheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                // только давность: размер виден по самой миниатюре
                ago(p.updated),
                style = if (modern) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (list) {
        Row(
            Modifier.fillMaxWidth().then(pressMod).clip(cardShape).background(if (ios) scheme.surfaceContainerHigh else scheme.surfaceContainerLow)
                .clickable(interactionSource = source, indication = card, onClick = onClick)
                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(72.dp).clip(adaptiveShape(20.dp)).background(scheme.surfaceContainerHighest)) {
                ProjectThumb(p, inset = 8.dp, persist = true)
            }
            Spacer(Modifier.width(14.dp))
            Titles(Modifier.weight(1f))
            Menu()
        }
    } else {
        Column(
            Modifier.then(pressMod).clip(cardShape).background(if (ios) Color.Transparent else scheme.surfaceContainerLow)
                .clickable(interactionSource = source, indication = card, onClick = onClick),
        ) {
            Box(
                // Material 3: внутреннее скругление = внешнее (16) - отступ 8, оптическая согласованность
                Modifier.fillMaxWidth().aspectRatio(1f).padding(if (ios) 0.dp else 8.dp).clip(RoundedCornerShape(if (ios) 28.dp else if (modern) 8.dp else 20.dp))
                    .background(if (ios) scheme.surfaceContainerHigh else scheme.surfaceContainerHighest)
                    .then(if (ios) Modifier.glassRim(RoundedCornerShape(28.dp)) else Modifier),
            ) {
                ProjectThumb(p, inset = 14.dp, persist = true)
            }
            Row(Modifier.padding(start = if (ios) 4.dp else 14.dp, end = 2.dp, top = if (ios) 6.dp else 0.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Titles(Modifier.weight(1f))
                Menu()
            }
        }
    }
}

private fun ago(t: Long): String {
    val m = (System.currentTimeMillis() - t) / 60000
    return when {
        m < 1 -> tr("just_now")
        m < 60 -> tr("min_ago", m)
        m < 60 * 24 -> tr("hours_ago", m / 60)
        m < 60 * 24 * 30 -> tr("days_ago", m / (60 * 24))
        else -> java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(t))
    }
}

@Composable
private fun NewProjectSheet(onDismiss: () -> Unit, onCreate: (String, Float, Float, Tone, ProjectTemplate?) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(tr("new_project")) }
    var w by remember { mutableFloatStateOf(360f) }
    var h by remember { mutableFloatStateOf(800f) }
    var dark by remember { mutableStateOf(false) }
    var seed by remember { mutableStateOf<Int?>(null) }   // null - базовая схема
    var dynamic by remember { mutableStateOf(false) }
    var template by remember { mutableStateOf<ProjectTemplate?>(null) }
    var ios by remember { mutableStateOf(false) }
    val canDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val tone = when {
        dynamic && canDynamic -> dynamicTone(context, dark)
        seed != null -> Tone.fromSeed(seed!!, dark)
        else -> Tone.baseline(dark)
    }
    SubScreen(tr("new_project"), onDismiss) {
      Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 16.dp).padding(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FormCard(null) {
                OutlinedTextField(
                    name, { name = it }, label = { Text(tr("name")) }, singleLine = true,
                    shape = DsShape.field, modifier = Modifier.fillMaxWidth(),
                )
            }
            FormCard(tr("template_hint")) {
                Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !ios, onClick = { ios = false }, label = { Text("MD3") })
                    FilterChip(selected = ios, onClick = { ios = true }, label = { github.qwenz.vexel.ui.common.LabelWithBeta("iOS", beta = true) })
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        TemplateTile(tr("blank"), template == null, null) {
                            if (name == template?.name) name = tr("new_project")
                            template = null
                        }
                    }
                    items(Templates.all.filter { it.id.startsWith("ios") == ios }, key = { it.id }) { tpl ->
                        val preview by produceState<Project?>(null, tpl.id, tone) {
                            value = withContext(Dispatchers.Default) { runCatching { tpl.toProject(tpl.name, tone) }.getOrNull() }
                        }
                        TemplateTile(tpl.name, template?.id == tpl.id, preview) {
                            if (name == tr("new_project") || name == template?.name) name = tpl.name
                            template = tpl; w = tpl.width; h = tpl.height
                        }
                    }
                }
            }
            if (template == null) FormCard(tr("canvas_size_dp")) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Presets) { (label, pw, ph) ->
                        FilterChip(
                            selected = w == pw && h == ph, onClick = { w = pw; h = ph },
                            label = { Text("$label ${pw.roundToInt()}x${ph.roundToInt()}") },
                        )
                    }
                }
            }
            if (template == null) FormCard(null) {
              Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(tr("width"), w, { w = it.coerceIn(16f, 4096f) }, Modifier.weight(1f))
                NumberField(tr("height"), h, { h = it.coerceIn(16f, 4096f) }, Modifier.weight(1f))
              }
            }
            FormCard(tr("project_tone")) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    item {
                        FilterChip(selected = seed == null && !dynamic, onClick = { seed = null; dynamic = false }, label = { Text(tr("tone_base")) })
                    }
                    if (canDynamic) item {
                        FilterChip(selected = dynamic, onClick = { dynamic = true; seed = null }, label = { Text(tr("tone_wallpaper")) })
                    }
                    items(SeedPresets) { c ->
                        val selected = !dynamic && seed == c
                        // Material 3: цель касания 48dp, сам кружок цвета - 36dp внутри
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).clickable(role = androidx.compose.ui.semantics.Role.Button) { seed = c; dynamic = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                                    .border(if (selected) 3.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            )
                        }
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("dark_scheme"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    github.qwenz.vexel.ui.common.VexelSwitch(dark, { dark = it })
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (t in intArrayOf(0, 2, 5, 7, 12, 16, 17)) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(Color(tone.color(t)))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        )
                    }
                }
            }
        }
        // кнопка внизу всегда на виду: список можно листать под ней
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)))
                .navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp),
        ) {
            // Material 3: кнопка 56dp (средний размер), одна filled-кнопка главного действия
            Button(onClick = { onCreate(name, w, h, tone, template) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(tr("create")) }
        }
      }
    }
}

/** Карточка раздела формы: приглушённый фон со скруглением из токенов стиля и необязательный заголовок. */
@Composable
private fun FormCard(title: String?, content: @Composable () -> Unit) {
    val d = github.qwenz.vexel.ui.theme.Ds.t
    // Material 3: карточка формы - filled карточка на surfaceContainerHighest с углом large (16)
    Column(
        Modifier.fillMaxWidth()
            .clip(if (github.qwenz.vexel.ui.common.UiStyle.modern) MaterialTheme.shapes.large else adaptiveShape(d.groupOuter))
            .background(if (github.qwenz.vexel.ui.common.UiStyle.modern) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (title != null) Text(
            title, style = MaterialTheme.typography.labelLarge,
            color = if (d.accentGroupTitle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

/** Отдельный экран поверх списка проектов: верхняя строка с кнопкой назад и содержимое. Системная кнопка 'назад' тоже закрывает. */
@Composable
internal fun SubScreen(title: String, onBack: () -> Unit, edgeToEdge: Boolean = false, content: @Composable () -> Unit) {
    // iOS: страница настроек идёт на весь экран под стеклянной панелью с большим заголовком
    if (edgeToEdge && github.qwenz.vexel.ui.common.UiStyle.ios) { github.qwenz.vexel.ui.common.IosEdgeSwipeBack(onBack) { github.qwenz.vexel.ui.common.IosLargeTitleScreen(title, onBack) { content() } }; return }
    androidx.activity.compose.BackHandler(onBack = onBack)
    github.qwenz.vexel.ui.common.IosEdgeSwipeBack(onBack) {
    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (github.qwenz.vexel.ui.common.UiStyle.modern) {
                // Material 3: TopAppBar - кнопка назад в слоте навигации, заголовок titleLarge.
                // Отступ под строку состояния уже даёт колонка (statusBarsPadding), поэтому у бара он нулевой.
                androidx.compose.material3.TopAppBar(
                    title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = { QIconButton(Ico.Back, onBack, label = tr("back"), plain = true) },
                    windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            } else Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 4.dp, bottom = 4.dp).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioIconButton(onClick = onBack) { io.github.neoruaa.glasmio.icons.SfIcon(io.github.neoruaa.glasmio.icons.SfSymbol.ChevronBack, tr("back")) }
                else if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.common.GlassIconButton(Ico.Back, onBack, label = tr("back"), size = 46.dp)
                else QIconButton(Ico.Back, onBack, label = tr("back"), tonal = true)
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            val overscroll = github.qwenz.vexel.ui.common.rememberIosOverscroll()
            Box(Modifier.weight(1f).fillMaxWidth().iosScrollHost(overscroll)) {
                Box(Modifier.fillMaxSize().iosScrollShift(overscroll)) { content() }
            }
        }
    }
    }
}

/** Плитка шаблона: превью проекта и название. [preview] = null - пустой холст. */
@Composable
private fun TemplateTile(title: String, selected: Boolean, preview: Project?, beta: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.width(104.dp).clip(TikTok.shape("t" + title, RoundedCornerShape(if (github.qwenz.vexel.ui.common.UiStyle.modern) 12.dp else 20.dp)))
            .border(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant, TikTok.shape("t" + title, RoundedCornerShape(if (github.qwenz.vexel.ui.common.UiStyle.modern) 12.dp else 20.dp)))
            .background(scheme.surfaceContainerLow).clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(120.dp).clip(adaptiveShape(14.dp)).background(scheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            if (preview != null) ProjectThumb(preview, inset = 6.dp, maxSide = 200)
            else QIcon(Ico.Add, tint = scheme.onSurfaceVariant, size = 32.dp)
        }
        Text(title, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (beta) github.qwenz.vexel.ui.common.BetaBadge()
    }
}


// ---------------------------------------------------------------- главная в духе Grafika: быстрые действия, недавние, шаблоны, цвета

@Composable
private fun HomeTab(
    controller: AppController,
    dark: Boolean,
    onNew: () -> Unit,
    onBlank: () -> Unit,
    onOpenFile: () -> Unit,
    onAll: () -> Unit,
    onOpen: (Project) -> Unit,
    onTemplate: (ProjectTemplate) -> Unit,
    onColor: (Tone) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ios = github.qwenz.vexel.ui.common.UiStyle.ios
    val recent = controller.projects.sortedByDescending { it.updated }.take(8)
    val tone = remember(dark) { Tone.baseline(dark) }
    val templates = remember(ios) { Templates.all.filter { it.id.startsWith("ios") == ios } }
    // Material 3: поля страницы 16dp на телефоне, 24dp на medium+ брейкпоинтах
    val margin = github.qwenz.vexel.ui.theme.Ds.pageMargin
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Box(Modifier.padding(horizontal = margin)) { Header(controller.versionName, onSearch = onAll) } }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item { QuickTile(Ico.Add, tr("new_project"), onNew) }
                item { QuickTile(Ico.Rect, tr("quick_blank"), onBlank) }
                item { QuickTile(Ico.Import, tr("quick_open"), onOpenFile) }
                item { QuickTile(Ico.Folder, tr("quick_all"), onAll) }
                // шуточные плитки в новом дизайне скрыты; включаются в Настройки - Смешное
                if (!github.qwenz.vexel.ui.common.UiStyle.modern) {
                    item { QuickTile(Ico.Apps, tr("quick_tiktok"), { controller.updateTiktok(!controller.tiktok) }, caption = tr("tiktok_caption"), active = controller.tiktok) }
                    item { QuickTile(Ico.Shapes, tr("quick_cold"), { controller.updateCold(!controller.cold) }, caption = tr("cold_caption"), active = controller.cold) }
                }
            }
        }
        item { SectionHeader(tr("continue_work"), if (recent.isEmpty()) null else tr("see_all_btn"), onAll) }
        item {
            if (!controller.loaded) {
                Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.Center) { MorphingShape(Modifier.size(64.dp)) }
            } else if (recent.isEmpty()) {
                Text(
                    tr("no_projects_hint"), Modifier.padding(horizontal = margin),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyRow(contentPadding = PaddingValues(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.id }) { p -> RecentCard(p) { onOpen(p) } }
                }
            }
        }
        item { SectionHeader(tr("templates"), tr("see_more_btn"), onNew) }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(templates, key = { it.id }) { tpl ->
                    val preview by produceState<Project?>(null, tpl.id, tone) {
                        value = withContext(Dispatchers.Default) { runCatching { tpl.toProject(tpl.name, tone) }.getOrNull() }
                    }
                    TemplateTile(tpl.name, false, preview) { onTemplate(tpl) }
                }
            }
        }
        item { SectionHeader(tr("start_color"), null, {}) }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(SeedPresets) { c -> ColorCard(c, dark, onColor) }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, action: String?, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        val modern = github.qwenz.vexel.ui.common.UiStyle.modern
        FunText(
            title, Modifier.weight(1f),
            style = if (modern) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            color = if (modern) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (action != null && github.qwenz.vexel.ui.common.UiStyle.glasmioOn) github.qwenz.vexel.ui.common.TextButton(onClick = onAction) { Text(action, maxLines = 1) }
        else if (action != null) Text(
            action, Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Плитка быстрого действия: значок и подпись (и необязательная приписка). Под пальцем проседает и пружинит обратно. */
@Composable
private fun QuickTile(ico: Ico, label: String, onClick: () -> Unit, caption: String? = null, active: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val ios = github.qwenz.vexel.ui.common.UiStyle.ios
    val modern = github.qwenz.vexel.ui.common.UiStyle.modern
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by androidx.compose.animation.core.animateFloatAsState(
        if (pressed && !modern) 0.93f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 500f), label = "quick",
    )
    val bg = when {
        active -> scheme.primaryContainer
        ios -> scheme.surfaceContainerHigh
        modern -> scheme.surfaceContainerLow
        else -> scheme.secondaryContainer
    }
    val fg = when {
        active -> scheme.onPrimaryContainer
        ios -> scheme.onSurface
        modern -> scheme.onSurface
        else -> scheme.onSecondaryContainer
    }
    val shape = TikTok.shape(label, RoundedCornerShape(if (ios) 22.dp else if (modern) 12.dp else 24.dp))
    Column(
        Modifier.width(if (caption != null) 168.dp else 108.dp).height(if (modern) 104.dp else 112.dp)
            .graphicsLayer { scaleX = press; scaleY = press }
            .clip(shape)
            .background(bg)
            .clickable(interactionSource = source, indication = if (ios) null else LocalIndication.current, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        QIcon(ico, tint = if ((ios || modern) && !active) scheme.primary else fg, size = 28.dp)
        Spacer(Modifier.height(6.dp))
        FunText(
            label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = fg,
        )
        if (caption != null) Text(
            caption, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
            maxLines = 3, overflow = TextOverflow.Ellipsis, color = fg.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun RecentCard(p: Project, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ios = github.qwenz.vexel.ui.common.UiStyle.ios
    val modern = github.qwenz.vexel.ui.common.UiStyle.modern
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by androidx.compose.animation.core.animateFloatAsState(
        if (pressed && !modern) 0.95f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 420f), label = "recent",
    )
    Column(
        Modifier.width(132.dp).graphicsLayer { scaleX = press; scaleY = press }
            .clickable(interactionSource = source, indication = if (modern) LocalIndication.current else null, onClick = onClick),
    ) {
        Box(
            Modifier.size(132.dp).clip(TikTok.shape(p.id, RoundedCornerShape(if (ios) 26.dp else if (modern) 12.dp else 24.dp)))
                .background(if (ios || modern) scheme.surfaceContainerHigh else scheme.surfaceContainerHighest),
        ) { ProjectThumb(p, inset = 18.dp, persist = true) }
        FunText(
            p.name, Modifier.padding(top = 6.dp, start = 4.dp), style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Старт с цвета: палитра тона в вертикальных полосах; нажатие создаёт пустой проект с этим тоном. */
@Composable
private fun ColorCard(seed: Int, dark: Boolean, onClick: (Tone) -> Unit) {
    val tone = remember(seed, dark) { Tone.fromSeed(seed, dark) }
    val shape = TikTok.shape(seed, RoundedCornerShape(if (github.qwenz.vexel.ui.common.UiStyle.modern) 12.dp else 16.dp))
    // Material 3: полоса цвета - цель не меньше 48dp по ширине, сам прямоугольник уже
    Column(
        Modifier.width(if (github.qwenz.vexel.ui.common.UiStyle.modern) 64.dp else 56.dp).height(100.dp).clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onClick(tone) },
    ) {
        for (t in intArrayOf(0, 2, 5, 7, 12)) Box(Modifier.fillMaxWidth().weight(1f).background(Color(tone.color(t))))
    }
}
