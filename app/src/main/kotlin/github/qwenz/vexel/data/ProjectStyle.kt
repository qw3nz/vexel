package github.qwenz.vexel.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Стиль проекта (Лаборатория): типографика, скругления, цвета и компоненты по гайдлайнам платформы.
 * iOS - Dynamic Type и Liquid Glass, MD3 - шкала текста и формы Material 3.
 * Преобразование меняет обычные слои и целиком отменяется кнопкой «Назад».
 */
object ProjectStyle {
    const val NONE = ""
    const val IOS = "ios"
    const val MD3 = "md3"

    /** Включено в «Лаборатории»: выключено - сохранённый стиль проекта не применяется к новым слоям. */
    var enabled = false

    const val IOS_FONT = "asset:InterSA"

    private val iosSizes = floatArrayOf(11f, 12f, 13f, 15f, 16f, 17f, 20f, 22f, 28f, 34f)
    private val md3Sizes = floatArrayOf(11f, 12f, 14f, 16f, 22f, 24f, 28f, 32f, 36f, 45f, 57f)

    fun tone(style: String, current: Tone): Tone = when (style) {
        IOS -> Tone.ios(current.dark)
        MD3 -> if (current.mode == Tone.MODE_IOS) Tone.baseline(current.dark) else current
        else -> current
    }

    /** Ближайший размер шкалы для [base] (в sp листа 360). Крупный плакатный текст не трогаем. */
    fun textSize(style: String, base: Float): Float {
        val scale = if (style == IOS) iosSizes else md3Sizes
        if (base > scale.last() * 1.25f) return base
        return scale.minByOrNull { abs(it - base) } ?: base
    }

    fun textWeight(style: String, size: Float, weight: Int): Int = when {
        style == IOS && weight >= 500 -> if (size >= 22f) 700 else 600
        style == IOS -> if (weight <= 300) weight else 400
        weight >= 500 -> 500
        else -> if (weight <= 300) weight else 400
    }

    // ------------------------------------------------------------------ замена компонентов

    private val toIos = mapOf(
        "btn-filled" to "ios-btn-filled", "btn-tonal" to "ios-btn-tinted", "btn-outlined" to "ios-btn-glass",
        "btn-elevated" to "ios-btn-glass", "btn-text" to "ios-btn-plain",
        "icon-btn" to "ios-btn-glass-icon", "fab" to "ios-btn-glass-icon", "fab-small" to "ios-btn-glass-icon",
        "switch" to "ios-switch-on", "switch-off" to "ios-switch-off", "slider" to "ios-slider",
        "segmented" to "ios-segmented", "search" to "ios-search", "nav-bar" to "ios-tab-bar",
        "top-bar" to "ios-nav-bar", "top-bar-large" to "ios-nav-large", "dialog" to "ios-alert",
        "textfield" to "glm-textfield", "textfield-filled" to "glm-textfield",
        "progress" to "glm-progress", "progress-circular" to "glm-activity", "loading" to "glm-activity",
    )

    private val toMd3 = mapOf(
        "ios-btn-filled" to "btn-filled", "ios-btn-tinted" to "btn-tonal", "ios-btn-glass" to "btn-elevated",
        "ios-btn-plain" to "btn-text", "ios-btn-glass-icon" to "fab-small",
        "ios-switch-on" to "switch", "ios-switch-off" to "switch-off", "ios-slider" to "slider",
        "ios-segmented" to "segmented", "ios-search" to "search", "ios-tab-bar" to "nav-bar",
        "ios-nav-bar" to "top-bar", "ios-nav-large" to "top-bar-large", "ios-alert" to "dialog",
        "glm-textfield" to "textfield", "glm-progress" to "progress", "glm-activity" to "progress-circular",
        "glm-btn-medium" to "btn-tonal", "glm-btn-small" to "btn-tonal",
    )

