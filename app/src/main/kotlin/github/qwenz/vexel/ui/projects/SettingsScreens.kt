package github.qwenz.vexel.ui.projects

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import github.qwenz.vexel.ui.common.glassRim
import github.qwenz.vexel.ui.common.SquircleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import github.qwenz.vexel.ui.common.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.i18n.I18n
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.render.Fonts
import github.qwenz.vexel.render.Gallery
import github.qwenz.vexel.ui.common.ColorPickerDialog
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.QwelLogo
import github.qwenz.vexel.ui.theme.Ds
import github.qwenz.vexel.ui.editor.Gesture
import github.qwenz.vexel.ui.editor.SeedPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------- кирпичики: группы карточек как в Inugram

/** Цвета плиток-значков в настройках iOS (системная палитра). */
private val IosTileColors = listOf(
    Color(0xFF007AFF), Color(0xFFFF9500), Color(0xFF34C759), Color(0xFFAF52DE), Color(0xFFFF3B30), Color(0xFF5856D6), Color(0xFF30B0C7), Color(0xFFFF2D55),
)

class SettingsGroupScope {
    internal val items = ArrayList<@Composable () -> Unit>()
    fun item(content: @Composable () -> Unit) { items += content }
}

/** Группа: заголовок, плитки (или одна карточка в iOS), подпись снизу. Размеры берутся из [Ds]. */
@Composable
internal fun SettingsGroup(title: String? = null, footer: String? = null, content: SettingsGroupScope.() -> Unit) {
    val scope = SettingsGroupScope().apply(content)
    val d = Ds.t
    val n = scope.items.size
    Column(Modifier.fillMaxWidth()) {
        if (title != null && github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioSectionTitle(title)
        else if (title != null) Text(
            title, Modifier.padding(start = d.captionPad, top = 12.dp, bottom = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (d.accentGroupTitle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (github.qwenz.vexel.ui.common.UiStyle.modern) {
            // Material 3 Expressive: сегментированный список - пункты через 2dp, крупное скругление только у краёв группы
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                scope.items.forEachIndexed { i, item ->
                    val top = if (i == 0) 16.dp else 4.dp
                    val bottom = if (i == n - 1) 16.dp else 4.dp
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom))
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                    ) { item() }
                }
            }
        } else if (d.joinedGroups) {
            val cardShape = github.qwenz.vexel.ui.common.adaptiveShape(d.groupOuter)
            val body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
                scope.items.forEachIndexed { i, item ->
                    Box(Modifier.fillMaxWidth()) { item() }
                    if (i < n - 1) Box(
                        Modifier.fillMaxWidth().padding(start = d.separatorInset)
                            .height(if (github.qwenz.vexel.ui.common.UiStyle.modern) 1.dp else 0.5.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                }
            }
            if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioGroupedList(Modifier.fillMaxWidth(), framed = true, content = body)
            else Column(Modifier.fillMaxWidth().clip(cardShape).background(MaterialTheme.colorScheme.surfaceContainerLow), content = body)
        } else Column(verticalArrangement = Arrangement.spacedBy(d.tileGap)) {
            scope.items.forEachIndexed { i, item ->
                val top = if (i == 0) d.groupOuter else d.groupInner
                val bottom = if (i == n - 1) d.groupOuter else d.groupInner
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) { item() }
            }
        }
        if (footer != null && github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioGroupedTableFooter(footer)
        else if (footer != null) Text(
            footer, Modifier.padding(horizontal = d.captionPad, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Chevron() {
    val c = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(width = 10.dp, height = 16.dp)) {
        val w = 2.dp.toPx()
        drawLine(c, Offset(size.width * 0.2f, size.height * 0.1f), Offset(size.width * 0.85f, size.height * 0.5f), w, StrokeCap.Round)
        drawLine(c, Offset(size.width * 0.85f, size.height * 0.5f), Offset(size.width * 0.2f, size.height * 0.9f), w, StrokeCap.Round)
    }
}

/** Строка: значок слева, название и пояснение, справа значение, стрелка или свой элемент. */
@Composable
internal fun SettingsRow(
    title: String,
    subtitle: String? = null,
    icon: Ico? = null,
    value: String? = null,
    chevron: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val d = Ds.t
    val alpha = if (enabled) 1f else 0.4f
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
        val leading: (@Composable () -> Unit)? = if (icon == null) null else {
            {
                Box(Modifier.padding(end = 14.dp).size(30.dp).clip(SquircleShape(8.dp)).background(IosTileColors[icon.ordinal % IosTileColors.size]), contentAlignment = Alignment.Center) {
                    QIcon(icon, tint = Color.White, size = 18.dp)
                }
            }
        }
        val sub: (@Composable () -> Unit)? = if (subtitle == null) null else {
            { Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant) }
        }
        io.github.neoruaa.glasmio.ui.GlasmioListRow(
            titleContent = { Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = if (subtitle == null) 1 else 3) },
            subtitleContent = sub, detail = value, leading = leading, onClick = onClick, trailing = trailing,
            showTopSeparator = false, enabled = enabled, showDisclosure = chevron,
        )
        return
    }
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (onClick != null && enabled) Modifier.clickable(
                    interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.common.IosPressIndication else androidx.compose.foundation.LocalIndication.current,
                    onClick = onClick,
                ) else Modifier,
            )
            .heightIn(min = d.rowMinHeight).padding(horizontal = d.rowPadH, vertical = d.rowPadV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            if (github.qwenz.vexel.ui.common.UiStyle.ios) {
                // iOS: цветной скруглённый квадрат с белым значком, как в системных настройках
                val tile = IosTileColors[(icon.ordinal) % IosTileColors.size]
                Box(Modifier.size(30.dp).clip(SquircleShape(8.dp)).background(tile.copy(alpha = alpha)), contentAlignment = Alignment.Center) {
                    QIcon(icon, tint = Color.White, size = 18.dp)
                }
                Spacer(Modifier.width(14.dp))
            } else if (github.qwenz.vexel.ui.common.UiStyle.modern) {
                // Material 3 ListItem: обычный значок 24dp без подложки
                QIcon(icon, tint = scheme.onSurfaceVariant.copy(alpha = alpha), size = 24.dp)
                Spacer(Modifier.width(16.dp))
            } else {
                QIcon(icon, tint = scheme.onSurfaceVariant.copy(alpha = alpha))
                Spacer(Modifier.width(16.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface.copy(alpha = alpha))
            if (subtitle != null) Text(
                subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant.copy(alpha = alpha),
            )
        }
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = if (github.qwenz.vexel.ui.common.UiStyle.modern) scheme.onSurfaceVariant else scheme.primary)
        }
        // в Material 3 у пунктов списка стрелок нет
        if (chevron && !github.qwenz.vexel.ui.common.UiStyle.modern) { Spacer(Modifier.width(12.dp)); Chevron() }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
    }
}

