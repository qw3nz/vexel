package github.qwenz.vexel.data

import github.qwenz.vexel.i18n.trOr

/** Дополнительные заготовки: пустое состояние, поле кода, шаги, карточка тарифа, строка профиля, заголовок раздела. */
object MoreComponents {
    private fun rect(t: Tone, g: String, x: Float, y: Float, w: Float, h: Float, corner: Float, fill: Int, stroke: Int = -1, sw: Float = 0f) =
        Components.rect(t, "", g, x, y, w, h, corner, fill, stroke, sw)

    private fun oval(t: Tone, g: String, x: Float, y: Float, d: Float, fill: Int) = Components.oval(t, "", g, x, y, d, d, fill)
    private fun mid(t: Tone, g: String, s: String, cx: Float, cy: Float, size: Float, weight: Int, tok: Int) = Components.label(t, g, s, cx, cy, size, weight, tok)
    private fun left(t: Tone, g: String, s: String, x: Float, cy: Float, size: Float, weight: Int, tok: Int) = Components.labelLeft(t, g, s, x, cy, size, weight, tok)

    /** Шаги: [current] - номер текущего с нуля (равен числу шагов - всё пройдено). */
    fun stepper(t: Tone, g: String, ox: Float, oy: Float, count: Int = 4, current: Int = 1,
                names: List<String> = listOf("Данные", "Адрес", "Оплата", "Готово")): List<Node> {
        val out = ArrayList<Node>()
        val span = 252f / (count - 1).coerceAtLeast(1)
        for (i in 0 until count) {
            val cx = ox + 14f + i * span
            if (i < count - 1 && span > 30f) out += rect(t, g, cx + 14f, oy + 13f, span - 28f, 2f, 1f, if (i < current) Tok.PRIMARY else Tok.OUTLINE_VARIANT)
            out += when {
                i < current -> oval(t, g, cx - 14f, oy, 28f, Tok.PRIMARY)
                i == current -> Components.ring(t, "", g, cx - 14f, oy, 28f, Tok.PRIMARY, 2f)
                else -> oval(t, g, cx - 14f, oy, 28f, Tok.SURFACE_HIGHEST)
            }
            out += mid(t, g, (i + 1).toString(), cx, oy + 14f, 13f, 600, if (i < current) Tok.ON_PRIMARY else if (i == current) Tok.PRIMARY else Tok.ON_SURFACE_VARIANT)
            val name = names.getOrElse(i) { "" }
            if (name.isNotEmpty()) out += mid(t, g, name, cx, oy + 44f, 12f, 400, if (i <= current) Tok.ON_SURFACE else Tok.ON_SURFACE_VARIANT)
        }
        return out
    }

