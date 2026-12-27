package github.qwenz.vexel.render

/**
 * Поиск иконок по смыслу, как в Google Icons: у иконки есть несколько ключевых слов, запрос можно писать по-русски.
 * Слова иконки берутся из её имени (home_work -> home, work), к ним добавляются синонимы из групп ниже.
 * Группа - слова одного смысла; иконка с любым словом группы находится по любому другому слову.
 */
object IconSearch {
    private val groups: List<List<String>> = listOf(
        listOf("delete", "trash", "bin", "remove", "garbage", "корзина", "удалить", "мусор", "урна"),
        listOf("add", "plus", "new", "create", "добавить", "плюс", "новый", "создать"),
        listOf("close", "cancel", "clear", "x", "закрыть", "отмена", "крестик"),
        listOf("check", "done", "ok", "tick", "confirm", "галочка", "готово", "подтвердить"),
        listOf("edit", "pencil", "write", "draw", "карандаш", "редактировать", "писать", "рисовать"),
        listOf("settings", "gear", "cog", "preferences", "tune", "настройки", "шестерёнка", "шестеренка", "параметры"),
        listOf("home", "house", "main", "дом", "домой", "главная"),
        listOf("search", "find", "magnify", "lookup", "поиск", "найти", "лупа"),
        listOf("menu", "hamburger", "list", "меню", "список"),
        listOf("more", "dots", "ellipsis", "options", "ещё", "еще", "точки"),
        listOf("back", "arrow", "previous", "left", "назад", "стрелка", "влево"),
        listOf("forward", "next", "right", "вперёд", "вперед", "дальше", "вправо"),
        listOf("up", "top", "above", "вверх", "верх"),
        listOf("down", "bottom", "below", "вниз", "низ"),
        listOf("expand", "chevron", "caret", "развернуть", "шеврон"),
        listOf("favorite", "heart", "like", "love", "сердце", "нравится", "лайк", "избранное"),
        listOf("star", "rate", "bookmark", "звезда", "рейтинг", "закладка"),
        listOf("share", "send", "поделиться", "отправить"),
        listOf("mail", "email", "message", "letter", "inbox", "почта", "письмо", "сообщение"),
        listOf("chat", "comment", "forum", "sms", "чат", "комментарий", "переписка"),
        listOf("call", "phone", "telephone", "звонок", "телефон", "позвонить"),
        listOf("person", "account", "user", "profile", "people", "человек", "аккаунт", "профиль", "пользователь", "люди"),
        listOf("group", "groups", "team", "community", "группа", "команда"),
        listOf("lock", "secure", "security", "private", "замок", "заблокировать", "безопасность"),
        listOf("key", "password", "ключ", "пароль"),
        listOf("visibility", "eye", "view", "show", "глаз", "показать", "видимость"),
        listOf("hide", "invisible", "off", "скрыть", "невидимый"),
        listOf("notifications", "bell", "alert", "alarm", "уведомления", "колокольчик", "звонок", "оповещение"),
        listOf("camera", "photo", "picture", "image", "photo_camera", "камера", "фото", "картинка", "изображение"),
        listOf("gallery", "collections", "album", "галерея", "альбом"),
        listOf("video", "movie", "film", "videocam", "видео", "кино", "фильм"),
        listOf("music", "audio", "note", "song", "музыка", "аудио", "песня", "нота"),
        listOf("play", "start", "run", "играть", "пуск", "воспроизвести"),
        listOf("pause", "пауза"),
        listOf("stop", "square", "стоп"),
        listOf("volume", "sound", "speaker", "громкость", "звук", "динамик"),
        listOf("mic", "microphone", "record", "микрофон", "запись"),
        listOf("folder", "directory", "папка", "каталог"),
        listOf("file", "document", "description", "article", "файл", "документ", "страница"),
        listOf("download", "save_alt", "скачать", "загрузить"),
        listOf("upload", "publish", "выгрузить", "загрузка"),
        listOf("save", "disk", "floppy", "сохранить", "дискета"),
        listOf("copy", "content_copy", "duplicate", "clone", "копировать", "дубликат", "копия"),
        listOf("paste", "content_paste", "вставить"),
        listOf("cut", "scissors", "content_cut", "вырезать", "ножницы"),
        listOf("undo", "revert", "отменить", "вернуть"),
        listOf("redo", "повторить"),
        listOf("refresh", "reload", "sync", "update", "autorenew", "обновить", "синхронизация", "перезагрузить"),
        listOf("info", "information", "help", "about", "инфо", "информация", "справка", "помощь"),
        listOf("warning", "error", "caution", "report", "предупреждение", "ошибка", "внимание"),
        listOf("link", "chain", "url", "attach", "ссылка", "цепь", "прикрепить"),
        listOf("location", "place", "pin", "map", "gps", "место", "карта", "геолокация", "метка"),
        listOf("language", "globe", "world", "web", "public", "язык", "мир", "интернет", "сайт"),
        listOf("wifi", "network", "signal", "сеть", "вайфай"),
        listOf("bluetooth", "блютуз"),
        listOf("battery", "power", "charge", "батарея", "заряд", "питание"),
        listOf("brightness", "light", "sun", "light_mode", "яркость", "свет", "солнце", "светлая"),
        listOf("dark_mode", "moon", "night", "тёмная", "темная", "луна", "ночь"),
        listOf("palette", "color", "colors", "paint", "brush", "format_paint", "цвет", "палитра", "краска", "кисть"),
        listOf("fill", "bucket", "заливка", "ведро"),
        listOf("opacity", "transparency", "water_drop", "прозрачность"),
        listOf("layers", "stack", "слои", "слой"),
        listOf("grid", "view_module", "apps", "dashboard", "сетка", "приложения", "плитки"),
        listOf("crop", "trim", "frame", "обрезать", "обрезка", "рамка"),
        listOf("rotate", "turn", "flip", "повернуть", "поворот", "отразить"),
        listOf("zoom", "scale", "magnification", "масштаб", "увеличить", "приблизить"),
        listOf("fullscreen", "fit", "aspect", "во весь экран", "полноэкранный"),
        listOf("align", "format_align", "выровнять", "выравнивание"),
        listOf("text", "font", "title", "type", "format_size", "текст", "шрифт", "заголовок"),
        listOf("bold", "жирный"),
        listOf("italic", "курсив"),
        listOf("shape", "category", "shapes", "форма", "фигура", "фигуры"),
        listOf("circle", "ellipse", "круг", "овал"),
        listOf("rectangle", "rect", "crop_square", "прямоугольник", "квадрат"),
        listOf("triangle", "треугольник"),
        listOf("line", "remove", "horizontal_rule", "линия", "черта"),
        listOf("code", "developer", "terminal", "code_blocks", "код", "разработка", "терминал"),
        listOf("bug", "debug", "bug_report", "баг", "ошибка", "отладка"),
        listOf("shopping", "cart", "basket", "store", "shop", "покупки", "корзина", "магазин"),
        listOf("payment", "card", "credit", "money", "wallet", "оплата", "карта", "деньги", "кошелёк", "кошелек"),
        listOf("calendar", "date", "event", "schedule", "календарь", "дата", "событие", "расписание"),
        listOf("time", "clock", "schedule", "watch", "history", "время", "часы", "история"),
        listOf("timer", "hourglass", "stopwatch", "таймер", "секундомер", "песочные"),
        listOf("flag", "report", "флаг"),
        listOf("tag", "label", "sell", "ярлык", "метка", "тег"),
        listOf("filter", "sort", "tune", "filter_list", "фильтр", "сортировка"),
        listOf("swap", "compare", "exchange", "обмен", "сравнить"),
        listOf("drag", "move", "open_with", "drag_indicator", "перетащить", "переместить"),
        listOf("pan", "hand", "pan_tool", "рука", "ладонь"),
        listOf("touch", "tap", "fingerprint", "touch_app", "касание", "палец", "отпечаток"),
        listOf("keyboard", "клавиатура"),
        listOf("mouse", "cursor", "pointer", "ads_click", "мышь", "курсор", "указатель"),
        listOf("computer", "laptop", "desktop", "pc", "компьютер", "ноутбук"),
        listOf("smartphone", "mobile", "phone_android", "phone_iphone", "смартфон", "мобильный"),
        listOf("tablet", "планшет"),
        listOf("tv", "television", "телевизор"),
        listOf("print", "printer", "печать", "принтер"),
        listOf("cloud", "облако"),
        listOf("storage", "database", "data", "хранилище", "база", "данные"),
        listOf("bolt", "flash", "lightning", "electric", "молния", "вспышка"),
        listOf("fire", "whatshot", "огонь", "горячее"),
        listOf("eco", "leaf", "nature", "plant", "листок", "природа", "растение"),
        listOf("pets", "paw", "dog", "cat", "animal", "животные", "лапа", "собака", "кошка"),
        listOf("restaurant", "food", "dining", "eat", "еда", "ресторан"),
        listOf("coffee", "cafe", "cup", "кофе", "чашка"),
        listOf("car", "drive", "auto", "directions_car", "машина", "авто"),
        listOf("flight", "airplane", "plane", "travel", "самолёт", "самолет", "путешествие"),
        listOf("bike", "bicycle", "велосипед"),
        listOf("walk", "directions_walk", "pedestrian", "ходьба", "пешком"),
        listOf("school", "education", "learn", "book", "школа", "учёба", "учеба", "книга"),
        listOf("work", "business", "briefcase", "job", "работа", "бизнес", "портфель"),
        listOf("health", "medical", "hospital", "medication", "здоровье", "медицина", "больница"),
        listOf("fitness", "sports", "exercise", "workout", "спорт", "фитнес", "тренировка"),
        listOf("game", "gamepad", "controller", "sports_esports", "игра", "геймпад"),
        listOf("trophy", "award", "win", "emoji_events", "кубок", "награда"),
        listOf("emoji", "smile", "face", "mood", "sentiment", "смайлик", "улыбка", "лицо", "настроение"),
        listOf("gift", "present", "card_giftcard", "подарок"),
        listOf("celebration", "party", "праздник", "вечеринка"),
        listOf("translate", "перевод", "перевести"),
        listOf("accessibility", "доступность"),
        listOf("verified", "badge", "approved", "проверено", "значок"),
        listOf("block", "forbidden", "ban", "запретить", "запрет", "блок"),
        listOf("logout", "exit", "sign_out", "выход", "выйти"),
        listOf("login", "sign_in", "enter", "вход", "войти"),
        listOf("toolbar", "app_bar", "top_app_bar", "header", "панель", "тулбар", "шапка"),
        listOf("navigation", "bottom_navigation", "tabs", "tab", "навигация", "вкладки", "вкладка"),
        listOf("button", "smart_button", "кнопка"),
        listOf("switch", "toggle", "toggle_on", "переключатель", "тумблер"),
        listOf("slider", "linear_scale", "ползунок"),
        listOf("input", "text_fields", "textbox", "field", "ввод", "поле"),
        listOf("dialog", "popup", "modal", "диалог", "окно"),
        listOf("sheet", "bottom_sheet", "шторка"),
        listOf("card", "web_asset", "карточка"),
        listOf("screen", "page", "экран"),
        listOf("layout", "view_quilt", "view_agenda", "макет", "раскладка"),
        listOf("column", "view_column", "столбец", "колонка"),
        listOf("row", "table_rows", "строка", "ряд"),
        listOf("padding", "margin", "space", "spacing", "отступ", "поле", "интервал"),
        listOf("size", "width", "height", "straighten", "размер", "ширина", "высота"),
    )

