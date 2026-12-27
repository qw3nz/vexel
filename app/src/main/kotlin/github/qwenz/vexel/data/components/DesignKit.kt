package github.qwenz.vexel.data

import github.qwenz.vexel.i18n.tr
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** Крупные блоки для макетов экранов: системные панели, клавиатура, чат, карточки, диаграммы, календарь. Цвета - по тону проекта. */
object DesignKit {
    private fun box(t: Tone, g: String, x: Float, y: Float, w: Float, h: Float, corner: Float, tok: Int, name: String = tr("container")) =
        Components.rect(t, name, g, x, y, w, h, corner, tok)

    private fun dot(t: Tone, g: String, x: Float, y: Float, d: Float, tok: Int) = Components.oval(t, tr("icon"), g, x, y, d, d, tok)

    private fun txt(t: Tone, g: String, s: String, x: Float, cy: Float, size: Float, weight: Int, tok: Int) =
        Components.labelLeft(t, g, s, x, cy, size, weight, tok)

    private fun mid(t: Tone, g: String, s: String, cx: Float, cy: Float, size: Float, weight: Int, tok: Int) =
        Components.label(t, g, s, cx, cy, size, weight, tok)

    private fun num(v: Float) = String.format(Locale.US, "%.4f", v)

    /** Контур из точек в долях рамки; [closed] - замкнутый и залитый, иначе линия толщиной [sw]. */
    private fun path(t: Tone, g: String, x: Float, y: Float, w: Float, h: Float, pts: List<Pair<Float, Float>>, tok: Int, closed: Boolean, sw: Float = 0f): Node {
        val d = pts.mapIndexed { i, (px, py) -> (if (i == 0) "M " else "L ") + num(px) + " " + num(py) }.joinToString(" ") + if (closed) " Z" else ""
        val c = t.color(tok)
        return Node(newId(), NodeKind.PATH, tr("icon"), x, y, w, h, path = d, group = g,
            fill = if (closed) c else 0, fillToken = if (closed) tok else -1,
            stroke = if (closed) 0 else c, strokeToken = if (closed) -1 else tok, strokeWidth = sw)
    }

    private fun star(t: Tone, g: String, x: Float, y: Float, d: Float, tok: Int): Node {
        val pts = (0 until 10).map { i ->
            val a = -Math.PI / 2 + Math.PI * i / 5
            val r = if (i % 2 == 0) 0.5f else 0.21f
            (0.5f + r * cos(a).toFloat()) to (0.5f + r * sin(a).toFloat())
        }
        return path(t, g, x, y, d, d, pts, tok, true)
    }

    private fun signal(t: Tone, g: String, x: Float, y: Float) = listOf(
        path(t, g, x, y, 14f, 12f, listOf(1f to 0f, 1f to 1f, 0f to 1f), Tok.ON_SURFACE, true),
        box(t, g, x + 20f, y + 1f, 20f, 10f, 3f, Tok.ON_SURFACE, tr("icon")),
        box(t, g, x + 41f, y + 4f, 2f, 4f, 1f, Tok.ON_SURFACE, tr("icon")),
    )

    private fun arc(t: Tone, g: String, x: Float, y: Float, d: Float, from: Float, to: Float, tok: Int, sw: Float): Node {
        val steps = maxOf(2, ((to - from) * 72).toInt())
        val pts = (0..steps).map { i ->
            val a = -Math.PI / 2 + 2 * Math.PI * (from + (to - from) * i / steps)
            (0.5f + 0.5f * cos(a).toFloat()) to (0.5f + 0.5f * sin(a).toFloat())
        }
        return path(t, g, x, y, d, d, pts, tok, false, sw)
    }