@Composable
internal fun SettingsSwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    SettingsRow(
        title, subtitle, enabled = enabled, onClick = { onChange(!checked) },
        // GlasmioSwitch без обработчика рисуется выключенным (серым), поэтому в Glasmio отдаём ему настоящий
        trailing = { github.qwenz.vexel.ui.common.VexelSwitch(checked, if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) onChange else null, enabled = enabled) },
    )
}

@Composable
internal fun SettingsChoiceRow(title: String, subtitle: String? = null, selected: Boolean, enabled: Boolean = true, beta: Boolean = false, onClick: () -> Unit) {
    SettingsRow(title, subtitle, enabled = enabled, onClick = onClick, trailing = {
        if (beta) { github.qwenz.vexel.ui.common.BetaBadge(); Spacer(Modifier.width(8.dp)) }
        if (github.qwenz.vexel.ui.common.UiStyle.ios) { if (selected) github.qwenz.vexel.ui.common.IosCheck() } else RadioButton(selected, null, enabled = enabled)
    })
}

/** Прокручиваемая страница настроек с отступами по краям. */
@Composable
internal fun SettingsPage(content: @Composable () -> Unit) {
    val d = Ds.t
    // в iOS экран прокручивается на весь экран под панелью: состояние прокрутки и верхний отступ приходят от IosLargeTitleScreen
    val ss = github.qwenz.vexel.ui.common.LocalIosScroll.current ?: rememberScrollState()
    val top = github.qwenz.vexel.ui.common.LocalIosTopInset.current
    Column(
        Modifier.fillMaxSize().verticalScroll(ss).padding(top = top).navigationBarsPadding()
            // поля страницы: 16dp на телефоне, 24dp на medium+ (Material 3 breakpoints)
            .padding(horizontal = if (github.qwenz.vexel.ui.common.UiStyle.modern) Ds.pageMargin else d.pageSide).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(d.groupGap),
    ) { content() }
}