    private val byWord: Map<String, Set<Int>> by lazy {
        val m = HashMap<String, MutableSet<Int>>()
        groups.forEachIndexed { i, g -> for (w in g) m.getOrPut(w.lowercase()) { HashSet() }.add(i) }
        m
    }

    private fun tokens(s: String): List<String> = s.lowercase().split('_', ' ', '-').filter { it.isNotEmpty() }

    /** Группы, к которым относится слово: точно либо слово начинается так же. */
    private val memo = HashMap<String, Set<Int>>()

    private fun groupsOf(word: String): Set<Int> = memo.getOrPut(word) { computeGroups(word) }

    private fun computeGroups(word: String): Set<Int> {
        val out = HashSet<Int>()
        byWord[word]?.let { out += it }
        if (word.length >= 3) for ((w, g) in byWord) if (w.startsWith(word)) out += g
        return out
    }

    /**
     * Отбирает и сортирует имена иконок по запросу. Каждое слово запроса должно подойти иконке:
     * по имени (подстрока) или по смыслу (общая группа синонимов). Точные совпадения по имени идут первыми.
     */
    fun search(all: List<String>, query: String): List<String> {
        val words = tokens(query)
        if (words.isEmpty()) return all
        val qGroups = words.map { groupsOf(it) }
        val scored = ArrayList<Pair<Int, String>>()
        for (name in all) {
            val nt = tokens(name)
            var total = 0
            var ok = true
            for ((i, w) in words.withIndex()) {
                var best = 0
                if (name == w) best = 100
                else if (nt.any { it == w }) best = 60
                else if (nt.any { it.startsWith(w) }) best = 45
                else if (w.length >= 2 && name.contains(w)) best = 30
                else if (qGroups[i].isNotEmpty() && nt.any { t -> groupsOf(t).any { it in qGroups[i] } }) best = 15
                if (best == 0) { ok = false; break }
                total += best
            }
            if (ok) scored += (total - name.length / 4) to name
        }
        return scored.sortedWith(compareByDescending<Pair<Int, String>> { it.first }.thenBy { it.second }).map { it.second }
    }
}
