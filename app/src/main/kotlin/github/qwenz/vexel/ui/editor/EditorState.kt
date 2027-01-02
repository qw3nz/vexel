package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.anim.setColorAt
import github.qwenz.vexel.anim.valueAt
import github.qwenz.vexel.i18n.tr

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntSize
import github.qwenz.vexel.data.AlignMode
import github.qwenz.vexel.data.Layouts
import github.qwenz.vexel.data.AlignTo
import github.qwenz.vexel.data.Axis
import github.qwenz.vexel.data.Box
import github.qwenz.vexel.data.Clip
import github.qwenz.vexel.data.DesignCheck
import github.qwenz.vexel.data.Library
import github.qwenz.vexel.data.ProjectColors
import github.qwenz.vexel.data.Echo
import github.qwenz.vexel.data.EchoParams
import github.qwenz.vexel.data.MatchDim
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.levels
import github.qwenz.vexel.data.topGroup
import github.qwenz.vexel.data.Page
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.withTextSize
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.ProjectStyle
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.data.withTone
import github.qwenz.vexel.data.alignNodes
import github.qwenz.vexel.data.boundsOf
import github.qwenz.vexel.data.distributeNodes
import github.qwenz.vexel.data.matchSize
import github.qwenz.vexel.data.newId
import androidx.compose.ui.graphics.asImageBitmap
import github.qwenz.vexel.render.BoolOp
import github.qwenz.vexel.render.applyBoolOp
import github.qwenz.vexel.render.blendNodes
import github.qwenz.vexel.shapes.ShapeLibrary
import kotlin.math.min

/** Всё состояние открытого проекта: слои, выделение, вьюпорт, история. */
data class MotionKeyRef(val trackId: String, val index: Int)

class EditorState(initial: Project) {
    val id: String = initial.id
    val created: Long = initial.created

    var name by mutableStateOf(initial.name)
    var width by mutableFloatStateOf(initial.width)
    var height by mutableFloatStateOf(initial.height)
    var background by mutableIntStateOf(initial.background)
    var nodes by mutableStateOf(initial.nodes)
    /** Тон проекта и токен фона (-1 - фон обычного цвета). */
    var tone by mutableStateOf(initial.tone)
    // --- режим 'Играть': временное состояние компонентов, в проект попадает только то, что осталось выставленным
    var play by mutableStateOf(false)
    val playTarget = androidx.compose.runtime.mutableStateMapOf<String, Float>()
    val playShown = androidx.compose.runtime.mutableStateMapOf<String, Float>()
    /** Навигация Material 3: группа -> (прежний пункт, доля раскрытия индикатора на новом). */
    val playGrow = androidx.compose.runtime.mutableStateMapOf<String, Pair<Int, Float>>()
    val playKind = HashMap<String, String>()
    var playTime by mutableStateOf(0f)
    /** Тянучее стекло: смещение пальца от центра слоя (документ) и скорость возврата; удерживаемые слои. */
    val playPull = androidx.compose.runtime.mutableStateMapOf<String, Pair<Float, Float>>()
    val playPullV = HashMap<String, Pair<Float, Float>>()
    val playHold = HashSet<String>()
    /** Нажатие на стеклянные вкладки: цель (0/1) и показанное значение 0..1. */
    val playPressT = HashMap<String, Float>()
    val playPress = androidx.compose.runtime.mutableStateMapOf<String, Float>()
    var playHasSpin = false
    /** Скорость перехода стеклянных вкладок (пунктов за кадр) - по ней индикатор тянется. */
    val playVel = androidx.compose.runtime.mutableStateMapOf<String, Float>()
    /** Группы, у которых палец уже отпущен: нажатие (линза) снимется, когда индикатор доедет до цели. */
    val playRelease = HashSet<String>()
    /** 'Заморозка': после отпускания всё остаётся в состоянии нажатия/перетягивания, как на экране. */
    var playFreeze by mutableStateOf(false)

    // --- запись превью приложения: каждый кадр игры (слои как на экране + кружок касания) складывается в список, потом кодируется в MP4
    var recording by mutableStateOf(false)
    val recFrames = ArrayList<List<Node>>()
    var recTouch by mutableStateOf<Offset?>(null)
    var recDialog by mutableStateOf(false)
    var recSeconds by mutableStateOf(0f)
    private var recKeep = false

    /** Слои так, как они сейчас показаны в игре (с учётом состояний компонентов). */
    fun shownNodes(): List<Node> = if (!play && motionOn && !motion.isEmpty) github.qwenz.vexel.data.PlayMode.withBasePress(motionFrame(motionTime), tone) else if (!play) github.qwenz.vexel.data.PlayMode.withBasePress(nodes, tone) else github.qwenz.vexel.data.PlayMode.apply(if (motion.isEmpty) nodes else motionFrame(motionTime), playShown, tone, playTime, playPull, playPress, playVel, playGrow)
        .let { l -> if (playVis.isEmpty() && playAppear.isEmpty()) l else l.map { n ->
            val ap = playAppear[n.id]
            if (ap != null) github.qwenz.vexel.data.AppearAnim.apply(n, ap) else playVis[n.id]?.let { v -> n.copy(visible = v) } ?: n
        } }

    fun startRec() { recFrames.clear(); github.qwenz.vexel.render.Assets.clearMemory(); recSeconds = 0f; recTouch = null; recording = true }
    fun stopRec() { recording = false; recTouch = null; if (recFrames.size >= 6) recDialog = true else recFrames.clear() }

    private var lastTouch: Offset? = null
    private var touchFade = 0

    fun captureFrame(base: List<Node> = shownNodes()) {
        val tp = recTouch
        // точка касания не пропадает мгновенно: после отпускания она ещё ~0.3 с гаснет, быстрый тап в видео виден
        val dot: Node? = if (tp != null) { lastTouch = tp; touchFade = 9; touchDot(tp, 1f) }
        else if (touchFade > 0) { touchFade--; lastTouch?.let { touchDot(it, touchFade / 9f) } } else null
        // во время эффекта перехода экранов в кадр кладётся готовая картинка перехода, а не слои
        val fx = playFx
        val shown: List<Node> = if (fx != null) runCatching {
            github.qwenz.vexel.render.Transitions.render(fx.id, fx.a, fx.b, playFxT.coerceIn(0f, 1f), fx.out, background)
            val copy = android.graphics.Bitmap.createBitmap(fx.out)
            val name = "fx_" + newId()
            github.qwenz.vexel.render.Assets.putMemory(name, copy.asImageBitmap())
            listOf(Node(newId(), NodeKind.IMAGE, "fx", 0f, 0f, width, height, asset = name))
        }.getOrDefault(base) else base
        recFrames.add(if (dot == null) shown else shown + dot)
        recSeconds = recFrames.size / 30f
    }

    private fun touchDot(p: Offset, a: Float = 1f): Node {
        val r = (maxOf(width, height) * 0.028f).coerceIn(10f, 40f)
        return Node(newId(), NodeKind.ELLIPSE, "touch", p.x - r, p.y - r, 2 * r, 2 * r, fill = 0x66808080, stroke = 0xCCFFFFFF.toInt(), strokeWidth = r * 0.08f,
            shadowBlur = r * 0.3f, shadowDy = 1f, shadowColor = 0x33000000, opacity = a)
    }

    /** Снять заморозку: удержания отпускаются, вкладки доезжают до ближайшего пункта. */
    fun playUnfreeze() {
        playFreeze = false
        for (g in playHold.toList()) { playHold.remove(g); if (playKind[g] == "press") playTarget[g] = 0f }
        for (g in playPressT.keys.toList()) playRelease += g
        for ((g, k) in playKind) if (k == "pick") playTarget[g] = Math.round(playTarget[g] ?: 0f).toFloat()
    }

    fun startPlay() {
        clearSelection()
        playTarget.clear(); playShown.clear(); playGrow.clear(); playKind.clear(); playTime = 0f
        playPull.clear(); playPullV.clear(); playHold.clear(); playPressT.clear(); playPress.clear()
        playVel.clear(); playRelease.clear(); playFreeze = false
        if (!recKeep) { recording = false; recTouch = null }
        playAppear.clear(); playAppearV.clear()
        motionOn = false; motionTime = 0f; motionPlaying = motion.tracks.isNotEmpty()
        for (w in github.qwenz.vexel.data.PlayMode.widgets(nodes)) {
            val v = github.qwenz.vexel.data.PlayMode.initial(w)
            playTarget[w.group] = v; playShown[w.group] = v
            playKind[w.group] = if (github.qwenz.vexel.data.PlayMode.isStandardNav(w)) "nav" else w.kind
        }
        // появление при входе на экран: слои с анимацией стартуют «скрытыми» и въезжают пружиной
        for (n in nodes) if (n.visible && n.appear != 0) { playAppear[n.id] = 0f; playAppearV[n.id] = 0f }
        playHasSpin = playKind.values.any { it == "spin" }
        playVis.clear()
        play = true
    }