// ---------------------------------------------------------------- экраны

/** Настройки поверх экрана (для Windows и терминала, где нет нижней панели): главная и вложенные страницы. */
@Composable
internal fun SettingsSheet(controller: AppController, onDismiss: () -> Unit) {
    var page by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf("look") }
    Box(Modifier.fillMaxSize()) {
        SubScreen(tr("settings"), onDismiss, edgeToEdge = true) { SettingsRoot(controller, onDismiss, { page = it; shown = it }, showHeader = !github.qwenz.vexel.ui.common.UiStyle.ios) }
        AnimatedVisibility(
            page.isNotEmpty(),
            enter = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.theme.IosMotion.pushIn() else if (github.qwenz.vexel.ui.common.UiStyle.modern) slideInHorizontally(github.qwenz.vexel.ui.theme.Motion.enter()) { it / 3 } + fadeIn(github.qwenz.vexel.ui.theme.Motion.enter()) else slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(260)),
            exit = if (github.qwenz.vexel.ui.common.UiStyle.ios) github.qwenz.vexel.ui.theme.IosMotion.pushOut() else if (github.qwenz.vexel.ui.common.UiStyle.modern) slideOutHorizontally(github.qwenz.vexel.ui.theme.Motion.exit()) { it / 3 } + fadeOut(github.qwenz.vexel.ui.theme.Motion.exit()) else slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(200)),
        ) { SettingsSubPage(controller, shown, { page = "" }, onDismiss) }
    }
}

/** Вкладка «Настройки» в нижней панели: главная страница настроек без отдельного экрана. */
@Composable
internal fun SettingsTab(controller: AppController, modifier: Modifier = Modifier, open: (String) -> Unit) {
    // iOS: большой заголовок «Настройки», страница на весь экран под таб-баром; остальные стили - как раньше
    if (github.qwenz.vexel.ui.common.UiStyle.ios) Box(modifier) {
        github.qwenz.vexel.ui.common.IosLargeTitleScreen(tr("settings"), null, bottomExtra = 88.dp) { SettingsRoot(controller, {}, open, showHeader = false) }
    } else Box(modifier.statusBarsPadding().padding(bottom = 88.dp)) { SettingsRoot(controller, {}, open) }
}

/** Вложенная страница настроек по ключу ("look", "lang", "gest", ...). */
@Composable
internal fun SettingsSubPage(controller: AppController, shown: String, onBack: () -> Unit, onDismiss: () -> Unit) {
    when (shown) {
        "look" -> SubScreen(tr("settings_look"), onBack, edgeToEdge = true) { LookPage(controller) }
        "lang" -> SubScreen(tr("language"), onBack, edgeToEdge = true) { LanguagePage() }
        "gest" -> SubScreen(tr("gestures_settings"), onBack, edgeToEdge = true) {
            GesturesPage(controller) { onBack(); onDismiss(); controller.replayOnboarding() }
        }
        "funny" -> SubScreen(tr("funny"), onBack, edgeToEdge = true) { FunnyPage(controller) }
        "ny" -> SubScreen(tr("newyear_mode"), onBack, edgeToEdge = true) { NewYearPage(controller) }
        "editor" -> SubScreen(trOr("settings_editor_page", "Редактор"), onBack, edgeToEdge = true) { EditorSettingsPage(controller) }
        "engine" -> SubScreen(trOr("settings_engine", "Лаборатория"), onBack, edgeToEdge = true) { EnginePage(controller) }
        "update" -> SubScreen(trOr("upd_title", "Обновление"), onBack, edgeToEdge = true) { UpdatePage(controller) }
        "ai" -> SubScreen(trOr("ai_title", "ИИ-помощник"), onBack, edgeToEdge = true) { AiPage(controller) }
        else -> SubScreen(tr("settings_export"), onBack, edgeToEdge = true) { ExportPage(controller) }
    }
}

