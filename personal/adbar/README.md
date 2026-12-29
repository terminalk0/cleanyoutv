# AdBar («Полоса рекламы»)

Небольшое приложение для Android TV (`com.gathin.adbar`), которое рисует чёрную полосу
внизу экрана поверх плеера Кинопоиска (`ru.kinopoisk.tv`), чтобы закрыть постоянный
рекламный баннер канала. Проверено на Xiaomi TV (Android 9, SDK 28, прошивка на базе MStar).

## Как работает

- Служба спецвозможностей `PlayerBarService` слушает `TYPE_WINDOW_STATE_CHANGED`:
  - окно `ru.kinopoisk.tv` с классом `*PlayerActivity` (например,
    `ru.kinopoisk.player.television.presentation.TelevisionPlayerActivity`) или классом
    `ru.kinopoisk.player*` — показывает полосу (высота по умолчанию 150 px, `TYPE_APPLICATION_OVERLAY`);
  - окно любого другого настоящего экрана (класс заканчивается на `Activity` — меню Кинопоиска,
    лаунчер, YouTube и т.д.) — скрывает полосу.
- Окна, которые **не** являются `Activity` (панели, диалоги внутри плеера и особенно шкала громкости
  `com.android.systemui.mitv.volume.VolumVerticalDialog`), полосу **не скрывают**. Это важно:
  индикатор громкости прилетает с пакетом `com.android.systemui` и сбрасывал бы состояние плеера.
- Флаг «сейчас в плеере» (`in_player`) и настройки (`enabled`, `height`) хранятся в
  `SharedPreferences` (`adbar_prefs`), поэтому перезапуск службы во время просмотра не теряет полосу.

## Жесты пультом по громкости

Прошивка MStar обрабатывает кнопки громкости раньше фильтра клавиш спецвозможностей —
`onKeyEvent` их не получает вообще. Поэтому жесты определяются **по изменению индекса громкости**
(`AudioManager.getStreamVolume`, опрос раз в 80 мс), только когда открыт плеер Кинопоиска:

- **Два быстрых шага Громкость+** — включить полосу (`enabled = true`).
- **Два быстрых шага Громкость−** — выключить полосу (`enabled = false`).
- **Игнорируется:** 3 и более шага подряд, интервал между шагами > 300 мс, серия длиннее ~450 мс,
  скачок >= 4 единиц, а также срабатывание mute (с паузой 600 мс). Поэтому долгое нажатие
  со ступенчатым снижением и уходом в мьют работает штатно и полосу не переключает.
- Кнопки **никогда не перехватываются и не блокируются** (`flagRequestFilterKeyEvents` не используется):
  одиночные нажатия, автоповтор и мьют не задерживаются. Побочный эффект: при двойном нажатии
  громкость меняется на ~2 шага.

В приложениях ТВ есть иконка **«Полоса рекламы»** (`MainActivity`): D-pad кнопки вкл/выкл и `±10 px`
высоты (40–300 px), без ADB.

## Сборка

JDK 17, Android SDK platform 34, build-tools 34.0.0:

```sh
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk   # или local.properties с sdk.dir
./gradlew assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk` (подписан debug-ключом сборки —
для обновления через `pm install -r` подпись должна совпадать).

## Установка и включение

На устройстве должно быть место в `/data` выше порога low-storage, иначе `pm install` откажет.

```sh
adb connect <tv ip>:5555
adb push app/build/outputs/apk/release/app-release.apk /data/local/tmp/adbar.apk
adb shell pm install -r /data/local/tmp/adbar.apk
adb shell rm -f /data/local/tmp/adbar.apk
adb shell appops set com.gathin.adbar SYSTEM_ALERT_WINDOW allow
```

Служба включается через `enabled_accessibility_services`. **Важно не перезаписать существующие
службы** (например, `InputKeyService` лаунчера `com.gathin.tvhome/.InputKeyService`):

```sh
adb shell settings get secure enabled_accessibility_services
# Дописать к текущему значению через двоеточие (если значение пустое/null — только наш компонент):
adb shell settings put secure enabled_accessibility_services "<existing>:com.gathin.adbar/.PlayerBarService"
adb shell settings put secure accessibility_enabled 1
```

После перезагрузки служба стартует автоматически. Если после `pm install -r` служба не переподключилась:
`settings put` с тем же самым значением не отправляет уведомление — нужно временно записать значение
без `com.gathin.adbar/.PlayerBarService` и затем вернуть с ним (с паузой ~2 с).

## Отключение / удаление

```sh
adb shell settings put secure enabled_accessibility_services "<existing>"
adb shell pm uninstall --user 0 com.gathin.adbar
```
