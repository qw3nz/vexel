package github.qwenz.vexel.data

import github.qwenz.vexel.i18n.trOr
import java.util.Locale

/**
 * Заготовки на раскладках: тулбар (Linear по горизонтали с пунктами, у каждого пункта Linear по вертикали: значок и подпись)
 * и колонка-карточка. Пункты - вложенные группы: к ним применяются отступы и вес, у слоёв можно менять значок и текст,
 * а в поле «Действие при нажатии» назначить переход на экран.
 */
object LayoutComponents {
    private fun num(v: Float) = String.format(Locale.US, "%.3f", v)
    private fun poly(pts: List<Pair<Float, Float>>) =
        pts.mapIndexed { i, (x, y) -> (if (i == 0) "M " else "L ") + num(x) + " " + num(y) }.joinToString(" ")

    private val HOME = poly(listOf(0f to 0.48f, 0.5f to 0f, 1f to 0.48f, 0.88f to 0.48f, 0.88f to 1f, 0.12f to 1f, 0.12f to 0.48f, 0f to 0.48f))
    private val STAR = poly(listOf(0.5f to 0f, 0.62f to 0.36f, 1f to 0.38f, 0.7f to 0.62f, 0.8f to 1f, 0.5f to 0.78f, 0.2f to 1f, 0.3f to 0.62f, 0f to 0.38f, 0.38f to 0.36f, 0.5f to 0f))
    private val PLUS = "M 0.5 0 L 0.5 1 M 0 0.5 L 1 0.5"
    private val HEART = poly(listOf(0.5f to 1f, 0.05f to 0.5f, 0f to 0.25f, 0.2f to 0.02f, 0.5f to 0.25f, 0.8f to 0.02f, 1f to 0.25f, 0.95f to 0.5f, 0.5f to 1f))

    private val CHECK = "M 0.05 0.55 L 0.38 0.9 L 0.95 0.1"
    private val MENU = "M 0 0.15 L 1 0.15 M 0 0.5 L 1 0.5 M 0 0.85 L 1 0.85"
    private val SEARCH = "M 0.4 0 L 0.65 0.08 L 0.78 0.3 L 0.75 0.55 L 0.58 0.72 L 0.32 0.72 L 0.12 0.55 L 0.05 0.3 L 0.15 0.1 L 0.4 0 M 0.58 0.72 L 1 1"
    private val USER = "M 0.5 0.05 L 0.7 0.15 L 0.7 0.4 L 0.5 0.5 L 0.3 0.4 L 0.3 0.15 L 0.5 0.05 M 0.1 1 L 0.2 0.7 L 0.5 0.58 L 0.8 0.7 L 0.9 1"

    /** Значки для выбора у пунктов: название и контур в единичном квадрате. */
    val icons: List<Pair<String, String>> = listOf(
        trOr("ic_home", "Дом") to HOME, trOr("ic_star", "Звезда") to STAR, trOr("ic_plus", "Плюс") to PLUS,
        trOr("ic_heart", "Сердце") to HEART, trOr("ic_check", "Галочка") to CHECK, trOr("ic_menu", "Меню") to MENU,
        trOr("ic_search", "Поиск") to SEARCH, trOr("ic_user", "Профиль") to USER,
    )

    private fun icon(t: Tone, g: String, outer: String, path: String, x: Float, y: Float, tok: Int) =
        Node(newId(), NodeKind.PATH, trOr("icon", "Значок"), x, y, 24f, 24f, fill = 0, stroke = t.color(tok), strokeWidth = 2f,
            path = path, group = g, outer = outer, strokeToken = tok)

    private fun text(t: Tone, g: String, outer: String, s: String, x: Float, y: Float, size: Float, weight: Int, tok: Int): Node =
        Components.label(t, g, s, 0f, 0f, size, weight, tok).let { it.copy(x = x, y = y, group = g, outer = outer) }

    val list: List<ComponentDef> = listOf(
        ComponentDef("lay-toolbar", "Toolbar (Linear)", 360f, 72f) { ox, oy, g, t ->
            val items = listOf(
                Triple(trOr("lay_home", "Главная"), HOME, Tok.PRIMARY),
                Triple(trOr("lay_fav", "Избранное"), STAR, Tok.ON_SURFACE_VARIANT),
                Triple(trOr("lay_add", "Создать"), PLUS, Tok.ON_SURFACE_VARIANT),
                Triple(trOr("lay_likes", "Лайки"), HEART, Tok.ON_SURFACE_VARIANT),
            )
            val nodes = ArrayList<Node>()
            val bg = Components.rect(t, trOr("background", "Фон"), g, ox, oy, 360f, 72f, 28f, Tok.SURFACE_CONTAINER)
            nodes += bg
            val subs = ArrayList<String>()
            items.forEachIndexed { i, (label, path, tok) ->
                val sub = newId(); subs += sub
                val px = ox + 24f + i * 80f
                nodes += icon(t, sub, g, path, px + 8f, oy + 14f, tok)
                nodes += text(t, sub, g, label, px, oy + 44f, 12f, 500, tok)
            }
            var out: List<Node> = nodes
            out = Layouts.setMar(out, bg.id, LayMar(free = true))
            out = Layouts.setSpec(out, g, LaySpec('h', gap = 0f, pl = 12f, pt = 8f, pr = 12f, pb = 8f, align = 1, just = 3, w = 360f, h = 72f))
            for (s in subs) out = Layouts.setSpec(out, s, LaySpec('v', gap = 4f, align = 1))
            Layouts.relayoutAll(out)
        },
        ComponentDef("lay-column", "Card (Linear)", 280f, 150f) { ox, oy, g, t ->
            val bg = Components.rect(t, trOr("background", "Фон"), g, ox, oy, 280f, 150f, 24f, Tok.SURFACE_CONTAINER)
            val a = Components.labelLeft(t, g, trOr("title", "Заголовок"), ox + 16f, oy + 28f, 22f, 500, Tok.ON_SURFACE)
            val b = Components.labelLeft(t, g, trOr("lay_sub", "Подзаголовок"), ox + 16f, oy + 70f, 14f, 400, Tok.ON_SURFACE_VARIANT)
            val c = Components.rect(t, "Button", g, ox + 16f, oy + 100f, 120f, 40f, 9999f, Tok.PRIMARY)
            var out: List<Node> = listOf(bg, a, b, c)
            out = Layouts.setMar(out, bg.id, LayMar(free = true))
            out = Layouts.setMar(out, b.id, LayMar(t = 4f))
            out = Layouts.setMar(out, c.id, LayMar(t = 16f))
            out = Layouts.setSpec(out, g, LaySpec('v', gap = 0f, pl = 16f, pt = 16f, pr = 16f, pb = 16f, align = 0, just = 0, w = 280f, h = 0f))
            Layouts.relayoutAll(out)
        },
    )
}