@Composable
private fun SettingsRoot(controller: AppController, onDismiss: () -> Unit, open: (String) -> Unit, showHeader: Boolean = true) {
    val context = LocalContext.current
    val langName = remember(I18n.selected) {
        if (I18n.selected == I18n.AUTO) tr("language_auto") else I18n.languages(context).firstOrNull { it.code == I18n.selected }?.name.orEmpty()
    }
    SettingsPage {
        if (showHeader) {
            val modern = github.qwenz.vexel.ui.common.UiStyle.modern
            var taps by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            var lastTap by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
            val logoMod = Modifier.size(88.dp).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                val now = System.currentTimeMillis()
                taps = if (now - lastTap < 800L) taps + 1 else 1
                lastTap = now
                if (taps == 7) github.qwenz.vexel.ui.common.Eggs.fireworks()
                if (taps >= 15) { taps = 0; github.qwenz.vexel.ui.common.Eggs.bsod = true }
            }
            if (modern) Text(
                // Material 3: крупный заголовок экрана; быстрые нажатия по нему - прежняя пасхалка логотипа
                tr("settings"),
                Modifier.padding(start = 4.dp, top = 24.dp, bottom = 12.dp).clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null,
                ) {
                    val now = System.currentTimeMillis()
                    taps = if (now - lastTap < 800L) taps + 1 else 1
                    lastTap = now
                    if (taps == 7) github.qwenz.vexel.ui.common.Eggs.fireworks()
                    if (taps >= 15) { taps = 0; github.qwenz.vexel.ui.common.Eggs.bsod = true }
                },
                style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface,
            ) else Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                QwelLogo(logoMod)
                Text("Vexel", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        SettingsGroup {
            item { SettingsRow(tr("settings_look"), icon = Ico.Style, chevron = true, onClick = { open("look") }) }
            item { SettingsRow(tr("language"), icon = Ico.Text, value = langName, onClick = { open("lang") }) }
            item { SettingsRow(tr("newyear_mode"), icon = Ico.Shapes, value = if (controller.newYear) trOr("on", "Вкл") else trOr("off", "Выкл"), chevron = true, onClick = { open("ny") }) }
        }
        SettingsGroup(tr("settings_editor")) {
            item { SettingsRow(tr("gestures_settings"), icon = Ico.Select, chevron = true, onClick = { open("gest") }) }
            item { SettingsRow(trOr("settings_editor_page", "Редактор"), icon = Ico.Edit, chevron = true, onClick = { open("editor") }) }
            item { SettingsRow(tr("settings_export"), icon = Ico.Export, value = "${controller.exportScale}x", onClick = { open("export") }) }
        }
        SettingsGroup(tr("settings_other")) {
            item { SettingsRow(trOr("settings_engine", "Лаборатория"), icon = Ico.Layers, chevron = true, onClick = { open("engine") }) }
            if (controller.funnyOn) item { SettingsRow(tr("funny"), icon = Ico.Shapes, chevron = true, onClick = { open("funny") }) }
            if (controller.labAi) item { SettingsRow(trOr("ai_title", "ИИ-помощник"), icon = Ico.Shapes, chevron = true, onClick = { open("ai") }) }
            item { SettingsRow(trOr("upd_title", "Обновление"), icon = Ico.Import, value = controller.versionName, chevron = true, onClick = { open("update") }) }
            item { SettingsRow(tr("news_entry"), icon = Ico.Shapes, chevron = true, onClick = { onDismiss(); controller.openNews() }) }
        }
    }
}

