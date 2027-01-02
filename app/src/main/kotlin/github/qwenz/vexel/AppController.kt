package github.qwenz.vexel

import github.qwenz.vexel.i18n.tr

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.ui.common.News
import github.qwenz.vexel.data.ProjectTemplate
import github.qwenz.vexel.data.ProjectStore
import github.qwenz.vexel.data.Samples
import github.qwenz.vexel.data.Tok
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.render.Assets
import github.qwenz.vexel.ui.editor.EditorState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Список проектов, открытый редактор и настройки приложения. */
class AppController(context: Context) {
    private val appContext = context.applicationContext
    private val store = ProjectStore(context)
    init { github.qwenz.vexel.data.Library.init(context) }
    private val prefs = context.getSharedPreferences("qwel", Context.MODE_PRIVATE)

    val projects = mutableStateListOf<Project>()
    var loaded by mutableStateOf(false)
    var editor by mutableStateOf<EditorState?>(null)

    /** Включённые жесты редактора (каждый отключается отдельно). */
    val gestures = github.qwenz.vexel.ui.editor.Gestures(prefs)

    /** Подсказки по ходу работы (по одной, только при первом попадании в нужное место). */
    val hints = github.qwenz.vexel.ui.editor.Hints(prefs)

    /** Приветствие и обучение: само показывается при первом запуске, потом - из настроек. */
    var showTutorial by mutableStateOf(!prefs.getBoolean("onboarded", false))
        private set
    fun startTutorial() { showTutorial = true }

    /** Обучение заново вместе с подсказками. */
    fun replayOnboarding() { hints.reset(); showTutorial = true }
    fun finishTutorial() { showTutorial = false; prefs.edit().putBoolean("onboarded", true).apply() }

    /** Версия приложения из манифеста: по ней решаем, показывать ли 'Что нового'. */
    private val pkgInfo = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    private val cfg = github.qwenz.vexel.data.AppConfig.load(context)
    /** false в SettingsRow.json ("funny": false) - все смешнявки выключены и раздел скрыт. */
    val funnyOn: Boolean = cfg.funny
    val versionName: String = cfg.versionName.ifBlank { pkgInfo?.versionName ?: "" }
    val versionCode: Int = if (cfg.versionCode > 0) cfg.versionCode else pkgInfo?.let {
        if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt()
        else @Suppress("DEPRECATION") it.versionCode
    } ?: 0
    /** Обновление приложения: GitHub с зеркалами или JSON в Dropbox. */
    val update = github.qwenz.vexel.update.UpdateModel(context, versionName, versionCode)
    /** Версия, чьи заметки показываются: из SettingsRow.json, иначе версия приложения. */
    val newsVersion: String = cfg.newsVersion.ifBlank { versionName }

    /** 'Что нового' показывается один раз после обновления; при первой установке не показывается. */
    var showNews by mutableStateOf(false)
        private set

    init {
        if (!prefs.getBoolean("onboarded", false)) prefs.edit().putInt("news_seen", versionCode).apply()
        else if (prefs.getInt("news_seen", 0) != versionCode && News.has(newsVersion)) showNews = true
    }

    fun openNews() { showNews = true }
    fun dismissNews() { showNews = false; prefs.edit().putInt("news_seen", versionCode).apply() }