    /** Клавиатура: [lang] 'en' или 'ru'. */
    fun keyboard(t: Tone, g: String, ox: Float, oy: Float, lang: String = "en"): List<Node> = buildList {
        add(box(t, g, ox, oy, 360f, 232f, 0f, Tok.SURFACE_CONTAINER))
        fun key(x: Float, y: Float, w: Float, s: String, tok: Int = Tok.SURFACE_HIGHEST) {
            add(box(t, g, ox + x, oy + y, w, 46f, 8f, tok, tr("button")))
            if (s.isNotEmpty()) add(mid(t, g, s, ox + x + w / 2f, oy + y + 23f, if (s.length > 1) 13f else 19f, 400, Tok.ON_SURFACE))
        }
        /** Ряд букв по центру; ширина клавиши подбирается по самому длинному ряду. */
        fun row(letters: String, y: Float, longest: Int, side: Float) {
            val step = (356f - 2 * side) / longest
            val w = step - 4f
            val left = (360f - (letters.length * step - 4f)) / 2f
            letters.forEachIndexed { i, c -> key(left + i * step, y, w, c.toString()) }
        }
        val rows = if (lang == "ru") listOf("йцукенгшщзх", "фывапролджэ", "ячсмитьбю") else listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        row(rows[0], 10f, rows[0].length, 0f)
        row(rows[1], 64f, rows[0].length, 0f)
        row(rows[2], 118f, if (lang == "ru") 9 else 7, 50f)
        key(4f, 118f, 46f, "⇧", Tok.SECONDARY_CONTAINER)
        key(310f, 118f, 46f, "⌫", Tok.SECONDARY_CONTAINER)
        key(4f, 172f, 52f, "?123", Tok.SECONDARY_CONTAINER)
        key(60f, 172f, 32f, ",")
        key(96f, 172f, 168f, "")
        key(268f, 172f, 32f, ".")
        key(304f, 172f, 52f, "↵", Tok.PRIMARY_CONTAINER)
    }

    /** Диаграмма-столбики: значения 0..100, выделенный столбик и подписи под ними. */
    fun barChart(t: Tone, g: String, ox: Float, oy: Float, values: List<Int> = listOf(40, 68, 49, 92, 74, 31, 55),
                 highlight: Int = 3, labels: List<String> = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")): List<Node> = buildList {
        add(box(t, g, ox, oy, 328f, 208f, 20f, Tok.SURFACE_CONTAINER))
        add(txt(t, g, "Weekly activity", ox + 16f, oy + 26f, 16f, 500, Tok.ON_SURFACE))
        val step = 294f / values.size.coerceAtLeast(1)
        val w = step * 2f / 3f
        for ((i, v) in values.withIndex()) {
            val x = ox + 24f + i * step
            val h = (v.coerceIn(0, 100) * BAR_MAX / 100f).coerceAtLeast(2f)
            add(box(t, g, x, oy + 176f - h, w, h, minOf(8f, w / 2f, h / 2f), if (i == highlight) Tok.PRIMARY else Tok.PRIMARY_CONTAINER, tr("progress")))
            add(mid(t, g, labels.getOrElse(i) { (i + 1).toString() }, x + w / 2f, oy + 190f, 11f, 500, Tok.ON_SURFACE_VARIANT))
        }
    }

    /** Самый высокий столбик диаграммы в dp. */
    const val BAR_MAX = 130f

    /** Кольцевая диаграмма: доли в процентах (по часовой с верха). С одной долей под дугой рисуется дорожка. */
    fun donut(t: Tone, g: String, ox: Float, oy: Float, values: List<Int> = listOf(55, 25, 14),
              label: String = "${values.firstOrNull() ?: 0}%", sub: String = "done"): List<Node> = buildList {
        val gap = if (values.size > 1) 0.02f else 0f
        val room = 1f - gap * values.size
        val sum = values.sumOf { it.coerceAtLeast(0) } / 100f
        val k = if (sum > room && sum > 0f) room / sum else 1f
        if (values.size == 1) add(arc(t, g, ox + 12f, oy + 12f, 136f, 0f, 1f, Tok.SURFACE_HIGHEST, 20f).copy(name = tr("track")))
        val colors = listOf(Tok.PRIMARY, Tok.TERTIARY, Tok.SECONDARY, Tok.PRIMARY_CONTAINER, Tok.ERROR)
        var from = 0f
        for ((i, v) in values.withIndex()) {
            val len = v.coerceAtLeast(0) / 100f * k
            add(arc(t, g, ox + 12f, oy + 12f, 136f, from, from + len.coerceAtLeast(0.005f), colors[i % colors.size], 20f))
            from += len + gap
        }
        add(mid(t, g, label, ox + 80f, oy + 74f, 28f, 700, Tok.ON_SURFACE))
        add(mid(t, g, sub, ox + 80f, oy + 98f, 13f, 400, Tok.ON_SURFACE_VARIANT))
    }