/** Новогодний режим: главный переключатель и его настройки. */
@Composable
private fun NewYearPage(controller: AppController) {
    SettingsPage {
        SettingsGroup {
            item { SettingsSwitchRow(tr("newyear_mode"), null, controller.newYear) { controller.updateNewYear(it) } }
            if (controller.newYear) {
                item { SettingsSwitchRow(trOr("ny_accent", "Красный акцент"), null, controller.nyAccent) { controller.updateNyAccent(it) } }
                item { SettingsSwitchRow(trOr("ny_snow", "Снег"), null, controller.nySnow) { controller.updateNySnow(it) } }
                if (controller.nySnow) {
                    item { SettingsChoiceRow(trOr("ny_snow_few", "Снег: редкий"), selected = controller.nySnowAmount == 0) { controller.updateNySnowAmount(0) } }
                    item { SettingsChoiceRow(trOr("ny_snow_norm", "Снег: обычный"), selected = controller.nySnowAmount == 1) { controller.updateNySnowAmount(1) } }
                    item { SettingsChoiceRow(trOr("ny_snow_storm", "Снег: метель"), selected = controller.nySnowAmount == 2) { controller.updateNySnowAmount(2) } }
                }
                item { SettingsSwitchRow(trOr("ny_garland", "Гирлянда"), null, controller.nyGarland) { controller.updateNyGarland(it) } }
                if (controller.nyGarland) {
                    item { SettingsSwitchRow(trOr("ny_blink", "Мигание лампочек"), null, controller.nyBlink) { controller.updateNyBlink(it) } }
                    item { SettingsChoiceRow(trOr("ny_pal_multi", "Лампочки: разноцветные"), selected = controller.nyPalette == 0) { controller.updateNyPalette(0) } }
                    item { SettingsChoiceRow(trOr("ny_pal_warm", "Лампочки: тёплые"), selected = controller.nyPalette == 1) { controller.updateNyPalette(1) } }
                    item { SettingsChoiceRow(trOr("ny_pal_cold", "Лампочки: холодные"), selected = controller.nyPalette == 2) { controller.updateNyPalette(2) } }
                }
            }
        }
    }
}

/** Настройки редактора: подсказки, классический вид, быстрая панель. */
@Composable
private fun EditorSettingsPage(controller: AppController) {
    SettingsPage {
        SettingsGroup {
            item { SettingsSwitchRow(tr("hints_setting"), null, controller.hints.enabled) { controller.hints.updateEnabled(it) } }
            item { SettingsSwitchRow(tr("classic_editor"), tr("classic_editor_desc"), controller.classicEditor) { controller.updateClassicEditor(it) } }
            item { SettingsSwitchRow(trOr("old_panels", "Старые панели"), trOr("old_panels_desc", "Нижние панели фиксированной высоты"), controller.oldPanels) { controller.updateOldPanels(it) } }
            item { SettingsSwitchRow(trOr("figma_labels", "Подписи у кнопок панели слоя"), null, controller.figmaLabels) { controller.updateFigmaLabels(it) } }
            item { SettingsSwitchRow(trOr("figma_ui", "Интерфейс как в Figma"), null, controller.figmaUi) { controller.updateFigmaUi(it) } }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(trOr("panel_scale", "Размер панелей редактора") + ": " + Math.round(controller.panelScale * 100) + "%")
                    github.qwenz.vexel.ui.common.Slider(controller.panelScale, { controller.updatePanelScale(it) }, valueRange = 0.7f..1.15f)
                }
            }
            item { SettingsSwitchRow(trOr("new_props", "Новая быстрая панель"), null, controller.newProps) { controller.updateNewProps(it) } }
        }
    }
}