    /** Тема: 0 - как в системе, 1 - акцентная светлая, 2 - акцентная тёмная, 3 - AMOLED, 4 - AMOLED светлая. */
    var themeMode by mutableIntStateOf(prefs.getInt("theme", 2))
        private set
    /** Акцент: 0 - Vexel, 1 - динамический (обои, Android 12+), 2 - свой цвет из [accentSeed]. */
    var accent by mutableIntStateOf(prefs.getInt("accent", if (prefs.getBoolean("dynamic", false)) 1 else 0))
        private set
    var accentSeed by mutableIntStateOf(prefs.getInt("accent_seed", github.qwenz.vexel.data.Tone.BASE_SEED))
        private set
    val dynamicColor: Boolean get() = accent == 1
    /** Шрифт интерфейса: имя встроенного семейства или пустая строка для системного. */
    var uiFont by mutableStateOf(prefs.getString("ui_font", github.qwenz.vexel.render.Fonts.UI_FONT) ?: github.qwenz.vexel.render.Fonts.UI_FONT)
        private set
    fun updateUiFont(family: String) { uiFont = family; prefs.edit().putString("ui_font", family).apply() }
    fun updateAccent(a: Int) { accent = a.coerceIn(0, 2); prefs.edit().putInt("accent", accent).apply() }
    /** Свой акцент: сохраняет цвет и сразу включает его. */
    fun updateAccentSeed(argb: Int) {
        accentSeed = argb or 0xFF000000.toInt(); accent = 2
        prefs.edit().putInt("accent_seed", accentSeed).putInt("accent", 2).apply()
    }

    /** Вид списка проектов: false - сетка, true - список. */
    var viewList by mutableStateOf(prefs.getBoolean("list", false))
        private set
    /** Сортировка: 0 - недавние, 1 - по имени, 2 - по размеру листа. */
    var sortMode by mutableIntStateOf(prefs.getInt("sort", 0))
        private set
    /** Закреплённые проекты: в списке они идут первыми. */
    var pinned by mutableStateOf(prefs.getStringSet("pinned", emptySet()).orEmpty().toSet())
        private set
    fun togglePin(id: String) {
        pinned = if (id in pinned) pinned - id else pinned + id
        prefs.edit().putStringSet("pinned", pinned).apply()
    }
    /** Сколько манулов-питомцев гуляет по приложению (0-5). */
    var pets by mutableIntStateOf((if (funnyOn) prefs.getInt("pets", 0) else 0))
        private set
    fun updatePets(n: Int) { pets = n.coerceIn(0, 5); prefs.edit().putInt("pets", pets).apply() }
    /** Сколько печенек-питомцев (прыгают, морфятся и лагают) гуляет по приложению (0-5). */
    var cookies by mutableIntStateOf((if (funnyOn) prefs.getInt("cookies", 0) else 0))
        private set
    fun updateCookies(n: Int) { cookies = n.coerceIn(0, 5); prefs.edit().putInt("cookies", cookies).apply() }

    /** Смешной режим 'тикток MD3': формы MD3 на фоне, у карточек и вместо букв. */
    var tiktok by mutableStateOf((funnyOn && prefs.getBoolean("tiktok", false)).also { github.qwenz.vexel.ui.common.TikTok.on = it })
        private set
    fun updateTiktok(on: Boolean) { tiktok = on; github.qwenz.vexel.ui.common.TikTok.on = on; prefs.edit().putBoolean("tiktok", on).apply() }

    /** 'Холодный режим' (мем): холодные смайлики в подписях и снег на фоне. */
    var cold by mutableStateOf((funnyOn && prefs.getBoolean("cold", false)).also { github.qwenz.vexel.ui.common.TikTok.cold = it })
        private set
    fun updateCold(on: Boolean) { cold = on; github.qwenz.vexel.ui.common.TikTok.cold = on; prefs.edit().putBoolean("cold", on).apply() }

    /** Clawd летает по всему приложению. */
    var clawd by mutableStateOf((funnyOn && prefs.getBoolean("clawd", false)))
        private set
    fun updateClawd(on: Boolean) { clawd = on; prefs.edit().putBoolean("clawd", on).apply() }

    /** 'Радужный приступ': плавная радуга поверх экрана; включается только после предупреждения. */
    var rainbow by mutableStateOf((funnyOn && prefs.getBoolean("rainbow", false)))
        private set
    fun updateRainbow(on: Boolean) { rainbow = on; prefs.edit().putBoolean("rainbow", on).apply() }