    /** Выход из режима: то, что выставили в игре (слайдеры, переключатели, выбор), остаётся в проекте одним шагом отмены. */
    fun stopPlay() {
        if (recording && !recKeep) stopRec()
        val pm = github.qwenz.vexel.data.PlayMode
        val ws = pm.widgets(nodes).associateBy { it.group }
        val touched = HashMap(playTarget.mapValues { (g, v) -> if (playKind[g] == "pick") Math.round(v).toFloat() else v }.filter { (g, v) ->
            ws[g]?.let { pm.persistent(it) && kotlin.math.abs(pm.initial(it) - v) > 0.001f } == true
        })
        // заморозка: состояние нажатия (линза, раздутая панель) остаётся в проекте как нарисованное
        val frozen = if (playFreeze) playPress.filter { (g, p) -> p > 0.05f && ws[g]?.let { pm.isGlassPick(it) } == true }.keys.toSet() else emptySet()
        for (g in frozen) touched[g] = playShown[g] ?: playTarget[g] ?: 0f
        val baked = pm.apply(nodes, touched, tone)
        // заморозка: нажатие запоминается в роли индикатора ('pick:ind/g@80'), геометрия не меняется - вкладки остаются живыми
        val final = if (frozen.isEmpty()) baked else baked.map { n ->
            val g = n.group
            if (g in frozen && pm.glassBase(n.widget) != null) n.copy(widget = "pick:ind/g@" + Math.round((playPress[g] ?: 1f).coerceIn(0f, 1f) * 100)) else n
        }
        val changed = final != nodes
        motionPlaying = false
        play = false; playTarget.clear(); playShown.clear(); playGrow.clear(); playKind.clear(); playVis.clear(); playAppear.clear(); playAppearV.clear()
        playFreeze = false; playPress.clear(); playPressT.clear(); playRelease.clear(); playVel.clear()
        if (changed) edit(null) { final }
    }

    /** Слои, которые в игре показали или скрыли действием "показать/скрыть слой": id -> виден ли. */
    val playVis = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    /** Слои, которые сейчас появляются или исчезают: id -> стадия 0..1 (пружина), см. [github.qwenz.vexel.data.AppearAnim]. */
    val playAppear = androidx.compose.runtime.mutableStateMapOf<String, Float>()
    private val playAppearV = HashMap<String, Float>()

    fun playAppearStep(dt: Float) {
        if (playAppear.isEmpty() || playFreeze) return
        for (id in playAppear.keys.toList()) {
            val n = nodes.firstOrNull { it.id == id }
            if (n == null) { playAppear.remove(id); playAppearV.remove(id); continue }
            val target = if (playShown(n)) 1f else 0f
            val s = floatArrayOf(playAppear[id] ?: target, playAppearV[id] ?: 0f)
            github.qwenz.vexel.data.AppearAnim.step(s, target, n.appearSpring, dt)
            if (kotlin.math.abs(s[0] - target) < 0.002f && kotlin.math.abs(s[1]) < 0.02f) { playAppear.remove(id); playAppearV.remove(id) }
            else { playAppear[id] = s[0]; playAppearV[id] = s[1] }
        }
    }
    private val playBack = ArrayList<Int>()
    /** Ссылка, которую действие просит открыть; экран открывает её и обнуляет. */
    var playUrl by mutableStateOf<String?>(null)

    fun playShown(n: Node): Boolean = playVis[n.id] ?: n.visible

    /** Выполняет действие слоя [n] по нажатию в режиме "Играть". */
    fun playAction(n: Node) {
        val a = n.action
        when {
            a.startsWith("goto:") -> {
                val i = pagesWithCurrent().indexOfFirst { it.id == a.substringAfter(':') }
                if (i >= 0 && i != activePage) { playBack.add(activePage); playGoto(i) }
            }
            a == "back" -> playBack.removeLastOrNull()?.let { playGoto(it) }
            a.startsWith("toggle:") -> {
                val id = a.substringAfter(':')
                val tn = nodes.firstOrNull { it.id == id } ?: return
                val cur = playVis[id] ?: tn.visible
                // слой с настроенным появлением не прыгает, а плавно появляется или исчезает с места, где остановился
                if (tn.appear != 0 && id !in playAppear) { playAppear[id] = if (cur) 1f else 0f; playAppearV[id] = 0f }
                playVis[id] = !cur
            }
            a.startsWith("url:") -> playUrl = a.substringAfter(':').trim().takeIf { it.isNotEmpty() }
        }
    }

    /** Переход на другой экран внутри игры: состояние, выставленное в игре, сохраняется как при выходе, дальше игра продолжается. */
    private fun playGoto(i: Int) {
        // эффект перехода (как у видео): снимок уходящего экрана до переключения и приходящего после
        val pg = pages.getOrNull(activePage)
        val fxId = pg?.transition.orEmpty()
        val fxMs = pg?.transitionMs?.takeIf { it > 0 } ?: 450
        val from = if (fxId.isNotEmpty() && !github.qwenz.vexel.render.Transitions.isMorph(fxId) && i != activePage) snapshotScreen() else null
        // запись при переходе между экранами продолжается: останавливает её только сам пользователь
        recKeep = true
        try { stopPlay(); switchPage(i); startPlay() } finally { recKeep = false }
        if (from != null) snapshotScreen()?.let { playFx = PlayFx(from, it, fxId, fxMs.toFloat()); playFxT = 0f }
    }

    /** Картинка перехода между экранами в игре: [a] уходящий экран, [b] приходящий, [ms] длительность. */
    class PlayFx(val a: android.graphics.Bitmap, val b: android.graphics.Bitmap, val id: String, val ms: Float) {
        val out: android.graphics.Bitmap = android.graphics.Bitmap.createBitmap(a.width, a.height, android.graphics.Bitmap.Config.ARGB_8888)
    }
    var playFx by mutableStateOf<PlayFx?>(null)
        private set
    var playFxT by androidx.compose.runtime.mutableFloatStateOf(0f)
        private set

    fun playFxStep(dtSec: Float) {
        val fx = playFx ?: return
        playFxT += dtSec * 1000f / fx.ms
        if (playFxT >= 1f) { playFx = null; playFxT = 0f }
    }

    private fun snapshotScreen(): android.graphics.Bitmap? = runCatching {
        val k = minOf(1f, 720f / maxOf(width, height))
        val w = (width * k).toInt().coerceAtLeast(1); val h = (height * k).toInt().coerceAtLeast(1)
        val px = github.qwenz.vexel.render.renderFrameArgb(motionBase(), shownNodes(), w, h)
        android.graphics.Bitmap.createBitmap(px.copyOf(), w, h, android.graphics.Bitmap.Config.ARGB_8888)
    }.getOrNull()

    fun playSlide(group: String, v: Float) { playTarget[group] = v; playShown[group] = v }

    /** Свайп по выбору пункта (вкладки, карусель): на соседний пункт. */
    fun playSwipe(w: github.qwenz.vexel.data.PlayMode.Widget, dir: Int) {
        if (w.kind != "pick") return
        val n = github.qwenz.vexel.data.PlayMode.pickCount(w)
        val cur = Math.round(playTarget[w.group] ?: 0f)
        playTarget[w.group] = (cur + dir).coerceIn(0, maxOf(n - 1, 0)).toFloat()
    }

    fun playTap(w: github.qwenz.vexel.data.PlayMode.Widget, x: Float, y: Float) {
        val g = w.group
        when (w.kind) {
            "pick" -> github.qwenz.vexel.data.PlayMode.pickHit(w, x, y)?.let { playTarget[g] = it.toFloat() }
            "counter" -> {
                val b = w.bounds ?: return
                val d = if (x < b.cx - b.w * 0.2f) -1 else if (x > b.cx + b.w * 0.2f) 1 else 0
                if (d != 0) playSlide(g, ((playTarget[g] ?: 0f) + d).coerceIn(0f, 99f))
            }
            "press" -> playTarget[g] = 1f
            "radio" -> {
                if ((playTarget[g] ?: 0f) > 0.5f) return
                playTarget[g] = 1f
                // радиокнопки в одном ряду или колонке образуют группу: включение одной выключает остальные
                val mine = w.bounds ?: return
                for (o in github.qwenz.vexel.data.PlayMode.widgets(nodes)) {
                    if (o.kind != "radio" || o.group == g) continue
                    val ob = o.bounds ?: continue
                    val sameRow = kotlin.math.abs(ob.cy - mine.cy) < 12f && kotlin.math.abs(ob.cx - mine.cx) < 240f
                    val sameCol = kotlin.math.abs(ob.cx - mine.cx) < 12f && kotlin.math.abs(ob.cy - mine.cy) < 240f
                    if (sameRow || sameCol) playTarget[o.group] = 0f
                }
            }
            else -> playToggle(g)
        }
    }

    fun playToggle(group: String) { playTarget[group] = if ((playTarget[group] ?: 0f) > 0.5f) 0f else 1f }


    var bgToken by mutableIntStateOf(initial.bgToken)

    /** Размер вставляемых компонентов: 0 - по холсту, иначе 1..4 раза. */
    var compScale by mutableIntStateOf(0)

    /** Во сколько раз увеличить компонент: на большом холсте (например 4K) заготовки в 'dp' были бы крошечными. */
    fun componentScaleFactor(): Float {
        if (compScale > 0) return compScale.toFloat()
        val side = minOf(width, height)
        return if (side < 600f) 1f else (Math.round(side / 400f * 4f) / 4f).coerceIn(1f, 12f)
    }

    /** Стекло в проекте (см. [Project.glassMode]); применяется сразу ко всему рендеру. */
    var glassMode by mutableIntStateOf(initial.glassMode.also { github.qwenz.vexel.render.LiquidGlass.projectMode = it })
        private set
    fun updateGlassMode(m: Int) { glassMode = m; github.qwenz.vexel.render.LiquidGlass.projectMode = m; touch() }

