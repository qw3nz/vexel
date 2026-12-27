package github.qwenz.vexel.data

import github.qwenz.vexel.i18n.tr
import java.util.Locale

/**
 * Заготовки в стиле интерфейсов Apple (iOS): размеры и скругления близки к системным, цвета - системные
 * (светлые и тёмные, выбираются по тону проекта в момент вставки), шрифт Inter (SF Pro нельзя включать в приложение).
 * Стеклянные панели используют слой 'жидкое стекло' и красиво выглядят поверх картинки или цветного фона.
 * Это не Material 3, поэтому цвета без токенов: после вставки их можно менять как обычные слои.
 */
object AppleComponents {
    private const val FONT = "asset:InterSA"

    private fun pick(t: Tone, light: Long, dark: Long): Int = (if (t.dark) dark else light).toInt()

    private fun blue(t: Tone) = pick(t, 0xFF007AFF, 0xFF0A84FF)
    private fun green(t: Tone) = pick(t, 0xFF34C759, 0xFF30D158)
    private fun red(t: Tone) = pick(t, 0xFFFF3B30, 0xFFFF453A)
    private fun label(t: Tone) = pick(t, 0xFF000000, 0xFFFFFFFF)
    private fun label2(t: Tone) = pick(t, 0x993C3C43, 0x99EBEBF5)
    private fun label3(t: Tone) = pick(t, 0x4D3C3C43, 0x4DEBEBF5)
    private fun card(t: Tone) = pick(t, 0xFFFFFFFF, 0xFF1C1C1E)
    private fun grouped(t: Tone) = pick(t, 0xFFF2F2F7, 0xFF000000)
    private fun fillSoft(t: Tone) = pick(t, 0x1F787880, 0x5C787880)
    private fun switchOff(t: Tone) = pick(t, 0xFFE9E9EA, 0xFF39393D)
    private fun separator(t: Tone) = pick(t, 0xFFC6C6C8, 0xFF38383A)
    private fun glassFill(t: Tone) = pick(t, 0x66FAFAFA, 0x66121212)
    private fun glassRim(t: Tone) = pick(t, 0x59FFFFFF, 0x2EFFFFFF)
    private const val WHITE = 0xFFFFFFFF.toInt()

    private fun r(t: Tone, name: String, g: String, x: Float, y: Float, w: Float, h: Float, corner: Float, fill: Int,
                  stroke: Int = 0, sw: Float = 0f) =
        Components.rect(t, name, g, x, y, w, h, corner, -1).copy(fill = fill, stroke = stroke, strokeWidth = sw)

    private fun o(t: Tone, name: String, g: String, x: Float, y: Float, d: Float, fill: Int) =
        Components.oval(t, name, g, x, y, d, d, Tok.PRIMARY).copy(fill = fill, fillToken = -1)

    private fun txt(t: Tone, g: String, text: String, cx: Float, cy: Float, size: Float, weight: Int, color: Int): Node =
        Components.label(t, g, text, cx, cy, size, weight, Tok.ON_SURFACE).copy(fill = color, fillToken = -1, font = FONT).withTextSize().let {
            it.copy(x = cx - it.w / 2f, y = cy - it.h / 2f)
        }

    private fun txtLeft(t: Tone, g: String, text: String, x: Float, cy: Float, size: Float, weight: Int, color: Int): Node =
        txt(t, g, text, 0f, cy, size, weight, color).let { it.copy(x = x) }

    private fun txtRight(t: Tone, g: String, text: String, xr: Float, cy: Float, size: Float, weight: Int, color: Int): Node =
        txt(t, g, text, 0f, cy, size, weight, color).let { it.copy(x = xr - it.w) }

    private fun num(v: Float) = String.format(Locale.US, "%.4f", v)

    private fun line(name: String, g: String, x: Float, y: Float, w: Float, h: Float, pts: List<Pair<Float, Float>>,
                     color: Int, sw: Float): Node {
        val sb = StringBuilder()
        pts.forEachIndexed { i, (px, py) -> sb.append(if (i == 0) "M " else "L ").append(num(px)).append(' ').append(num(py)).append(' ') }
        return Node(newId(), NodeKind.PATH, name, x, y, w, h, fill = 0, stroke = color, strokeWidth = sw, path = sb.toString().trim(), group = g)
    }

    private fun chevron(g: String, cx: Float, cy: Float, color: Int, size: Float = 12f, sw: Float = 2f) =
        line(tr("icon"), g, cx - size / 4f, cy - size / 2f, size / 2f, size, listOf(0f to 0f, 1f to 0.5f, 0f to 1f), color, sw)

    private fun chevronLeft(g: String, cx: Float, cy: Float, color: Int, size: Float = 20f, sw: Float = 2.6f) =
        line(tr("icon"), g, cx - size / 4f, cy - size / 2f, size / 2f, size, listOf(1f to 0f, 0f to 0.5f, 1f to 1f), color, sw)

