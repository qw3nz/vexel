# Сторонний код и ресурсы

| Компонент | Где | Лицензия |
| --- | --- | --- |
| Backdrop (Kyant0, AndroidLiquidGlass) | `app/src/main/kotlin/com/kyant/backdrop/` | Apache-2.0, текст в `LICENSE.txt` рядом |
| AndroidX / Jetpack Compose / Material 3 | зависимости Gradle | Apache-2.0 |
| Inter (RSMS) — файлы `InterSA-*.otf` | `app/src/main/assets/fonts/` | SIL OFL 1.1, текст в `Inter-OFL.txt` |
| Figtree (Erik Kennedy) | `app/src/main/assets/fonts/` | SIL OFL 1.1, текст в `Figtree-OFL.txt` |
| Наборы иконок | `app/src/main/assets/ui/` | Apache-2.0, текст в `ICONS_LICENSE.txt` |
| Glasmio (iOS Liquid Glass) | зависимости Gradle | Apache-2.0 |
| Значки SF Symbols (Apple), приходят вместе с Glasmio | в APK попадает нужная часть | права принадлежат Apple, условия использования SF Symbols |

## Что проверено

- `app/src/main/assets/ui/icons.json` — векторные пути в стиле Material Symbols (Apache-2.0, текст лицензии рядом в
  `ICONS_LICENSE.txt`). Это не SF Symbols.
- Стиль iOS на Glasmio использует значки SF Symbols: в исходниках их нет, но при сборке часть набора попадает в APK.
  Лицензия Apple разрешает их только в приложениях для платформ Apple, это стоит учитывать при распространении.
- Раздел «Смешнявки» в открытой сборке выключен (`"funny": false` в `assets/SettingsRow.json`), картинки
  (`assets/fun/*`: маскот, мемы, сгенерированные нейросетью манулы) из репозитория удалены. Если форк захочет
  вернуть раздел, нужно положить в `assets/fun` собственные изображения.
- Логотип и иконки приложения — собственные.