    /** Экраны проекта. Слои активного экрана живут в [nodes], а в списке его копия обновляется при смене экрана и сохранении. */
    var pages by mutableStateOf(
        if (initial.pages.size > 1) initial.pages else listOf(Page(newId(), tr("screen_n", 1), initial.nodes)),
    )
        private set
    var activePage by mutableIntStateOf(if (initial.pages.size > 1) initial.activePage.coerceIn(0, initial.pages.size - 1) else 0)
        private set

    /** Пипетка: пока не null, тап по холсту берёт цвет и отдаёт его сюда. */
    var eyedrop by mutableStateOf<((Int) -> Unit)?>(null)
    /** Снимок листа для пипетки; рисуется один раз, когда пипетка включена. */
    var eyedropImage by mutableStateOf<ImageBitmap?>(null)

    /** Цвет пикселя листа в точке документа ([x], [y]) или null, если точка вне листа или снимок ещё не готов. */
    fun sampleColor(x: Float, y: Float): Int? {
        val img = eyedropImage ?: return null
        if (x < 0f || y < 0f || x >= width || y >= height) return null
        val px = (x / width * img.width).toInt().coerceIn(0, img.width - 1)
        val py = (y / height * img.height).toInt().coerceIn(0, img.height - 1)
        return img.asAndroidBitmap().getPixel(px, py)
    }

    var selection by mutableStateOf<Set<String>>(emptySet())
    /** Инструмент «Выбор». Выключен - касания по холсту только двигают и масштабируют его, слои не выделяются и не сдвигаются. */
    var selectOn by mutableStateOf(true)
    /** Режим 'несколько': тап добавляет/убирает слой из выделения. */
    var multi by mutableStateOf(false)

    // вьюпорт: экран = pan + документ * scale (scale - пикселей на единицу документа)
    var scale by mutableFloatStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
    var viewSize by mutableStateOf(IntSize.Zero)
    var fitted = false

    /** Короткая подсказка поверх холста ('Отменено' и т. п.); сама исчезает через ~1 с. */
    var flash by mutableStateOf<String?>(null)
    var flashId by mutableIntStateOf(0)
    fun flashMessage(text: String) { flash = text; flashId++ }

    // --- перо: рисование контура прямо на холсте
    var penOn by mutableStateOf(false)
    val penPts = androidx.compose.runtime.mutableStateListOf<Offset>()
    var penSmooth by mutableStateOf(true)
    var penClosed by mutableStateOf(false)
    /** Карандаш: просто веди пальцем, линия сразу становится слоем. */
    var penFree by mutableStateOf(false)
    var penWidth by mutableFloatStateOf(4f)
    var penColor by mutableIntStateOf(0xFF000000.toInt())
    /** Ножницы-лассо: слой, который режут по обведённой линии. */
    var penCutId by mutableStateOf<String?>(null)
    fun startPen() { clearSelection(); penPts.clear(); penSmooth = true; penClosed = false; penFree = false; penCutId = null; penOn = true }
    fun startLasso(id: String) { penPts.clear(); penSmooth = true; penClosed = true; penFree = true; penCutId = id; penOn = true }
    fun cancelPen() { penOn = false; penPts.clear(); penCutId = null }

    var showGrid by mutableStateOf(true)
    var smartGuides by mutableStateOf(true)
    /** Что именно притягивает: края и центр листа, края и центры других слоёв (внутри общего переключателя [smartGuides]). */
    var snapSheetEdges by mutableStateOf(true)
    var snapSheetCenter by mutableStateOf(true)
    var snapObjEdges by mutableStateOf(true)
    var snapObjCenters by mutableStateOf(true)
    fun snapKinds() = github.qwenz.vexel.data.SnapKinds(snapSheetEdges, snapSheetCenter, snapObjEdges, snapObjCenters)
    var guidesX by mutableStateOf<List<Float>>(emptyList())
    var guidesY by mutableStateOf<List<Float>>(emptyList())

    /** Растёт при каждом изменении документа - по нему работает автосохранение. */
    var rev by mutableIntStateOf(0)
    var undoCount by mutableIntStateOf(0)
    var redoCount by mutableIntStateOf(0)

    /** Стиль проекта (см. [ProjectStyle]); задаётся из «Лаборатории». */
    var style by mutableStateOf(initial.style)

    private class Snap(
        val nodes: List<Node>, val w: Float, val h: Float, val bg: Int, val tone: Tone, val bgToken: Int, val style: String,
        /** Правка сразу всех экранов (смена стиля): id экрана -> (что на нём должно лежать сейчас, что вернуть). */
        val others: Map<String, Pair<List<Node>, List<Node>>> = emptyMap(),
    )
    private val undoStack = ArrayList<Snap>()
    private val redoStack = ArrayList<Snap>()
    private var lastKey: String? = null
    private var lastTime = 0L

    private fun snap(others: Map<String, Pair<List<Node>, List<Node>>> = emptyMap()) =
        Snap(nodes, width, height, background, tone, bgToken, style, others)

    /** Снимок для обратного действия: у правки всех экранов стороны меняются местами. */
    private fun inverse(s: Snap) = snap(s.others.mapValues { (_, v) -> v.second to v.first })

    /** Запись в историю. Одинаковый [key] в пределах ~1 c склеивается (слайдеры, поля). */
    private fun record(key: String?) {
        val now = System.currentTimeMillis()
        if (key == null || key != lastKey || now - lastTime > 1000) {
            undoStack.add(snap())
            if (undoStack.size > 100) undoStack.removeAt(0)
            redoStack.clear()
        }
        lastKey = key; lastTime = now
        undoCount = undoStack.size; redoCount = redoStack.size
    }

    fun touch() { rev++ }

    fun edit(key: String? = null, f: (List<Node>) -> List<Node>) {
        record(key); nodes = f(nodes); touch()
    }

    /** Правка компонента [group] из панели настроек: после неё компонент остаётся выделенным целиком. */
    fun editGroup(key: String, group: String, f: (List<Node>) -> List<Node>) {
        val next = f(nodes)
        if (next == nodes) return
        edit(key) { next }
        selection = nodes.filter { it.group == group && it.visible && !it.locked }.map { it.id }.toSet()
    }

    /** Начало жеста (перетаскивание/ресайз): одна запись в историю на весь жест. */
    fun beginGesture() { record(null) }

    /** Конец жеста: раскладки групп встают на места (слой, который перетащили, занимает своё место в Linear). Это часть той же записи отмены. */
    fun endGesture() {
        if (!Layouts.hasAny(nodes)) return
        val r = Layouts.relayoutAll(nodes)
        if (r != nodes) { nodes = r; touch() }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val s = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(inverse(s)); restore(s)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val s = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(inverse(s)); restore(s)
    }

    private fun restore(s: Snap) {
        nodes = s.nodes; width = s.w; height = s.h; background = s.bg; tone = s.tone; bgToken = s.bgToken; style = s.style
        // другие экраны возвращаются, только если их с тех пор не правили
        if (s.others.isNotEmpty()) pages = pages.mapIndexed { i, p ->
            val v = s.others[p.id]
            if (i != activePage && v != null && p.nodes == v.first) p.copy(nodes = v.second) else p
        }
        val ids = nodes.map { it.id }.toSet()
        selection = selection.filter { it in ids }.toSet()
        lastKey = null
        undoCount = undoStack.size; redoCount = redoStack.size
        touch()
    }

    // ------------------------------------------------------------ выделение

    /** Группа (компонент), внутрь которой 'вошли': в ней выбирается один объект, а не вся группа. */
    var enteredGroup by mutableStateOf<String?>(null)

    /** Единица выделения для слоя: слой целиком или вся группа на один уровень глубже той, в которую 'вошли'. */
    private fun unitOf(n: Node, entered: String?): List<Node> {
        val lv = n.levels
        if (lv.isEmpty()) return listOf(n)
        val at = if (entered == null) -1 else lv.indexOf(entered)
        val depth = at + 1
        if (depth >= lv.size) return listOf(n)
        val prefix = lv.subList(0, depth + 1)
        return nodes.filter { m -> m.levels.size > depth && m.levels.subList(0, depth + 1) == prefix }
    }

    private fun expand(ids: Set<String>, entered: String? = null): Set<String> {
        val out = HashSet<String>(ids)
        for (n in nodes) if (n.id in ids) unitOf(n, entered).forEach { out += it.id }
        return out
    }

    fun select(ids: Set<String>) {
        val eg = enteredGroup
        if (eg != null && ids.isNotEmpty() && nodes.filter { it.id in ids }.all { eg in it.levels }) {
            selection = expand(ids, eg); return
        }
        enteredGroup = null
        selection = expand(ids)
    }

    /** Выбрать один объект внутри группы/компонента (без расширения выделения на всю группу). */
    fun selectInside(id: String) {
        val n = nodes.firstOrNull { it.id == id } ?: return
        val lv = n.levels
        if (lv.isEmpty()) { enteredGroup = null; selection = setOf(id); return }
        // каждое следующее касание заходит на уровень глубже: группа в группе - слой
        val cur = enteredGroup?.let { lv.indexOf(it) } ?: -1
        val next = lv[minOf(cur + 1, lv.size - 1)]
        enteredGroup = next
        selection = unitOf(n, next).map { it.id }.toSet().ifEmpty { setOf(id) }
    }