    private fun magnifier(g: String, cx: Float, cy: Float, size: Float, color: Int): List<Node> {
        val d = size * 0.72f
        val ring = Node(newId(), NodeKind.ELLIPSE, tr("icon"), cx - size / 2f, cy - size / 2f, d, d, fill = 0, stroke = color,
            strokeWidth = size * 0.13f, group = g)
        val handle = line(tr("icon"), g, cx + size * 0.12f, cy + size * 0.12f, size * 0.36f, size * 0.36f, listOf(0f to 0f, 1f to 1f), color, size * 0.13f)
        return listOf(ring, handle)
    }

    private fun house(g: String, cx: Float, cy: Float, size: Float, color: Int) = listOf(
        line(tr("icon"), g, cx - size / 2f, cy - size / 2f, size, size,
            listOf(0f to 0.48f, 0.5f to 0f, 1f to 0.48f, 0.88f to 0.48f, 0.88f to 1f, 0.12f to 1f, 0.12f to 0.48f, 0f to 0.48f), color, 2f),
    )

    private fun grid(t: Tone, g: String, cx: Float, cy: Float, size: Float, color: Int): List<Node> {
        val c = size * 0.42f
        val x0 = cx - size / 2f; val y0 = cy - size / 2f
        return listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f).map { (i, j) ->
            r(t, tr("icon"), g, x0 + i * (size - c), y0 + j * (size - c), c, c, c * 0.25f, 0, color, 2f)
        }
    }

    private fun person(g: String, cx: Float, cy: Float, size: Float, color: Int): List<Node> = listOf(
        Node(newId(), NodeKind.ELLIPSE, tr("icon"), cx - size * 0.2f, cy - size * 0.5f, size * 0.4f, size * 0.4f, fill = 0, stroke = color, strokeWidth = 2f, group = g),
        line(tr("icon"), g, cx - size * 0.45f, cy + size * 0.05f, size * 0.9f, size * 0.45f,
            listOf(0f to 1f, 0.1f to 0.4f, 0.5f to 0f, 0.9f to 0.4f, 1f to 1f), color, 2f),
    )


    /** Иконка из набора 'ios' (assets/icons/ios), иначе из Material Symbols, иначе простой рисунок [fallback]. */
    private fun ic(t: Tone, g: String, key: String, cx: Float, cy: Float, size: Float, color: Int, fallback: () -> List<Node>): List<Node> {
        val (ios, mat) = ICONS[key] ?: return fallback()
        IconNodes.make(t, ios, g, cx, cy, size, -1, false, "ios", color)?.let { return it }
        IconNodes.make(t, mat, g, cx, cy, size, -1, false, "outlined", color)?.let { return it }
        return fallback()
    }

    private val ICONS = mapOf(
        "house" to ("house" to "home"),
        "search" to ("magnifyingglass" to "search"),
        "grid" to ("square-grid-2x2" to "grid_view"),
        "person" to ("person" to "person"),
        "back" to ("chevron-left" to "chevron_left"),
        "next" to ("chevron-right" to "chevron_right"),
        "plus" to ("plus" to "add"),
        "star" to ("star" to "star"),
    )

    private fun def(id: String, name: String, w: Float, h: Float, b: (Float, Float, String, Tone) -> List<Node>) =
        ComponentDef(id, name, w, h, b)

    /** Панель-бар (вкладки, поиск): рецепт LiquidBottomTabs из библиотеки Backdrop - размытие 8, линза 24/24. */
    private fun bar(n: Node, t: Tone) = glass(n, t).copy(blur = 16f, fill = pick(t, 0xB3F2F2F7, 0xB31C1C1E), lqDepth = 2f, lqPower = 1f)

    private fun glass(n: Node, t: Tone, strength: Float = 0.8f) =
        n.copy(liquid = strength, fill = glassFill(t), stroke = glassRim(t), strokeWidth = 0.5f, shadowBlur = 6f, shadowDy = 3f, shadowColor = 0x1F000000)

    /** Стеклянный бегунок (переключатель, ползунок, сегмент): по HIG стекло появляется на интерактивном элементе. */
    private fun glassThumb(n: Node, t: Tone) =
        n.copy(liquid = 0f, fill = WHITE, stroke = 0, strokeWidth = 0f,
            shadowBlur = 4f, shadowDy = 1f, shadowColor = 0x33000000)

    /** Стеклянная панель (алерт, меню действий, лист): плотнее обычного стекла, чтобы читался текст. */
    private fun glassPanel(n: Node, t: Tone, bg: Int) =
        n.copy(liquid = 0.6f, fill = pick(t, 0x99F2F2F7, 0x80505459), blur = 12f, stroke = glassRim(t), strokeWidth = 0.5f,
            shadowBlur = 20f, shadowDy = 6f, shadowColor = 0x2E000000)

    /** Роль слоя для режима 'Играть': переключатель iOS с цветами трека (выкл/вкл). */
    private fun Node.ios(role: String, off: Int = 0, on: Int = 0) =
        copy(widget = "switch:$role/${off.toLong() and 0xFFFFFFFFL}/${on.toLong() and 0xFFFFFFFFL}")

    /** Затемнение сверху (scroll edge effect iOS): цвет фона плавно переходит в прозрачный, под заголовком и кнопками. */
    private fun scrim(t: Tone, g: String, x: Float, y: Float, w: Float, h: Float): Node =
        r(t, tr("background"), g, x, y, w, h, 0f, grouped(t)).copy(gradKind = 1, gradAngle = 90f, fill2 = grouped(t) and 0x00FFFFFF, opacity = 0.96f)

    /** Цвет фона листа в стиле iOS (для шаблона). */
    fun background(t: Tone): Int = grouped(t)

    private fun shadowed(n: Node) = n.copy(shadowBlur = 6f, shadowDy = 2f, shadowColor = 0x26000000)

    /** Роль для режима 'Играть': пункт [i] выбора, цвета выбранного и невыбранного (готовые ARGB). */
    private fun Node.item(i: Int, sel: Int, un: Int) = copy(widget = "pick:i$i/${sel.toLong() and 0xFFFFFFFFL}/${un.toLong() and 0xFFFFFFFFL}")

    /** Панель вкладок как LiquidBottomTabs из библиотеки Backdrop: капсула стекла, плоский индикатор выбранной вкладки, выбранная вкладка - акцентным цветом. */
    private fun tabBar(t: Tone, g: String, ox: Float, oy: Float, labels: List<String>, sel: Int, w: Float, h: Float): List<Node> = buildList {
        add(bar(r(t, tr("container"), g, ox, oy, w, h, h / 2f, 0), t))
        val pad = 4f
        val step = (w - 2 * pad) / labels.size
        val on = blue(t)
        val off = label(t)
        for ((i, l) in labels.withIndex()) {
            val cx = ox + pad + step * (i + 0.5f)
            val col = if (i == sel) on else off
            val cy = oy + h * 0.38f
            // в панели из трёх вкладок последняя - профиль
            val icon = when (if (labels.size == 3 && i == 2) 3 else i % 4) {
                0 -> ic(t, g, "house", cx, cy, 24f, col) { house(g, cx, cy, 22f, col) }
                1 -> ic(t, g, "search", cx, cy, 24f, col) { magnifier(g, cx, cy, 22f, col) }
                2 -> ic(t, g, "grid", cx, cy, 24f, col) { grid(t, g, cx, cy, 22f, col) }
                else -> ic(t, g, "person", cx, cy, 24f, col) { person(g, cx, cy, 22f, col) }
            }
            for (n in icon) add(n.item(i, on, off))
            add(txt(t, g, l, cx, oy + h * 0.76f, 11f, 600, col).item(i, on, off))
        }
        // индикатор сверху значков: при нажатии он становится линзой и преломляет значки под собой (режим 'Играть')
        add(r(t, tr("container"), g, ox + pad + step * sel, oy + 4f, step, h - 8f, (h - 8f) / 2f,
            pick(t, 0x1A000000, 0x26FFFFFF)).copy(widget = "pick:ind/g"))
    }

    /** Панель вкладок iOS с чужими подписями (перевод проекта в стиль iOS). */
    fun tabBarFor(t: Tone, g: String, labels: List<String>, w: Float): List<Node> =
        tabBar(t, g, 0f, 0f, labels.take(5), 0, w.coerceAtLeast(64f * labels.size), 64f)

        // ------------------------------------------------------------------ iOS 26: актуальные компоненты

    private fun star(g: String, cx: Float, cy: Float, size: Float, color: Int): List<Node> {
        val pts = ArrayList<Pair<Float, Float>>()
        for (i in 0..10) {
            val a = -Math.PI / 2 + Math.PI * i / 5
            val rad = if (i % 2 == 0) 0.5f else 0.21f
            pts += (0.5f + rad * Math.cos(a).toFloat()) to (0.5f + rad * Math.sin(a).toFloat())
        }
        return listOf(line(tr("icon"), g, cx - size / 2f, cy - size / 2f, size, size, pts, color, 1.6f))
    }

    /** Пустая иконка действия: квадрат с тонкой обводкой (место под значок). */
    private fun slot(t: Tone, g: String, cx: Float, cy: Float, size: Float, color: Int): Node =
        r(t, tr("icon"), g, cx - size / 2f, cy - size / 2f, size, size, size * 0.22f, 0, color, 1.4f)

    /** Алерт iOS 26: почти непрозрачная панель с большим скруглением, текст слева, кнопки-капсулы одна под другой. */
    private fun alert26(t: Tone, g: String, ox: Float, oy: Float): List<Node> {
        val w = 300f
        val pill = pick(t, 0xFFE3E3E3, 0xFF3A3A3C)
        val panel = r(t, tr("window"), g, ox, oy, w, 306f, 38f, pick(t, 0xFFFAFAFA, 0xFF2A2A2C), pick(t, 0x33000000, 0x33FFFFFF), 0.6f)
            .copy(shadowBlur = 40f, shadowDy = 14f, shadowColor = 0x2E000000)
        return listOf(
            panel,
            txtLeft(t, g, tr("comp_alert_title"), ox + 24f, oy + 42f, 18f, 700, label(t)),
            txtLeft(t, g, tr("comp_alert_msg1"), ox + 24f, oy + 82f, 16f, 400, label(t)),
            txtLeft(t, g, tr("comp_alert_msg2"), ox + 24f, oy + 104f, 16f, 400, label(t)),
            r(t, tr("button"), g, ox + 12f, oy + 138f, w - 24f, 48f, 24f, blue(t)),
            txt(t, g, tr("comp_default"), ox + w / 2f, oy + 162f, 17f, 600, WHITE),
            r(t, tr("button"), g, ox + 12f, oy + 194f, w - 24f, 48f, 24f, pill),
            txt(t, g, tr("comp_destructive"), ox + w / 2f, oy + 218f, 17f, 600, red(t)),
            r(t, tr("button"), g, ox + 12f, oy + 250f, w - 24f, 48f, 24f, pill),
            txt(t, g, tr("cancel"), ox + w / 2f, oy + 274f, 17f, 600, label(t)),
        )
    }

    /** Контекстное меню iOS 26: ряд из трёх кнопок со значками, действия с горячими клавишами, разделы и подменю. */
    private fun menu26(t: Tone, g: String, ox: Float, oy: Float): List<Node> {
        val w = 250f
        val gray = label2(t)
        val sep = pick(t, 0x1F000000, 0x33FFFFFF)
        val list = ArrayList<Node>()
        list += glassPanel(r(t, tr("container"), g, ox, oy, w, 612f, 30f, 0), t, 0).copy(fill = pick(t, 0xE6EBEBEB, 0xE62C2C2E))
        // верхний ряд
        list += r(t, tr("container"), g, ox + 10f, oy + 11f, 72f, 58f, 16f, pick(t, 0x1A000000, 0x26FFFFFF))
        val tops = listOf(tr("comp_label"), tr("comp_label"), tr("comp_destructive_short"))
        for ((i, l) in tops.withIndex()) {
            val cx = ox + 46f + i * 79f
            val col = if (i == 2) red(t) else label(t)
            list += ic(t, g, "star", cx, oy + 28f, 22f, col) { star(g, cx, oy + 28f, 20f, col) }
            list += txt(t, g, l, cx, oy + 55f, 11f, if (i == 2) 600 else 500, col)
        }
        fun divider(y: Float) { list += r(t, tr("divider"), g, ox + 17f, oy + y, w - 34f, 0.5f, 0f, sep) }
        fun action(cy: Float, text: String, key: String, col: Int, kcol: Int, two: Boolean = false) {
            list += slot(t, g, ox + 37f, cy, 17f, col)
            if (two) {
                val parts = text.split('\n')
                list += txtLeft(t, g, parts[0], ox + 61f, cy - 10.5f, 17f, 400, col)
                list += txtLeft(t, g, parts.getOrElse(1) { "" }, ox + 61f, cy + 10.5f, 17f, 400, col)
            } else list += txtLeft(t, g, text, ox + 61f, cy, 17f, 400, col)
            list += txtRight(t, g, key, ox + w - 17f, cy, 14f, 400, kcol)
        }
        fun submenu(cy: Float, text: String) {
            val parts = text.split('\n')
            if (parts.size == 1) list += txtLeft(t, g, text, ox + 23f, cy, 17f, 400, label(t))
            else { list += txtLeft(t, g, parts[0], ox + 23f, cy - 10.5f, 17f, 400, label(t)); list += txtLeft(t, g, parts[1], ox + 23f, cy + 10.5f, 17f, 400, label(t)) }
            list += ic(t, g, "next", ox + w - 22f, cy, 16f, label(t)) { listOf(chevron(g, ox + w - 22f, cy, label(t), 10f, 2f)) }
        }
        divider(80f)
        action(112f, tr("comp_label"), "⌘ A", label(t), gray)
        action(155f, tr("comp_disabled"), "⌘ B", label3(t), label3(t))
        action(207f, tr("comp_destructive_action"), "⌘ C", red(t), gray, two = true)
        divider(251f)
        action(283f, tr("comp_action"), "", label(t), gray)
        divider(315f)
        list += txtLeft(t, g, tr("comp_section"), ox + 23f, oy + 338f, 12f, 400, label3(t))
        submenu(378f, tr("comp_submenu"))
        submenu(420f, tr("comp_submenu"))
        submenu(473f, tr("comp_submenu_long"))
        divider(516f)
        list += txtLeft(t, g, tr("comp_section"), ox + 23f, oy + 539f, 12f, 400, label3(t))
        action(580f, tr("comp_action"), "⌘ Y", label(t), gray)
        return list
    }

    val list: List<ComponentDef> = listOf(
        def("ios26-alert", "iOS 26 alert", 300f, 306f) { ox, oy, g, t -> alert26(t, g, ox, oy) },
        def("ios26-menu", "iOS 26 context menu", 250f, 612f) { ox, oy, g, t -> menu26(t, g, ox, oy) },
        def("ios-btn-filled", "iOS filled button", 200f, 50f) { ox, oy, g, t ->
            listOf(glass(r(t, tr("container"), g, ox, oy, 200f, 50f, 25f, 0), t).copy(fill = (blue(t) and 0x00FFFFFF) or 0xB3000000.toInt()),
                txt(t, g, "Continue", ox + 100f, oy + 25f, 17f, 600, WHITE))
        },
        def("ios-btn-tinted", "iOS tinted button", 200f, 50f) { ox, oy, g, t ->
            listOf(glass(r(t, tr("container"), g, ox, oy, 200f, 50f, 25f, 0), t).copy(fill = (blue(t) and 0x00FFFFFF) or 0x33000000),
                txt(t, g, "Continue", ox + 100f, oy + 25f, 17f, 600, blue(t)))
        },
        def("ios-btn-plain", "iOS plain button", 120f, 44f) { ox, oy, g, t ->
            listOf(txt(t, g, "Button", ox + 60f, oy + 22f, 17f, 400, blue(t)))
        },
        def("ios-btn-glass", "iOS glass button", 200f, 50f) { ox, oy, g, t ->
            listOf(glass(r(t, tr("container"), g, ox, oy, 200f, 50f, 25f, 0), t),
                txt(t, g, "Continue", ox + 100f, oy + 25f, 17f, 600, label(t)))
        },
        def("ios-btn-glass-icon", "iOS glass round button", 52f, 52f) { ox, oy, g, t ->
            listOf(
                glass(r(t, tr("container"), g, ox, oy, 52f, 52f, 26f, 0), t),
                r(t, tr("icon"), g, ox + 15f, oy + 24.7f, 22f, 2.6f, 1.3f, label(t)),
                r(t, tr("icon"), g, ox + 24.7f, oy + 15f, 2.6f, 22f, 1.3f, label(t)),
            )
        },
        def("ios-switch-on", "iOS switch (on)", 64f, 28f) { ox, oy, g, t ->
            listOf(r(t, tr("track"), g, ox, oy, 64f, 28f, 14f, green(t)).ios("itrack", switchOff(t), green(t)),
                glassThumb(r(t, tr("thumb"), g, ox + 22f, oy + 2f, 40f, 24f, 12f, WHITE), t).ios("ithumb"))
        },
        def("ios-switch-off", "iOS switch (off)", 64f, 28f) { ox, oy, g, t ->
            listOf(r(t, tr("track"), g, ox, oy, 64f, 28f, 14f, switchOff(t)).ios("itrack", switchOff(t), green(t)),
                glassThumb(r(t, tr("thumb"), g, ox + 2f, oy + 2f, 40f, 24f, 12f, WHITE), t).ios("ithumb"))
        },
        def("ios-segmented", "iOS segmented control", 280f, 32f) { ox, oy, g, t ->
            val seg = 280f / 3f
            listOf(
                r(t, tr("container"), g, ox, oy, 280f, 32f, 16f, fillSoft(t)),
                glassThumb(r(t, tr("thumb"), g, ox + 2f, oy + 2f, seg - 4f, 28f, 14f, 0), t).copy(widget = "pick:ind/g"),
                txt(t, g, "Day", ox + seg * 0.5f, oy + 16f, 13f, 600, label(t)).item(0, label(t), label(t)),
                txt(t, g, "Week", ox + seg * 1.5f, oy + 16f, 13f, 500, label(t)).item(1, label(t), label(t)),
                txt(t, g, "Month", ox + seg * 2.5f, oy + 16f, 13f, 500, label(t)).item(2, label(t), label(t)),
            )
        },
        def("ios-slider", "iOS slider", 300f, 28f) { ox, oy, g, t ->
            listOf(
                r(t, tr("track"), g, ox, oy + 12f, 300f, 4f, 2f, pick(t, 0xFFE5E5EA, 0xFF3A3A3C)).copy(widget = "slider:track"),
                r(t, tr("track"), g, ox, oy + 12f, 150f, 4f, 2f, blue(t)).copy(widget = "slider:active"),
                glassThumb(o(t, tr("thumb"), g, ox + 136f, oy, 28f, WHITE), t).copy(widget = "slider:thumb"),
            )
        },
        def("ios-search", "iOS search field", 358f, 36f) { ox, oy, g, t ->
            buildList {
                add(bar(r(t, tr("container"), g, ox, oy, 358f, 36f, 18f, 0), t))
                addAll(magnifier(g, ox + 22f, oy + 18f, 16f, label2(t)))
                add(txtLeft(t, g, tr("search"), ox + 38f, oy + 18f, 17f, 400, label2(t)))
            }
        },
        def("ios-edge-top", "iOS top fade (scroll edge)", 375f, 120f) { ox, oy, g, t -> listOf(scrim(t, g, ox, oy, 375f, 120f)) },
        def("ios-nav-bar", "iOS navigation (glass back button)", 375f, 120f) { ox, oy, g, t ->
            buildList {
                add(scrim(t, g, ox, oy, 375f, 120f))
                add(glass(r(t, tr("container"), g, ox + 16f, oy + 56f, 44f, 44f, 22f, 0), t))
                addAll(ic(t, g, "back", ox + 37f, oy + 78f, 24f, label(t)) { listOf(chevronLeft(g, ox + 37f, oy + 78f, label(t))) })
                add(txt(t, g, tr("title"), ox + 187.5f, oy + 78f, 17f, 600, label(t)))
            }
        },
        def("ios-nav-large", "iOS large title", 375f, 160f) { ox, oy, g, t ->
            buildList {
                add(scrim(t, g, ox, oy, 375f, 120f))
                add(glass(r(t, tr("container"), g, ox + 16f, oy + 56f, 44f, 44f, 22f, 0), t))
                addAll(ic(t, g, "back", ox + 37f, oy + 78f, 24f, label(t)) { listOf(chevronLeft(g, ox + 37f, oy + 78f, label(t))) })
                add(txtLeft(t, g, tr("title"), ox + 16f, oy + 136f, 34f, 700, label(t)))
            }
        },
        def("ios-section-header", "iOS section header", 343f, 28f) { ox, oy, g, t ->
            listOf(txtLeft(t, g, "SECTION", ox + 16f, oy + 14f, 15f, 600, label2(t)))
        },
        def("ios-section-footer", "iOS section footer", 343f, 54f) { ox, oy, g, t ->
            listOf(
                txtLeft(t, g, tr("dialog_text"), ox + 16f, oy + 10f, 13f, 400, label2(t)),
                txtLeft(t, g, tr("dialog_text"), ox + 16f, oy + 28f, 13f, 400, label2(t)),
            )
        },
        def("ios-card-stat", "iOS stat card", 343f, 112f) { ox, oy, g, t ->
            listOf(
                r(t, tr("container"), g, ox, oy, 343f, 112f, 26f, card(t)),
                txtLeft(t, g, "80", ox + 16f, oy + 38f, 48f, 700, label(t)),
                txtLeft(t, g, "%", ox + 78f, oy + 48f, 20f, 600, label(t)),
                txtLeft(t, g, tr("message"), ox + 16f, oy + 70f, 15f, 600, label(t)),
                r(t, tr("track"), g, ox + 16f, oy + 88f, 311f, 8f, 4f, fillSoft(t)),
                r(t, tr("track"), g, ox + 16f, oy + 88f, 248f, 8f, 4f, pick(t, 0xFF8E8E93, 0xFF8E8E93)),
            )
        },
        def("ios-tab-bar", "iOS tab bar (glass, floating)", 360f, 64f) { ox, oy, g, t ->
            tabBar(t, g, ox, oy, listOf("Home", "Search", "Library", "Profile"), 0, 360f, 64f)
        },
        def("ios-list-group", "iOS inset grouped list", 343f, 156f) { ox, oy, g, t ->
            buildList {
                add(r(t, tr("container"), g, ox, oy, 343f, 156f, 26f, card(t)))
                val rows = listOf("Wi-Fi" to "Home", "Bluetooth" to "On", "Notifications" to "")
                for ((i, row) in rows.withIndex()) {
                    val cy = oy + 26f + i * 52f
                    add(txtLeft(t, g, row.first, ox + 16f, cy, 17f, 400, label(t)))
                    if (row.second.isNotEmpty()) add(txtRight(t, g, row.second, ox + 306f, cy, 17f, 400, label2(t)))
                    addAll(ic(t, g, "next", ox + 322f, cy, 20f, label3(t)) { listOf(chevron(g, ox + 322f, cy, label3(t), 12f, 2f)) })
                    if (i < rows.lastIndex) add(r(t, tr("divider"), g, ox + 16f, oy + 52f + i * 52f, 311f, 0.5f, 0f, separator(t)))
                }
            }
        },
        def("ios-list-switch", "iOS list row with switch", 343f, 52f) { ox, oy, g, t ->
            listOf(
                r(t, tr("container"), g, ox, oy, 343f, 52f, 26f, card(t)),
                txtLeft(t, g, "Airplane Mode", ox + 16f, oy + 26f, 17f, 400, label(t)),
                r(t, tr("track"), g, ox + 263f, oy + 12f, 64f, 28f, 14f, green(t)).ios("itrack", switchOff(t), green(t)),
                glassThumb(r(t, tr("thumb"), g, ox + 285f, oy + 14f, 40f, 24f, 12f, WHITE), t).ios("ithumb"),
            )
        },
        def("ios-alert", "iOS alert (18)", 270f, 160f) { ox, oy, g, t ->
            val bg = pick(t, 0xE6F2F2F2, 0xE62C2C2E)
            listOf(
                glassPanel(r(t, tr("window"), g, ox, oy, 270f, 160f, 26f, 0), t, bg),
                txt(t, g, tr("title"), ox + 135f, oy + 34f, 17f, 600, label(t)),
                txt(t, g, tr("message"), ox + 135f, oy + 68f, 13f, 400, label(t)),
                r(t, tr("divider"), g, ox, oy + 116f, 270f, 0.5f, 0f, separator(t)),
                r(t, tr("divider"), g, ox + 135f, oy + 116f, 0.5f, 44f, 0f, separator(t)),
                txt(t, g, tr("cancel"), ox + 67.5f, oy + 138f, 17f, 400, blue(t)),
                txt(t, g, tr("ok"), ox + 202.5f, oy + 138f, 17f, 600, blue(t)),
            )
        },
        def("ios-action-sheet", "iOS action sheet (18)", 358f, 214f) { ox, oy, g, t ->
            val bg = pick(t, 0xE6F2F2F2, 0xE62C2C2E)
            listOf(
                glassPanel(r(t, tr("container"), g, ox, oy, 358f, 148f, 26f, 0), t, bg),
                txt(t, g, tr("title"), ox + 179f, oy + 24f, 13f, 600, label2(t)),
                r(t, tr("divider"), g, ox, oy + 48f, 358f, 0.5f, 0f, separator(t)),
                txt(t, g, "Edit", ox + 179f, oy + 76f, 20f, 400, blue(t)),
                r(t, tr("divider"), g, ox, oy + 100f, 358f, 0.5f, 0f, separator(t)),
                txt(t, g, "Delete", ox + 179f, oy + 124f, 20f, 400, red(t)),
                glassPanel(r(t, tr("container"), g, ox, oy + 156f, 358f, 58f, 29f, 0), t, bg),
                txt(t, g, tr("cancel"), ox + 179f, oy + 185f, 20f, 600, blue(t)),
            )
        },
        def("ios-sheet", "iOS sheet", 390f, 300f) { ox, oy, g, t ->
            listOf(
                glassPanel(r(t, tr("container"), g, ox, oy, 390f, 300f, 38f, 0), t, (grouped(t) and 0x00FFFFFF) or 0xE6000000.toInt()),
                r(t, tr("handle"), g, ox + 177f, oy + 8f, 36f, 5f, 2.5f, label3(t)),
                txt(t, g, tr("title"), ox + 195f, oy + 40f, 17f, 600, label(t)),
                txtLeft(t, g, tr("dialog_text"), ox + 20f, oy + 80f, 15f, 400, label2(t)),
            )
        },
        def("ios-widget", "iOS widget", 158f, 158f) { ox, oy, g, t ->
            listOf(
                r(t, tr("container"), g, ox, oy, 158f, 158f, 22f, card(t)).copy(shadowBlur = 12f, shadowDy = 3f, shadowColor = 0x1F000000),
                txtLeft(t, g, "Today", ox + 16f, oy + 24f, 13f, 600, red(t)),
                txtLeft(t, g, "72", ox + 16f, oy + 70f, 54f, 300, label(t)),
                txtLeft(t, g, "Sunny", ox + 16f, oy + 130f, 15f, 500, label(t)),
                txtLeft(t, g, "H 75  L 61", ox + 16f, oy + 146f, 12f, 400, label2(t)),
            )
        },
        def("ios-app-icon", "iOS app icon", 60f, 60f) { ox, oy, g, t ->
            listOf(
                r(t, tr("container"), g, ox, oy, 60f, 60f, 13.4f, blue(t)),
                txt(t, g, "A", ox + 30f, oy + 30f, 32f, 700, WHITE),
            )
        },
    )

    // ------------------------------------------------------------------ Glasmio: метрики как у компонентов библиотеки

    /** Кнопка-капсула GlasmioButton: Small 28 (текст 15), Medium 34 (текст 17). */
    private fun glasmioButton(t: Tone, g: String, ox: Float, oy: Float, w: Float, h: Float, size: Float): List<Node> = listOf(
        glass(r(t, tr("container"), g, ox, oy, w, h, h / 2f, 0), t),
        txt(t, g, "Button", ox + w / 2f, oy + h / 2f, size, 500, label(t)),
    )

    /** Меню Liquid Glass: строки по 44, поле сверху и снизу по 10, разделитель перед опасным действием. */
    private fun glasmioMenu(t: Tone, g: String, ox: Float, oy: Float): List<Node> = buildList {
        add(glassPanel(r(t, tr("container"), g, ox, oy, 250f, 208f, 26f, 0), t, 0).copy(fill = pick(t, 0xCCF2F2F7, 0xCC2C2C2E)))
        val rows = listOf("Copy", "Duplicate", "Share", "Delete")
        for ((i, row) in rows.withIndex()) {
            val last = i == rows.lastIndex
            val cy = oy + 10f + 22f + i * 44f + if (last) 12f else 0f
            val col = if (last) red(t) else label(t)
            add(slot(t, g, ox + 30f, cy, 18f, col))
            add(txtLeft(t, g, row, ox + 52f, cy, 17f, 400, col))
        }
        add(r(t, tr("divider"), g, ox + 20f, oy + 147.5f, 210f, 1f, 0.5f, pick(t, 0x1F000000, 0x33FFFFFF)))
    }

    val glasmio: List<ComponentDef> = listOf(
        def("glm-toolbar", "Glasmio toolbar group", 140f, 44f) { ox, oy, g, t ->
            buildList {
                add(glass(r(t, tr("container"), g, ox, oy, 140f, 44f, 22f, 0), t))
                addAll(ic(t, g, "back", ox + 26f, oy + 22f, 22f, label(t)) { listOf(chevronLeft(g, ox + 26f, oy + 22f, label(t), 18f)) })
                addAll(ic(t, g, "plus", ox + 70f, oy + 22f, 22f, label(t)) {
                    listOf(
                        r(t, tr("icon"), g, ox + 61f, oy + 21f, 18f, 2f, 1f, label(t)),
                        r(t, tr("icon"), g, ox + 69f, oy + 13f, 2f, 18f, 1f, label(t)),
                    )
                })
                addAll(ic(t, g, "star", ox + 114f, oy + 22f, 22f, label(t)) { star(g, ox + 114f, oy + 22f, 20f, label(t)) })
            }
        },
        def("glm-btn-small", "Glasmio button (small)", 76f, 28f) { ox, oy, g, t -> glasmioButton(t, g, ox, oy, 76f, 28f, 15f) },
        def("glm-btn-medium", "Glasmio button (medium)", 92f, 34f) { ox, oy, g, t -> glasmioButton(t, g, ox, oy, 92f, 34f, 17f) },
        def("glm-textfield", "Glasmio text field", 343f, 52f) { ox, oy, g, t ->
            listOf(
                r(t, tr("container"), g, ox, oy, 343f, 52f, 26f, card(t)),
                txtLeft(t, g, tr("title"), ox + 16f, oy + 26f, 17f, 400, label3(t)),
            )
        },
        def("glm-stepper", "Glasmio stepper", 92f, 32f) { ox, oy, g, t ->
            listOf(
                r(t, tr("container"), g, ox, oy, 92f, 32f, 16f, fillSoft(t)),
                r(t, tr("divider"), g, ox + 45.5f, oy + 4f, 1f, 24f, 0.5f, separator(t)),
                r(t, tr("icon"), g, ox + 15f, oy + 15f, 16f, 2f, 1f, label(t)),
                r(t, tr("icon"), g, ox + 61f, oy + 15f, 16f, 2f, 1f, label(t)),
                r(t, tr("icon"), g, ox + 68f, oy + 8f, 2f, 16f, 1f, label(t)),
            )
        },
        def("glm-page-control", "Glasmio page control", 72f, 24f) { ox, oy, g, t ->
            buildList {
                add(glass(r(t, tr("container"), g, ox, oy, 72f, 24f, 12f, 0), t))
                for (i in 0..3) add(o(t, tr("icon"), g, ox + 12f + i * 14f, oy + 9f, 6f, if (i == 0) label(t) else label3(t)))
            }
        },
        def("glm-progress", "Glasmio progress bar", 280f, 6f) { ox, oy, g, t ->
            listOf(
                r(t, tr("track"), g, ox, oy, 280f, 6f, 3f, fillSoft(t)),
                r(t, tr("track"), g, ox, oy, 180f, 6f, 3f, blue(t)),
            )
        },
        def("glm-activity", "Glasmio activity indicator", 28f, 28f) { ox, oy, g, t ->
            (0 until 8).map { i ->
                val a = Math.PI * i / 4
                val cx = ox + 14f + (Math.sin(a) * 9.5).toFloat()
                val cy = oy + 14f - (Math.cos(a) * 9.5).toFloat()
                r(t, tr("icon"), g, cx - 1.4f, cy - 4f, 2.8f, 8f, 1.4f, label2(t)).copy(rotation = i * 45f, opacity = 1f - i * 0.1f)
            }
        },
        def("glm-menu", "Glasmio menu", 250f, 208f) { ox, oy, g, t -> glasmioMenu(t, g, ox, oy) },
        def("glm-checklist", "Glasmio checklist", 343f, 156f) { ox, oy, g, t ->
            buildList {
                add(r(t, tr("container"), g, ox, oy, 343f, 156f, 26f, card(t)))
                val rows = listOf("Small", "Medium", "Large")
                for ((i, row) in rows.withIndex()) {
                    val cy = oy + 26f + i * 52f
                    add(txtLeft(t, g, row, ox + 16f, cy, 17f, 400, label(t)))
                    if (i == 1) add(line(tr("icon"), g, ox + 310f, cy - 6f, 16f, 12f, listOf(0f to 0.55f, 0.35f to 1f, 1f to 0f), blue(t), 2.4f))
                    if (i < rows.lastIndex) add(r(t, tr("divider"), g, ox + 16f, oy + 52f + i * 52f, 311f, 0.5f, 0f, separator(t)))
                }
            }
        },
        def("glm-datetime", "Glasmio date and time", 343f, 52f) { ox, oy, g, t ->
            listOf(
                r(t, tr("container"), g, ox, oy, 343f, 52f, 26f, card(t)),
                txtLeft(t, g, "Starts", ox + 16f, oy + 26f, 17f, 400, label(t)),
                r(t, tr("button"), g, ox + 147f, oy + 9f, 114f, 34f, 17f, fillSoft(t)),
                txt(t, g, "Dec 25, 2026", ox + 204f, oy + 26f, 15f, 400, label(t)),
                r(t, tr("button"), g, ox + 267f, oy + 9f, 64f, 34f, 17f, fillSoft(t)),
                txt(t, g, "09:41", ox + 299f, oy + 26f, 15f, 400, label(t)),
            )
        },
    )
}
