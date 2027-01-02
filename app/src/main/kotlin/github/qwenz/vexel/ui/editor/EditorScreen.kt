package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.common.GlassSurface
import github.qwenz.vexel.ui.common.GlassStyle
import github.qwenz.vexel.ui.common.WithoutBackdrop
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.OutlinedButton
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.frostedGlass
import github.qwenz.vexel.ui.common.glassBorder
import github.qwenz.vexel.ui.common.glassElevation
import github.qwenz.vexel.ui.common.glassColor
import github.qwenz.vexel.ui.common.LocalBackdrop
import github.qwenz.vexel.ui.common.rememberGlassBackdrop
import github.qwenz.vexel.ui.common.recordBackdrop
import github.qwenz.vexel.ui.common.recordGlasmio
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.withTextSize
import github.qwenz.vexel.render.BoolOp
import github.qwenz.vexel.render.Gallery
import github.qwenz.vexel.render.CubicsShape
import github.qwenz.vexel.render.renderPng
import androidx.compose.material3.Switch
import github.qwenz.vexel.data.ComposeCode
import github.qwenz.vexel.render.SvgImport
import androidx.compose.material3.CircularProgressIndicator
import github.qwenz.vexel.render.renderPreview
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import github.qwenz.vexel.render.toSvg
import github.qwenz.vexel.shapes.ShapeLibrary
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.theme.DsShape
import github.qwenz.vexel.ui.common.rememberGallerySaver
import github.qwenz.vexel.ui.common.UiStyle
import github.qwenz.vexel.ui.theme.Motion
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class Panel(private val key: String) {
    None(""), Layers("layers"), Style("style"), Insert("add"), Align("align");

    /** Заголовок на текущем языке. */
    val title: String get() = if (key.isEmpty()) "" else tr(key)
}

/**
 * Меню «Ещё» редактора: один список для стиля Material 3 и остальных стилей.
 * Пункты сгруппированы подписями разделов, между группами - разделитель.
 */
@Composable
private fun EditorMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    anchor: @Composable (toggle: () -> Unit) -> Unit,
    m3: Boolean,
    classic: Boolean,
    onLayers: () -> Unit,
    onRename: () -> Unit,
    onVersions: () -> Unit,
    onScreens: () -> Unit,
    onMotion: () -> Unit,
    onFit: () -> Unit,
    onGrid: () -> Unit,
    onGuides: () -> Unit,
    showGrid: Boolean,
    smartGuides: Boolean,
    onSelectAll: () -> Unit,
    onGestures: () -> Unit,
    onProject: () -> Unit,
    onCheck: () -> Unit,
    onPaste: (() -> Unit)?,
    onImportSvg: () -> Unit,
    onImportCompose: () -> Unit,
    onComposeCode: () -> Unit,
    onComposeProject: () -> Unit,
    onCodeAssist: () -> Unit,
    onExport: () -> Unit,
    multi: Boolean = false,
    onMulti: (() -> Unit)? = null,
) {
    github.qwenz.vexel.ui.common.VexelMenu(expanded, { if (it) onOpen() else onDismiss() }, anchor) {
        section(github.qwenz.vexel.i18n.trOr("menu_project", "Проект"))
        if (m3) item(tr("layers"), onClick = { onDismiss(); onLayers() }, ico = Ico.Layers)
        if (!classic) item(tr("rename"), onClick = { onDismiss(); onRename() }, ico = Ico.Edit)
        item(github.qwenz.vexel.i18n.trOr("versions_title", "Версии проекта"), onClick = { onDismiss(); onVersions() }, ico = Ico.Undo)
        item(tr("screens"), onClick = { onDismiss(); onScreens() }, ico = Ico.Screens)
        item(tr("project_settings"), onClick = { onDismiss(); onProject() }, ico = Ico.Project)
        item(tr("check_title"), onClick = { onDismiss(); onCheck() }, ico = Ico.Verify)
        if (onPaste != null) item(tr("paste"), onClick = { onDismiss(); onPaste() }, ico = Ico.Paste)
        divider()
        section(github.qwenz.vexel.i18n.trOr("menu_view", "Вид и выделение"))
        item(tr("motion_title"), onClick = { onDismiss(); onMotion() }, ico = Ico.Play)
        item(tr("fit_screen"), onClick = { onDismiss(); onFit() }, ico = Ico.Fit)
        item(tr("grid_8"), onClick = { onGrid() }, ico = Ico.Grid, checked = showGrid)
        item(tr("smart_guides"), onClick = { onGuides() }, ico = Ico.Guides, checked = smartGuides)
        item(tr("select_all"), onClick = { onDismiss(); onSelectAll() }, ico = Ico.Select)
        if (onMulti != null) item(tr("multi_short"), onClick = { onDismiss(); onMulti() }, ico = Ico.Multi, checked = multi)
        item(tr("gestures_settings"), onClick = { onDismiss(); onGestures() }, ico = Ico.Select)
        divider()
        section(github.qwenz.vexel.i18n.trOr("menu_export", "Импорт и экспорт"))
        item(tr("import_svg"), onClick = { onDismiss(); onImportSvg() }, ico = Ico.Import)
        item(tr("import_compose"), onClick = { onDismiss(); onImportCompose() }, ico = Ico.Import)
        item(tr("compose_code"), onClick = { onDismiss(); onComposeCode() }, ico = Ico.Code)
        item(tr("compose_project"), onClick = { onDismiss(); onComposeProject() }, ico = Ico.Code)
        item(tr("codeassist_project"), onClick = { onDismiss(); onCodeAssist() }, ico = Ico.Code)
        item(tr("export_menu"), onClick = { onDismiss(); onExport() }, ico = Ico.Export)
    }
}