    /** Главная в виде рабочего стола Windows 11. */
    var win11 by mutableStateOf((funnyOn && prefs.getBoolean("win11", false)).also { github.qwenz.vexel.ui.common.WinMode.on = it })
        private set
    fun updateWin11(on: Boolean) { win11 = on; github.qwenz.vexel.ui.common.WinMode.on = on; prefs.edit().putBoolean("win11", on).apply() }

    /** Подрежим Windows XP (обои Bliss, синяя панель задач). Работает вместе с [win11]. */
    var winXp by mutableStateOf((funnyOn && prefs.getBoolean("winXp", false)).also { github.qwenz.vexel.ui.common.WinMode.xp = it })
        private set
    fun updateWinXp(on: Boolean) { winXp = on; github.qwenz.vexel.ui.common.WinMode.xp = on; prefs.edit().putBoolean("winXp", on).apply() }

    /** Тема 'Linux' (Arch): моноширинный шрифт, синий акцент, панель Waybar. */
    var linux by mutableStateOf((funnyOn && prefs.getBoolean("linux", false)).also { github.qwenz.vexel.ui.common.Seasons.linux = it })
        private set
    fun updateLinux(on: Boolean) { linux = on; github.qwenz.vexel.ui.common.Seasons.linux = on; prefs.edit().putBoolean("linux", on).apply() }

    /** Терминальная тема (OpenBSD, LFS): чёрный экран, зелёный моноширинный текст, прямые углы, линии ЭЛТ. */
    var terminal by mutableStateOf((funnyOn && prefs.getBoolean("terminal", false)).also { github.qwenz.vexel.ui.common.Seasons.terminal = it })
        private set
    fun updateTerminal(on: Boolean) { terminal = on; github.qwenz.vexel.ui.common.Seasons.terminal = on; prefs.edit().putBoolean("terminal", on).apply() }

    /** Новогодняя тема: гирлянда, снегопад, красный акцент. */
    var newYear by mutableStateOf(prefs.getBoolean("newyear", false).also { github.qwenz.vexel.ui.common.Seasons.newYear = it })
        private set
    fun updateNewYear(on: Boolean) { if (on && !newYear) github.qwenz.vexel.ui.common.Eggs.fireworks(); newYear = on; github.qwenz.vexel.ui.common.Seasons.newYear = on; prefs.edit().putBoolean("newyear", on).apply() }

    /** Настройки новогодней темы (снег, гирлянда, мигание, густота снега, цвета лампочек); хранятся в тех же настройках. */
    var nySnow by mutableStateOf(prefs.getBoolean("ny_snow", true).also { github.qwenz.vexel.ui.common.Seasons.nySnow = it })
        private set
    var nyGarland by mutableStateOf(prefs.getBoolean("ny_garland", true).also { github.qwenz.vexel.ui.common.Seasons.nyGarland = it })
        private set
    var nyBlink by mutableStateOf(prefs.getBoolean("ny_blink", true).also { github.qwenz.vexel.ui.common.Seasons.nyBlink = it })
        private set
    var nySnowAmount by mutableStateOf(prefs.getInt("ny_amount", 1).also { github.qwenz.vexel.ui.common.Seasons.nySnowAmount = it })
        private set
    var nyPalette by mutableStateOf(prefs.getInt("ny_palette", 0).also { github.qwenz.vexel.ui.common.Seasons.nyPalette = it })
        private set
    fun updateNySnow(on: Boolean) { nySnow = on; github.qwenz.vexel.ui.common.Seasons.nySnow = on; prefs.edit().putBoolean("ny_snow", on).apply() }
    fun updateNyGarland(on: Boolean) { nyGarland = on; github.qwenz.vexel.ui.common.Seasons.nyGarland = on; prefs.edit().putBoolean("ny_garland", on).apply() }
    fun updateNyBlink(on: Boolean) { nyBlink = on; github.qwenz.vexel.ui.common.Seasons.nyBlink = on; prefs.edit().putBoolean("ny_blink", on).apply() }
    fun updateNySnowAmount(v: Int) { nySnowAmount = v; github.qwenz.vexel.ui.common.Seasons.nySnowAmount = v; prefs.edit().putInt("ny_amount", v).apply() }
    fun updateNyPalette(v: Int) { nyPalette = v; github.qwenz.vexel.ui.common.Seasons.nyPalette = v; prefs.edit().putInt("ny_palette", v).apply() }