    /** Компоненты постоянного размера: остальные при замене сохраняют ширину прежнего. */
    private val fixedSize = setOf(
        "switch", "switch-off", "ios-switch-on", "ios-switch-off", "icon-btn", "icon-btn-tonal", "fab", "fab-small", "fab-large",
        "ios-btn-glass-icon", "progress-circular", "loading", "glm-activity",
    )

    /** Панели навигации во всю ширину: их высота и шрифт зависят от листа, а не от того, как растянули прежнюю. */
    private val bars = setOf("top-bar", "top-bar-center", "top-bar-large", "nav-bar", "ios-nav-bar", "ios-nav-large", "ios-tab-bar")

    private fun componentId(group: String): String = group.substringAfter(ComponentDef.TAG, "")

    /** Компонент уже из «своего» семейства - он и так по гайдлайнам. */
    private fun native(id: String, style: String): Boolean {
        if (id.isEmpty()) return false
        // свои компоненты задуманы такими, какими их сохранили
        if (id.startsWith("user-")) return true
        val apple = id.startsWith("ios") || id.startsWith("glm-")
        return if (style == IOS) apple else !apple
    }

    private fun bounds(nodes: List<Node>): Box = nodes.map { Box(it.x, it.y, it.x + it.w, it.y + it.h) }.reduce(Box::union)

    /**
     * Слои группы [members] -> тот же компонент из целевого стиля: на том же месте, того же размера и с теми же надписями.
     * null - пары нет или группу сильно переделали (другое число надписей): тогда слои просто перекрашиваются.
     */
    private fun swap(members: List<Node>, group: String, style: String, tone: Tone, pageW: Float, pageH: Float): List<Node>? {
        val id = componentId(group)
        var targetId = (if (style == IOS) toIos else toMd3)[id] ?: return null
        val source = Components.all.firstOrNull { it.id == id } ?: return null
        if (members.any { it.locked || abs(it.rotation) > 60f }) return null
        val tpl = source.build(0f, 0f, "x", tone)
        if (tpl.isEmpty() || members.isEmpty()) return null
        val tb = bounds(tpl)
        val ob = bounds(members)
        val sx = ob.w / tb.w
        val sy = ob.h / tb.h
        val k = typeScaleFactor(pageW, pageH)
        // круглая кнопка внизу листа - это главное действие, то есть обычный FAB
        if (targetId == "fab-small" && ob.cy > pageH * 0.6f) targetId = "fab"
        val target = Components.all.firstOrNull { it.id == targetId } ?: return null
        // растянутые по ширине кнопки и поля судим по высоте, растянутые по высоте листы - по ширине
        val s = when {
            id in bars -> k
            targetId in fixedSize -> min(sx, sy)
            else -> min(sy, max(sx, k))
        }.coerceIn(0.1f, 40f)
        val baseName = group.substringBefore(ComponentDef.TAG)
        val groupName = baseName + ComponentDef.TAG + targetId
        val oldTexts = members.filter { it.kind == NodeKind.TEXT }

        var fresh = if (targetId == "ios-tab-bar" && oldTexts.isNotEmpty()) {
            AppleComponents.tabBarFor(tone, groupName, oldTexts.map { it.text }, ob.w / s)
        } else target.build(0f, 0f, baseName, tone)
        if (fresh.isEmpty()) return null
        val newTexts = fresh.filter { it.kind == NodeKind.TEXT }
        if (targetId != "ios-tab-bar" && oldTexts.size != newTexts.size) return null

        fresh = fresh.scaledBy(s, 0f, 0f)
        var nb = bounds(fresh)
        // плавающая панель вкладок iOS отступает от краёв, навигация MD3 лежит на всю ширину снизу
        val bottom = ob.b >= pageH - 1f || (id == "ios-tab-bar" && ob.b >= pageH - 18f * s)
        var width = ob.w
        if (bottom && targetId == "ios-tab-bar" && ob.w >= pageW - 1f) width = pageW - 32f * s
        if (bottom && id == "ios-tab-bar" && ob.w >= pageW - 34f * s) width = pageW
        if (targetId !in fixedSize) {
            fresh = stretch(fresh, nb.l, nb.w, width)
            nb = bounds(fresh)
        }
        fresh = keepValue(members, fresh)
        // навигация iOS рассчитана на место под строкой состояния; вместо невысокой панели она встаёт в её высоту
        val up = 78f * s - ob.h / 2f
        if (targetId == "ios-nav-bar" && ob.t <= 1f && up > 0f) {
            fresh = fresh.mapIndexed { i, n -> if (i == 0) n.copy(h = ob.h) else n.copy(y = n.y - up) }
            nb = bounds(fresh)
        }

        // надписи пользователя переносятся по порядку
        var i = 0
        fresh = fresh.map { n ->
            if (n.kind != NodeKind.TEXT) n else {
                val old = oldTexts.getOrNull(i++) ?: return@map n
                val t = n.copy(text = old.text).withTextSize()
                val leftAligned = n.x - nb.l < nb.w * 0.3f && abs(n.cx - nb.cx) > 2f * s
                t.copy(x = if (leftAligned) n.x else n.cx - t.w / 2f, y = n.cy - t.h / 2f)
            }
        }

        // прижатое к краю листа остаётся прижатым, остальное - по центру прежнего места и не выезжает за лист
        var dx = ob.cx - nb.cx
        if (ob.l >= -0.5f && ob.r <= pageW + 0.5f && nb.w <= pageW) dx = dx.coerceIn(-nb.l, pageW - nb.r)
        val dy = when {
            ob.t <= 1f -> ob.t - nb.t
            bottom -> (pageH - if (targetId == "ios-tab-bar") 16f * s else 0f) - nb.b
            else -> ob.cy - nb.cy
        }
        val first = members.first()
        val action = members.firstOrNull { it.action.isNotEmpty() }?.action.orEmpty()
        return fresh.mapIndexed { n, node ->
            node.copy(
                // id прежних слоёв сохраняются: на них ссылаются действия «Играть» и дорожки анимации
                id = members.getOrNull(n)?.id ?: node.id,
                x = node.x + dx, y = node.y + dy,
                group = groupName, outer = first.outer, lay = first.lay, mar = first.mar,
                action = if (n == 0) action else node.action,
                visible = members.getOrNull(n)?.visible ?: true,
            )
        }
    }

