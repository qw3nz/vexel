package github.qwenz.vexel

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import github.qwenz.vexel.render.Assets
import github.qwenz.vexel.render.Fonts
import github.qwenz.vexel.render.installTextMetrics
import github.qwenz.vexel.ui.editor.EditorScreen
import github.qwenz.vexel.ui.projects.ProjectsScreen
import github.qwenz.vexel.ui.theme.Motion
import github.qwenz.vexel.ui.theme.QwelTheme
import github.qwenz.vexel.ui.theme.isDarkMode

class MainActivity : ComponentActivity() {
    private lateinit var controller: AppController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        github.qwenz.vexel.i18n.I18n.init(applicationContext)
        Assets.init(applicationContext)
        Fonts.init(applicationContext)
        github.qwenz.vexel.render.IconLibrary.init(applicationContext)
        installTextMetrics()
        controller = AppController(applicationContext)
        warmUpFonts(controller.uiFont)
        setContent { QwelRoot(controller) }
        github.qwenz.vexel.ui.common.WinCursor.attach(this)
    }

    // Шрифт интерфейса (несколько OTF по 600 КБ) иначе читается на главном потоке в первом кадре: грузим заранее в фоне.
    // Кэш шрифтов у Compose общий, поэтому первый кадр берёт уже готовое. Если не сработает, ничего не ломается.
    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    private fun warmUpFonts(family: String) {
        if (family.isEmpty()) return
        val ctx = applicationContext
        Thread({
            runCatching {
                val fam = github.qwenz.vexel.render.Fonts.uiFamily(family) ?: return@runCatching
                val resolver = androidx.compose.ui.text.font.createFontFamilyResolver(ctx)
                kotlinx.coroutines.runBlocking { resolver.preload(fam) }
            }
        }, "fonts-warmup").start()
    }

    private var panicOk = false
    private var panicT0 = 0L
    private var panicLast = 0L
    private val panicStart = FloatArray(4)

    /** Экстренный выход из смешнявок: два раза подряд быстро тапнуть двумя пальцами. Касания не перехватываются. */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        try {
            val slop = 24f * resources.displayMetrics.density
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                    if (ev.pointerCount == 2) {
                        panicOk = true; panicT0 = ev.eventTime
                        for (i in 0..1) { panicStart[i * 2] = ev.getX(i); panicStart[i * 2 + 1] = ev.getY(i) }
                    } else panicOk = false
                }
                android.view.MotionEvent.ACTION_MOVE -> if (panicOk && ev.pointerCount == 2) {
                    for (i in 0..1) {
                        if (kotlin.math.abs(ev.getX(i) - panicStart[i * 2]) > slop || kotlin.math.abs(ev.getY(i) - panicStart[i * 2 + 1]) > slop) panicOk = false
                    }
                }
                android.view.MotionEvent.ACTION_POINTER_UP -> {
                    if (panicOk && ev.pointerCount == 2 && ev.eventTime - panicT0 < 300) {
                        if (!controller.panicReady) panicLast = 0L
                        else if (ev.eventTime - panicLast < 800) {
                            panicLast = 0L
                            controller.panicOff()
                            android.widget.Toast.makeText(this, github.qwenz.vexel.i18n.tr("panic_done"), android.widget.Toast.LENGTH_SHORT).show()
                        } else panicLast = ev.eventTime
                    }
                    panicOk = false
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> panicOk = false
            }
        } catch (_: Throwable) {
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        requestMaxRefreshRate()
    }

    // Без этого многие телефоны держат приложение на 60 Гц, и анимации выглядят рваными
    private fun requestMaxRefreshRate() {
        try {
            val disp = if (android.os.Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            if (disp == null) return
            val cur = disp.mode
            val best = disp.supportedModes
                .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
                .maxByOrNull { it.refreshRate } ?: return
            val lp = window.attributes
            lp.preferredDisplayModeId = best.modeId
            lp.preferredRefreshRate = best.refreshRate
            window.attributes = lp
        } catch (_: Throwable) {
        }
    }

    override fun onPause() {
        super.onPause()
        controller.flush()
    }
}

@Composable
fun QwelRoot(controller: AppController) {
    // Glasmio (лаборатория): всё приложение живёт внутри его темы, SF Symbols и хоста стекла, только в стиле iOS
    val glasmio = controller.uiStyle == 1 && controller.labGlasmio
    val dark = isDarkMode(if (controller.terminal || controller.linux) 2 else controller.themeMode, isSystemInDarkTheme())
    if (!glasmio) { QwelRootBody(controller); return }
    io.github.neoruaa.glasmio.core.GlasmioTheme(isDark = dark) {
        io.github.neoruaa.glasmio.icons.GlasmioIconProvider {
            io.github.neoruaa.glasmio.glass.GlasmioBackdropHost(
                sampledColor = io.github.neoruaa.glasmio.core.GlasmioTheme.colors.groupedBackground,
                modifier = Modifier.fillMaxSize(),
            ) {
                // своё iOS-меню правки, выделение и лупа у полей ввода
                io.github.neoruaa.glasmio.ui.GlasmioTextSelectionHost(Modifier.fillMaxSize()) { QwelRootBody(controller) }
            }
        }
    }
}