    /** Экстренный выход: выключает все смешные режимы (двойной тап двумя пальцами дважды). */
    /** Жест экстренного выхода работает, только если что-то из смешнявок сейчас включено и жест не отключён в SettingsRow.json ("panic": false). */
    val panicReady: Boolean get() = cfg.panic && (tiktok || cold || clawd || rainbow || win11 || winXp || linux || terminal || bugs || pets > 0 || cookies > 0)

    fun panicOff() {
        updateTiktok(false); updateCold(false); updateClawd(false); updateRainbow(false); updateWin11(false); updateWinXp(false)
        updateLinux(false); updateTerminal(false); updateBugs(false); updatePets(0); updateCookies(0)
    }

    /** Виртуальный курсор Windows (работает только вместе с режимом Windows 11). */
    var winCursor by mutableStateOf(prefs.getBoolean("winCursor", true))
        private set
    fun updateWinCursor(on: Boolean) { winCursor = on; prefs.edit().putBoolean("winCursor", on).apply() }

    /** Тараканы бегают по экрану и съедают куски интерфейса. */
    var bugs by mutableStateOf((funnyOn && prefs.getBoolean("bugs", false)))
        private set
    fun updateBugs(on: Boolean) { bugs = on; prefs.edit().putBoolean("bugs", on).apply() }

    /** Старый вид редактора: верхняя панель с названием и нижняя панель инструментов вместо дока. */
    var classicEditor by mutableStateOf(prefs.getBoolean("classic_editor", false))
        private set
    fun updateClassicEditor(on: Boolean) { classicEditor = on; prefs.edit().putBoolean("classic_editor", on).apply() }

    /** Масштаб PNG-экспорта по умолчанию (1-4). */
    var exportScale by mutableIntStateOf(prefs.getInt("scale", 2))
        private set

    fun updateViewList(v: Boolean) { viewList = v; prefs.edit().putBoolean("list", v).apply() }
    fun updateSortMode(m: Int) { sortMode = m; prefs.edit().putInt("sort", m).apply() }
    fun updateExportScale(k: Int) { exportScale = k.coerceIn(1, 4); prefs.edit().putInt("scale", exportScale).apply() }

    fun updateThemeMode(mode: Int) { themeMode = mode; prefs.edit().putInt("theme", mode).apply() }
    /** 'Матовое стекло' в панелях редактора (нужен Android 12+). */
    var glassUi by mutableStateOf(prefs.getBoolean("glass", true))
        private set
    fun updateGlassUi(on: Boolean) { glassUi = on; prefs.edit().putBoolean("glass", on).apply() }