    val list: List<ComponentDef> = listOf(
        // пустое состояние: значок в круге, заголовок, пояснение и кнопка
        ComponentDef("empty-state", trOr("c_empty_state", "Пустое состояние"), 280f, 236f) { ox, oy, g, t ->
            listOf(
                oval(t, g, ox + 100f, oy, 80f, Tok.PRIMARY_CONTAINER),
                rect(t, g, ox + 122f, oy + 30f, 36f, 20f, 6f, Tok.ON_PRIMARY_CONTAINER),
                mid(t, g, trOr("c_empty_title", "Здесь пока пусто"), ox + 140f, oy + 112f, 20f, 600, Tok.ON_SURFACE),
                mid(t, g, trOr("c_empty_text", "Добавьте первый элемент"), ox + 140f, oy + 142f, 14f, 400, Tok.ON_SURFACE_VARIANT),
                rect(t, g, ox + 70f, oy + 178f, 140f, 48f, 9999f, Tok.PRIMARY),
                mid(t, g, trOr("c_add", "Добавить"), ox + 140f, oy + 202f, 15f, 500, Tok.ON_PRIMARY),
            )
        },
        // поле для кода из четырёх цифр, первая ячейка активна
        ComponentDef("otp-field", trOr("c_otp", "Поле кода"), 260f, 64f) { ox, oy, g, t ->
            val out = ArrayList<Node>()
            for (i in 0 until 4) {
                val x = ox + i * 68f
                out += if (i == 0) rect(t, g, x, oy, 56f, 64f, 16f, Tok.SURFACE_HIGH, Tok.PRIMARY, 2f) else rect(t, g, x, oy, 56f, 64f, 16f, Tok.SURFACE_HIGH)
                out += mid(t, g, listOf("4", "2", "", "")[i], x + 28f, oy + 32f, 24f, 600, Tok.ON_SURFACE)
            }
            out.filter { it.kind != NodeKind.TEXT || it.text.isNotEmpty() }
        },
        // шаги: пройденные залиты, текущий с обводкой, будущие серые
        ComponentDef("stepper", trOr("c_stepper", "Шаги"), 280f, 56f) { ox, oy, g, t -> stepper(t, g, ox, oy) },
        // карточка тарифа с ценой, тремя преимуществами и кнопкой
        ComponentDef("pricing-card", trOr("c_pricing", "Карточка тарифа"), 240f, 320f) { ox, oy, g, t ->
            val out = arrayListOf(
                rect(t, g, ox, oy, 240f, 320f, 28f, Tok.SURFACE_CONTAINER, Tok.OUTLINE_VARIANT, 1f),
                left(t, g, trOr("c_plan", "Pro"), ox + 24f, oy + 36f, 16f, 600, Tok.PRIMARY),
                left(t, g, "490 ₽", ox + 24f, oy + 82f, 40f, 700, Tok.ON_SURFACE),
                left(t, g, trOr("c_per_month", "в месяц"), ox + 24f, oy + 116f, 14f, 400, Tok.ON_SURFACE_VARIANT),
            )
            for ((i, s) in listOf("Без рекламы", "Экспорт в 4K", "Облачные копии").withIndex()) {
                out += oval(t, g, ox + 24f, oy + 148f + i * 36f, 8f, Tok.PRIMARY)
                out += left(t, g, s, ox + 44f, oy + 152f + i * 36f, 15f, 400, Tok.ON_SURFACE)
            }
            out += rect(t, g, ox + 24f, oy + 256f, 192f, 48f, 9999f, Tok.PRIMARY)
            out += mid(t, g, trOr("c_choose", "Выбрать"), ox + 120f, oy + 280f, 15f, 500, Tok.ON_PRIMARY)
            out
        },
        // строка профиля: аватар, имя, подпись и кнопка
        ComponentDef("profile-row", trOr("c_profile_row", "Строка профиля"), 328f, 72f) { ox, oy, g, t ->
            listOf(
                oval(t, g, ox, oy + 8f, 56f, Tok.TERTIARY_CONTAINER),
                left(t, g, trOr("c_name", "Алиса Ким"), ox + 72f, oy + 26f, 17f, 600, Tok.ON_SURFACE),
                left(t, g, trOr("c_status", "в сети"), ox + 72f, oy + 50f, 14f, 400, Tok.ON_SURFACE_VARIANT),
                rect(t, g, ox + 232f, oy + 16f, 96f, 40f, 9999f, Tok.SECONDARY_CONTAINER),
                mid(t, g, trOr("c_follow", "Читать"), ox + 280f, oy + 36f, 14f, 500, Tok.ON_SECONDARY_CONTAINER),
            )
        },
        // заголовок раздела со ссылкой «Все»
        ComponentDef("section-title", trOr("c_section_title", "Заголовок раздела"), 328f, 40f) { ox, oy, g, t ->
            listOf(
                left(t, g, trOr("c_section", "Недавние"), ox, oy + 20f, 20f, 600, Tok.ON_SURFACE),
                left(t, g, trOr("c_all", "Все"), ox + 296f, oy + 20f, 14f, 500, Tok.PRIMARY),
            )
        },
    )
}