    /**
     * Меняет ширину компонента с [oldW] на [newW]: фон растягивается, правая часть уезжает вправо, середина - на половину.
     * Ползунки, индикаторы и пункты выбора распределяются пропорционально.
     */
    private fun stretch(nodes: List<Node>, left: Float, oldW: Float, newW: Float): List<Node> {
        val extra = newW - oldW
        if (abs(extra) < 1f) return nodes
        val f = newW / oldW
        return nodes.map { n ->
            val at = (n.cx - left) / oldW
            val role = n.widget
            when {
                role == "slider:thumb" || role.startsWith("pick:i") && !role.startsWith("pick:ind") ->
                    n.copy(x = left + (n.cx - left) * f - n.w / 2f)
                role.startsWith("slider:") || role.startsWith("pick:ind") ->
                    n.copy(x = left + (n.x - left) * f, w = max(1f, n.w * f))
                n.w >= oldW * 0.85f -> n.copy(w = max(1f, n.w + extra))
                at > 0.66f -> n.copy(x = n.x + extra)
                at > 0.33f -> n.copy(x = n.x + extra / 2f)
                else -> n
            }
        }
    }

    /** Положение ползунка пользователя переносится на новый компонент. */
    private fun keepValue(old: List<Node>, fresh: List<Node>): List<Node> {
        val oldTrack = old.firstOrNull { it.widget == "slider:track" } ?: return fresh
        val oldActive = old.firstOrNull { it.widget == "slider:active" } ?: return fresh
        val track = fresh.firstOrNull { it.widget == "slider:track" } ?: return fresh
        val value = (oldActive.w / oldTrack.w.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return fresh.map { n ->
            when (n.widget) {
                "slider:active" -> n.copy(w = max(1f, track.w * value))
                "slider:thumb" -> n.copy(x = track.x + track.w * value - n.w / 2f)
                else -> n
            }
        }
    }

    // ------------------------------------------------------------------ обычные слои

    private fun text(n: Node, style: String, k: Float, all: List<Node>, pageW: Float): Node {
        val base = n.fontSize / k
        val step = textSize(style, base)
        val size = if (step == base) n.fontSize else round(step * k * 2f) / 2f
        val tok = if (style == MD3 && TypeScale.any { it.second == step }) step else 0f
        val out = n.copy(
            font = if (style == IOS) IOS_FONT else "",
            fontSize = size, weight = textWeight(style, step, n.weight), textTok = tok,
        )
        if (out == n) return n
        val sized = out.withTextSize()
        if (n.fixW || n.fixH) return sized
        // где стоял текст: по центру фигуры или листа, по правому краю или по левому
        val host = all.filter {
            it.id != n.id && (it.kind == NodeKind.RECT || it.kind == NodeKind.ELLIPSE) && it.group == n.group &&
                n.cx >= it.x && n.cx <= it.x + it.w && n.cy >= it.y && n.cy <= it.y + it.h
        }.minByOrNull { it.w * it.h }
        val centered = n.textAlign == 1 || n.rotation != 0f || abs(n.cx - pageW / 2f) <= 2f * k ||
            (host != null && abs(host.cx - n.cx) <= 2f * k)
        val x = when {
            centered -> n.cx - sized.w / 2f
            n.textAlign == 2 -> n.x + n.w - sized.w
            else -> n.x
        }
        return sized.copy(x = x, y = n.cy - sized.h / 2f)
    }

    private fun shape(n: Node, style: String, k: Float): Node {
        if (n.kind != NodeKind.RECT || n.hasCorners || n.corner <= 0f) return n
        // дорожки, переключатели и отметки держат свою форму
        if (n.widget.isNotEmpty()) return n
        val w = n.w / k
        val h = n.h / k
        val side = min(w, h)
        if (side <= 24f) return n
        val pill = n.corner >= min(n.w, n.h) / 2f - 0.5f
        val filled = (n.fill ushr 24) > 0x20
        val stroked = (n.stroke ushr 24) != 0 && n.strokeWidth > 0f
        val radius: Float? = when {
            // кнопки, поля и чипы
            h <= 64f && w >= h * 1.5f -> when {
                style == IOS -> h / 2f
                stroked && !filled && h >= 48f -> 4f
                h <= 36f -> 8f
                else -> h / 2f
            }
            pill -> null
            side <= 64f -> if (style == IOS) side * 0.28f else 16f
            style == IOS -> if (side >= 200f) 34f else min(26f, side * 0.28f)
            else -> if (side >= 280f) 28f else 12f
        }
        if (radius == null || abs(radius * k - n.corner) < 0.5f) return n
        return n.copy(corner = radius * k, cornerTok = 0f)
    }

    /** В Material нет жидкого стекла: стеклянный слой становится обычной поверхностью или акцентной заливкой. */
    private fun flatten(n: Node, tone: Tone): Node {
        if (n.kind == NodeKind.TEXT || n.liquid <= 0f) return n
        val r = (n.fill ushr 16) and 0xFF
        val b = n.fill and 0xFF
        val accent = b - r > 90
        val tok = if (accent) Tok.PRIMARY else Tok.SURFACE_HIGH
        return n.copy(liquid = 0f, blur = 0f, fill = tone.color(tok, n.fill), fillToken = tok, stroke = 0, strokeWidth = 0f)
    }

    /** Системные цвета iOS -> токены Material: дальше слой следует тону проекта. */
    private fun tokens(n: Node, tone: Tone): Node {
        if (n.fillToken >= 0 || (n.fill ushr 24) == 0) return n
        val tok = when (n.fill) {
            0xFF007AFF.toInt(), 0xFF0A84FF.toInt(), 0xFF34C759.toInt(), 0xFF30D158.toInt() -> Tok.PRIMARY
            0xFFFF3B30.toInt(), 0xFFFF453A.toInt() -> Tok.ERROR
            0x993C3C43.toInt(), 0x99EBEBF5.toInt() -> Tok.ON_SURFACE_VARIANT
            0xFFF2F2F7.toInt() -> Tok.SURFACE
            0xFF1C1C1E.toInt() -> Tok.SURFACE_CONTAINER
            0xFFC6C6C8.toInt(), 0xFF38383A.toInt() -> Tok.OUTLINE_VARIANT
            0xFF000000.toInt() -> if (n.kind == NodeKind.TEXT) Tok.ON_SURFACE else -1
            0xFFFFFFFF.toInt() -> if (n.kind == NodeKind.TEXT) (if (tone.dark) Tok.ON_SURFACE else Tok.ON_PRIMARY) else Tok.SURFACE_HIGHEST
            else -> -1
        }
        return if (tok < 0) n else n.copy(fill = tone.color(tok, n.fill), fillToken = tok)
    }

    // ------------------------------------------------------------------ всё вместе

    /** Переводит слои листа [pageW] x [pageH] в стиль [style]; [tone] - уже тон этого стиля. */
    fun apply(nodes: List<Node>, style: String, tone: Tone, pageW: Float, pageH: Float): List<Node> {
        if (style != IOS && style != MD3) return nodes
        val k = typeScaleFactor(pageW, pageH)
        val groups = nodes.filter { componentId(it.group).isNotEmpty() }.groupBy { it.group }
        val swapped = HashMap<String, List<Node>>()
        for ((group, members) in groups) swap(members, group, style, tone, pageW, pageH)?.let { swapped[group] = it }

        val done = HashSet<String>()
        val out = ArrayList<Node>(nodes.size)
        for (n in nodes) {
            val replacement = swapped[n.group]
            if (replacement != null) {
                if (done.add(n.group)) out.addAll(replacement)
                continue
            }
            val id = componentId(n.group)
            if (n.locked || native(id, style) || n.levels.any { componentId(it).startsWith("user-") }) { out.add(n); continue }
            var r = n
            if (style == MD3) {
                r = flatten(r, tone)
                if (id.startsWith("ios") || id.startsWith("glm-")) r = tokens(r, tone)
            }
            r = if (r.kind == NodeKind.TEXT) text(r, style, k, nodes, pageW) else shape(r, style, k)
            out.add(r)
        }
        var result: List<Node> = out.withTone(tone)

        // у заменённых групп сменился id: правим ссылки в раскладках и вложенных группах
        for ((old, fresh) in swapped) {
            val new = fresh.firstOrNull()?.group ?: continue
            result = result.map { n ->
                if (old !in n.lay && old !in n.mar && old !in n.outer) n
                else n.copy(lay = n.lay.replace(old, new), mar = n.mar.replace(old, new), outer = n.outer.replace(old, new))
            }
        }
        return if (Layouts.hasAny(result)) Layouts.relayoutAll(result) else result
    }

    /** Цвет фона листа: белый, чёрный и системные серые становятся поверхностью стиля. */
    fun background(background: Int, bgToken: Int, tone: Tone): Pair<Int, Int> {
        if (bgToken >= 0) return tone.color(bgToken, background) to bgToken
        val neutral = background == 0xFFFFFFFF.toInt() || background == 0xFF000000.toInt() ||
            background == 0xFFF2F2F7.toInt() || background == 0xFF1C1C1E.toInt()
        return if (neutral) tone.color(Tok.SURFACE, background) to Tok.SURFACE else background to -1
    }
}