/** Лаборатория: экспериментальные штуки, которые можно включить и выключить. */
@Composable
private fun EnginePage(controller: AppController) {
    SettingsPage {
        SettingsGroup(trOr("engine_export", "Экспорт")) {
            item { SettingsSwitchRow(trOr("exp_export", "Экспериментальный экспорт"), null, controller.expExport) { controller.updateExpExport(it) } }
            item { SettingsSwitchRow(trOr("half_blur", "Размытие вполовину (быстрее)"), null, controller.halfBlur) { controller.updateHalfBlur(it) } }
            item { SettingsSwitchRow(trOr("surface_export", "Видео через Surface (бета)"), null, controller.surfaceExport) { controller.updateSurfaceExport(it) } }
            item { SettingsSwitchRow(trOr("rust_export", "Экспорт на Rust v1"), if (github.qwenz.vexel.render.NativeExport.loaded) null else trOr("rust_export_missing", "Библиотека libqwel_native.so не найдена в приложении, пока работает обычный экспорт"), controller.rustExport) { controller.updateRustExport(it) } }
        }
        SettingsGroup(trOr("lab_new", "Новое (экспериментально)")) {
            item { SettingsSwitchRow("Glasmio (iOS 26)", if (controller.appStyle == 2) null else trOr("lab_glasmio_desc", "Работает в стиле iOS"), controller.labGlasmio) { controller.updateLabGlasmio(it) } }
            item { SettingsSwitchRow(trOr("lab_styles", "Стиль проекта"), null, controller.labStyles) { controller.updateLabStyles(it) } }
            item { SettingsSwitchRow(trOr("ai_title", "ИИ-помощник"), null, controller.labAi) { controller.updateLabAi(it) } }
        }
        SettingsGroup(trOr("engine_ui", "Интерфейс")) {
            item { SettingsSwitchRow(trOr("asset_icons", "Иконки Material Symbols"), null, controller.assetIcons) { controller.updateAssetIcons(it) } }
        }
    }
}

/** Жесты по одному и 'пройти обучение заново' - на странице, не в окошке. */
@Composable
private fun GesturesPage(controller: AppController, onTutorial: () -> Unit) {
    SettingsPage {
        SettingsGroup {
            for (g in Gesture.values().filter { it.toggleable }) item {
                SettingsSwitchRow(tr(g.titleKey), tr(g.descKey), controller.gestures.isOn(g)) { controller.gestures.set(g, it) }
            }
        }
        SettingsGroup {
            item { SettingsRow(tr("tut_replay"), onClick = onTutorial) }
        }
    }
}