@Composable
private fun QwelRootBody(controller: AppController) {
    QwelTheme(
        if (controller.terminal) 3 else if (controller.linux) 2 else controller.themeMode,
        if (controller.terminal || controller.linux || (controller.newYear && controller.nyAccent)) 2 else controller.accent,
        if (controller.terminal) 0xFF33FF66.toInt() else if (controller.linux) 0xFF1793D1.toInt() else if (controller.newYear && controller.nyAccent) 0xFFD32F2F.toInt() else controller.accentSeed,
        controller.uiFont, controller.uiStyle == 1, mono = controller.linux || controller.terminal, flat = controller.terminal,
        clean = controller.cleanUi && controller.uiStyle != 1,
    ) {
        val dark = isDarkMode(if (controller.terminal || controller.linux) 2 else controller.themeMode, isSystemInDarkTheme())
        val activity = LocalContext.current as ComponentActivity
        DisposableEffect(dark) {
            val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
            activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            onDispose {}
        }
        LaunchedEffect(Unit) { controller.load() }
        // системные панели и ориентация из настроек
        LaunchedEffect(controller.hideBars) {
            val c = androidx.core.view.WindowInsetsControllerCompat(activity.window, activity.window.decorView)
            if (controller.hideBars) {
                c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            } else c.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
        LaunchedEffect(controller.orientation) {
            activity.requestedOrientation = when (controller.orientation) {
                1 -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                2 -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                3 -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                else -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        LaunchedEffect(controller.win11, controller.winCursor) { github.qwenz.vexel.ui.common.WinCursor.enable(controller.win11 && controller.winCursor) }
        if (github.qwenz.vexel.ui.common.TikTok.on) github.qwenz.vexel.ui.common.TikTokTicker()

        // Surface задаёт цвет содержимого по умолчанию - без него текст на тёмной теме остаётся чёрным
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxSize()) {
        // дыры от тараканов вырезаются только из самого приложения, а не из тараканов и окон поверх
        Box(Modifier.fillMaxSize().then(if (controller.bugs) github.qwenz.vexel.ui.projects.bugBites() else Modifier)) {
        AnimatedContent(
            targetState = controller.editor,
            transitionSpec = {
                val ios = github.qwenz.vexel.ui.common.UiStyle.ios
                val open = targetState != null
                val m3 = github.qwenz.vexel.ui.common.UiStyle.modern
                val t = if (ios) {
                    // iOS: проект открывается как push - редактор выезжает справа, список сдвигается влево; назад - наоборот
                    (if (open) github.qwenz.vexel.ui.theme.IosMotion.pushIn() else github.qwenz.vexel.ui.theme.IosMotion.underIn()) togetherWith
                        (if (open) github.qwenz.vexel.ui.theme.IosMotion.underOut() else github.qwenz.vexel.ui.theme.IosMotion.pushOut())
                } else if (m3) {
                    // Material 3: переход верхнего уровня - быстрый fade (top-level transition), без масштабирования
                    (fadeIn(Motion.enter<Float>())) togetherWith (fadeOut(Motion.exit<Float>()))
                } else if (open) {
                    // открытие проекта: редактор вырастает поверх списка
                    (fadeIn(Motion.effects()) + scaleIn(Motion.spatial(), initialScale = 0.92f)) togetherWith
                        (fadeOut(Motion.effects()) + scaleOut(Motion.spatial(), targetScale = 1.04f))
                } else {
                    // назад: редактор уходит вглубь, список возвращается
                    (fadeIn(Motion.effects()) + scaleIn(Motion.spatial(), initialScale = 1.04f)) togetherWith
                        (fadeOut(Motion.effects()) + scaleOut(Motion.spatial(), targetScale = 0.92f))
                }
                t.targetContentZIndex = if (ios) (if (open) 1f else -1f) else if (open) 1f else 0f
                t
            },
            label = "screens",
        ) { editor ->
            if (editor == null) ProjectsScreen(controller) { controller.open(it) }
            else EditorScreen(editor, controller) { controller.close() }
        }
        }
        if (controller.pets > 0) github.qwenz.vexel.ui.projects.ManulPets(controller.pets)
        if (controller.cookies > 0) github.qwenz.vexel.ui.projects.CookiePets(controller.cookies)
        github.qwenz.vexel.ui.projects.FunOverlays(controller)
        github.qwenz.vexel.ui.common.SeasonOverlays()
        github.qwenz.vexel.ui.common.EggOverlays()
        if (controller.showTutorial) github.qwenz.vexel.ui.editor.TutorialFlow(controller)
        else github.qwenz.vexel.ui.common.NewsScreen(controller)
        }
        }
    }
}
