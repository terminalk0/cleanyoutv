# MiTV-MSSP1 (nino): бэкапы и откат

Сессия CleanYourTV для телевизора **Xiaomi MiTV-MSSP1 (nino), Android TV 9 (SDK 28), прошивка PI.5925**, адрес `192.168.89.22` (MAC `EC:FA:5C:F1:D9:F6`).

Репозиторий приватный: внутри есть серийный номер, MAC, IP и имя устройства. Не публикуйте его.

## Что сделано

- Деблоат: 19 пакетов переведены в `disabled-user` (телеметрия Xiaomi, PatchWall и его каналы, рекомендации Google, отправители отчётов, автоустановщик партнёров, TV Manager, Play Games, Films, WebView Shell, Print Spooler, Talkback, MiMusic, галерея). Ничего не удалено.
- Оставлены по просьбе владельца: Google Assistant, Chromecast, обновления прошивки (`com.xiaomi.mitv.updateservice`), скринсейвер `com.mitv.dream` и `com.google.android.backdrop`, Live TV и HDMI-сервисы.
- Установлен лаунчер `com.gathin.tvhome` (собран из этого репозитория), штатный `com.google.android.tvlauncher` отключён и снят с Home.
- Док: YouTube, Кинопоиск, VK Видео, Media Player. Настройки лаунчера — `launcher/app/src/main/res/values/config.xml`.
- Отладка по сети выключена, порт 5555 проверен после перезагрузки: закрыт.

## Что лежит здесь

| Путь | Что это |
|---|---|
| `lists/debloat-nino.txt` | Итоговый список отключённых пакетов (с пометками, что и почему оставлено). |
| `lists/batches/` | Те же пакеты, разбитые на 4 партии — так они применялись. |
| `device-dumps/packages-before.txt` | Все пакеты до изменений. |
| `device-dumps/disabled-before.txt` | Отключённые пакеты до изменений (было пусто). |
| `device-dumps/getprop.txt` | Полный `getprop` (серийник, MAC). |
| `device-dumps/settings-global.txt` | Глобальные настройки Android до изменений. |
| `recovery-records/` | Записи `disable.sh` из `~/.cleanyourtv/`: состояние каждого пакета до отключения, Home и анимации. |
| `restore.sh` | Скрипт полного отката (см. ниже). |

## Как откатить

1. Включите на телевизоре отладку: Настройки → О телевизоре → 7 раз OK на «Сборка» → Для разработчиков → Отладка по USB/сети. Телевизор должен быть в той же сети.
2. На компьютере:

```bash
git clone https://github.com/terminalk0/cleanyoutv
cd cleanyoutv
python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt
TV_HOST=192.168.89.22 personal/restore.sh
```

3. Перезагрузите телевизор.

`restore.sh` делает три вещи: возвращает отключённые пакеты (`tools/restore.sh`), включает `com.google.android.tvlauncher` и делает его Home. Сам лаунчер `com.gathin.tvhome` остаётся установленным — если он больше не нужен, удалите его в Настройки → Приложения или командой:

```bash
TV_HOST=192.168.89.22 tools/venv/bin/python -I tools/tv.py 'pm uninstall --user 0 com.gathin.tvhome'
```

### Про записи отката

`tools/restore.sh` ищет запись по абсолютному пути списка и IP (`~/.cleanyourtv/recovery-<ip>-<hash>.json`). Записи в `recovery-records/` сняты для путей вида `/Users/filalex/Documents/git/cleanyourtv/work/batchN.txt` — на другой машине или из другой папки путь не совпадёт, и `restore.sh` просто включит все пакеты из списка. Для этого телевизора это безопасно: до сессии все они были включены (см. `disabled-before.txt`).

Если хотите откатываться именно по записям, скопируйте их в `~/.cleanyourtv/` и запускайте `restore.sh` с теми же путями списков, что указаны в поле `list` внутри JSON.

## Если после обновления прошивки что-то вернулось

После обновления пакеты и штатный Home возвращаются. Включите отладку и сравните состояние с итоговым списком:

```bash
TV_HOST=192.168.89.22 tools/venv/bin/python -I tools/check.py personal/lists/debloat-nino.txt
TV_HOST=192.168.89.22 tools/venv/bin/python -I tools/check.py personal/lists/debloat-nino.txt --fix
```

## Пересобрать лаунчер

Нужны JDK 17 (в этой сессии стоял Temurin в `~/jdks/jdk-17.0.21+9/Contents/Home`) и Android SDK 34. Док и прочие настройки — в `launcher/app/src/main/res/values/config.xml`.

```bash
cd launcher
JAVA_HOME=~/jdks/jdk-17.0.21+9/Contents/Home \
ANDROID_HOME=/usr/local/share/android-commandlinetools \
TV_HOST=192.168.89.22 ./build-and-install.sh
```

## Важное

- Всё сделано через `pm disable-user`; ничего не удалено и не прошито.
- После работ отладка выключена. Порт 5555 в локальной сети больше не слушается.
- Не добавляйте этот каталог в публичный репозиторий: в нём идентификаторы устройства.