@Composable
private fun LookPage(controller: AppController) {
    val canDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val glassOk = Build.VERSION.SDK_INT >= 31
    var picker by remember { mutableStateOf(false) }
    SettingsPage {
        SettingsGroup(trOr("style_title", "Стиль интерфейса")) {
            item { SettingsChoiceRow("Vexel", selected = controller.appStyle == 0) { controller.updateAppStyle(0) } }
            item { SettingsChoiceRow("Material 3", selected = controller.appStyle == 1) { controller.updateAppStyle(1) } }
            item { SettingsChoiceRow("iOS", selected = controller.appStyle == 2, beta = true) { controller.updateAppStyle(2) } }
        }
        SettingsGroup(tr("app_theme")) {
            for ((mode, label) in listOf(
                0 to tr("theme_system"), 1 to tr("theme_light"), 2 to tr("theme_dark"), 3 to tr("theme_amoled"), 4 to tr("theme_amoled_light"),
            )) item { SettingsChoiceRow(label, selected = controller.themeMode == mode) { controller.updateThemeMode(mode) } }
        }
        SettingsGroup(
            tr("accent_title"),
            footer = if (canDynamic) null else tr("accent_dynamic_unavailable"),
        ) {
            // Material 3: акцент по умолчанию - базовая схема Google (фиолетовая), в стиле Vexel - бирюзовый логотипа
            item { SettingsChoiceRow(if (controller.appStyle == 1) "Material 3" else tr("accent_vexel"), selected = controller.accent == 0) { controller.updateAccent(0) } }
            item { SettingsChoiceRow(tr("accent_dynamic"), selected = controller.accent == 1 && canDynamic, enabled = canDynamic) { controller.updateAccent(1) } }
            item { SettingsChoiceRow(tr("accent_custom"), selected = controller.accent == 2) { controller.updateAccent(2) } }
            if (controller.accent == 2) item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (c in SeedPresets) {
                        val selected = controller.accentSeed == c
                        Box(
                            Modifier.size(40.dp).background(Color(c), CircleShape)
                                .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { controller.updateAccentSeed(c) },
                        )
                    }
                    FilterChip(selected = false, onClick = { picker = true }, label = { Text(tr("accent_pick")) })
                }
            }
        }
        SettingsGroup(tr("ui_font")) {
            for (f in Fonts.uiFontFamilies) item { SettingsChoiceRow(Fonts.familyLabel(f), selected = controller.uiFont == f) { controller.updateUiFont(f) } }
            item { SettingsChoiceRow(tr("font_system"), selected = controller.uiFont.isEmpty()) { controller.updateUiFont("") } }
        }
        SettingsGroup(tr("liquid_title")) {
            item { SettingsChoiceRow(tr("liquid_auto"), selected = controller.liquidMode == 0) { controller.updateLiquidMode(0) } }
            item { SettingsChoiceRow(tr("liquid_shader"), selected = controller.liquidMode == 1 && Build.VERSION.SDK_INT >= 33, enabled = Build.VERSION.SDK_INT >= 33) { controller.updateLiquidMode(1) } }
            item { SettingsChoiceRow(tr("liquid_simple"), selected = controller.liquidMode == 2) { controller.updateLiquidMode(2) } }
        }
        SettingsGroup(tr("settings_screen")) {
            item { SettingsSwitchRow(tr("hide_bars"), null, controller.hideBars) { controller.updateHideBars(it) } }
            item { SettingsChoiceRow(tr("orient_system"), selected = controller.orientation == 0) { controller.updateOrientation(0) } }
            item { SettingsChoiceRow(tr("orient_portrait"), selected = controller.orientation == 1) { controller.updateOrientation(1) } }
            item { SettingsChoiceRow(tr("orient_landscape"), selected = controller.orientation == 2) { controller.updateOrientation(2) } }
            item { SettingsChoiceRow(tr("orient_sensor"), selected = controller.orientation == 3) { controller.updateOrientation(3) } }
        }
        SettingsGroup(tr("settings_interface")) {
            item {
                SettingsSwitchRow(
                    tr("glass_ui"), if (glassOk) null else tr("unavailable_android"),
                    controller.glassUi && glassOk, enabled = glassOk,
                ) { controller.updateGlassUi(it) }
            }
        }
    }
    if (picker) ColorPickerDialog(controller.accentSeed, onDismiss = { picker = false }, onConfirm = { controller.updateAccentSeed(it); picker = false })
}

/** Выбор языка: 'Авто', найденные файлы из assets/lang и импорт своего файла. */
@Composable
private fun LanguagePage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rev by remember { mutableIntStateOf(0) }
    val langs = remember(rev) { I18n.languages(context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val code = withContext(Dispatchers.IO) { I18n.importLanguage(context, uri) }
            if (code == null) Toast.makeText(context, tr("language_import_failed"), Toast.LENGTH_LONG).show()
            else { rev++; I18n.setLanguage(context, code) }
        }
    }
    SettingsPage {
        SettingsGroup {
            item { SettingsChoiceRow(tr("language_auto"), selected = I18n.selected == I18n.AUTO) { I18n.setLanguage(context, I18n.AUTO) } }
            for (l in langs) item { SettingsChoiceRow(l.name, selected = I18n.selected == l.code) { I18n.setLanguage(context, l.code) } }
            item { SettingsRow(tr("add_language"), onClick = { picker.launch("*/*") }) }
        }
    }
}