@OptIn(FlowPreview::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(state: EditorState, controller: AppController, onBack: () -> Unit) {
    val context = LocalContext.current
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { github.qwenz.vexel.render.LiquidGlass.projectMode = -1 } }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var panel by remember { mutableStateOf(Panel.None) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var projectOpen by remember { mutableStateOf(false) }
    var checkOpen by remember { mutableStateOf(false) }
    var versionsOpen by remember { mutableStateOf(false) }
    var editTextId by remember { mutableStateOf<String?>(null) }
    var dockOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var insertTab by remember { mutableIntStateOf(0) }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    var rootHeight by remember { mutableIntStateOf(0) }
    val pickImage = rememberImageInserter(state)
    val classic = controller.classicEditor
    var exportOpen by remember { mutableStateOf(false) }
    var guide by remember { mutableStateOf(false) }
    var exportSvg by remember { mutableStateOf(false) }
    var exportAll by remember { mutableStateOf(false) }
    var screensOpen by remember { mutableStateOf(false) }
    var composeImportDialog by remember { mutableStateOf(false) }
    var codeDialog by remember { mutableStateOf<String?>(null) }
    var projectDialog by remember { mutableStateOf<String?>(null) }
    var zipPackage by remember { mutableStateOf("") }
    var zipKind by remember { mutableStateOf("") }
    var codeForSelection by remember { mutableStateOf(false) }
    var exportScale by remember { mutableIntStateOf(controller.exportScale) }
    // Guided first-run coachmarks point to real controls and react to the user's tap.
    var guidedStep by remember { mutableIntStateOf(if (!controller.showTutorial && !controller.hints.hasSeen("guided_add")) 0 else -1) }
    var addTarget by remember { mutableStateOf<Rect?>(null) }
    var insertTarget by remember { mutableStateOf<Rect?>(null) }
    val initialNodeCount = remember(state) { state.nodes.size }
    val saveToGallery = rememberGallerySaver()
    val saveBatch = github.qwenz.vexel.ui.common.rememberGalleryBatchSaver()
    LaunchedEffect(state.selection.isEmpty()) { if (state.selection.isEmpty()) dockOpen = false }

    // --- подсказки по ходу работы: каждая один раз, когда человек впервые оказался в нужном месте
    val hints = controller.hints
    val tutorialOn = controller.showTutorial
    var previousTutorialOn by remember { mutableStateOf(tutorialOn) }
    LaunchedEffect(tutorialOn) {
        if (previousTutorialOn && !tutorialOn && !hints.hasSeen("guided_add")) guidedStep = 0
        previousTutorialOn = tutorialOn
    }
    LaunchedEffect(guidedStep, tutorialOn) {
        if (!tutorialOn && guidedStep < 0) {
            delay(700)
            hints.show("editor_start")
        }
    }
    LaunchedEffect(panel, guidedStep) {
        if (guidedStep == 0 && panel == Panel.Insert) guidedStep = 1
        else if (guidedStep == 1 && panel != Panel.Insert) guidedStep = 0
    }
    LaunchedEffect(state.nodes.size, guidedStep) {
        if (guidedStep == 1 && state.nodes.size > initialNodeCount) {
            hints.markSeen("guided_add")
            guidedStep = -1
        }
    }
    LaunchedEffect(state.selection.size, tutorialOn) {
        if (!tutorialOn && guidedStep < 0 && state.selection.isNotEmpty()) {
            delay(500)
            hints.show(if (state.selection.size >= 2) "select_multi" else "select")
        }
    }
    LaunchedEffect(panel, tutorialOn) {
        if (!tutorialOn && guidedStep < 0 && panel != Panel.None) {
            delay(350)
            when (panel) {
                Panel.Insert -> hints.show("panel_insert")
                Panel.Align -> hints.show("panel_align")
                Panel.Layers -> hints.show("panel_layers")
                Panel.Style -> hints.show(if (state.selection.isEmpty()) "style_project" else "style_layer")
                else -> {}
            }
        }
    }
    val anyBlur = state.nodes.any { it.visible && it.blur > 0.5f }
    LaunchedEffect(anyBlur, tutorialOn, guidedStep) { if (anyBlur && !tutorialOn && guidedStep < 0) hints.show("style_blur") }
    LaunchedEffect(state.multi, tutorialOn, guidedStep) { if (!tutorialOn && guidedStep < 0 && state.multi) hints.show("multi_mode") }

    val statusTop = WindowInsets.statusBars.getTop(density)
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this) }

    // --- вписать лист в экран при открытии
    LaunchedEffect(state.viewSize, state.fitted) {
        if (!state.fitted && state.viewSize.width > 0) {
            val d = density.density
            state.fit(topInset = statusTop + 64 * d, bottomInset = navBottom + 96 * d, padding = 24 * d)
        }
    }

    // --- выделенный слой не должен прятаться под нижней панелью: после её открытия вид плавно сдвигается в свободную полосу
    LaunchedEffect(panel, state.selection) {
        if (panel == Panel.None || state.selection.isEmpty()) return@LaunchedEffect
        kotlinx.coroutines.delay(380)
        val top = insertTarget?.top ?: return@LaunchedEffect
        val d = density.density
        val target = state.revealTarget(statusTop + 64 * d, top, 16 * d) ?: return@LaunchedEffect
        val s0 = state.scale; val p0 = state.pan
        androidx.compose.animation.core.animate(0f, 1f, animationSpec = androidx.compose.animation.core.tween(260)) { f, _ ->
            state.scale = s0 + (target.first - s0) * f
            state.pan = p0 + (target.second - p0) * f
        }
    }

    // --- автосохранение (debounce: новый rev отменяет ожидание)
    // rev читается только внутри snapshotFlow: экран не перекомпонуется на каждый кадр перетаскивания
    LaunchedEffect(state) {
        snapshotFlow { state.rev }
            .drop(1)
            .debounce(700)
            .collect { controller.saveEditor() }
    }

    if (versionsOpen) VersionsDialog(state, controller) { versionsOpen = false }
    if (guide) GestureSettingsDialog(controller.gestures, onTutorial = { controller.replayOnboarding() }) { guide = false }

    // --- экспорт
    val pngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) scope.launch {
            val project = state.toProject()
            val ok = withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = renderPng(project, exportScale.toFloat())
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.isSuccess
            }
            Toast.makeText(context, if (ok) tr("png_saved") else tr("save_failed"), Toast.LENGTH_SHORT).show()
        }
    }
    // проект целиком: файлы Kotlin по экранам, VexelApp, картинки в res/drawable, README и зависимости
    val zipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            val project = state.toProject()
            val pkg = zipPackage
            val ok = withContext(Dispatchers.Default) {
                runCatching {
                    val ca = zipKind == "ca"
                    val r = if (ca) github.qwenz.vexel.data.ProjectExport.buildCodeAssist(github.qwenz.vexel.render.withoutLibraryShapes(project), pkg, github.qwenz.vexel.render.Fonts::exportFaces)
                    else github.qwenz.vexel.data.ProjectExport.build(project, pkg, pkg, github.qwenz.vexel.render.Fonts::exportFaces)
                    val root = github.qwenz.vexel.data.ComposeCode.functionName(project.name).let { if (it.startsWith("Screen") && it.length <= 6) "vexel-export" else it.lowercase() + (if (ca) "-codeassist" else "-vexel") } + "/"
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        java.util.zip.ZipOutputStream(out.buffered()).use { zip ->
                            for ((path, text) in r.files) {
                                zip.putNextEntry(java.util.zip.ZipEntry(root + path)); zip.write(text.toByteArray(Charsets.UTF_8)); zip.closeEntry()
                            }
                            for ((asset, path) in r.images) {
                                val f = github.qwenz.vexel.render.Assets.file(asset)
                                if (!f.exists()) continue
                                zip.putNextEntry(java.util.zip.ZipEntry(root + path)); zip.write(f.readBytes()); zip.closeEntry()
                            }
                            for ((path, fw) in r.fonts) {
                                val d = github.qwenz.vexel.render.Fonts.embedData(fw.first, fw.second) ?: continue
                                zip.putNextEntry(java.util.zip.ZipEntry(root + path)); zip.write(d.first); zip.closeEntry()
                            }
                        }
                    }
                }.isSuccess
            }
            Toast.makeText(context, if (ok) tr("compose_project_saved") else tr("save_failed"), Toast.LENGTH_SHORT).show()
        }
    }
    val svgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { uri ->
        if (uri != null) scope.launch {
            val project = state.toProject()
            val ok = withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = toSvg(project).toByteArray()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.isSuccess
            }
            Toast.makeText(context, if (ok) tr("svg_saved") else tr("save_failed"), Toast.LENGTH_SHORT).show()
        }
    }

    val svgImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val w = state.width; val h = state.height
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.let { SvgImport.parse(it, w, h) }
                }.getOrNull()
            }
            when {
                res == null -> Toast.makeText(context, tr("svg_import_failed"), Toast.LENGTH_LONG).show()
                res.nodes.isEmpty() -> Toast.makeText(context, tr("svg_import_empty"), Toast.LENGTH_LONG).show()
                else -> {
                    state.addNodes(res.nodes)
                    panel = Panel.None
                    val msg = tr("svg_imported", res.nodes.size) +
                        (if (res.skipped > 0) " " + tr("svg_skipped", res.skipped) else "") +
                        (if (res.approximated) " " + tr("svg_approx") else "")
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // пипетка: пока она включена, прячем панели и один раз рисуем снимок листа, по которому берём цвета
    val eyedropOn = state.eyedrop != null
    LaunchedEffect(eyedropOn) {
        if (eyedropOn) {
            panel = Panel.None; dockOpen = false
            val project = state.toProject()
            state.eyedropImage = withContext(Dispatchers.Default) { runCatching { renderPreview(project, 1200) }.getOrNull() }
        } else state.eyedropImage = null
    }

    fun exportToGallery() {
        val project = state.toProject()
        val targets = if (exportAll && state.pages.size > 1) project.pageProjects()
        else listOf(project.copy(pages = emptyList(), activePage = 0))
        val sc = exportScale.toFloat()
        val svg = exportSvg
        if (targets.size <= 1) {
            for (pr in targets) {
                if (svg) saveToGallery(Gallery.safeName(pr.name, "svg"), "image/svg+xml") { toSvg(pr).toByteArray() }
                else saveToGallery(Gallery.safeName(pr.name, "png"), "image/png") { renderPng(pr, sc) }
            }
        } else saveBatch(targets.map { pr ->
            // вес: пиксели результата, у слоёв с размытием, стеклом и тенями втрое больше (они рисуются в отдельных проходах)
            val fx = pr.nodes.any { it.blur > 0.5f || it.softBlur > 0.5f || it.shadowBlur > 0.5f || it.liquid > 0.01f }
            val px = if (svg) 1L else (pr.width * sc).toLong().coerceIn(1, 8192) * (pr.height * sc).toLong().coerceIn(1, 8192)
            github.qwenz.vexel.ui.common.ExportJob(
                Gallery.safeName(pr.name, if (svg) "svg" else "png"), if (svg) "image/svg+xml" else "image/png",
                if (fx) px * 4 else px,
            ) { if (svg) toSvg(pr).toByteArray() else renderPng(pr, sc) }
        })
    }

    fun showCode() {
        val sel = state.selectedNodes()
        val project = state.toProject()
        val title = state.pages.getOrNull(state.activePage)?.name?.takeIf { state.pages.size > 1 } ?: state.name
        codeForSelection = sel.isNotEmpty()
        codeDialog = if (sel.isNotEmpty()) ComposeCode.generate(project, sel, title, state.selectionBox())
        else ComposeCode.generate(project, project.nodes, title)
    }

    fun openProject() {
        panel = Panel.None; dockOpen = false; moreOpen = false; state.clearSelection()
        if (state.play) state.stopPlay()
        projectOpen = true
    }

    fun startPreview() {
        panel = Panel.None; dockOpen = false; moreOpen = false
        if (!github.qwenz.vexel.data.PlayMode.hasWidgets(state.nodes) && state.nodes.none { it.action.isNotEmpty() }) {
            Toast.makeText(context, tr("play_none"), Toast.LENGTH_LONG).show()
        }
        state.startPlay()
    }
    LaunchedEffect(state.penOn, state.play, state.motionOn) { if (state.penOn || state.play || state.motionOn) moreOpen = false }

    BackHandler {
        when {
            moreOpen -> moreOpen = false
            state.penOn -> state.cancelPen()
            state.play -> state.stopPlay()
            // в анимации «назад» идёт по шагам: запись, слот, выход из режима
            state.motionOn && state.motionRec != 0 -> { if (state.liveOn) state.liveEnd(); state.motionRec = 0 }
            state.motionOn && state.motionSlotId != null -> state.openSlot(null)
            state.motionOn -> state.closeMotion()
            state.eyedrop != null -> state.eyedrop = null
            dockOpen -> dockOpen = false
            panel != Panel.None -> panel = Panel.None
            state.selection.isNotEmpty() -> state.clearSelection()
            else -> onBack()
        }
    }

    LaunchedEffect(state.penOn) { if (state.penOn) { panel = Panel.None; dockOpen = false } }
    // содержимое холста пишется в графический слой - панели-'стекло' размывают именно его
    val backdropSource = rememberGlassBackdrop(MaterialTheme.colorScheme.surfaceContainer)
    val glasmio = github.qwenz.vexel.ui.common.UiStyle.glasmioOn
    val glass = !glasmio && controller.glassUi && github.qwenz.vexel.ui.common.UiStyle.ios && android.os.Build.VERSION.SDK_INT >= 31
    val glasmioCanvas = github.qwenz.vexel.ui.common.rememberGlasmioCanvas(MaterialTheme.colorScheme.surfaceContainer)
    CompositionLocalProvider(
        LocalBackdrop provides (if (glass) backdropSource else null),
    ) {
    github.qwenz.vexel.ui.common.GlasmioOver(glasmioCanvas, glasmio) {
    // Material 3: фон экрана редактора - surface (как у TopAppBar), Vexel/iOS - прежний surfaceContainer
    Box(
        Modifier.fillMaxSize()
            .background(if (github.qwenz.vexel.ui.common.UiStyle.modern) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer)
            .onSizeChanged { rootHeight = it.height },
    ) {
        github.qwenz.vexel.ui.common.FunBackdrop(Modifier.fillMaxSize())
        EditorCanvas(
            state = state,
            onEditText = { editTextId = it },
            onOpenStyle = { panel = Panel.Style },
            onLongPressEmpty = {
                dockOpen = false
                if (classic) { insertTab = 0; panel = Panel.Insert } else moreOpen = true
            },
            gestures = controller.gestures,
            modifier = Modifier
                .recordBackdrop(backdropSource, glass)
                .recordGlasmio(glasmioCanvas, glasmio),
        )

        if (github.qwenz.vexel.ui.common.UiStyle.ios && !state.play) {
            val edge = MaterialTheme.colorScheme.surfaceContainer
            github.qwenz.vexel.ui.common.ScrollEdgeFade(edge, 150.dp, top = true, modifier = Modifier.align(Alignment.TopCenter))
            github.qwenz.vexel.ui.common.ScrollEdgeFade(edge, 190.dp, top = false, modifier = Modifier.align(Alignment.BottomCenter))
        }
        // ------------------------------------------------ верхняя панель
        val win = github.qwenz.vexel.ui.common.WinMode.on && !state.play
        val winTop = if (win) WinTitleHeight + 1.dp else 0.dp
        val topShape = if (win) RoundedCornerShape(4.dp) else CircleShape
        if (win) EditorWinBar(
            title = state.name,
            info = tr("win_objects", state.nodes.size),
            onClose = onBack,
            onMaximize = { state.flashMessage(tr("win_max_hint")) },
        )
        Row(
            Modifier.fillMaxWidth()
                .statusBarsPadding()
                .padding(top = winTop).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            github.qwenz.vexel.ui.common.GlassActions(topShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp) {
                QIconButton(Ico.Back, onBack, label = tr("back"), plain = true)
            }
            if (classic) {
                GlassSurface(
                    topShape, Modifier.weight(1f, fill = false), classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp,
                    onClick = { renaming = true },
                ) {
                    Text(
                        state.pages.getOrNull(state.activePage)?.name?.takeIf { state.pages.size > 1 } ?: state.name,
                        Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                        style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(Modifier.weight(0.01f))
            } else {
                github.qwenz.vexel.ui.common.GlassActions(topShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp) {
                    QIconButton(Ico.Undo, { state.undo() }, label = tr("undo"), plain = true, enabled = state.undoCount > 0 && !state.play)
                    QIconButton(Ico.Redo, { state.redo() }, label = tr("redo"), plain = true, enabled = state.redoCount > 0 && !state.play)
                }
                Box(Modifier.weight(1f))
            }
            github.qwenz.vexel.ui.common.GlassActions(topShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp) {
                    if (classic) {
                        QIconButton(
                            if (state.play) Ico.Stop else Ico.Play,
                            { if (state.play) state.stopPlay() else startPreview() },
                            label = tr(if (state.play) "play_stop" else "play"), selected = state.play, plain = true,
                        )
                        QIconButton(Ico.Undo, { state.undo() }, label = tr("undo"), plain = true, enabled = state.undoCount > 0 && !state.play)
                        QIconButton(Ico.Redo, { state.redo() }, label = tr("redo"), plain = true, enabled = state.redoCount > 0 && !state.play)
                    } else {
                        if (state.play) QIconButton(Ico.Stop, { state.stopPlay() }, label = tr("play_stop"), selected = true, plain = true)
                        QIconButton(
                            Ico.Layers, { moreOpen = false; dockOpen = false; panel = if (panel == Panel.Layers) Panel.None else Panel.Layers },
                            label = tr("layers"), selected = panel == Panel.Layers, plain = true,
                        )
                        QIconButton(Ico.Export, { moreOpen = false; exportOpen = true }, label = tr("export"), plain = true)
                    }
                        EditorMenu(
                            menu, { menu = false }, onOpen = { menu = true },
                            anchor = { toggle -> QIconButton(Ico.More, toggle, label = tr("menu"), plain = true) },
                            m3 = false, classic = classic,
                            onLayers = { moreOpen = false; dockOpen = false; panel = if (panel == Panel.Layers) Panel.None else Panel.Layers },
                            onRename = { renaming = true }, onVersions = { versionsOpen = true }, onScreens = { screensOpen = true },
                            onMotion = { panel = Panel.None; dockOpen = false; state.openMotion() },
                            onFit = { state.fitted = false }, onGrid = { state.showGrid = !state.showGrid }, onGuides = { state.smartGuides = !state.smartGuides },
                            showGrid = state.showGrid, smartGuides = state.smartGuides,
                            onSelectAll = { state.selectAll() }, onGestures = { guide = true },
                            onProject = { openProject() }, onCheck = { checkOpen = true },
                            onPaste = if (github.qwenz.vexel.data.Library.layers != null && !state.play) { { state.pasteLayers() } } else null,
                            onImportSvg = { svgImportLauncher.launch(arrayOf("*/*")) }, onImportCompose = { composeImportDialog = true },
                            onComposeCode = { showCode() },
                            onComposeProject = { projectDialog = "module" }, onCodeAssist = { projectDialog = "ca" },
                            onExport = { exportOpen = true },
                        )
            }
        }

        if (state.eyedrop != null) {
            Surface(
                shape = when {
                    github.qwenz.vexel.ui.common.UiStyle.ios -> RoundedCornerShape(50.dp)
                    // Material 3: баннер подсказки - как снекбар, extra-small (4dp)
                    github.qwenz.vexel.ui.common.UiStyle.modern -> MaterialTheme.shapes.extraSmall
                    else -> RoundedCornerShape(20.dp)
                }, color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = if (github.qwenz.vexel.ui.common.UiStyle.modern) 0.dp else 4.dp,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 72.dp + winTop, start = 16.dp, end = 16.dp),
            ) {
                Row(Modifier.padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("eyedrop_hint"), color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f, fill = false))
                    TextButton({ state.eyedrop = null }) { Text(tr("cancel"), color = MaterialTheme.colorScheme.inversePrimary) }
                }
            }
        }

        // ------------------------------------------------ подсказки поверх холста
        LaunchedEffect(state.flashId) { if (state.flash != null) { delay(1100); state.flash = null } }
        AnimatedVisibility(
            visible = state.flash != null,
            enter = fadeIn(Motion.effects()), exit = fadeOut(Motion.effects()),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 72.dp + winTop),
        ) {
            // Material 3: короткое сообщение - снекбар с формой extra-small (4dp), без большой тени
            Surface(
                shape = if (github.qwenz.vexel.ui.common.UiStyle.modern) MaterialTheme.shapes.extraSmall else CircleShape,
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = if (github.qwenz.vexel.ui.common.UiStyle.modern) 0.dp else 4.dp,
            ) {
                Text(
                    state.flash.orEmpty(), Modifier.padding(horizontal = 16.dp, vertical = if (github.qwenz.vexel.ui.common.UiStyle.modern) 12.dp else 14.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        }
        // подсказка пустого листа: только когда ничего не открыто (иначе она просвечивает сквозь панели и диалоги)
        if (state.nodes.isEmpty() && panel == Panel.None && !state.motionOn && !state.play && !screensOpen) {
            Text(
                tr("empty_canvas_hint"), Modifier.align(Alignment.Center).padding(horizontal = 56.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        // плавающая мини-панель у выделенного слоя (режим Figma)
        if (github.qwenz.vexel.ui.common.UiStyle.figma && state.selection.isNotEmpty() && !state.play && !state.motionOn && !state.penOn && editTextId == null) {
            FloatingSelectionBar(
                state = state,
                topLimit = statusTop + 56 * density.density,
                bottomLimit = insertTarget?.takeIf { panel != Panel.None }?.top ?: (state.viewSize.height - navBottom - 120 * density.density),
                onProps = { dockOpen = false; panel = Panel.Style },
                onEditText = { editTextId = it },
            )
        }

        // касание мимо меню 'Еще' закрывает его (слой лежит под доком, поэтому док остаётся нажимаемым)
        if (moreOpen) Box(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { moreOpen = false } },
        )

        // ------------------------------------------------ нижний блок
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .navigationBarsPadding().imePadding()
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HintCard(hints)

            // масштаб; при открытой панели прячем, иначе кнопку выталкивает на заголовок. Экраны лежат фреймами на холсте.
            if (panel == Panel.None) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassSurface(
                    CircleShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp,
                    onClick = { state.fitted = false },
                ) {
                    Text(
                        "${(state.scale / density.density * 100).roundToInt()}%",
                        Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge,
                    )
                }
                // как в Figma: масштаб по шагам, центр - середина экрана
                val zoomAt = { k: Float -> state.zoomAt(k, Offset(state.viewSize.width / 2f, state.viewSize.height / 2f)) }
                github.qwenz.vexel.ui.common.GlassActions(CircleShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp) {
                    QIconButton(Ico.Minus, { zoomAt(1f / 1.25f) }, label = trOr("zoom_out", "Уменьшить"), size = 36.dp)
                }
                github.qwenz.vexel.ui.common.GlassActions(CircleShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp) {
                    QIconButton(Ico.Add, { zoomAt(1.25f) }, label = trOr("zoom_in", "Увеличить"), size = 36.dp)
                }
                if (!state.play) {
                    github.qwenz.vexel.ui.common.GlassActions(CircleShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp) {
                        QIconButton(Ico.Screens, { screensOpen = true }, label = tr("screens"), size = 36.dp)
                    }
                    github.qwenz.vexel.ui.common.GlassActions(CircleShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp) {
                        QIconButton(Ico.Project, { openProject() }, label = tr("project_settings"), size = 36.dp)
                    }
                    // вставка под рукой, пока в буфере есть слои
                    if (github.qwenz.vexel.data.Library.layers != null && state.selection.isEmpty()) {
                        github.qwenz.vexel.ui.common.GlassActions(CircleShape, classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 2.dp) {
                            QIconButton(Ico.Paste, { state.pasteLayers() }, label = tr("paste"), size = 36.dp)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = state.selection.isNotEmpty() && !state.play && !state.motionOn && !github.qwenz.vexel.ui.common.UiStyle.figma,
                enter = fadeIn(Motion.effects()) + scaleIn(Motion.spatial(), initialScale = 0.85f) + slideInVertically(Motion.spatial<IntOffset>()) { it / 2 },
                exit = fadeOut(Motion.effects()) + scaleOut(Motion.effects(), targetScale = 0.9f),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                SelectionDock(
                    // две большие панели друг над другом не показываем: открыл одну - другая сворачивается
                    state = state, expanded = dockOpen && panel == Panel.None, onExpanded = { dockOpen = it; if (it) panel = Panel.None },
                    onEditText = { editTextId = it }, onOpenPanel = { panel = it; dockOpen = false },
                )
            }

            AnimatedVisibility(
                visible = panel != Panel.None,
                enter = fadeIn(Motion.effects()) + slideInVertically(Motion.spatial<IntOffset>()) { it },
                exit = fadeOut(Motion.effects()) + slideOutVertically(Motion.effects<IntOffset>()) { it },
            ) {
                GlassSurface(
                    // Material 3: панель - bottom sheet с большим скруглением (28dp) и тональным уровнем 2 (3dp);
                    // iOS оставляет свой squircle, Vexel - прежнее скругление с тенью
                    if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.common.SquircleShape(30.dp)
                    // Material 3 bottom sheet: скруглены только верхние углы (extra-large 28dp), контейнер surfaceContainerLow, уровень 1 (1dp)
                    else if (github.qwenz.vexel.ui.common.UiStyle.modern) RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    else RoundedCornerShape(28.dp),
                    Modifier.fillMaxWidth().onGloballyPositioned { insertTarget = it.boundsInRoot() },
                    GlassStyle.Panel, classicColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    classicElevation = if (github.qwenz.vexel.ui.common.UiStyle.modern) 1.dp else 6.dp,
                ) {
                    val panelBody: @Composable () -> Unit = {
                        when (panel) {
                            Panel.Layers -> LayersPanel(state)
                            Panel.Style -> StylePanel(state, { openProject() }) { editTextId = it }
                            Panel.Insert -> InsertPanel(state, if (classic) 0 else insertTab)
                            Panel.Align -> AlignPanel(state)
                            Panel.None -> {}
                        }
                    }
                    if (!controller.oldPanels) EditorSheet(panel.title, onClose = { panel = Panel.None }, swipeClose = controller.gestures.isOn(Gesture.PANEL_SWIPE)) { panelBody() }
                    else Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
                        // прежняя панель: шапку можно потянуть вниз, чтобы закрыть
                        Row(
                            Modifier.fillMaxWidth().pointerInput(Unit) {
                                var acc = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { acc = 0f },
                                    onDragEnd = { if (acc > 48.dp.toPx() && controller.gestures.isOn(Gesture.PANEL_SWIPE)) panel = Panel.None },
                                    onDragCancel = { acc = 0f },
                                    onVerticalDrag = { _, dy -> acc += dy },
                                )
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(panel.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                            QIconButton(Ico.Close, { panel = Panel.None }, label = tr("close"))
                        }
                        Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()).padding(end = 8.dp)) { panelBody() }
                    }
                }
            }

            if (state.play) {
                Column(Modifier.align(Alignment.CenterHorizontally), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
                            io.github.neoruaa.glasmio.ui.GlasmioButton(onClick = { if (state.playFreeze) state.playUnfreeze() else state.playFreeze = true }) {
                                Text(tr(if (state.playFreeze) "play_unfreeze" else "play_freeze"))
                            }
                            io.github.neoruaa.glasmio.ui.GlasmioButton(onClick = { if (state.recording) state.stopRec() else state.startRec() }, destructive = state.recording) {
                                Text(if (state.recording) tr("rec_stop", "%.1f".format(state.recSeconds)) else tr("rec_start"))
                            }
                        } else {
                        // заморозка: после отпускания пальца состояние (нажатие, линза, промежуточное положение) остаётся как есть
                        Surface(
                            shape = CircleShape,
                            color = if (state.playFreeze) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.clip(CircleShape).clickable { if (state.playFreeze) state.playUnfreeze() else state.playFreeze = true },
                        ) {
                            Text(
                                tr(if (state.playFreeze) "play_unfreeze" else "play_freeze"), Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (state.playFreeze) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        // запись превью приложения: всё, что происходит в игре, сохраняется кадрами и потом кодируется в видео
                        Surface(
                            shape = CircleShape,
                            color = if (state.recording) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.clip(CircleShape).clickable { if (state.recording) state.stopRec() else state.startRec() },
                        ) {
                            Text(
                                if (state.recording) tr("rec_stop", "%.1f".format(state.recSeconds)) else tr("rec_start"),
                                Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (state.recording) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        }
                    }
                    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioButton(
                        onClick = { state.stopPlay() }, emphasis = io.github.neoruaa.glasmio.glass.GlassEmphasis.Prominent,
                    ) { Text(tr("play_banner")) }
                    else Surface(
                        shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.clip(CircleShape).clickable { state.stopPlay() },
                    ) {
                        Text(
                            tr("play_banner"), Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            } else if (state.penOn) PenBar(state) else if (state.motionOn) MotionBar(state, onVideo = { state.motionToRecording() }) else if (classic) Toolbar(
                state, panel,
                onAddBounds = { addTarget = it },
            ) { p -> dockOpen = false; panel = if (panel == p) Panel.None else p } else EditorDock(
                shapeOpen = panel == Panel.Insert,
                moreActive = moreOpen || state.multi,
                onText = {
                    moreOpen = false; dockOpen = false; panel = Panel.None
                    val id = dockInsertText(state)
                    if (id.isNotEmpty()) editTextId = id
                },
                onShape = {
                    moreOpen = false; dockOpen = false
                    if (panel == Panel.Insert && insertTab == 1) panel = Panel.None else { insertTab = 1; panel = Panel.Insert }
                },
                onImage = { moreOpen = false; dockOpen = false; pickImage() },
                onDraw = { moreOpen = false; dockOpen = false; state.startPen() },
                onMore = { dockOpen = false; moreOpen = !moreOpen },
                onBounds = { dockBounds = it },
                onShapeBounds = { addTarget = it },
            )
        }

        // ------------------------------------------------ меню 'Еще': пилюли над доком
        val moreItems = listOfNotNull(
            if (github.qwenz.vexel.data.Library.layers != null) MoreAction(Ico.Paste, tr("paste")) { moreOpen = false; state.pasteLayers() } else null,
            MoreAction(Ico.Components, tr("tab_components")) { moreOpen = false; dockOpen = false; insertTab = 2; panel = Panel.Insert },
            MoreAction(Ico.Grid, tr("tab_icons")) { moreOpen = false; dockOpen = false; insertTab = 3; panel = Panel.Insert },
            MoreAction(Ico.Rect, tr("rectangle")) { moreOpen = false; dockInsertRect(state) },
            MoreAction(Ico.Project, tr("project_short")) { openProject() },
            MoreAction(Ico.Screens, tr("screens")) { moreOpen = false; screensOpen = true },
            MoreAction(Ico.Multi, tr("multi_short"), active = state.multi) { moreOpen = false; state.multi = !state.multi },
            MoreAction(Ico.Key, tr("motion_title")) { moreOpen = false; dockOpen = false; panel = Panel.None; state.openMotion() },
            MoreAction(Ico.Style, trOr("float_bar", "Плавающая панель"), active = !github.qwenz.vexel.ui.common.UiStyle.barHidden) { moreOpen = false; controller.updateFloatBarHidden(!github.qwenz.vexel.ui.common.UiStyle.barHidden) },
            MoreAction(Ico.Play, tr("play")) { startPreview() },
        )
        val dockGap = dockBounds?.let { with(density) { (rootHeight - it.top).toDp() } } ?: 96.dp
        MoreStack(
            visible = moreOpen, items = moreItems,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = dockGap + 10.dp),
        )

        // отдельные экраны: каждый следующий лежит поверх предыдущего
        ProjectScreen(projectOpen, state, controller, onClose = { projectOpen = false }, onScreens = { screensOpen = true }, onCheck = { checkOpen = true })
        ScreensScreen(screensOpen, state, onClose = { screensOpen = false }) { screensOpen = false; projectOpen = false }
        ExportScreen(
            exportOpen, state,
            ExportChoice(exportSvg, exportAll, exportScale, { exportSvg = it }, { exportAll = it }, { exportScale = it }),
            onClose = { exportOpen = false },
            onGallery = { exportToGallery() },
            onFolder = { if (exportSvg) svgLauncher.launch("${state.name}.svg") else pngLauncher.launch("${state.name}.png") },
            onCode = { showCode() },
            onAndroidProject = { projectDialog = "module" },
            onCodeAssist = { projectDialog = "ca" },
        )

        // Spotlight over the exact control. It does not consume taps, so the target stays clickable.
        val target = when (guidedStep) {
            0 -> addTarget
            1 -> insertTarget
            else -> null
        }
        if (guidedStep in 0..1 && !projectOpen && !screensOpen && !exportOpen) {
            GuidedCoachmark(
                target = target,
                title = tr(if (guidedStep == 0) "guide_add_title" else "guide_insert_title"),
                body = tr(if (guidedStep == 0) "guide_add_body" else "guide_insert_body"),
                skip = tr("guide_skip"),
                onSkip = { hints.markSeen("guided_add"); guidedStep = -1 },
            )
        }
    }
    }
    }

    // ------------------------------------------------ диалоги
    if (renaming) {
        var text by remember { mutableStateOf(state.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(tr("project_name")) },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, shape = DsShape.field) },
            confirmButton = { TextButton({ state.rename(text); renaming = false }) { Text(tr("done")) } },
            dismissButton = { TextButton({ renaming = false }) { Text(tr("cancel")) } },
        )
    }
    if (checkOpen) DesignCheckDialog(state, { checkOpen = false }) { checkOpen = false; projectOpen = false; panel = Panel.None; state.fitted = false }
    state.playUrl?.let { raw ->
        LaunchedEffect(raw) {
            val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            state.playUrl = null
        }
    }
    if (composeImportDialog) ComposeImportDialog(state) { composeImportDialog = false }
    state.effect?.let { kind ->
        val sel = state.selectedNodes()
        when {
            kind == "echo" && sel.size == 1 -> EchoDialog(state, sel[0]) { state.effect = null }
            kind == "blend" && sel.size == 2 -> BlendDialog(state, sel[0], sel[1]) { state.effect = null }
            else -> LaunchedEffect(kind) { state.effect = null }
        }
    }
    projectDialog?.let { kind ->
        ProjectExportDialog(kind == "ca", { projectDialog = null }) { pkg -> zipPackage = pkg; zipKind = kind; zipLauncher.launch(if (kind == "ca") "vexel-codeassist.zip" else "vexel-project.zip") }
    }
    codeDialog?.let { code -> ComposeCodeDialog(code, codeForSelection) { codeDialog = null } }
    if (state.recDialog) VideoScreen(state) { state.recDialog = false; state.recFrames.clear(); github.qwenz.vexel.render.Assets.clearMemory() }
    editTextId?.let { id ->
        val node = state.nodes.firstOrNull { it.id == id && it.kind == NodeKind.TEXT }
        if (node == null) editTextId = null else {
            var field by remember(id) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(node.text)) }
            var spans by remember(id) { mutableStateOf(node.spans) }
            val text = field.text
            AlertDialog(
                onDismissRequest = { editTextId = null },
                title = { Text(tr("text")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // цвета частей видны прямо в поле; без выделения красится весь текст
                        val spanView = remember(spans) { spanTransformation(spans) }
                        OutlinedTextField(field, { nv ->
                            if (nv.text != field.text) spans = github.qwenz.vexel.data.TextSpans.edit(spans, field.text, nv.text)
                            field = nv
                        }, minLines = 2, shape = DsShape.field, visualTransformation = spanView)
                        val sel = field.selection
                        val from = if (sel.collapsed) 0 else sel.min
                        val to = if (sel.collapsed) text.length else sel.max
                        Text(
                            if (sel.collapsed) tr("text_color_all") else tr("text_color_part", text.substring(from, to).take(16)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        var wheel by remember { mutableStateOf(false) }
                        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Material 3: цель касания не меньше 48dp, сам кружок цвета - 32dp внутри
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { wheel = true }
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            )
                            for (c in listOf(0xFFFF3B30L, 0xFFFF9500L, 0xFFFFCC00L, 0xFF34C759L, 0xFF00C7BEL, 0xFF007AFFL, 0xFF5856D6L, 0xFFAF52DEL, 0xFFFF2D55L, 0xFF8E8E93L, 0xFF000000L, 0xFFFFFFFFL)) {
                                Box(
                                    Modifier.size(48.dp).clip(CircleShape)
                                        .clickable(role = androidx.compose.ui.semantics.Role.Button) { spans = github.qwenz.vexel.data.TextSpans.paint(spans, from, to, c.toInt(), text.length) }
                                        .padding(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(c.toInt()))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                )
                            }
                            TextButton(onClick = { spans = github.qwenz.vexel.data.TextSpans.paint(spans, from, to, 0, text.length) }) {
                                Text(tr("text_parts_reset"))
                            }
                        }
                        if (wheel) github.qwenz.vexel.ui.common.ColorPickerDialog(
                            0xFF007AFF.toInt(), onDismiss = { wheel = false },
                            onConfirm = { c -> spans = github.qwenz.vexel.data.TextSpans.paint(spans, from, to, c, text.length); wheel = false },
                        )
                    }
                },
                confirmButton = {
                    TextButton({
                        val t = text.ifEmpty { " " }
                        state.updateNode(id) { it.copy(text = t, spans = if (text.isEmpty()) "" else spans, name = if (it.name == it.text) t.take(24) else it.name).withTextSize() }
                        editTextId = null
                    }) { Text(tr("done")) }
                },
                dismissButton = { TextButton({ editTextId = null }) { Text(tr("cancel")) } },
            )
        }
    }
}

@Composable
private fun Toolbar(state: EditorState, panel: Panel, onAddBounds: (Rect) -> Unit, onPanel: (Panel) -> Unit) {
    GlassSurface(
        CircleShape, Modifier.fillMaxWidth(), GlassStyle.Bar,
        classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 6.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ToolButton(Ico.Layers, tr("layers"), panel == Panel.Layers) { onPanel(Panel.Layers) }
            ToolButton(Ico.Style, tr("style"), panel == Panel.Style) { onPanel(Panel.Style) }
            AddButton(open = panel == Panel.Insert, onBounds = onAddBounds) { onPanel(Panel.Insert) }
            ToolButton(Ico.Align, tr("align_short"), panel == Panel.Align) { onPanel(Panel.Align) }
            ToolButton(Ico.Multi, tr("multi_short"), state.multi) { state.multi = !state.multi }
        }
    }
}

/** Кнопка нижней панели с подписью - по иконке одной не всегда понятно, что она делает. */
@Composable
private fun ToolButton(ico: Ico, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        QIconButton(ico, onClick, label = label, selected = selected, plain = true)
        Text(
            label, style = MaterialTheme.typography.labelSmall, maxLines = 1,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Главная кнопка: 'печенька' превращается в 'мягкую вспышку', плюс поворачивается в крестик. */
@Composable
private fun AddButton(open: Boolean, onBounds: (Rect) -> Unit, onClick: () -> Unit) {
    val p by animateFloatAsState(if (open) 1f else 0f, Motion.spatial(), label = "add")
    val morph = remember { ShapeLibrary.morph("cookie-9", "soft-burst") }
    val shape: Shape = if (github.qwenz.vexel.ui.common.UiStyle.ios) CircleShape else morph?.let { CubicsShape(it.asCubics(p)) } ?: CircleShape
    if (github.qwenz.vexel.ui.common.UiStyle.ios) {
        // iOS 26: главное действие - цветное жидкое стекло, плюс поворачивается в крестик
        GlassSurface(
            CircleShape, Modifier.size(60.dp).onGloballyPositioned { onBounds(it.boundsInRoot()) }, GlassStyle.Control,
            tint = MaterialTheme.colorScheme.primary, onClick = onClick,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                QIcon(Ico.Add, Modifier.graphicsLayer { rotationZ = 45f * p }, tint = Color.White, size = 28.dp)
            }
        }
        return
    }
    Box(
        Modifier.size(60.dp).onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .then(if (github.qwenz.vexel.ui.common.UiStyle.ios) Modifier.frostedGlass(CircleShape, radius = 2.dp) else Modifier)
            .clip(shape)
            .background(if (github.qwenz.vexel.ui.common.UiStyle.ios) glassColor(MaterialTheme.colorScheme.surfaceContainerHighest, 0.5f) else MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        QIcon(
            Ico.Add, Modifier.graphicsLayer { rotationZ = 45f * p },
            tint = if (github.qwenz.vexel.ui.common.UiStyle.ios) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary, size = 28.dp,
        )
    }
}


@Composable
private fun GuidedCoachmark(
    target: Rect?,
    title: String,
    body: String,
    skip: String,
    onSkip: () -> Unit,
) {
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        if (target != null) {
            val left = with(density) { target.left.toDp() }
            val top = with(density) { target.top.toDp() }
            val width = with(density) { target.width.toDp() }
            val height = with(density) { target.height.toDp() }
            Box(
                Modifier.offset(x = left - 7.dp, y = top - 7.dp)
                    .size(width = width + 14.dp, height = height + 14.dp)
                    .border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f), RoundedCornerShape(24.dp)),
            )
        }
        Surface(
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                .padding(horizontal = 20.dp).padding(top = 84.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.secondaryContainer,
            tonalElevation = 3.dp,
            shadowElevation = 5.dp,
        ) {
            Column(Modifier.padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QIcon(Ico.Select, tint = MaterialTheme.colorScheme.onSecondaryContainer, size = 20.dp)
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Text(body, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onSkip) { Text(skip) }
                }
            }
        }
    }
}


/** Показывает цвета частей текста прямо в поле ввода. */
private fun spanTransformation(spans: String) = androidx.compose.ui.text.input.VisualTransformation { t ->
    val cols = github.qwenz.vexel.data.TextSpans.colors(spans, t.length)
    val out = androidx.compose.ui.text.buildAnnotatedString {
        append(t.text)
        var i = 0
        while (i < t.length) {
            val c = cols[i]
            var j = i + 1
            while (j < t.length && cols[j] == c) j++
            if (c != 0) addStyle(androidx.compose.ui.text.SpanStyle(color = Color(c)), i, j)
            i = j
        }
    }
    androidx.compose.ui.text.input.TransformedText(out, androidx.compose.ui.text.input.OffsetMapping.Identity)
}
