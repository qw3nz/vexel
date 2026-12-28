<div align="center">

<img src="docs/logo.svg" width="96" alt="">

# Vexel

**Дизайн интерфейсов прямо на телефоне.**

Векторный редактор для Android: экраны, компоненты, анимация и жидкое стекло, без компьютера и аккаунта.

[![Релиз](https://img.shields.io/github/v/release/qw3nz/vexel?label=релиз&color=407D7C)](https://github.com/qw3nz/vexel/releases/latest)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
[![Лицензия](https://img.shields.io/badge/лицензия-MPL--2.0-555)](LICENSE)

[**Скачать**](#скачать) · [Что внутри](#что-внутри) · [Сборка](#сборка-из-исходников) · [Архитектура](ARCHITECTURE.md)

<br>

<img src="docs/images/editor.png" width="900" alt="Редактор с шаблонами «Вход» и «Главная» и список проектов">

</div>

<br>

<table>
<tr>
<td width="33%" valign="top">

### Экраны рядом
Все экраны проекта лежат на одном холсте. Слои и целые экраны копируются между проектами.

</td>
<td width="33%" valign="top">

### Готовые блоки
Компоненты Material 3 и iOS, шаблоны экранов. Свои выделенные слои можно сохранить как компонент.

</td>
<td width="33%" valign="top">

### Жидкое стекло
Преломление и блик считаются на GPU (AGSL), а при экспорте та же математика работает на CPU.

</td>
</tr>
<tr>
<td width="33%" valign="top">

### Анимация
Таймлайн с ключевыми кадрами и кривыми, просмотр в редакторе, экспорт в видео.

</td>
<td width="33%" valign="top">

### Проверка дизайна
Находит низкий контраст, мелкий текст, тесные зоны нажатия и выход за край. Часть исправляет сама.

</td>
<td width="33%" valign="top">

### Мост с кодом
Импорт экранов из кода Compose и экспорт обратно со строками и столбцами.

</td>
</tr>
</table>

<div align="center">
<br>
<img src="docs/images/styles.png" width="900" alt="Главный экран в трёх стилях: Material 3, Vexel и iOS">
<br>
<sub>Один редактор, три оболочки: Material 3, Vexel и iOS на <a href="https://github.com/qw3nz/vexel/blob/main/THIRD_PARTY_NOTICES.md">Glasmio</a></sub>
</div>

## Что внутри

| Раздел | Что есть |
| --- | --- |
| **Рисование** | фигуры, перо и карандаш, ножницы, булевы операции (в том числе с картинками), маски, группы |
| **Текст** | обводка, масштаб по осям, разбиение на строки, рамка по тексту |
| **Слои** | мультивыбор, копирование стиля, повтор рядом или сеткой, поворот и порядок |
| **Картинки** | отдельный редактор фото |
| **Проекты** | поиск, сортировка, закрепление, тон и стиль всего проекта (Material 3 или iOS 26) |
| **Импорт** | `.qwel`, SVG, значки, код Compose (`.kt` или проект в `.zip`) |
| **Экспорт** | PNG, SVG, видео, Compose, файл проекта `.qwel` |
| **ИИ-помощник** | по желанию: рисунок по описанию через OpenAI-совместимый API с вашим ключом |
| **Языки** | русский и английский (английский переведён не полностью) |

Проекты хранятся на устройстве, регистрация не нужна. Сеть используется для проверки обновлений и для ИИ-помощника, если вы его настроили.

## Скачать

| Платформа | Где взять | Состояние |
| --- | --- | --- |
| **Android 12+** | [APK из последнего релиза](https://github.com/qw3nz/vexel/releases/latest) | основная версия |
| **Windows, Linux** | сборка через [Actions → Desktop](https://github.com/qw3nz/vexel/actions/workflows/desktop.yml) | ранняя проба: открывает `.qwel` и показывает экраны и слои, холста пока нет |
| **iPhone** | — | в планах |

Скриншоты сняты с версии 3.1.0 из ветки `main`; версия в релизах может отставать.

<details>
<summary>Как установить APK</summary>

Скачайте `app-release.apk` на телефон, откройте и разрешите установку из этого источника. Если Android отказывается ставить обновление поверх старой версии, значит у сборок разные подписи: сохраните проекты в `.qwel`, удалите приложение и установите заново.

</details>

## Сборка из исходников

**На GitHub.** Сделайте форк, откройте **Actions → Android debug build → Run workflow**. APK появится в Releases форка как пре-релиз `build-N`.

**Локально.** Нужны JDK 21, Gradle 9.6 и Android SDK с платформой 37:

```bash
gradle :app:assembleDebug   # APK: app/build/outputs/apk/debug/
```

<details>
<summary>Постоянная подпись сборок</summary>

Чтобы новые сборки ставились поверх старых, добавьте в секреты репозитория свой ключ. Без них APK подписывается временным debug-ключом.

```bash
base64 -w0 release.jks | gh secret set RELEASE_KEYSTORE_B64 -R ВЛАДЕЛЕЦ/РЕПО
gh secret set RELEASE_STORE_PASSWORD -R ВЛАДЕЛЕЦ/РЕПО
gh secret set RELEASE_KEY_ALIAS -R ВЛАДЕЛЕЦ/РЕПО
gh secret set RELEASE_KEY_PASSWORD -R ВЛАДЕЛЕЦ/РЕПО
```

Сам ключ в репозиторий не добавляйте.

</details>

<details>
<summary>Ядро на Rust (необязательно)</summary>

Ускоряет размытие и кадры видео. Без него приложение работает.

```bash
cd native/qwel_native
cargo build --release --target aarch64-linux-android
```

</details>

## Участие

Баги и идеи пишите в [Issues](https://github.com/qw3nz/vexel/issues). При правках интерфейса проверяйте все три стиля и тёмную тему. Сторонние ресурсы добавляйте вместе с записью в [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Авторы и лицензия

Автор проекта **Qwenz** ([@Cheburek-Qwenz](https://github.com/Cheburek-Qwenz)): идея, дизайн и направление. **Claude** (Anthropic) и другие ИИ-ассистенты участвовали как соавторы кода. Подробнее в [`AUTHORS.md`](AUTHORS.md).

Код распространяется по [Mozilla Public License 2.0](LICENSE). Сторонние компоненты остаются под своими лицензиями: [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