    /** Выделение удержанием: долгое нажатие выбирает слой, дальше можно вести пальцем (добавлять слои) или рамкой по пустому месту. */
    var holdSelect by mutableStateOf(true)
    /** Рамка выделения в экранных координатах (пока идёт жест). */
    var marquee by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)

    fun clearSelection() { selection = emptySet(); enteredGroup = null }
    fun selectAll() { selection = nodes.filter { it.visible && !it.locked }.map { it.id }.toSet() }

    fun toggle(id: String) {
        val node = nodes.firstOrNull { it.id == id }
        val ids = if (node != null && enteredGroup != null && enteredGroup in node.levels) expand(setOf(id), enteredGroup) else expand(setOf(id))
        selection = if (ids.all { it in selection }) selection - ids else selection + ids
    }

    fun selectedNodes(): List<Node> = nodes.filter { it.id in selection }
    fun selectionBox(): Box? = boundsOf(selectedNodes())

    // ------------------------------------------------------------ вьюпорт

    fun toDoc(screen: Offset): Offset = (screen - pan) / scale
    fun toScreen(doc: Offset): Offset = doc * scale + pan

    fun zoomAt(factor: Float, focal: Offset) {
        val ns = (scale * factor).coerceIn(0.05f * density0, 16f * density0)
        val k = ns / scale
        pan = focal - (focal - pan) * k
        scale = ns
    }

    /** Базовая плотность (px на dp) - нужна для границ зума; выставляется канвасом. */
    var density0 = 1f

    fun fit(topInset: Float, bottomInset: Float, padding: Float) {
        if (viewSize.width == 0 || viewSize.height == 0) return
        val availW = viewSize.width - 2 * padding
        val availH = viewSize.height - topInset - bottomInset - 2 * padding
        if (availW <= 0 || availH <= 0) return
        val s = min(availW / width, availH / height)
        scale = s
        pan = Offset(
            (viewSize.width - width * s) / 2f,
            topInset + padding + (availH - height * s) / 2f,
        )
        fitted = true
    }

    /** Куда нужно сдвинуть (и при необходимости уменьшить) вид, чтобы выделенное целиком оказалось в полосе [top, bottom] экрана; null - уже видно. */
    fun revealTarget(top: Float, bottom: Float, margin: Float): Pair<Float, Offset>? {
        val b = selectionBox() ?: return null
        val avail = bottom - top - 2 * margin
        if (avail < 40f) return null
        val tl = toScreen(Offset(b.l, b.t)); val br = toScreen(Offset(b.r, b.b))
        if (tl.y >= top + margin * 0.5f && br.y <= bottom - margin * 0.5f) return null
        val s = if (br.y - tl.y > avail) scale * avail / (br.y - tl.y) else scale
        val mid = (top + bottom) / 2f
        val sx = (tl.x + br.x) / 2f
        return s to Offset(sx - b.cx * s, mid - b.cy * s)
    }

    fun viewCenterDoc(): Offset = toDoc(Offset(viewSize.width / 2f, viewSize.height / 2f))

    fun canvasBox() = Box(0f, 0f, width, height)

    // ------------------------------------------------------------ операции над слоями

    fun addNodes(list: List<Node>) {
        if (list.isEmpty()) return
        edit { it + list }
        select(list.map { it.id }.toSet())
    }

    /** Экраны из импорта становятся фреймами проекта. Пустой открытый экран занимается первым из них. */
    fun addScreens(screens: List<Pair<String, List<Node>>>) {
        val list = pagesWithCurrent().toMutableList()
        var rest = screens
        var open = -1
        if (nodes.isEmpty() && rest.isNotEmpty()) {
            list[activePage] = list[activePage].copy(name = rest[0].first, nodes = rest[0].second)
            open = activePage
            rest = rest.drop(1)
        }
        if (open < 0) open = list.size
        list.addAll(rest.map { Page(newId(), it.first, it.second) })
        if (open == activePage) {
            // открытый экран меняется на месте: это обычная правка, её можно отменить
            record(null)
            nodes = list[activePage].nodes
            pages = list
            selection = emptySet(); enteredGroup = null
            touch()
        } else loadPage(open, list)
    }

    fun deleteSelected() {
        if (selection.isEmpty()) return
        val sel = selection
        edit { l -> l.filter { it.id !in sel } }
        selection = emptySet()
    }

    // ------------------------------------------------------------ буфер обмена и свои компоненты

    /** Копирует выделенное в общий буфер: вставить можно в другой экран или проект. */
    fun copySelection() {
        val cut = Clip.cut(nodes, selection)
        if (cut.isEmpty()) return
        Library.copyLayers(cut, width, height)
        flashMessage(tr("clip_copied", cut.size))
    }

    fun cutSelection() {
        if (selection.isEmpty()) return
        copySelection()
        deleteSelected()
    }

    fun pasteLayers() {
        val clip = Library.layers ?: return
        val added = styled(Clip.paste(clip.nodes, clip.w, clip.h, width, height, tone, nodes, pages.mapTo(HashSet()) { it.id }))
        addNodes(added)
        flashMessage(tr("clip_pasted", added.size))
    }

    /** Копирует экраны с номерами [indices] в общий буфер. */
    fun copyScreens(indices: List<Int>) {
        val list = pagesWithCurrent()
        val picked = indices.mapNotNull { list.getOrNull(it) }
        if (picked.isEmpty()) return
        Library.copyScreens(picked, width, height)
        flashMessage(tr("clip_screens_copied", picked.size))
    }

    /** Вставляет экраны из буфера после существующих; открывается первый вставленный. */
    fun pasteScreens() {
        val clip = Library.screens ?: return
        val current = pagesWithCurrent()
        var added = Clip.screens(clip.pages, clip.w, clip.h, width, height, tone, current.mapTo(HashSet()) { it.id })
        if (ProjectStyle.enabled && style.isNotEmpty())
            added = added.map { it.copy(nodes = ProjectStyle.apply(it.nodes, style, tone, width, height)) }
        val blank = current.size == 1 && current[0].nodes.isEmpty()
        val names = current.mapTo(HashSet()) { it.name }
        if (!blank) added = added.map { p ->
            var name = p.name
            var i = 2
            while (name in names) name = "${p.name} ${i++}"
            names.add(name)
            p.copy(name = name)
        }
        loadPage(if (blank) 0 else current.size, if (blank) added else current + added)
        flashMessage(tr("clip_screens_pasted", added.size))
    }

    /** Выделенное -> свой компонент. */
    fun saveAsComponent(name: String) {
        val picked = Clip.cut(nodes, selection)
        if (picked.isEmpty()) return
        Library.addOwn(name.trim().ifEmpty { tr("comp_own_default", Library.own.size + 1) }, Clip.normalize(picked, componentScaleFactor()))
        flashMessage(tr("comp_own_saved"))
    }

    // ------------------------------------------------------------ правки всего проекта

    /** Слои всех экранов (для списка цветов и проверки). */
    fun allPages(): List<Page> = pagesWithCurrent()

    /** Одна отменяемая правка сразу всех экранов. [force] - записать в историю, даже если слои не изменились. */
    private fun editAll(force: Boolean = false, f: (List<Node>) -> List<Node>) {
        val others = HashMap<String, Pair<List<Node>, List<Node>>>()
        val changed = pages.mapIndexed { i, p ->
            if (i == activePage) p else {
                val after = f(p.nodes)
                if (after == p.nodes) p else { others[p.id] = after to p.nodes; p.copy(nodes = after) }
            }
        }
        val here = f(nodes)
        if (!force && here == nodes && others.isEmpty()) return
        record(null)
        undoStack[undoStack.lastIndex] = undoStack.last().let { Snap(it.nodes, it.w, it.h, it.bg, it.tone, it.bgToken, it.style, others) }
        nodes = here; pages = changed
        touch()
    }

    fun replaceProjectColor(from: Int, to: Int) {
        val sheet = (background and 0xFFFFFF) == (from and 0xFFFFFF)
        editAll(force = sheet) { ProjectColors.replace(it, from, to) }
        if (sheet) { background = (background and 0xFF000000.toInt()) or (to and 0xFFFFFF); bgToken = -1 }
    }

    fun setProjectFont(font: String) = editAll { ProjectColors.withFont(it, font) }

    /** Показывает слой [id] на экране [page]: открывает экран и выделяет именно этот слой. */
    fun focusLayer(page: Int, id: String) {
        switchPage(page)
        val n = nodes.firstOrNull { it.id == id } ?: return
        enteredGroup = n.group.ifEmpty { null }
        selection = setOf(id)
    }

    fun fixIssue(page: Int, issue: DesignCheck.Issue) {
        switchPage(page)
        edit { DesignCheck.fix(it, issue, width, height, background) }
    }

    /** Исправляет все замечания проверки дизайна на всех экранах. */
    fun fixDesign() = editAll { DesignCheck.fixAll(it, width, height, background) }

    fun duplicateSelected() {
        val sel = selectedNodes()
        if (sel.isEmpty()) return
        val selIds = sel.map { it.id }.toSet()
        // новая группа только для групп, выбранных целиком; одиночный объект из компонента копируется без группы
        val fullGroups = sel.flatMap { it.levels }.filter { g -> nodes.filter { n -> g in n.levels }.all { it.id in selIds } }
            .distinct().associateWith { g -> newId() + (if (g.contains('~')) "~" + g.substringAfter('~') else "") }
        val copies = sel.map { n ->
            n.copy(id = newId(), x = n.x + 16f, y = n.y + 16f, group = fullGroups[n.group] ?: "",
                outer = n.outer.split('/').mapNotNull { fullGroups[it] }.joinToString("/"))
        }
        addNodes(copies)
    }

    /** Какое окно эффекта открыто: "echo" или "blend" (null - никакого). */
    var effect by mutableStateOf<String?>(null)

    /** 'Эхо': копии выделенного слоя под ним, все вместе в одной группе. */
    fun applyEcho(p: EchoParams) {
        val src = selectedNodes().singleOrNull()?.takeIf { Echo.canEcho(it) } ?: return
        val g = src.group.ifEmpty { newId() }
        val copies = Echo.copies(src, p).map { it.copy(group = g) }
        edit { l ->
            val i = l.indexOfFirst { it.id == src.id }
            if (i < 0) l else l.take(i) + copies + l[i].copy(group = g) + l.drop(i + 1)
        }
        selection = (copies.map { it.id } + src.id).toSet()
    }

    /** 'Переход' между двумя выделенными слоями: промежуточные формы встают сразу над нижним из них. */
    fun applyBlend(steps: Int) {
        val sel = selectedNodes()
        if (sel.size != 2) return
        val mids = blendNodes(sel[0], sel[1], steps)
        if (mids == null) { flashMessage(tr("effect_failed")); return }
        val lowId = sel[0].id
        edit { l ->
            val i = l.indexOfFirst { it.id == lowId }
            if (i < 0) l else l.take(i + 1) + mids + l.drop(i + 1)
        }
        selection = mids.map { it.id }.toSet()
    }

    fun group() {
        val ids = selection
        if (ids.size < 2) return
        val sel = selectedNodes()
        // одна уже собранная группа целиком: оборачивать нечего
        val tops = sel.map { it.topGroup }.distinct()
        if (tops.size == 1 && tops[0].isNotEmpty() && nodes.filter { it.topGroup == tops[0] }.all { it.id in ids }) return
        val g = newId()
        // слои без группы входят в новую группу сами, а уже сгруппированные (компонент, таб-бар) сохраняют свою группу
        // внутри новой: роль компонента в игре не теряется
        edit { l ->
            l.map {
                if (it.id !in ids) it
                else if (it.levels.isEmpty()) it.copy(group = g)
                else it.copy(outer = if (it.outer.isEmpty()) g else "$g/${it.outer}")
            }
        }
    }

    /** Разгруппировать: снимается самая внешняя группа (вложенные остаются). */
    fun ungroup() {
        val ids = selection
        edit { l ->
            l.map {
                if (it.id !in ids || it.levels.isEmpty()) it
                else if (it.outer.isEmpty()) it.copy(group = "")
                else it.copy(outer = it.outer.substringAfter('/', ""))
            }
        }
        enteredGroup = null
    }

    fun hasGroupSelected() = selectedNodes().any { it.levels.isNotEmpty() }

    /** Переносит слой [id] на позицию [toIndex] в порядке отрисовки (0 - самый нижний, конец списка - верхний). */
    fun moveNodeTo(id: String, toIndex: Int) {
        edit("mvz") { l ->
            val from = l.indexOfFirst { it.id == id }
            if (from < 0) return@edit l
            val m = l.toMutableList()
            val n = m.removeAt(from)
            m.add(toIndex.coerceIn(0, m.size), n)
            m
        }
    }

    fun reorder(forward: Boolean, toEnd: Boolean) {
        val ids = selection
        if (ids.isEmpty()) return
        edit { l ->
            if (toEnd) {
                val (s, rest) = l.partition { it.id in ids }
                if (forward) rest + s else s + rest
            } else {
                val m = l.toMutableList()
                if (forward) {
                    for (i in m.size - 2 downTo 0) if (m[i].id in ids && m[i + 1].id !in ids) { val t = m[i]; m[i] = m[i + 1]; m[i + 1] = t }
                } else {
                    for (i in 1 until m.size) if (m[i].id in ids && m[i - 1].id !in ids) { val t = m[i]; m[i] = m[i - 1]; m[i - 1] = t }
                }
                m
            }
        }
    }

    fun updateSelected(key: String? = null, f: (Node) -> Node) {
        val ids = selection
        if (ids.isEmpty()) return
        edit(key) { l -> l.map { if (it.id in ids) f(it) else it }.let { r -> if (Layouts.hasAny(r)) Layouts.relayoutAll(r) else r } }
    }

    fun updateNode(id: String, key: String? = null, f: (Node) -> Node) {
        edit(key) { l -> l.map { if (it.id == id) f(it) else it }.let { r -> if (Layouts.hasAny(r)) Layouts.relayoutAll(r) else r } }
    }

    fun toggleVisible(id: String) = updateNode(id) { it.copy(visible = !it.visible) }
    fun toggleLock(id: String) = updateNode(id) { it.copy(locked = !it.locked) }

    /**
     * Маска: один выделенный слой-фигура (под ним есть слой, либо он уже маска - чтобы снять) или два выделенных слоя,
     * где верхний - фигура. Во втором случае фигура сама ставится вплотную над нижним слоем (например над картинкой).
     */
    fun canMaskSelection(): Boolean {
        val ids = selection
        if (ids.size == 2) {
            val two = nodes.filter { it.id in ids }
            return two.size == 2 && two[1].canMask
        }
        val id = ids.singleOrNull() ?: return false
        val i = nodes.indexOfFirst { it.id == id }
        val n = nodes.getOrNull(i) ?: return false
        return n.canMask && (n.mask || i > 0)
    }
    fun selectionIsMask(): Boolean = selectedNodes().singleOrNull()?.isMask == true
    fun toggleMask() {
        if (!canMaskSelection()) return
        val ids = selection
        if (ids.size == 1) { updateSelected { it.copy(mask = !it.mask) }; return }
        edit { l ->
            val two = l.filter { it.id in ids }
            val target = two.first(); val m = two.last()
            val rest = l.filter { it.id != m.id }.toMutableList()
            rest.add(rest.indexOfFirst { it.id == target.id } + 1, m.copy(mask = true))
            rest
        }
    }

    fun setShape(shapeId: String) {
        val def = ShapeLibrary.get(shapeId) ?: return
        updateSelected { if (it.kind == NodeKind.SHAPE) it.copy(shapeId = shapeId, name = def.name) else it }
    }

    fun align(mode: AlignMode, to: AlignTo) { val ids = selection; edit { alignNodes(it, ids, mode, canvasBox(), to) } }
    fun distribute(axis: Axis) { val ids = selection; edit { distributeNodes(it, ids, axis) } }
    fun matchSize(dim: MatchDim) { val ids = selection; edit { matchSize(it, ids, dim) } }

    fun centerOnCanvas() {
        val ids = selection
        edit { l ->
            val h = alignNodes(l, ids, AlignMode.H_CENTER, canvasBox(), AlignTo.CANVAS)
            alignNodes(h, ids, AlignMode.V_CENTER, canvasBox(), AlignTo.CANVAS)
        }
    }

    fun setCanvasSize(w: Float, h: Float) {
        if (w < 16f || h < 16f) return
        record("canvas")
        val oldK = github.qwenz.vexel.data.typeScaleFactor(width, height)
        width = w; height = h
        // токены текста MD3 зависят от размера листа: текст с токеном пересчитывается
        val newK = github.qwenz.vexel.data.typeScaleFactor(w, h)
        if (newK != oldK && nodes.any { it.kind == NodeKind.TEXT && it.textTok > 0f }) {
            nodes = nodes.map { if (it.kind == NodeKind.TEXT && it.textTok > 0f) it.copy(fontSize = kotlin.math.round(it.textTok * newK)).withTextSize() else it }
        }
        touch()
    }

    fun updateBackground(argb: Int, token: Int = -1) { record("bg"); background = argb; bgToken = token; touch() }

    /** Меняет тон проекта: все слои и фон с токенами перекрашиваются под новую схему. */
    fun applyTone(t: Tone) {
        if (t == tone) return
        record("tone")
        tone = t
        nodes = nodes.withTone(t)
        // на остальных экранах слои тоже следуют тону
        pages = pages.mapIndexed { i, p -> if (i == activePage) p else p.copy(nodes = p.nodes.withTone(t)) }
        if (bgToken >= 0) background = t.color(bgToken, background)
        touch()
    }

    /**
     * Переводит весь проект в стиль [s] (типографика, формы, цвета и компоненты) одной отменяемой правкой.
     * Пустой стиль только снимает отметку - слои остаются как есть.
     */
    fun applyProjectStyle(s: String) {
        if (s.isEmpty()) {
            if (style.isEmpty()) return
            record(null); style = s; touch()
            return
        }
        val t = ProjectStyle.tone(s, tone)
        val others = HashMap<String, Pair<List<Node>, List<Node>>>()
        val restyled = pages.mapIndexed { i, p ->
            if (i == activePage) p else {
                val after = ProjectStyle.apply(p.nodes, s, t, width, height)
                others[p.id] = after to p.nodes
                p.copy(nodes = after)
            }
        }
        record(null)
        // в только что сделанный снимок добавляются остальные экраны
        undoStack[undoStack.lastIndex] = undoStack.last().let { Snap(it.nodes, it.w, it.h, it.bg, it.tone, it.bgToken, it.style, others) }
        nodes = ProjectStyle.apply(nodes, s, t, width, height)
        pages = restyled
        val (bg, tok) = ProjectStyle.background(background, bgToken, t)
        background = bg; bgToken = tok
        tone = t
        style = s
        selection = emptySet(); enteredGroup = null
        touch()
    }

    /** Новые слои (из панели вставки) сразу приводятся к стилю проекта. */
    fun styled(list: List<Node>): List<Node> =
        if (!ProjectStyle.enabled || style.isEmpty()) list else ProjectStyle.apply(list, style, tone, width, height)

    fun rename(newName: String) { name = newName.ifBlank { tr("untitled") }; touch() }

    // ------------------------------------------------------------ булевы операции

    /** Применяет операцию к выделенным слоям. false - операция невозможна (мало слоёв или ошибка геометрии). */
    fun applyBool(op: BoolOp): Boolean {
        val ids = selection
        val operands = nodes.filter { it.id in ids && it.visible }
        val need = when (op) { BoolOp.COMBINE, BoolOp.FLATTEN -> 1; else -> 2 }
        if (operands.size < need) return false
        val result = runCatching { applyBoolOp(operands, op) }.getOrNull()
        if (result.isNullOrEmpty()) return false
        val sharedGroup = operands.map { it.group }.distinct().singleOrNull().orEmpty()
        val fixed = result.map { it.copy(group = if (op == BoolOp.FLATTEN) "" else sharedGroup) }
        val operandIds = operands.map { it.id }.toSet()
        val top = nodes.indexOfLast { it.id in operandIds }
        edit { l ->
            val out = ArrayList<Node>()
            for ((i, n) in l.withIndex()) {
                if (n.id !in operandIds) out.add(n)
                if (i == top) out.addAll(fixed)
            }
            out
        }
        enteredGroup = null
        selection = fixed.map { it.id }.toSet()
        return true
    }

    // ------------------------------------------------------------ экраны

    /** Переход от экрана [i] к следующему в видео (id из Transitions, пусто - общий). */
    fun setPageTransition(i: Int, id: String, ms: Int = -1) {
        pages = pages.mapIndexed { k, p -> if (k == i) p.copy(transition = id, transitionMs = if (ms >= 0) ms else p.transitionMs) else p }
        touch()
    }

    private fun pagesWithCurrent(): List<Page> = pages.mapIndexed { i, p -> if (i == activePage) p.copy(nodes = nodes) else p }

    /** История отмены каждого экрана: при возврате на экран она продолжается, а не начинается заново. */
    private val pageHistory = HashMap<String, Pair<List<Snap>, List<Snap>>>()

    private fun loadPage(i: Int, list: List<Page>) {
        pages.getOrNull(activePage)?.let { pageHistory[it.id] = undoStack.toList() to redoStack.toList() }
        pages = list; activePage = i; nodes = list[i].nodes
        selection = emptySet(); enteredGroup = null
        undoStack.clear(); redoStack.clear(); lastKey = null
        pageHistory[list[i].id]?.let { undoStack.addAll(it.first); redoStack.addAll(it.second) }
        pageHistory.keys.retainAll(list.map { it.id }.toSet())
        undoCount = undoStack.size; redoCount = redoStack.size
        touch()
    }

    fun switchPage(i: Int) {
        if (i == activePage || i !in pages.indices) return
        loadPage(i, pagesWithCurrent())
    }

    // ------------------------------------------------------------------ фреймы на холсте, как в Figma
    // Открытый экран всегда лежит в начале координат, соседние рисуются слева и справа от него,
    // поэтому правка слоёв ничего не знает о фреймах. При выборе другого фрейма вид сдвигается на ту же величину.
    /** Шаг между левыми краями соседних фреймов в единицах документа. */
    val frameStep: Float get() = width + maxOf(48f, width * 0.12f)

    /** Сдвиг фрейма [i] по горизонтали относительно открытого. */
    fun frameOffset(i: Int): Float = (i - activePage) * frameStep

    /** Номер фрейма под точкой документа; pages.size - пустой фрейм 'новый экран'; null - мимо. */
    fun frameAt(x: Float, y: Float): Int? {
        if (y < 0f || y > height) return null
        for (i in 0..pages.size) {
            val left = frameOffset(i)
            if (x >= left && x <= left + width) return i
        }
        return null
    }

    /** Открыть фрейм касанием по холсту: картинка на экране остаётся на месте. [pages].size - создать новый. */
    fun activateFrame(i: Int) {
        val from = activePage
        if (i == from || i < 0 || i > pages.size) return
        val shift = (i - from) * frameStep * scale
        if (i == pages.size) addPage(false) else switchPage(i)
        pan = Offset(pan.x + shift, pan.y)
    }

    /** Новый экран: пустой или копия текущего. Открывается сразу. */
    fun addPage(copyCurrent: Boolean) {
        val list = pagesWithCurrent()
        val fresh = Page(newId(), tr("screen_n", list.size + 1), if (copyCurrent) nodes else emptyList())
        loadPage(list.size, list + fresh)
    }

    /** Копия экрана [i] сразу после него; открывается. */
    fun duplicatePage(i: Int) {
        val list = pagesWithCurrent()
        val src = list.getOrNull(i) ?: return
        val copy = Page(newId(), "${src.name} 2", src.nodes)
        loadPage(i + 1, list.take(i + 1) + copy + list.drop(i + 1))
    }

    /** Сдвигает экран [i] на [delta] позиций (-1 раньше, 1 позже); открытый экран остаётся открытым. */
    fun movePage(i: Int, delta: Int) {
        val j = i + delta
        if (i !in pages.indices || j !in pages.indices) return
        val list = pagesWithCurrent().toMutableList()
        val activeId = list[activePage].id
        list.add(j, list.removeAt(i))
        pages = list; activePage = list.indexOfFirst { it.id == activeId }
        touch()
    }

    fun deletePage(i: Int) {
        val list = pagesWithCurrent()
        if (list.size < 2 || i !in list.indices) return
        val rest = list.filterIndexed { k, _ -> k != i }
        val next = when {
            i < activePage -> activePage - 1
            i == activePage -> i.coerceAtMost(rest.size - 1)
            else -> activePage
        }
        loadPage(next, rest)
    }

    fun renamePage(i: Int, newName: String) {
        if (i !in pages.indices) return
        pages = pages.mapIndexed { k, p -> if (k == i) p.copy(name = newName.ifBlank { tr("screen_n", i + 1) }) else p }
        touch()
    }

    /** Откат к версии: полотно и слои текущего экрана берутся из [p]; это обычная правка, её можно отменить. */
    fun restoreVersion(p: Project) {
        record(null)
        val list = if (p.pages.size > 1) p.pages.getOrNull(activePage.coerceAtMost(p.pages.size - 1))?.nodes ?: p.nodes else p.nodes
        nodes = list; width = p.width; height = p.height; background = p.background; tone = p.tone; bgToken = p.bgToken; style = p.style
        selection = emptySet(); enteredGroup = null
        touch()
    }

    fun toProject(now: Long = System.currentTimeMillis()) =
        Project(
            id, name, width, height, background, nodes, created, now, tone, bgToken,
            pages = if (pages.size > 1) pagesWithCurrent() else emptyList(), activePage = activePage, glassMode = glassMode,
            motion = motion, style = style,
        )

    // ------------------------------------------------------------------ анимация (ключевые кадры)
    /** Дорожки анимации проекта; кадр считается поверх текущих слоёв. */
    var motion by mutableStateOf(initial.motion)
    /** Панель анимации открыта: холст показывает кадр на [motionTime]. */
    var motionOn by mutableStateOf(false)
    var motionTime by androidx.compose.runtime.mutableFloatStateOf(0f)
    var motionPlaying by mutableStateOf(false)
    var motionTarget by mutableStateOf<github.qwenz.vexel.anim.Target?>(null)
    var motionKey by mutableStateOf<MotionKeyRef?>(null)
    private val motionUndo = ArrayDeque<github.qwenz.vexel.anim.MotionData>()
    private val motionRedo = ArrayDeque<github.qwenz.vexel.anim.MotionData>()
    private var motionLastTag: String? = null
    private var motionLastAt = 0L
    val motionCanUndo: Boolean get() = motionUndo.isNotEmpty()
    val motionCanRedo: Boolean get() = motionRedo.isNotEmpty()

    /** Скопированная анимация слоя (его слоты) - вставляется на другой слой кнопкой «Вставить анимацию». */
    var slotClipboard by mutableStateOf<List<github.qwenz.vexel.anim.MotionSlot>?>(null)
    /** Буфер ключа: значение, цвет, фигура и кривая скопированного ключа (время своё у каждого). */
    var keyClipboard by mutableStateOf<github.qwenz.vexel.anim.Key?>(null)
        private set

    private var evData: github.qwenz.vexel.anim.MotionData? = null
    private var evNodes: List<Node>? = null
    private var evCache: github.qwenz.vexel.anim.Evaluator? = null

    private fun motionBase() = Project(id, name, width, height, background, nodes, created, 0L, tone)
    fun motionDoc(): github.qwenz.vexel.anim.MotionDoc = motion.doc(motionBase())

    /** Слои в момент [ms] с применёнными дорожками. */
    fun motionFrame(ms: Float): List<Node> {
        if (motion.isEmpty) return nodes
        if (evData !== motion || evNodes !== nodes) {
            evCache = github.qwenz.vexel.anim.Evaluator(motionDoc()); evData = motion; evNodes = nodes
        }
        val fr = evCache!!.frame(ms)
        evBlends = fr.blends
        return fr.nodes
    }

    private var evBlends: Map<String, github.qwenz.vexel.anim.ShapeBlend> = emptyMap()

    /** Контур слоя-фигуры в текущем кадре анимации (морфинг в другую фигуру); null - рисовать как есть. */
    fun motionCubics(n: Node): List<androidx.graphics.shapes.Cubic>? {
        val b = evBlends[n.id] ?: return null
        if (b.from.isEmpty() && b.to.isEmpty()) return null
        if (b.from == b.to) return if (b.from.isEmpty() || b.from == n.shapeId) null else ShapeLibrary.get(b.from)?.cubics
        return ShapeLibrary.morph(b.from, b.to)?.asCubics(b.progress)
    }

    private fun pushMotionUndo(tag: String?) {
        val now = android.os.SystemClock.uptimeMillis()
        if (tag == null || tag != motionLastTag || now - motionLastAt > 700) {
            motionUndo.addLast(motion); if (motionUndo.size > 100) motionUndo.removeFirst()
            motionRedo.clear()
        }
        motionLastTag = tag; motionLastAt = now
    }

    /** Открытый в панели слот анимации. */
    var motionSlotId by mutableStateOf<String?>(null)
    /** Запись в открытый слот: 0 - выключена, 1 - по кадрам, 2 - вживую пальцем. */
    var motionRec by androidx.compose.runtime.mutableIntStateOf(0)
    fun motionSlot(): github.qwenz.vexel.anim.MotionSlot? = motionSlotId?.let { id -> motion.slots.firstOrNull { it.id == id } }

    /** Правка слотов; [tag] склеивает правки одного жеста в один шаг отмены. Длительность растёт вслед за слотами. */
    fun editSlots(tag: String? = null, f: (List<github.qwenz.vexel.anim.MotionSlot>) -> List<github.qwenz.vexel.anim.MotionSlot>) {
        pushMotionUndo(tag)
        val next = f(motion.slots)
        val end = next.maxOfOrNull { it.end } ?: 0
        motion = motion.copy(slots = next, durationMs = maxOf(motion.durationMs, end).coerceAtMost(github.qwenz.vexel.anim.MotionSlot.MAX_TIME))
        touch()
    }

    fun updateSlot(id: String, tag: String? = null, f: (github.qwenz.vexel.anim.MotionSlot) -> github.qwenz.vexel.anim.MotionSlot) =
        editSlots(tag) { list -> list.map { if (it.id == id) f(it) else it } }

    /** Новый пустой слот цели: от курсора, а если там уже занято - сразу после последнего слота этого слоя. */
    fun createSlot(target: github.qwenz.vexel.anim.Target): String {
        val own = motion.slots.filter { it.target == target }
        val cur = motionTime.toInt()
        val busy = own.any { cur < it.end && cur + 1000 > it.start }
        val start = if (busy) own.maxOf { it.end } else cur.coerceAtMost((motion.durationMs - 1000).coerceAtLeast(0))
        val free = if (own.any { start < it.end && start + 1000 > it.start }) own.maxOf { it.end } else start
        val slot = github.qwenz.vexel.anim.MotionSlot(newId(), target, start = free)
        editSlots { it + slot }
        openSlot(slot.id)
        return slot.id
    }

    /** Копирует ключ [ref] слота [slot] в буфер ключей. */
    fun copyKey(slot: github.qwenz.vexel.anim.MotionSlot, ref: MotionKeyRef) {
        val k = slot.tracks.firstOrNull { it.id == ref.trackId }?.keys?.getOrNull(ref.index) ?: return
        keyClipboard = k
        flashMessage(github.qwenz.vexel.i18n.trOr("key_copied", "Ключ скопирован"))
    }

    /** Вставляет скопированный ключ в дорожку [trackId] слота [slot] в момент курсора (или в [at]). */
    fun pasteKey(slot: github.qwenz.vexel.anim.MotionSlot, trackId: String, at: Int? = null) {
        val k = keyClipboard ?: return
        val t = (at ?: (Math.round(motionTime) - slot.start)).coerceIn(0, slot.len)
        val fresh = k.copy(t = t, blk = "")
        updateSlot(slot.id) { s ->
            s.copy(tracks = s.tracks.map { tr ->
                if (tr.id != trackId) tr else tr.copy(keys = (tr.keys.filter { kotlin.math.abs(it.t - t) > 15 } + fresh).sortedBy { it.t })
            })
        }
        val ni = motionSlot()?.tracks?.firstOrNull { it.id == trackId }?.keys?.indexOfFirst { kotlin.math.abs(it.t - t) <= 1 } ?: -1
        if (ni >= 0) motionKey = MotionKeyRef(trackId, ni)
    }

    fun openSlot(id: String?) {
        motionRec = 0; motionPlaying = false; motionKey = null
        motionSlotId = id
        motionSlot()?.let { motionSeek(it.start.toFloat()) }
    }

    fun deleteSlot(id: String) {
        if (motionSlotId == id) openSlot(null)
        editSlots { list -> list.filter { it.id != id } }
    }

    fun duplicateSlot(id: String) {
        val src = motion.slots.firstOrNull { it.id == id } ?: return
        val copy = src.copyAs(motion.slots.filter { it.target == src.target }.maxOf { it.end })
        editSlots { it + copy }
        openSlot(copy.id)
    }

    /** Время курсора внутри открытого слота (от его начала). */
    private fun slotTime(slot: github.qwenz.vexel.anim.MotionSlot): Int =
        (Math.round(motionTime) - slot.start).coerceIn(0, github.qwenz.vexel.anim.MotionSlot.MAX_TIME)

    /** Документ из одного слота: чтобы пользоваться обычными правками ключей внутри него. */
    private fun slotDoc(slot: github.qwenz.vexel.anim.MotionSlot) =
        github.qwenz.vexel.anim.MotionDoc(id, name, motionBase(), slot.len, 60, false, slot.tracks)

    /**
     * Записывает в открытый слот значения свойств в момент курсора. Если свойство в слоте ещё не двигалось,
     * в начале слота ставится ключ с тем, что было до него, - движение идёт от этого значения.
     */
    fun record(values: Map<github.qwenz.vexel.anim.Prop, Float>, tag: String? = null) {
        val slot = motionSlot() ?: return
        val t = slotTime(slot)
        val whole = motionDoc()
        var d = slotDoc(slot)
        for ((prop, v) in values) {
            if (d.trackOf(slot.target, prop) == null && t > 1) {
                d = d.withKey(slot.target, prop, github.qwenz.vexel.anim.Key(0, v = whole.valueAt(slot.target, prop, slot.start.toFloat()), curve = github.qwenz.vexel.anim.defaultCurveFor(prop)))
            }
            val old = d.trackOf(slot.target, prop)?.keys?.firstOrNull { kotlin.math.abs(it.t - t) <= 30 }
            d = d.withKey(slot.target, prop, (old ?: github.qwenz.vexel.anim.Key(t, curve = github.qwenz.vexel.anim.defaultCurveFor(prop))).copy(v = v))
        }
        updateSlot(slot.id, tag) { it.copy(tracks = d.tracks, len = maxOf(it.len, t)) }
    }

    fun recordColor(argb: Int) {
        val slot = motionSlot() ?: return
        val t = slotTime(slot)
        val d = slotDoc(slot).setColorAt(slot.target, t, argb)
        updateSlot(slot.id) { it.copy(tracks = d.tracks, len = maxOf(it.len, t)) }
    }

    // --- живая запись: пока палец на холсте, время идёт, а путь складывается в дорожки X и Y
    var liveOn by mutableStateOf(false)
        private set
    private var liveDx = 0f
    private var liveDy = 0f
    private var liveBaseX = 0f
    private var liveBaseY = 0f
    private var liveMs = 0f
    private val liveT = ArrayList<Int>()
    private val liveX = ArrayList<Float>()
    private val liveY = ArrayList<Float>()

    fun liveBegin() {
        val slot = motionSlot() ?: return
        pushMotionUndo(null)
        motionPlaying = false
        val doc = motion.copy(slots = motion.slots.filter { it.id != slot.id }).doc(motionBase())
        liveBaseX = doc.valueAt(slot.target, github.qwenz.vexel.anim.Prop.X, slot.start.toFloat())
        liveBaseY = doc.valueAt(slot.target, github.qwenz.vexel.anim.Prop.Y, slot.start.toFloat())
        liveDx = 0f; liveDy = 0f; liveMs = 0f
        liveT.clear(); liveX.clear(); liveY.clear()
        liveOn = true
        liveSample()
    }

    fun liveMove(dx: Float, dy: Float) { liveDx = dx; liveDy = dy }

    fun liveTick(dtSec: Float) {
        if (!liveOn) return
        liveMs = (liveMs + dtSec * 1000f).coerceAtMost(15000f)
        liveSample()
    }

    private fun liveSample() {
        val slot = motionSlot() ?: return
        val t = liveMs.toInt()
        if (liveT.isNotEmpty() && t - liveT.last() < 16) return
        liveT += t; liveX += liveBaseX + liveDx; liveY += liveBaseY + liveDy
        writeLive(slot, liveT.indices.toList(), maxOf(slot.len, t))
        motionTime = (slot.start + t).toFloat()
    }

    private fun writeLive(slot: github.qwenz.vexel.anim.MotionSlot, keep: List<Int>, len: Int) {
        fun track(prop: github.qwenz.vexel.anim.Prop, v: List<Float>) = github.qwenz.vexel.anim.Track(
            newId(), slot.target, prop, keep.map { github.qwenz.vexel.anim.Key(liveT[it], v = v[it], curve = github.qwenz.vexel.anim.Curve.Linear) },
        )
        val others = slot.tracks.filter { it.prop != github.qwenz.vexel.anim.Prop.X && it.prop != github.qwenz.vexel.anim.Prop.Y }
        val next = slot.copy(kind = "", len = len, tracks = others + track(github.qwenz.vexel.anim.Prop.X, liveX) + track(github.qwenz.vexel.anim.Prop.Y, liveY))
        motion = motion.copy(
            slots = motion.slots.map { if (it.id == slot.id) next else it },
            durationMs = maxOf(motion.durationMs, next.end).coerceAtMost(github.qwenz.vexel.anim.MotionSlot.MAX_TIME),
        )
    }

    /** Палец отпущен: лишние точки убираются, длина слота равна длине записи. */
    fun liveEnd() {
        if (!liveOn) return
        liveOn = false
        val slot = motionSlot() ?: return
        val keep = github.qwenz.vexel.anim.simplifyPath(liveT, liveX, liveY, maxOf(width, height) * 0.004f)
        val length = (liveT.lastOrNull() ?: 0).coerceAtLeast(github.qwenz.vexel.anim.MotionSlot.MIN_LEN)
        // другие свойства слота сжимаются или растягиваются под новую длину
        writeLive(slot.resized(length), keep, length)
        motionRec = 0
        touch()
        motionSeek(slot.start.toFloat()); motionPlaying = true
    }

    /** Проиграть открытый слот (или всё, если слот не открыт) с начала. */
    fun playMotion() {
        val slot = motionSlot()
        val end = slot?.end ?: motion.durationMs
        if (motionTime >= end - 1 || (slot != null && motionTime < slot.start)) motionTime = (slot?.start ?: 0).toFloat()
        motionPlaying = true
    }

    fun undoMotion() {
        val prev = motionUndo.removeLastOrNull() ?: return
        motionRedo.addLast(motion); if (motionRedo.size > 100) motionRedo.removeFirst()
        motion = prev; motionKey = null; motionLastTag = null; touch()
        if (motionSlot() == null) { motionSlotId = null; motionRec = 0 }
    }

    /** Вернуть отменённую правку анимации. */
    fun redoMotion() {
        val next = motionRedo.removeLastOrNull() ?: return
        motionUndo.addLast(motion); if (motionUndo.size > 100) motionUndo.removeFirst()
        motion = next; motionKey = null; motionLastTag = null; touch()
        if (motionSlot() == null) { motionSlotId = null; motionRec = 0 }
    }

    /** Скопировать всю анимацию выбранного слоя (его слоты), чтобы вставить её на другой слой. */
    fun copyTargetSlots(): Int {
        val t = motionTarget ?: return 0
        val list = motion.slots.filter { it.target == t }
        if (list.isEmpty()) return 0
        slotClipboard = list
        flashMessage(github.qwenz.vexel.i18n.trOr("slot_copied", "Анимация скопирована") + ": " + list.size)
        return list.size
    }

    /** Цели для вставки анимации: все выбранные слои (или группа, если включён режим компонента). */
    private fun pasteTargets(): List<github.qwenz.vexel.anim.Target> {
        val out = ArrayList<github.qwenz.vexel.anim.Target>()
        for (id in selection) {
            val n = nodes.firstOrNull { it.id == id } ?: continue
            val t = if (motionGroup && n.group.isNotEmpty()) github.qwenz.vexel.anim.Target(true, n.group) else github.qwenz.vexel.anim.Target(false, n.id)
            if (t !in out) out += t
        }
        if (out.isEmpty()) motionTarget?.let { out += it }
        return out
    }

    /**
     * Вставляет скопированную анимацию на выбранный слой (или сразу на все выбранные слои).
     * Прежние слоты этих слоёв заменяются - вернуть можно отменой.
     */
    fun pasteSlots(): Int {
        val cb = slotClipboard ?: return 0
        val targets = pasteTargets()
        if (cb.isEmpty() || targets.isEmpty()) return 0
        val added = ArrayList<github.qwenz.vexel.anim.MotionSlot>()
        for (t in targets) for (s in cb) {
            added += s.copy(
                id = newId(), target = t,
                tracks = s.tracks.map { tr -> tr.copy(id = newId(), target = t) },
            )
        }
        editSlots { all -> all.filter { it.target !in targets } + added }
        flashMessage(github.qwenz.vexel.i18n.trOr("slot_pasted", "Анимация вставлена") + ": " + targets.size)
        val first = added.firstOrNull { it.target == motionTarget } ?: added.firstOrNull()
        if (first != null) openSlot(first.id)
        return targets.size
    }

    fun setMotionDuration(ms: Int) { motion = motion.copy(durationMs = ms.coerceIn(500, 30000)); touch() }
    fun setMotionLoop(on: Boolean) { motion = motion.copy(loop = on); touch() }

    fun motionSeek(ms: Float) { motionTime = ms.coerceIn(0f, motion.durationMs.toFloat()) }

    /** Шаг воспроизведения; вызывается из кадрового цикла холста. */
    fun motionStep(dtSec: Float) {
        if (playFx != null) return // идёт переход между экранами: анимация ждёт
        if (!motionPlaying) return
        val prev = motionTime
        var t = prev + dtSec * 1000f
        // автопереход на другой экран: в игре, когда время анимации проходит отметку перехода
        if (play) {
            val here = pages.getOrNull(activePage)?.id
            val jump = motion.jumps.filter { it.from == here && it.t > prev && it.t <= t }.minByOrNull { it.t }
            val idx = jump?.let { j -> pages.indexOfFirst { it.id == j.to } } ?: -1
            if (jump != null && idx >= 0 && idx != activePage) { playGoto(idx); return }
        }
        val slot = if (!play && motionOn) motionSlot() else null
        if (slot != null) {
            // открытый слот проигрывается по кругу своим отрезком
            if (t >= slot.end || t < slot.start) t = slot.start.toFloat()
        } else if (t >= motion.durationMs) { if (motion.loop) t %= motion.durationMs.toFloat() else { t = motion.durationMs.toFloat(); motionPlaying = false } }
        motionTime = t
    }

    /** Отметка 'перейти на экран' на текущем моменте анимации этого экрана (одна на экран). */
    fun setJump(toPageId: String?) {
        val here = pages.getOrNull(activePage)?.id ?: return
        motionUndo.addLast(motion); if (motionUndo.size > 100) motionUndo.removeFirst(); motionRedo.clear()
        val rest = motion.jumps.filter { it.from != here }
        motion = motion.copy(jumps = if (toPageId == null) rest else rest + github.qwenz.vexel.anim.Jump(motionTime.toInt().coerceAtLeast(50), here, toPageId))
        touch()
    }

    /** Растянуть или сжать всю анимацию по времени: ключи, длительность и моменты переходов умножаются на [k]. */
    fun stretchMotion(k: Float) {
        if (k <= 0f || motion.isEmpty) return
        motionUndo.addLast(motion); if (motionUndo.size > 100) motionUndo.removeFirst(); motionRedo.clear()
        motion = motion.copy(
            slots = motion.slots.map { sl -> sl.resized((sl.len * k).toInt()).copy(start = (sl.start * k).toInt()) },
            durationMs = (motion.durationMs * k).toInt().coerceIn(500, 30000),
            jumps = motion.jumps.map { it.copy(t = (it.t * k).toInt().coerceAtLeast(50)) },
        )
        motionTime = (motionTime * k).coerceIn(0f, motion.durationMs.toFloat())
        motionKey = null; touch()
    }

    /** Сдвинуть момент перехода текущего экрана на [deltaMs]; при необходимости удлиняет анимацию, чтобы переход в неё помещался. */
    fun nudgeJump(deltaMs: Int) {
        val j = currentJump() ?: return
        motionUndo.addLast(motion); if (motionUndo.size > 100) motionUndo.removeFirst(); motionRedo.clear()
        val t = (j.t + deltaMs).coerceIn(50, 30000)
        motion = motion.copy(
            jumps = motion.jumps.map { if (it === j) it.copy(t = t) else it },
            durationMs = maxOf(motion.durationMs, t + 200).coerceAtMost(30000),
        )
        touch()
    }

    fun currentJump(): github.qwenz.vexel.anim.Jump? {
        val here = pages.getOrNull(activePage)?.id ?: return null
        return motion.jumps.firstOrNull { it.from == here }
    }

    /** Слоты только текущего экрана: у других экранов свои слои. */
    fun pageSlots(): List<github.qwenz.vexel.anim.MotionSlot> {
        val d = motionDoc()
        return motion.slots.filter { d.hasTarget(it.target) }.sortedBy { it.start }
    }

    /** Кадры анимации (30 к/с) кладутся в запись: дальше её сохраняет обычный диалог видео. */
    fun motionToRecording() {
        recFrames.clear(); recTouch = null
        val n = (motion.durationMs * 30 / 1000).coerceIn(2, 900)
        for (i in 0 until n) recFrames.add(github.qwenz.vexel.data.PlayMode.withBasePress(motionFrame(i * 1000f / 30f), tone))
        recSeconds = recFrames.size / 30f
        recDialog = true
    }

    fun openMotion() { stopPlayIfAny(); motionOn = true; motionTime = 0f; motionPlaying = false; motionSlotId = null; motionRec = 0; syncMotionTarget() }
    fun closeMotion() { if (liveOn) liveEnd(); motionOn = false; motionPlaying = false; motionKey = null; motionRec = 0; motionSlotId = null }
    private fun stopPlayIfAny() { if (play) stopPlay() }

    /** Цель анимации следует за выделением: слой или (если слой в группе и [motionGroup]) вся группа. */
    var motionGroup by mutableStateOf(true)
    fun syncMotionTarget() {
        val n = nodes.firstOrNull { it.id == selection.firstOrNull() }
        motionTarget = when {
            n == null -> motionTarget?.takeIf { motionDoc().hasTarget(it) }
            motionGroup && n.group.isNotEmpty() -> github.qwenz.vexel.anim.Target(true, n.group)
            else -> github.qwenz.vexel.anim.Target(false, n.id)
        }
    }

}