    /** Ряд звёзд: [value] из [count] закрашены. */
    fun rating(t: Tone, g: String, ox: Float, oy: Float, count: Int = 5, value: Int = 4): List<Node> =
        (0 until count).map { i -> star(t, g, ox + i * 28f, oy, 24f, if (i < value) Tok.PRIMARY else Tok.OUTLINE_VARIANT) }

    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    /** Дней в месяце и номер столбца первого числа (понедельник - 0). [month] 0..11. */
    fun monthShape(year: Int, month: Int): Pair<Int, Int> {
        val c = java.util.GregorianCalendar(year, month, 1)
        return c.getActualMaximum(java.util.Calendar.DAY_OF_MONTH) to (c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
    }

    /** Календарь на месяц; выбранный день обведён кружком ([selected] = 0 - без него). */
    fun calendar(t: Tone, g: String, ox: Float, oy: Float, year: Int = 2026, month: Int = 11, selected: Int = 25): List<Node> = buildList {
        val (days, offset) = monthShape(year, month)
        val rows = (offset + days - 1) / 7 + 1
        add(box(t, g, ox, oy, 328f, 90f + rows * 42f, 24f, Tok.SURFACE_CONTAINER))
        add(txt(t, g, "${months[month]} $year", ox + 20f, oy + 30f, 16f, 500, Tok.ON_SURFACE))
        add(mid(t, g, "‹", ox + 268f, oy + 30f, 22f, 400, Tok.ON_SURFACE_VARIANT))
        add(mid(t, g, "›", ox + 304f, oy + 30f, 22f, 400, Tok.ON_SURFACE_VARIANT))
        listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d -> add(mid(t, g, d, ox + 32f + i * 44f, oy + 66f, 12f, 500, Tok.ON_SURFACE_VARIANT)) }
        for (day in 1..days) {
            val cell = offset + day - 1
            val cx = ox + 32f + (cell % 7) * 44f
            val cy = oy + 100f + (cell / 7) * 42f
            if (day == selected) add(dot(t, g, cx - 17f, cy - 17f, 34f, Tok.PRIMARY))
            add(mid(t, g, day.toString(), cx, cy, 14f, 400, if (day == selected) Tok.ON_PRIMARY else Tok.ON_SURFACE))
        }
    }

    /** Заглушка загрузки: круг и [lines] полосок. */
    fun skeleton(t: Tone, g: String, ox: Float, oy: Float, lines: Int = 3): List<Node> = buildList {
        add(dot(t, g, ox, oy, 56f, Tok.SURFACE_HIGHEST))
        for (i in 0 until lines) {
            val h = if (i == 0) 12f else 10f
            val w = if (i == 0) 180f else if (i == lines - 1) 140f else 256f
            val y = if (i == 0) 6f else 26f + (i - 1) * 17f
            add(box(t, g, ox + 72f, oy + y, w, h, h / 2f, if (i == 0) Tok.SURFACE_HIGHEST else Tok.SURFACE_HIGH, tr("track")))
        }
    }