    /** Стиль интерфейса Vexel: 0 - классика, 1 - iOS (пока меняет только меню). */
    var uiStyle by mutableIntStateOf(prefs.getInt("ui_style", 0).also { github.qwenz.vexel.ui.common.UiStyle.ios = it == 1 })
        private set
    /** Лаборатория: Glasmio вместо собственных iOS-компонентов и ИИ-помощник. По умолчанию выключены. */
    var labGlasmio by mutableStateOf(prefs.getBoolean("lab_glasmio", false).also { github.qwenz.vexel.ui.common.UiStyle.glasmio = it })
    fun updateLabGlasmio(on: Boolean) { labGlasmio = on; github.qwenz.vexel.ui.common.UiStyle.glasmio = on; prefs.edit().putBoolean("lab_glasmio", on).apply() }
    var panelScale by androidx.compose.runtime.mutableFloatStateOf(prefs.getFloat("panel_scale", 0.9f).also { github.qwenz.vexel.ui.common.UiStyle.panelScale = it })
    var figmaUi by androidx.compose.runtime.mutableStateOf(prefs.getBoolean("figma_ui", true).also { github.qwenz.vexel.ui.common.UiStyle.figma = it })
    var figmaLabels by androidx.compose.runtime.mutableStateOf(prefs.getBoolean("figma_labels", true).also { github.qwenz.vexel.ui.common.UiStyle.figmaLabels = it })
    fun updateFigmaLabels(on: Boolean) { figmaLabels = on; github.qwenz.vexel.ui.common.UiStyle.figmaLabels = on; prefs.edit().putBoolean("figma_labels", on).apply() }
    var floatBarMini by mutableStateOf(prefs.getBoolean("bar_mini", false).also { github.qwenz.vexel.ui.common.UiStyle.barMini = it })
    var floatBarHidden by mutableStateOf(prefs.getBoolean("bar_hidden", false).also { github.qwenz.vexel.ui.common.UiStyle.barHidden = it })
    fun updateFloatBarHidden(on: Boolean) { floatBarHidden = on; github.qwenz.vexel.ui.common.UiStyle.barHidden = on; prefs.edit().putBoolean("bar_hidden", on).apply() }
    private val barPosInit = Unit.also {
        github.qwenz.vexel.ui.common.UiStyle.barDx = prefs.getFloat("bar_dx", 0f)
        github.qwenz.vexel.ui.common.UiStyle.barDy = prefs.getFloat("bar_dy", 0f)
    }
    fun updateFigmaUi(on: Boolean) { figmaUi = on; github.qwenz.vexel.ui.common.UiStyle.figma = on; prefs.edit().putBoolean("figma_ui", on).apply() }
    fun updatePanelScale(v: Float) { val s = v.coerceIn(0.7f, 1.15f); panelScale = s; github.qwenz.vexel.ui.common.UiStyle.panelScale = s; prefs.edit().putFloat("panel_scale", s).apply() }
    var labAi by mutableStateOf(prefs.getBoolean("lab_ai", false))
    fun updateLabAi(on: Boolean) { labAi = on; prefs.edit().putBoolean("lab_ai", on).apply() }
    /** Лаборатория: стиль проекта (типографика, формы, цвета и компоненты по гайдлайнам iOS 26 или Material 3). */
    var labStyles by mutableStateOf(prefs.getBoolean("lab_styles", false).also { github.qwenz.vexel.data.ProjectStyle.enabled = it })
    fun updateLabStyles(on: Boolean) { labStyles = on; github.qwenz.vexel.data.ProjectStyle.enabled = on; prefs.edit().putBoolean("lab_styles", on).apply() }
    fun updateUiStyle(s: Int) { uiStyle = s; github.qwenz.vexel.ui.common.UiStyle.ios = s == 1; prefs.edit().putInt("ui_style", s).apply() }

    /**
     * Дизайн приложения: true - Material 3 (стиль по умолчанию, гайдлайны Google), false - собственный стиль Vexel.
     * Старый прежний вид остаётся доступен выбором стиля Vexel в настройках.
     */
    var cleanUi by mutableStateOf(prefs.getBoolean("clean_ui", true).also { github.qwenz.vexel.ui.common.UiStyle.clean = it })
        private set
    fun updateCleanUi(on: Boolean) { cleanUi = on; github.qwenz.vexel.ui.common.UiStyle.clean = on; prefs.edit().putBoolean("clean_ui", on).apply() }

    /** Старые нижние панели редактора (большой заголовок, фиксированная высота) вместо новых с ручкой и двумя высотами. */
    var oldPanels by mutableStateOf(prefs.getBoolean("old_panels", false))
        private set
    fun updateOldPanels(on: Boolean) { oldPanels = on; prefs.edit().putBoolean("old_panels", on).apply() }