@Composable
private fun ExportPage(controller: AppController) {
    SettingsPage {
        SettingsGroup(tr("default_png_scale"), footer = tr("export_saved_in", Gallery.SHOWN)) {
            for (k in 1..4) item { SettingsChoiceRow("${k}x", selected = controller.exportScale == k) { controller.updateExportScale(k) } }
        }
    }
}


/** ИИ-помощник: подключение к OpenAI-совместимому API и создание проекта из SVG по описанию. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPage(controller: AppController) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var base by remember { androidx.compose.runtime.mutableStateOf(controller.aiBase) }
    var key by remember { androidx.compose.runtime.mutableStateOf(controller.aiKey) }
    var model by remember { androidx.compose.runtime.mutableStateOf(controller.aiModel) }
    var prompt by remember { androidx.compose.runtime.mutableStateOf("") }
    var models by remember { androidx.compose.runtime.mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { androidx.compose.runtime.mutableStateOf(false) }
    fun toast(t: String) = android.widget.Toast.makeText(context, t, android.widget.Toast.LENGTH_LONG).show()
    SettingsPage {
        SettingsGroup(
            trOr("ai_conn", "Подключение"),
            footer = trOr("ai_conn_footer", "Ключ хранится только на этом устройстве."),
        ) {
            item {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    github.qwenz.vexel.ui.common.OutlinedTextField(base, { base = it }, Modifier.fillMaxWidth(), label = { Text(trOr("ai_base", "Адрес API")) }, singleLine = true, shape = github.qwenz.vexel.ui.theme.DsShape.field)
                    github.qwenz.vexel.ui.common.OutlinedTextField(
                        key, { key = it }, Modifier.fillMaxWidth(), label = { Text(trOr("ai_key", "Ключ")) }, singleLine = true,
                        shape = github.qwenz.vexel.ui.theme.DsShape.field,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    )
                    github.qwenz.vexel.ui.common.OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text(trOr("ai_model", "Модель")) }, singleLine = true, shape = github.qwenz.vexel.ui.theme.DsShape.field)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        github.qwenz.vexel.ui.common.FilledTonalButton(
                            enabled = !busy && key.isNotBlank(),
                            onClick = {
                                controller.updateAi(base, key, model); busy = true
                                scope.launch {
                                    github.qwenz.vexel.data.ai.AiClient.models(base, key)
                                        .onSuccess { models = it; if (it.isEmpty()) toast("Список пуст") }
                                        .onFailure { toast(it.message ?: "Ошибка") }
                                    busy = false
                                }
                            },
                        ) { Text(trOr("ai_models", "Список моделей")) }
                        github.qwenz.vexel.ui.common.TextButton(onClick = { controller.updateAi(base, key, model); toast(trOr("saved", "Сохранено")) }) { Text(trOr("save", "Сохранить")) }
                    }
                    if (models.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        models.take(40).forEach { m ->
                            github.qwenz.vexel.ui.common.FilterChip(selected = m == model, onClick = { model = m; controller.updateAi(model = m) }, label = { Text(m, maxLines = 1) })
                        }
                    }
                }
            }
        }
        SettingsGroup(trOr("ai_draw", "Рисунок по описанию")) {
            item {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    github.qwenz.vexel.ui.common.OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(), label = { Text(trOr("ai_prompt", "Что нарисовать")) }, minLines = 2, shape = github.qwenz.vexel.ui.theme.DsShape.field)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        github.qwenz.vexel.ui.common.Button(
                            enabled = !controller.aiBusy && prompt.isNotBlank() && key.isNotBlank() && model.isNotBlank(),
                            onClick = { controller.updateAi(base, key, model); controller.aiDraw(prompt) },
                        ) { Text(trOr("ai_make", "Создать")) }
                        if (controller.aiBusy) github.qwenz.vexel.ui.common.OutlinedButton(onClick = { controller.aiCancel() }) { Text(trOr("ai_stop", "Стоп")) }
                    }
                    if (controller.aiStatus.isNotEmpty()) Text(controller.aiStatus, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