    val list: List<ComponentDef> = listOf(
        ComponentDef("kit-status-android", "Status bar", 360f, 36f) { ox, oy, g, t ->
            listOf(txt(t, g, "9:41", ox + 16f, oy + 18f, 14f, 500, Tok.ON_SURFACE)) + signal(t, g, ox + 299f, oy + 12f)
        },
        ComponentDef("kit-status-ios", "Status bar (iPhone)", 375f, 54f) { ox, oy, g, t ->
            listOf(
                txt(t, g, "9:41", ox + 30f, oy + 28f, 17f, 600, Tok.ON_SURFACE),
                Components.rect(t, tr("container"), g, ox + 125f, oy + 11f, 125f, 36f, 18f, -1).copy(fill = 0xFF000000.toInt()),
            ) + signal(t, g, ox + 302f, oy + 22f)
        },
        ComponentDef("kit-gesture-bar", "Gesture bar", 360f, 24f) { ox, oy, g, t ->
            listOf(box(t, g, ox + 126f, oy + 10f, 108f, 4f, 2f, Tok.ON_SURFACE, tr("handle")))
        },
        ComponentDef("kit-keyboard", "Keyboard", 360f, 232f) { ox, oy, g, t -> keyboard(t, g, ox, oy) },
        ComponentDef("kit-chat-in", "Message (incoming)", 260f, 62f) { ox, oy, g, t ->
            listOf(
                box(t, g, ox, oy, 260f, 62f, 20f, Tok.SURFACE_HIGH),
                txt(t, g, "Are we still on for today?", ox + 16f, oy + 23f, 14f, 400, Tok.ON_SURFACE),
                txt(t, g, "09:41", ox + 16f, oy + 46f, 11f, 400, Tok.ON_SURFACE_VARIANT),
            )
        },
        ComponentDef("kit-chat-out", "Message (outgoing)", 220f, 44f) { ox, oy, g, t ->
            listOf(
                box(t, g, ox, oy, 220f, 44f, 20f, Tok.PRIMARY),
                txt(t, g, "Sure, see you at six", ox + 16f, oy + 22f, 14f, 400, Tok.ON_PRIMARY),
            )
        },
        ComponentDef("kit-chat-input", "Message input", 360f, 64f) { ox, oy, g, t ->
            listOf(
                box(t, g, ox, oy, 360f, 64f, 0f, Tok.SURFACE_CONTAINER),
                box(t, g, ox + 12f, oy + 8f, 284f, 48f, 24f, Tok.SURFACE_HIGHEST, tr("track")),
                txt(t, g, "Message", ox + 30f, oy + 32f, 16f, 400, Tok.ON_SURFACE_VARIANT),
                dot(t, g, ox + 304f, oy + 8f, 48f, Tok.PRIMARY),
                path(t, g, ox + 319f, oy + 23f, 20f, 18f, listOf(0f to 0f, 1f to 0.5f, 0f to 1f, 0.2f to 0.5f), Tok.ON_PRIMARY, true),
            )
        },
        ComponentDef("kit-login", "Login form", 320f, 268f) { ox, oy, g, t ->
            listOf(
                txt(t, g, "Welcome back", ox, oy + 18f, 28f, 700, Tok.ON_SURFACE),
                box(t, g, ox, oy + 52f, 320f, 56f, 14f, Tok.SURFACE_HIGH, tr("track")),
                txt(t, g, "Email", ox + 16f, oy + 80f, 16f, 400, Tok.ON_SURFACE_VARIANT),
                box(t, g, ox, oy + 120f, 320f, 56f, 14f, Tok.SURFACE_HIGH, tr("track")),
                txt(t, g, "Password", ox + 16f, oy + 148f, 16f, 400, Tok.ON_SURFACE_VARIANT),
                box(t, g, ox, oy + 192f, 320f, 48f, 24f, Tok.PRIMARY, tr("button")),
                mid(t, g, "Log in", ox + 160f, oy + 216f, 15f, 600, Tok.ON_PRIMARY),
                mid(t, g, "Forgot password?", ox + 160f, oy + 258f, 13f, 500, Tok.PRIMARY),
            )
        },
        ComponentDef("kit-product", "Product card", 172f, 236f) { ox, oy, g, t ->
            listOf(
                box(t, g, ox, oy, 172f, 236f, 20f, Tok.SURFACE_CONTAINER),
                box(t, g, ox + 8f, oy + 8f, 156f, 132f, 14f, Tok.SECONDARY_CONTAINER, tr("background")),
                path(t, g, ox + 58f, oy + 56f, 56f, 36f, listOf(0f to 1f, 0.35f to 0.25f, 0.55f to 0.65f, 0.75f to 0f, 1f to 1f), Tok.ON_SECONDARY_CONTAINER, true),
                txt(t, g, "Headphones", ox + 14f, oy + 160f, 15f, 500, Tok.ON_SURFACE),
                txt(t, g, "Wireless", ox + 14f, oy + 180f, 12f, 400, Tok.ON_SURFACE_VARIANT),
                txt(t, g, "$129", ox + 14f, oy + 210f, 18f, 700, Tok.ON_SURFACE),
                dot(t, g, ox + 126f, oy + 192f, 34f, Tok.PRIMARY),
                box(t, g, ox + 136f, oy + 208f, 14f, 2f, 1f, Tok.ON_PRIMARY, tr("plus_h")),
                box(t, g, ox + 142f, oy + 202f, 2f, 14f, 1f, Tok.ON_PRIMARY, tr("plus_v")),
            )
        },
        ComponentDef("kit-rating", "Rating", 136f, 24f) { ox, oy, g, t -> rating(t, g, ox, oy) },
        ComponentDef("kit-notification", "Notification", 344f, 88f) { ox, oy, g, t ->
            listOf(
                box(t, g, ox, oy, 344f, 88f, 24f, Tok.SURFACE_HIGH),
                dot(t, g, ox + 14f, oy + 14f, 36f, Tok.PRIMARY),
                star(t, g, ox + 23f, oy + 23f, 18f, Tok.ON_PRIMARY),
                txt(t, g, "Vexel", ox + 62f, oy + 22f, 12f, 500, Tok.ON_SURFACE_VARIANT),
                txt(t, g, tr("title"), ox + 62f, oy + 44f, 15f, 600, Tok.ON_SURFACE),
                txt(t, g, tr("message"), ox + 62f, oy + 66f, 13f, 400, Tok.ON_SURFACE_VARIANT),
                txt(t, g, "now", ox + 302f, oy + 22f, 12f, 400, Tok.ON_SURFACE_VARIANT),
            )
        },
        ComponentDef("kit-player", "Mini player", 344f, 72f) { ox, oy, g, t ->
            listOf(
                box(t, g, ox, oy, 344f, 72f, 20f, Tok.SECONDARY_CONTAINER),
                box(t, g, ox + 10f, oy + 10f, 52f, 52f, 12f, Tok.TERTIARY_CONTAINER, tr("background")),
                txt(t, g, "Night drive", ox + 74f, oy + 26f, 15f, 600, Tok.ON_SECONDARY_CONTAINER),
                txt(t, g, "Aurora", ox + 74f, oy + 47f, 13f, 400, Tok.ON_SECONDARY_CONTAINER),
                path(t, g, ox + 260f, oy + 26f, 17f, 20f, listOf(0f to 0f, 1f to 0.5f, 0f to 1f), Tok.ON_SECONDARY_CONTAINER, true),
                path(t, g, ox + 306f, oy + 27f, 14f, 18f, listOf(0f to 0f, 0.8f to 0.5f, 0f to 1f), Tok.ON_SECONDARY_CONTAINER, true),
                box(t, g, ox + 319f, oy + 27f, 3f, 18f, 1.5f, Tok.ON_SECONDARY_CONTAINER, tr("icon")),
            )
        },
        ComponentDef("kit-bar-chart", "Bar chart", 328f, 208f) { ox, oy, g, t -> barChart(t, g, ox, oy) },
        ComponentDef("kit-donut", "Donut chart", 160f, 160f) { ox, oy, g, t -> donut(t, g, ox, oy) },
        ComponentDef("kit-calendar", "Calendar (month)", 328f, 300f) { ox, oy, g, t -> calendar(t, g, ox, oy) },
        ComponentDef("kit-skeleton", "Skeleton loading", 328f, 56f) { ox, oy, g, t -> skeleton(t, g, ox, oy) },
    )
}