    /** ИИ-помощник: любой OpenAI-совместимый API. Ключ хранится только в настройках на устройстве. */
    var aiBase by mutableStateOf(prefs.getString("ai_base", "https://api.reformboss.com/v1").orEmpty())
        private set
    var aiKey by mutableStateOf(prefs.getString("ai_key", "").orEmpty())
        private set
    var aiModel by mutableStateOf(prefs.getString("ai_model", "").orEmpty())
        private set
    /** Состояние ИИ-задачи живёт здесь, а не на странице: уход с экрана её не обрывает и не теряет результат. */
    var aiBusy by mutableStateOf(false)
        private set
    var aiStatus by mutableStateOf("")
        private set
    private var aiJob: kotlinx.coroutines.Job? = null
    private val aiScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)

    fun aiCancel() { aiJob?.cancel(); aiJob = null; aiBusy = false; aiStatus = "Остановлено" }

    /** Рисунок по описанию: запрос -> SVG -> новый проект. Идёт в фоне, по готовности показывает тост. */
    fun aiDraw(prompt: String) {
        if (aiBusy) return
        aiBusy = true; aiStatus = "Отправляю запрос..."
        val name = prompt.take(32)
        aiJob = aiScope.launch {
            fun toast(t: String) = android.widget.Toast.makeText(appContext, t, android.widget.Toast.LENGTH_LONG).show()
            try {
                val r = github.qwenz.vexel.data.ai.AiClient.chatStream(aiBase, aiKey, aiModel, github.qwenz.vexel.data.ai.AiClient.SVG_SYSTEM, prompt) { n, answering ->
                    aiStatus = if (answering) "Модель рисует: $n симв." else "Модель думает: $n симв."
                }
                val svg = r.getOrNull()?.let { github.qwenz.vexel.data.ai.AiClient.extractSvg(it) }
                if (svg == null) { aiStatus = r.exceptionOrNull()?.message ?: "Модель не вернула SVG"; toast(aiStatus) }
                else {
                    val made = withContext(Dispatchers.Default) { runCatching { github.qwenz.vexel.render.SvgImport.toProject(svg.toByteArray(), name) }.getOrNull() }
                    if (made == null || made.second.nodes.isEmpty()) { aiStatus = "Не удалось разобрать рисунок"; toast(aiStatus) }
                    else { importProject(made.first); aiStatus = "Готово: ${made.first.name}"; toast("Проект «${made.first.name}» добавлен") }
                }
            } finally { aiBusy = false }
        }
    }

    fun updateAi(base: String = aiBase, key: String = aiKey, model: String = aiModel) {
        aiBase = base; aiKey = key; aiModel = model
        prefs.edit().putString("ai_base", base).putString("ai_key", key).putString("ai_model", model).apply()
    }

    /** Единый стиль интерфейса: 0 - Vexel (свой), 1 - Material 3, 2 - iOS. Внутри сводится к прежним флагам [UiStyle.ios] и [UiStyle.clean]. */
    val appStyle: Int get() = if (uiStyle == 1) 2 else if (cleanUi) 1 else 0
    fun updateAppStyle(s: Int) { updateUiStyle(if (s == 2) 1 else 0); updateCleanUi(s == 1) }

    /** Новая панель свойств: вкладки вместо длинного списка. */
    var newProps by mutableStateOf(prefs.getBoolean("new_props", true).also { github.qwenz.vexel.ui.common.UiStyle.newProps = it })
        private set
    /** Иконки интерфейса: false - прежние (нарисованы кодом), true - скруглённый набор из assets/ui/icons.json. */
    var assetIcons by mutableStateOf(prefs.getBoolean("msym_icons", true).also { github.qwenz.vexel.ui.common.UiIcons.useAssets = it })
    fun updateAssetIcons(on: Boolean) { assetIcons = on; github.qwenz.vexel.ui.common.UiIcons.useAssets = on; prefs.edit().putBoolean("msym_icons", on).apply() }
    var expExport by mutableStateOf(prefs.getBoolean("exp_export", false).also { github.qwenz.vexel.render.ExportTuning.experimental = it })
    var rustExport by mutableStateOf(prefs.getBoolean("rust_export", false).also { github.qwenz.vexel.render.NativeExport.wanted = it })
    var surfaceExport by mutableStateOf(prefs.getBoolean("surface_export", false).also { github.qwenz.vexel.render.ExportTuning.surface = it })
    fun updateSurfaceExport(on: Boolean) { surfaceExport = on; github.qwenz.vexel.render.ExportTuning.surface = on; prefs.edit().putBoolean("surface_export", on).apply() }
    var halfBlur by mutableStateOf(prefs.getBoolean("half_blur", false).also { github.qwenz.vexel.render.ExportTuning.halfBlur = it })
    fun updateHalfBlur(on: Boolean) { halfBlur = on; github.qwenz.vexel.render.ExportTuning.halfBlur = on; prefs.edit().putBoolean("half_blur", on).apply() }
    fun updateExpExport(on: Boolean) { expExport = on; github.qwenz.vexel.render.ExportTuning.experimental = on; prefs.edit().putBoolean("exp_export", on).apply() }
    fun updateRustExport(on: Boolean) { rustExport = on; github.qwenz.vexel.render.NativeExport.wanted = on; prefs.edit().putBoolean("rust_export", on).apply() }
    fun updateNewProps(on: Boolean) { newProps = on; github.qwenz.vexel.ui.common.UiStyle.newProps = on; prefs.edit().putBoolean("new_props", on).apply() }
    /** Размер новой панели свойств: false - компактная, true - большая. */
    var bigProps by mutableStateOf(prefs.getBoolean("big_props", false).also { github.qwenz.vexel.ui.common.UiStyle.bigProps = it })
        private set
    fun updateBigProps(on: Boolean) { bigProps = on; github.qwenz.vexel.ui.common.UiStyle.bigProps = on; prefs.edit().putBoolean("big_props", on).apply() }

    /** Красный акцент новогодней темы (можно выключить и оставить свой акцент). */
    var nyAccent by mutableStateOf(prefs.getBoolean("ny_accent", true))
        private set
    fun updateNyAccent(on: Boolean) { nyAccent = on; prefs.edit().putBoolean("ny_accent", on).apply() }

    /** Скрыть системные панели (статус-бар и навигацию): появляются при свайпе от края. */
    var hideBars by mutableStateOf(prefs.getBoolean("hide_bars", false))
        private set
    fun updateHideBars(on: Boolean) { hideBars = on; prefs.edit().putBoolean("hide_bars", on).apply() }

    /** Ориентация приложения: 0 - как в системе, 1 - портретная, 2 - альбомная, 3 - по датчику. */
    var orientation by mutableIntStateOf(prefs.getInt("orientation", 0))
        private set
    fun updateOrientation(m: Int) { orientation = m; prefs.edit().putInt("orientation", m).apply() }

    /** Исполнение 'жидкого стекла' в слоях: 0 - авто, 1 - шейдер (Android 13+), 2 - упрощённое. */
    var liquidMode by mutableIntStateOf(prefs.getInt("liquid_mode", 0).also { github.qwenz.vexel.render.LiquidGlass.mode = it })
        private set
    fun updateLiquidMode(m: Int) { liquidMode = m; github.qwenz.vexel.render.LiquidGlass.mode = m; prefs.edit().putInt("liquid_mode", m).apply() }

    fun updateDynamicColor(on: Boolean) { updateAccent(if (on) 1 else 0) }

    suspend fun load() {
        if (loaded) return
        val files = withContext(Dispatchers.IO) { store.files() }
        if (files.isEmpty() && !prefs.getBoolean("seeded", false)) {
            val demo = withContext(Dispatchers.IO) {
                Samples.welcome().also { store.save(it); prefs.edit().putBoolean("seeded", true).apply() }
            }
            projects.clear(); projects.add(demo)
            loaded = true
            return
        }
        // Проекты разбираются параллельно и появляются в списке по мере готовности (самые свежие первыми):
        // раньше список ждал, пока по одному прочитаются все файлы, а тяжёлые проекты (с иконками) читаются долго.
        kotlinx.coroutines.coroutineScope {
            val jobs = files.map { f -> async(Dispatchers.Default) { store.read(f) } }
            projects.clear()
            for (j in jobs) {
                j.await()?.let { p -> if (projects.none { it.id == p.id }) projects.add(p) }
                if (!loaded) loaded = true
            }
            if (jobs.isEmpty()) loaded = true
        }
        projects.sortByDescending { it.updated }
        loaded = true
    }

    private fun put(p: Project) {
        val i = projects.indexOfFirst { it.id == p.id }
        if (i >= 0) projects[i] = p else projects.add(0, p)
    }

    fun create(name: String, w: Float, h: Float, tone: Tone = Tone.Baseline, template: ProjectTemplate? = null) {
        val now = System.currentTimeMillis()
        val title = name.trim().ifEmpty { template?.name ?: tr("untitled") }
        val p = template?.toProject(title, tone, now)
            ?: Project(newId(), title, w, h, tone.color(Tok.SURFACE), emptyList(), now, now, tone, Tok.SURFACE)
        put(p); store.save(p)
        open(p)
    }

    fun open(p: Project) { editor = EditorState(projects.firstOrNull { it.id == p.id } ?: p) }

    fun close() { flush(); editor = null }

    /** Синхронное сохранение (уход в фон, закрытие редактора). */
    fun flush() {
        val e = editor ?: return
        if (e.rev == 0) return
        val p = e.toProject(); put(p); store.save(p)
    }

    /** Автосохранение из редактора: запись на IO-потоке. */
    suspend fun saveEditor() {
        val e = editor ?: return
        val p = e.toProject()
        put(p)
        withContext(Dispatchers.IO) { store.save(p) }
    }

    /** Версии открытого проекта для отката (время, файл). */
    fun versionsOfEditor(): List<Pair<Long, java.io.File>> = editor?.let { store.versions(it.id) }.orEmpty()

    /** Читает версию из файла; null - файл не открылся. */
    fun readVersion(f: java.io.File): github.qwenz.vexel.data.Project? = store.read(f)

    /** Добавляет импортированный проект (из .qwel) в список. */
    fun importProject(p: Project) { put(p); store.save(p) }

    fun rename(id: String, name: String) {
        val p = projects.firstOrNull { it.id == id } ?: return
        val np = p.copy(name = name.trim().ifEmpty { p.name }, updated = System.currentTimeMillis())
        put(np); store.save(np)
    }

    fun duplicate(id: String) {
        val p = projects.firstOrNull { it.id == id } ?: return
        val now = System.currentTimeMillis()
        val copy = p.copy(id = newId(), name = p.name + tr("copy_suffix"), created = now, updated = now)
        put(copy); store.save(copy)
    }

    fun delete(id: String) {
        projects.removeAll { it.id == id }
        store.delete(id)
        if (id in pinned) togglePin(id)
        // чистим картинки, на которые больше не ссылается ничто: проекты (все экраны и версии), буфер и свои компоненты.
        // Список берётся из файлов на диске: проекты в памяти могут ещё не все загрузиться
        val inMemory = projects.flatMap { p -> p.nodes + p.pages.flatMap { it.nodes } }.map { it.asset }
        Assets.cleanup(store.referencedAssets() + inMemory + github.qwenz.vexel.data.Library.assets())
    }
}
